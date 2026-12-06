package dao;

import database.DatabaseConnection;
import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;

public class PhieuNhapDAO {
    public record LuaChon(String ma, String ten) {
        @Override
        public String toString() {
            return ten + " — " + ma;
        }
    }

    public record Dong(String ma, int soLuong, BigDecimal gia) {}

    public record ChiTiet(String ma, String ten, int soLuong, BigDecimal gia) {
        public BigDecimal thanhTien() {
            return gia.multiply(BigDecimal.valueOf(soLuong));
        }
    }

    public record Phieu(
            String ma, String ngay, String nhaCungCap, String nganSach,
            String nguoiLap, int maNguoiLap, BigDecimal tong,
            String trangThai, String ghiChu
    ) {}

    public record DuLieu(
            boolean quanLy, List<Phieu> phieu, List<LuaChon> doiTac,
            List<LuaChon> nganSach, List<LuaChon> sach
    ) {}

    private boolean quyen(Connection c, int user) throws SQLException {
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
                    if ("NHAN_VIEN".equals(r.getString(1))) {
                        return false;
                    }
                }
            }
        }
        throw new IllegalArgumentException("Tài khoản không có quyền quản lý phiếu nhập.");
    }

    private List<LuaChon> luaChon(Connection c, String sql) throws SQLException {
        List<LuaChon> list = new ArrayList<>();
        try (PreparedStatement p = c.prepareStatement(sql);
             ResultSet r = p.executeQuery()) {
            while (r.next()) {
                list.add(new LuaChon(r.getString(1), r.getString(2)));
            }
        }
        return List.copyOf(list);
    }

    public DuLieu lay(int user) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection()) {
            boolean admin = quyen(c, user);
            List<Phieu> list = new ArrayList<>();
            try (PreparedStatement p = c.prepareStatement("""
                    SELECT p.ma_phieu, p.ngay_mua, n.ten_nha_cung_cap,
                           CONCAT(b.nam, ' / ', b.ky, ' / ', b.ma_ngan_sach),
                           u.ho_ten, p.ma_nguoi_dung,
                           p.tong_tien, p.trang_thai, p.ghi_chu
                    FROM phieu_mua p
                    JOIN nha_cung_cap n ON n.ma_nha_cung_cap = p.ma_nha_cung_cap
                    JOIN ngan_sach b ON b.ma_ngan_sach = p.ma_ngan_sach
                    JOIN nguoi_dung u ON u.ma_nguoi_dung = p.ma_nguoi_dung
                    ORDER BY p.ngay_mua DESC, p.ma_phieu DESC
                    """); ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    list.add(new Phieu(
                            r.getString(1), r.getString(2), r.getString(3),
                            r.getString(4), r.getString(5), r.getInt(6),
                            r.getBigDecimal(7), r.getString(8), r.getString(9)
                    ));
                }
            }
            return new DuLieu(
                    admin, List.copyOf(list),
                    luaChon(c, """
                            SELECT ma_nha_cung_cap, ten_nha_cung_cap
                            FROM nha_cung_cap WHERE trang_thai = 'HOAT_DONG'
                            ORDER BY ten_nha_cung_cap
                            """),
                    luaChon(c, """
                            SELECT ma_ngan_sach, CONCAT(nam, ' / ', ky, ' / ', nguon_ngan_sach)
                            FROM ngan_sach WHERE trang_thai = 'HOAT_DONG'
                            ORDER BY nam DESC, ma_ngan_sach
                            """),
                    luaChon(c, """
                            SELECT ma_tai_lieu, ten_tai_lieu
                            FROM tai_lieu ORDER BY ten_tai_lieu
                            """)
            );
        }
    }

    public List<ChiTiet> chiTiet(int user, String ma) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection()) {
            quyen(c, user);
            return chiTiet(c, ma);
        }
    }

    private List<ChiTiet> chiTiet(Connection c, String ma) throws SQLException {
        List<ChiTiet> list = new ArrayList<>();
        try (PreparedStatement p = c.prepareStatement("""
                SELECT d.ma_tai_lieu, t.ten_tai_lieu, d.so_luong, d.don_gia_mua
                FROM chi_tiet_phieu_mua d
                JOIN tai_lieu t ON t.ma_tai_lieu = d.ma_tai_lieu
                WHERE d.ma_phieu = ? ORDER BY d.ma_tai_lieu
                """)) {
            p.setString(1, ma);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    list.add(new ChiTiet(
                            r.getString(1), r.getString(2), r.getInt(3), r.getBigDecimal(4)
                    ));
                }
            }
        }
        return List.copyOf(list);
    }

    public static BigDecimal tinhTong(List<Dong> list) {
        if (list == null || list.isEmpty() || list.size() > 100) {
            throw new IllegalArgumentException("Phiếu cần từ 1–100 loại sách.");
        }
        Set<String> codes = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;
        for (Dong d : list) {
            if (d == null || d.ma() == null || !codes.add(d.ma())) {
                throw new IllegalArgumentException("Mỗi mã sách chỉ được xuất hiện một lần.");
            }
            if (d.soLuong() < 1 || d.soLuong() > 10000 || d.gia() == null
                    || d.gia().signum() <= 0 || d.gia().scale() > 2
                    || d.gia().compareTo(new BigDecimal("999999999")) > 0) {
                throw new IllegalArgumentException("Số lượng 1–10.000, giá mua dương và tối đa 2 số lẻ.");
            }
            total = total.add(d.gia().multiply(BigDecimal.valueOf(d.soLuong())));
        }
        if (total.compareTo(new BigDecimal("9999999999999.99")) > 0) {
            throw new IllegalArgumentException("Tổng tiền vượt giới hạn lưu trữ.");
        }
        return total;
    }

    private String lyDo(String value) {
        String text = Objects.toString(value, "").trim();
        if (text.isEmpty() || text.length() > 1000) {
            throw new IllegalArgumentException("Nhập lý do hoặc ghi chú từ 1–1000 ký tự.");
        }
        return text;
    }

    private void doiTac(Connection c, String ma) throws SQLException {
        try (PreparedStatement p = c.prepareStatement("""
                SELECT trang_thai FROM nha_cung_cap
                WHERE ma_nha_cung_cap = ? FOR UPDATE
                """)) {
            p.setString(1, ma);
            try (ResultSet r = p.executeQuery()) {
                if (!r.next() || !"HOAT_DONG".equals(r.getString(1))) {
                    throw new IllegalArgumentException("Nhà cung cấp không còn hoạt động.");
                }
            }
        }
    }

    private BigDecimal nganSach(Connection c, String ma, LocalDate ngay) throws SQLException {
        try (PreparedStatement p = c.prepareStatement("""
                SELECT nam, so_tien_duoc_cap, trang_thai FROM ngan_sach
                WHERE ma_ngan_sach = ? FOR UPDATE
                """)) {
            p.setString(1, ma);
            try (ResultSet r = p.executeQuery()) {
                if (!r.next() || r.getInt(1) != ngay.getYear()
                        || !"HOAT_DONG".equals(r.getString(3))) {
                    throw new IllegalArgumentException("Chọn ngân sách đang hoạt động và cùng năm với ngày nhập.");
                }
                return r.getBigDecimal(2);
            }
        }
    }

    private void duKinhPhi(Connection c, String ma, BigDecimal cap, BigDecimal them)
            throws SQLException {
        try (PreparedStatement p = c.prepareStatement("""
                SELECT COALESCE(SUM(tong_tien), 0) FROM phieu_mua
                WHERE ma_ngan_sach = ?
                  AND trang_thai IN ('CHO_NHAP', 'DA_NHAP', 'DA_LUU')
                """)) {
            p.setString(1, ma);
            try (ResultSet r = p.executeQuery()) {
                r.next();
                if (r.getBigDecimal(1).add(them).compareTo(cap) > 0) {
                    throw new IllegalArgumentException("Ngân sách không đủ, gồm cả tiền đang giữ cho phiếu chờ nhập.");
                }
            }
        }
    }

    private void log(Connection c, int user, String ma, String action, String note)
            throws SQLException {
        try (PreparedStatement p = c.prepareStatement("""
                INSERT INTO lich_su_phieu_nhap
                (ma_phieu, hanh_dong, ly_do, ma_nguoi_thuc_hien)
                VALUES (?, ?, ?, ?)
                """)) {
            p.setString(1, ma);
            p.setString(2, action);
            p.setString(3, note);
            p.setInt(4, user);
            p.executeUpdate();
        }
    }

    public void tao(int user, String ma, String ncc, String ns, LocalDate ngay,
                    List<Dong> input, String note) throws SQLException {
        if (input == null) {
            throw new IllegalArgumentException("Phiếu cần có sách.");
        }
        List<Dong> list = new ArrayList<>(input);
        BigDecimal total = tinhTong(list);
        String reason = lyDo(note);
        if (ma == null || !ma.matches("PM14[A-F0-9]{12}") || ngay == null
                || ngay.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Mã phiếu hoặc ngày nhập không hợp lệ.");
        }
        try (Connection c = DatabaseConnection.getConnection()) {
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            c.setAutoCommit(false);
            try {
                quyen(c, user);
                BigDecimal cap = nganSach(c, ns, ngay);
                doiTac(c, ncc);
                duKinhPhi(c, ns, cap, total);
                try (PreparedStatement p = c.prepareStatement("""
                        INSERT INTO phieu_mua
                        (ma_phieu, ngay_mua, ma_nha_cung_cap, ma_ngan_sach,
                         ma_nguoi_dung, tong_tien, trang_thai, ghi_chu)
                        VALUES (?, ?, ?, ?, ?, ?, 'CHO_NHAP', ?)
                        """)) {
                    p.setString(1, ma);
                    p.setDate(2, java.sql.Date.valueOf(ngay));
                    p.setString(3, ncc);
                    p.setString(4, ns);
                    p.setInt(5, user);
                    p.setBigDecimal(6, total);
                    p.setString(7, reason);
                    p.executeUpdate();
                }
                for (Dong d : list) {
                    try (PreparedStatement p = c.prepareStatement("""
                            INSERT INTO chi_tiet_phieu_mua
                            (ma_phieu, ma_tai_lieu, so_luong, don_gia_mua, thanh_tien)
                            VALUES (?, ?, ?, ?, ?)
                            """)) {
                        p.setString(1, ma);
                        p.setString(2, d.ma());
                        p.setInt(3, d.soLuong());
                        p.setBigDecimal(4, d.gia());
                        p.setBigDecimal(5, d.gia().multiply(BigDecimal.valueOf(d.soLuong())));
                        p.executeUpdate();
                    }
                }
                log(c, user, ma, "TAO_PHIEU", reason);
                c.commit();
            } catch (SQLException | RuntimeException error) {
                c.rollback();
                throw error;
            }
        }
    }

    public void xuLy(int user, String ma, boolean nhap, String note) throws SQLException {
        String reason = lyDo(note);
        try (Connection c = DatabaseConnection.getConnection()) {
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            c.setAutoCommit(false);
            try {
                boolean admin = quyen(c, user);
                String ns;
                try (PreparedStatement p = c.prepareStatement(
                        "SELECT ma_ngan_sach FROM phieu_mua WHERE ma_phieu = ?")) {
                    p.setString(1, ma);
                    try (ResultSet r = p.executeQuery()) {
                        if (!r.next()) {
                            throw new IllegalArgumentException("Phiếu không còn tồn tại.");
                        }
                        ns = r.getString(1);
                    }
                }
                // Khoa ngan sach truoc phieu: tuan thu thu tu voi thao tac tao phieu.
                BigDecimal cap;
                try (PreparedStatement p = c.prepareStatement("""
                        SELECT so_tien_duoc_cap FROM ngan_sach
                        WHERE ma_ngan_sach = ? FOR UPDATE
                        """)) {
                    p.setString(1, ns);
                    try (ResultSet r = p.executeQuery()) {
                        if (!r.next()) {
                            throw new IllegalArgumentException("Ngân sách không còn tồn tại.");
                        }
                        cap = r.getBigDecimal(1);
                    }
                }
                String ncc;
                BigDecimal total;
                try (PreparedStatement p = c.prepareStatement("""
                        SELECT trang_thai, ma_nguoi_dung, ma_nha_cung_cap, tong_tien
                        FROM phieu_mua WHERE ma_phieu = ? FOR UPDATE
                        """)) {
                    p.setString(1, ma);
                    try (ResultSet r = p.executeQuery()) {
                        if (!r.next() || !"CHO_NHAP".equals(r.getString(1))) {
                            throw new IllegalArgumentException("Chỉ xử lý phiếu đang chờ nhập.");
                        }
                        if (nhap && !admin || !nhap && !admin && r.getInt(2) != user) {
                            throw new IllegalArgumentException("Chỉ quản lý xác nhận nhập; nhân viên chỉ hủy phiếu tự lập.");
                        }
                        ncc = r.getString(3);
                        total = r.getBigDecimal(4);
                    }
                }
                if (nhap) {
                    doiTac(c, ncc);
                    duKinhPhi(c, ns, cap, BigDecimal.ZERO);
                    List<ChiTiet> list = chiTiet(c, ma);
                    BigDecimal sum = tinhTong(list.stream().map(
                            d -> new Dong(d.ma(), d.soLuong(), d.gia())
                    ).toList());
                    if (sum.compareTo(total) != 0) {
                        throw new IllegalArgumentException("Tổng phiếu không khớp chi tiết. Cần kiểm tra lại dữ liệu.");
                    }
                    for (ChiTiet d : list) {
                        try (PreparedStatement p = c.prepareStatement("""
                                UPDATE tai_lieu SET so_luong = so_luong + ?
                                WHERE ma_tai_lieu = ? AND so_luong <= 2147483647 - ?
                                """)) {
                            p.setInt(1, d.soLuong());
                            p.setString(2, d.ma());
                            p.setInt(3, d.soLuong());
                            if (p.executeUpdate() != 1) {
                                throw new IllegalArgumentException("Không cập nhật được tồn kho sách " + d.ma());
                            }
                        }
                    }
                }
                try (PreparedStatement p = c.prepareStatement(
                        "UPDATE phieu_mua SET trang_thai = ? WHERE ma_phieu = ?")) {
                    p.setString(1, nhap ? "DA_NHAP" : "DA_HUY");
                    p.setString(2, ma);
                    p.executeUpdate();
                }
                log(c, user, ma, nhap ? "XAC_NHAN_NHAP" : "HUY_PHIEU", reason);
                c.commit();
            } catch (SQLException | RuntimeException error) {
                c.rollback();
                throw error;
            }
        }
    }

    public String lichSu(int user, String ma) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection()) {
            quyen(c, user);
            StringBuilder text = new StringBuilder();
            try (PreparedStatement p = c.prepareStatement("""
                    SELECT l.thoi_gian, l.hanh_dong, l.ly_do, u.ho_ten
                    FROM lich_su_phieu_nhap l
                    LEFT JOIN nguoi_dung u ON u.ma_nguoi_dung = l.ma_nguoi_thuc_hien
                    WHERE l.ma_phieu = ? ORDER BY l.ma_lich_su
                    """)) {
                p.setString(1, ma);
                try (ResultSet r = p.executeQuery()) {
                    while (r.next()) {
                        text.append(r.getString(1)).append(" • ")
                                .append(r.getString(2)).append(" • ")
                                .append(Objects.toString(r.getString(4), "Hệ thống")).append("\n")
                                .append(r.getString(3)).append("\n\n");
                    }
                }
            }
            return text.length() == 0 ? "Chưa có lịch sử." : text.toString();
        }
    }
}
