package dao;

import database.DatabaseConnection;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

public class NganSachDAO {
    public record ThongTin(
            String ma, int nam, String ky, String nguon,
            BigDecimal cap, String ghiChu, String trangThai
    ) {}

    public record Nguon(ThongTin thongTin, BigDecimal daChi, BigDecimal dangGiu, int soPhieu) {
        public BigDecimal khaDung() {
            return "HOAT_DONG".equals(thongTin.trangThai())
                    ? thongTin.cap().subtract(daChi).subtract(dangGiu)
                    : BigDecimal.ZERO;
        }
    }

    public record DanhSach(boolean quanLy, List<Nguon> nguon) {}

    private boolean quyen(Connection c, int user, boolean ghi) throws SQLException {
        try (PreparedStatement p = c.prepareStatement("""
                SELECT vai_tro, trang_thai FROM nguoi_dung
                WHERE ma_nguoi_dung = ? FOR UPDATE
                """)) {
            p.setInt(1, user);
            try (ResultSet r = p.executeQuery()) {
                if (r.next() && "HOAT_DONG".equals(r.getString(2))) {
                    if ("QUAN_LY".equals(r.getString(1))) {
                        return true;
                    }
                    if (!ghi && "NHAN_VIEN".equals(r.getString(1))) {
                        return false;
                    }
                }
            }
        }
        throw new IllegalArgumentException("Tài khoản không có quyền thực hiện thao tác ngân sách.");
    }

    private ThongTin doc(ResultSet r) throws SQLException {
        return new ThongTin(
                r.getString("ma_ngan_sach"), r.getInt("nam"), r.getString("ky"),
                r.getString("nguon_ngan_sach"), r.getBigDecimal("so_tien_duoc_cap"),
                r.getString("ghi_chu"), r.getString("trang_thai")
        );
    }

    public DanhSach lay(int user) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection()) {
            boolean admin = quyen(c, user, false);
            List<Nguon> rows = new ArrayList<>();
            try (PreparedStatement p = c.prepareStatement("""
                    SELECT n.*,
                           COALESCE(p.da_chi, 0) AS da_chi,
                           COALESCE(p.dang_giu, 0) AS dang_giu,
                           COALESCE(p.so_phieu, 0) AS so_phieu
                    FROM ngan_sach n
                    LEFT JOIN (
                        SELECT ma_ngan_sach, COUNT(*) AS so_phieu,
                               SUM(CASE WHEN trang_thai IN ('DA_LUU', 'DA_NHAP')
                                   THEN tong_tien ELSE 0 END) AS da_chi,
                               SUM(CASE WHEN trang_thai = 'CHO_NHAP'
                                   THEN tong_tien ELSE 0 END) AS dang_giu
                        FROM phieu_mua GROUP BY ma_ngan_sach
                    ) p ON p.ma_ngan_sach = n.ma_ngan_sach
                    ORDER BY n.nam DESC, n.ma_ngan_sach
                    """); ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    rows.add(new Nguon(doc(r), r.getBigDecimal("da_chi"),
                            r.getBigDecimal("dang_giu"), r.getInt("so_phieu")));
                }
            }
            return new DanhSach(admin, List.copyOf(rows));
        }
    }

    private ThongTin mot(Connection c, String ma) throws SQLException {
        try (PreparedStatement p = c.prepareStatement(
                "SELECT * FROM ngan_sach WHERE ma_ngan_sach = ? FOR UPDATE"
        )) {
            p.setString(1, ma);
            try (ResultSet r = p.executeQuery()) {
                return r.next() ? doc(r) : null;
            }
        }
    }

    private String text(String value, int max, String label, boolean required) {
        String next = Objects.toString(value, "").trim();
        if (next.length() > max || required && next.isEmpty()) {
            throw new IllegalArgumentException(label + " cần nội dung hợp lệ, tối đa " + max + " ký tự.");
        }
        return next;
    }

    public ThongTin kiemTra(ThongTin t) {
        if (t == null) {
            throw new IllegalArgumentException("Chưa có thông tin ngân sách.");
        }
        String ma = text(t.ma(), 12, "Mã", true).toUpperCase(Locale.ROOT);
        if (!ma.matches("[A-Z0-9_]{3,12}") || t.nam() < 2000 || t.nam() > 2100) {
            throw new IllegalArgumentException("Mã cần 3–12 chữ A–Z, số, gạch dưới; năm từ 2000–2100.");
        }
        if (t.cap() == null || t.cap().signum() < 0 || t.cap().scale() > 2
                || t.cap().compareTo(new BigDecimal("9999999999999.99")) > 0) {
            throw new IllegalArgumentException("Tiền cấp không âm, tối đa 2 số lẻ và không vượt giới hạn lưu trữ.");
        }
        if (!Set.of("HOAT_DONG", "DA_DONG").contains(Objects.toString(t.trangThai(), ""))) {
            throw new IllegalArgumentException("Trạng thái ngân sách không hợp lệ.");
        }
        return new ThongTin(
                ma, t.nam(), text(t.ky(), 30, "Kỳ", true),
                text(t.nguon(), 120, "Nguồn", true), t.cap(),
                text(t.ghiChu(), 2000, "Ghi chú", false), t.trangThai()
        );
    }

    private String snapshot(ThongTin t) {
        if (t == null) {
            return null;
        }
        return "Mã: " + t.ma() + "\nNăm: " + t.nam() + "\nKỳ: " + t.ky()
                + "\nNguồn: " + t.nguon() + "\nTiền cấp: " + t.cap().toPlainString()
                + "\nTrạng thái: " + t.trangThai() + "\nGhi chú: " + t.ghiChu();
    }

    private void log(Connection c, int user, String ma, String action,
                     String reason, ThongTin old, ThongTin next) throws SQLException {
        try (PreparedStatement p = c.prepareStatement("""
                INSERT INTO lich_su_ngan_sach
                (ma_ngan_sach, hanh_dong, ly_do, thong_tin_truoc,
                 thong_tin_sau, ma_nguoi_thuc_hien)
                VALUES (?, ?, ?, ?, ?, ?)
                """)) {
            p.setString(1, ma);
            p.setString(2, action);
            p.setString(3, reason);
            p.setString(4, snapshot(old));
            p.setString(5, snapshot(next));
            p.setInt(6, user);
            p.executeUpdate();
        }
    }

    private boolean bang(ThongTin a, ThongTin b) {
        if (a == null || b == null) {
            return a == b;
        }
        return a.ma().equals(b.ma()) && a.nam() == b.nam()
                && Objects.equals(a.ky(), b.ky()) && Objects.equals(a.nguon(), b.nguon())
                && a.cap().compareTo(b.cap()) == 0
                && Objects.equals(a.ghiChu(), b.ghiChu())
                && Objects.equals(a.trangThai(), b.trangThai());
    }

    private BigDecimal[] suDung(Connection c, String ma) throws SQLException {
        try (PreparedStatement p = c.prepareStatement("""
                SELECT COUNT(*),
                       COALESCE(SUM(CASE WHEN trang_thai IN ('DA_LUU', 'DA_NHAP', 'CHO_NHAP')
                           THEN tong_tien ELSE 0 END), 0),
                       COALESCE(SUM(CASE WHEN trang_thai = 'CHO_NHAP' THEN 1 ELSE 0 END), 0)
                FROM phieu_mua WHERE ma_ngan_sach = ?
                """)) {
            p.setString(1, ma);
            try (ResultSet r = p.executeQuery()) {
                r.next();
                return new BigDecimal[]{r.getBigDecimal(1), r.getBigDecimal(2), r.getBigDecimal(3)};
            }
        }
    }

    public void luu(int user, ThongTin expected, ThongTin input, String note) throws SQLException {
        ThongTin next = kiemTra(input);
        String reason = text(note, 1000, "Lý do", true);
        if (expected != null && !expected.ma().equals(next.ma())) {
            throw new IllegalArgumentException("Không đổi mã ngân sách khi sửa.");
        }
        try (Connection c = DatabaseConnection.getConnection()) {
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            c.setAutoCommit(false);
            try {
                quyen(c, user, true);
                ThongTin old = mot(c, next.ma());
                if (expected == null && old != null) {
                    throw new IllegalArgumentException("Mã ngân sách đã tồn tại.");
                }
                if (expected != null && !bang(expected, old)) {
                    throw new IllegalArgumentException("Ngân sách đã thay đổi. Vui lòng làm mới.");
                }
                BigDecimal[] used = suDung(c, next.ma());
                if (old != null && used[0].signum() > 0
                        && (old.nam() != next.nam() || !old.ky().equals(next.ky())
                        || !old.nguon().equals(next.nguon()))) {
                    throw new IllegalArgumentException("Nguồn đã có phiếu: giữ nguyên năm, kỳ và tên nguồn.");
                }
                if (next.cap().compareTo(used[1]) < 0) {
                    throw new IllegalArgumentException("Tiền cấp không được thấp hơn tổng đã chi và đang giữ.");
                }
                if ("DA_DONG".equals(next.trangThai()) && used[2].signum() > 0) {
                    throw new IllegalArgumentException("Xử lý hết phiếu chờ nhập trước khi đóng nguồn ngân sách.");
                }
                String sql = old == null ? """
                        INSERT INTO ngan_sach
                        (nam, ky, nguon_ngan_sach, so_tien_duoc_cap, ghi_chu, trang_thai, ma_ngan_sach)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        """ : """
                        UPDATE ngan_sach SET nam = ?, ky = ?, nguon_ngan_sach = ?,
                            so_tien_duoc_cap = ?, ghi_chu = ?, trang_thai = ?
                        WHERE ma_ngan_sach = ?
                        """;
                try (PreparedStatement p = c.prepareStatement(sql)) {
                    p.setInt(1, next.nam());
                    p.setString(2, next.ky());
                    p.setString(3, next.nguon());
                    p.setBigDecimal(4, next.cap());
                    p.setString(5, next.ghiChu());
                    p.setString(6, next.trangThai());
                    p.setString(7, next.ma());
                    p.executeUpdate();
                }
                log(c, user, next.ma(), old == null ? "THEM" : "SUA", reason, old, next);
                c.commit();
            } catch (SQLException | RuntimeException error) {
                c.rollback();
                throw error;
            }
        }
    }

    public void xoa(int user, ThongTin expected, String note) throws SQLException {
        String reason = text(note, 1000, "Lý do", true);
        if (expected == null) {
            throw new IllegalArgumentException("Chọn nguồn ngân sách cần xóa.");
        }
        try (Connection c = DatabaseConnection.getConnection()) {
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            c.setAutoCommit(false);
            try {
                quyen(c, user, true);
                ThongTin old = mot(c, expected.ma());
                if (!bang(expected, old)) {
                    throw new IllegalArgumentException("Ngân sách đã thay đổi. Vui lòng làm mới.");
                }
                if (suDung(c, old.ma())[0].signum() > 0) {
                    throw new IllegalArgumentException("Nguồn đã có phiếu không được xóa. Có thể sửa trạng thái để đóng nguồn.");
                }
                try (PreparedStatement p = c.prepareStatement(
                        "DELETE FROM ngan_sach WHERE ma_ngan_sach = ?"
                )) {
                    p.setString(1, old.ma());
                    p.executeUpdate();
                }
                log(c, user, old.ma(), "XOA", reason, old, null);
                c.commit();
            } catch (SQLException | RuntimeException error) {
                c.rollback();
                throw error;
            }
        }
    }

    public String lichSu(int user, String ma) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection()) {
            quyen(c, user, false);
            StringBuilder text = new StringBuilder();
            try (PreparedStatement p = c.prepareStatement("""
                    SELECT l.thoi_gian, l.hanh_dong, l.ly_do, l.thong_tin_truoc,
                           l.thong_tin_sau, n.ho_ten
                    FROM lich_su_ngan_sach l
                    LEFT JOIN nguoi_dung n ON n.ma_nguoi_dung = l.ma_nguoi_thuc_hien
                    WHERE l.ma_ngan_sach = ? ORDER BY l.ma_lich_su
                    """)) {
                p.setString(1, ma);
                try (ResultSet r = p.executeQuery()) {
                    while (r.next()) {
                        text.append(r.getString(1)).append(" • ").append(r.getString(2))
                                .append(" • ").append(Objects.toString(r.getString(6), "Hệ thống"))
                                .append("\nLý do: ").append(r.getString(3))
                                .append("\nTrước:\n").append(Objects.toString(r.getString(4), "Chưa có"))
                                .append("\nSau:\n").append(Objects.toString(r.getString(5), "Đã xóa"))
                                .append("\n\n");
                    }
                }
            }
            return text.length() == 0 ? "Chưa có lịch sử." : text.toString();
        }
    }
}
