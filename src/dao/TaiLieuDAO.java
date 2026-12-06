package dao;

import database.DatabaseConnection;
import java.math.BigDecimal;
import java.sql.*;
import java.time.Year;
import java.util.*;

public class TaiLieuDAO {
    public record ThongTin(
            String ma, String ten, String ke, String tacGia, String nhaXuatBan,
            int nam, BigDecimal gia, String moTa, String docThu, String bia,
            int soTrang, int soChap, String trangThai
    ) {}

    public record Sach(ThongTin t, String tenKe, int ton, int giu, int ban, long xem) {}

    public record Ke(String ma, String ten) {
        @Override
        public String toString() {
            return ten + " — " + ma;
        }
    }

    public record DanhSach(boolean quanLy, List<Sach> sach, List<Ke> ke) {}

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
        throw new IllegalArgumentException("Tài khoản không có quyền quản lý sách.");
    }

    private ThongTin doc(ResultSet r) throws SQLException {
        return new ThongTin(
                r.getString("ma_tai_lieu"), r.getString("ten_tai_lieu"),
                r.getString("ma_the_loai"), r.getString("tac_gia"), r.getString("nha_xuat_ban"),
                r.getInt("nam_xuat_ban"), r.getBigDecimal("don_gia"), r.getString("mo_ta"),
                r.getString("noi_dung_xem_truoc"), r.getString("anh_bia"),
                r.getInt("so_trang"), r.getInt("so_chap"), r.getString("trang_thai")
        );
    }

    public DanhSach lay(int user) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection()) {
            boolean admin = quyen(c, user);
            List<Sach> books = new ArrayList<>();
            List<Ke> shelves = new ArrayList<>();
            try (PreparedStatement p = c.prepareStatement("""
                    SELECT t.*, l.ten_the_loai FROM tai_lieu t
                    JOIN the_loai l ON l.ma_the_loai = t.ma_the_loai
                    ORDER BY t.ten_tai_lieu, t.ma_tai_lieu
                    """); ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    books.add(new Sach(doc(r), r.getString("ten_the_loai"),
                            r.getInt("so_luong"), r.getInt("so_luong_giu_cho"),
                            r.getInt("so_luong_da_ban"), r.getLong("luot_xem")));
                }
            }
            try (PreparedStatement p = c.prepareStatement("""
                    SELECT ma_the_loai, ten_the_loai FROM the_loai
                    WHERE trang_thai = 'HOAT_DONG' ORDER BY ten_the_loai
                    """); ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    shelves.add(new Ke(r.getString(1), r.getString(2)));
                }
            }
            return new DanhSach(admin, List.copyOf(books), List.copyOf(shelves));
        }
    }

    private String text(String value, int max, String label, boolean required) {
        String s = Objects.toString(value, "").trim();
        if (s.length() > max || required && s.isEmpty()) {
            throw new IllegalArgumentException(label + " cần nội dung hợp lệ, tối đa " + max + " ký tự.");
        }
        return s;
    }

    public ThongTin kiemTra(ThongTin t) {
        if (t == null) {
            throw new IllegalArgumentException("Chưa có thông tin sách.");
        }
        String ma = text(t.ma(), 12, "Mã", true).toUpperCase(Locale.ROOT);
        if (!ma.matches("[A-Z0-9_]{3,12}")) {
            throw new IllegalArgumentException("Mã cần 3–12 chữ A–Z, số hoặc gạch dưới.");
        }
        if (t.nam() < 1 || t.nam() > Year.now().getValue() + 1
                || t.soTrang() < 0 || t.soTrang() > 100000
                || t.soChap() < 0 || t.soChap() > 100000
                || t.soTrang() + t.soChap() == 0) {
            throw new IllegalArgumentException("Năm xuất bản hợp lệ; cần số trang hoặc số chap từ 1–100.000.");
        }
        if (t.gia() == null || t.gia().signum() < 0 || t.gia().scale() > 2
                || t.gia().compareTo(new BigDecimal("9999999999999.99")) > 0) {
            throw new IllegalArgumentException("Giá bán không âm, tối đa 2 số lẻ và không vượt giới hạn lưu trữ.");
        }
        if (!Set.of("DANG_BAN", "NGUNG_BAN").contains(Objects.toString(t.trangThai(), ""))) {
            throw new IllegalArgumentException("Trạng thái sách không hợp lệ.");
        }
        return new ThongTin(
                ma, text(t.ten(), 220, "Tên sách", true), text(t.ke(), 8, "Kệ", true),
                text(t.tacGia(), 120, "Tác giả", true), text(t.nhaXuatBan(), 120, "Nhà xuất bản", true),
                t.nam(), t.gia(), text(t.moTa(), 15000, "Mô tả", true),
                text(t.docThu(), 15000, "Đọc thử", true), text(t.bia(), 255, "Ảnh bìa", false),
                t.soTrang(), t.soChap(), t.trangThai()
        );
    }

    private boolean bang(ThongTin a, ThongTin b) {
        if (a == null || b == null) {
            return a == b;
        }
        return new ThongTin(a.ma(), a.ten(), a.ke(), a.tacGia(), a.nhaXuatBan(), a.nam(),
                a.gia().stripTrailingZeros(), a.moTa(), a.docThu(), a.bia(), a.soTrang(),
                a.soChap(), a.trangThai()).equals(new ThongTin(
                b.ma(), b.ten(), b.ke(), b.tacGia(), b.nhaXuatBan(), b.nam(),
                b.gia().stripTrailingZeros(), b.moTa(), b.docThu(), b.bia(), b.soTrang(), b.soChap(), b.trangThai()
        ));
    }

    private void log(Connection c, int user, ThongTin old, ThongTin next, String note)
            throws SQLException {
        try (PreparedStatement p = c.prepareStatement("""
                INSERT INTO lich_su_tai_lieu
                (ma_tai_lieu, hanh_dong, ly_do, thong_tin_truoc, thong_tin_sau, ma_nguoi_thuc_hien)
                VALUES (?, ?, ?, ?, ?, ?)
                """)) {
            p.setString(1, next.ma());
            p.setString(2, old == null ? "THEM" : "SUA");
            p.setString(3, note);
            p.setString(4, old == null ? null : old.toString());
            p.setString(5, next.toString());
            p.setInt(6, user);
            p.executeUpdate();
        }
    }

    public void luu(int user, ThongTin expected, ThongTin input, String note) throws SQLException {
        luu(user, expected, input, note, null, 0);
    }

    public void luu(int user, ThongTin expected, ThongTin input, String note,
                    List<TrangDocThuDAO.Trang> pages, int version) throws SQLException {
        luu(user, expected, input, note, pages, version, null, null);
    }

    public void luu(int user, ThongTin expected, ThongTin input, String note,
                    List<TrangDocThuDAO.Trang> pages, int version,
                    Integer tonCu, Integer tonMoi) throws SQLException {
        if (tonMoi != null && tonMoi < 0) {
            throw new IllegalArgumentException("Số lượng tồn kho phải là số nguyên không âm.");
        }
        if (expected != null && tonMoi != null && tonCu == null) {
            throw new IllegalArgumentException("Thiếu tồn kho ban đầu. Vui lòng tải lại sách.");
        }
        ThongTin next = kiemTra(input);
        String reason = text(note, 1000, "Lý do thay đổi", true);
        if (expected != null && !expected.ma().equals(next.ma())) {
            throw new IllegalArgumentException("Không đổi mã định danh khi sửa sách.");
        }
        try (Connection c = DatabaseConnection.getConnection()) {
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            c.setAutoCommit(false);
            try {
                boolean admin = quyen(c, user);
                ThongTin old;
                int tonHienTai = 0;
                int dangGiu = 0;
                try (PreparedStatement p = c.prepareStatement(
                        "SELECT * FROM tai_lieu WHERE ma_tai_lieu = ? FOR UPDATE"
                )) {
                    p.setString(1, next.ma());
                    try (ResultSet r = p.executeQuery()) {
                        if (r.next()) {
                            old = doc(r);
                            tonHienTai = r.getInt("so_luong");
                            dangGiu = r.getInt("so_luong_giu_cho");
                        } else {
                            old = null;
                        }
                    }
                }
                if (expected == null && old != null) {
                    throw new IllegalArgumentException("Mã sách đã tồn tại.");
                }
                if (expected != null && !bang(expected, old)) {
                    throw new IllegalArgumentException("Thông tin sách đã thay đổi. Vui lòng làm mới.");
                }
                if (!admin && (old == null && !next.trangThai().equals("DANG_BAN")
                        || old != null && !old.trangThai().equals(next.trangThai()))) {
                    throw new IllegalArgumentException("Chỉ quản lý được ngừng bán hoặc khôi phục sách.");
                }
                try (PreparedStatement p = c.prepareStatement("""
                        SELECT trang_thai FROM the_loai WHERE ma_the_loai = ? FOR UPDATE
                        """)) {
                    p.setString(1, next.ke());
                    try (ResultSet r = p.executeQuery()) {
                        if (!r.next() || !r.getString(1).equals("HOAT_DONG")) {
                            throw new IllegalArgumentException("Chọn kệ sách đang hoạt động.");
                        }
                    }
                }
                boolean doiTon = tonMoi != null
                        && (old == null || !tonMoi.equals(tonCu));
                if (doiTon && old != null && tonHienTai != tonCu) {
                    throw new IllegalArgumentException(
                            "Tồn kho đã thay đổi do giao dịch khác. Vui lòng làm mới rồi nhập lại.");
                }
                if (doiTon && tonMoi < dangGiu) {
                    throw new IllegalArgumentException(
                            "Tồn kho không được nhỏ hơn số đang giữ cho đơn hàng: " + dangGiu);
                }
                String sql = old == null ? """
                        INSERT INTO tai_lieu
                        (ten_tai_lieu, ma_the_loai, tac_gia, nha_xuat_ban, nam_xuat_ban,
                         don_gia, mo_ta, noi_dung_xem_truoc, anh_bia, so_trang, so_chap,
                         trang_thai, ma_tai_lieu)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """ : """
                        UPDATE tai_lieu SET ten_tai_lieu = ?, ma_the_loai = ?, tac_gia = ?,
                            nha_xuat_ban = ?, nam_xuat_ban = ?, don_gia = ?, mo_ta = ?,
                            noi_dung_xem_truoc = ?, anh_bia = ?, so_trang = ?, so_chap = ?,
                            trang_thai = ? WHERE ma_tai_lieu = ?
                        """;
                try (PreparedStatement p = c.prepareStatement(sql)) {
                    p.setString(1, next.ten());
                    p.setString(2, next.ke());
                    p.setString(3, next.tacGia());
                    p.setString(4, next.nhaXuatBan());
                    p.setInt(5, next.nam());
                    p.setBigDecimal(6, next.gia());
                    p.setString(7, next.moTa());
                    p.setString(8, next.docThu());
                    p.setString(9, next.bia());
                    p.setInt(10, next.soTrang());
                    p.setInt(11, next.soChap());
                    p.setString(12, next.trangThai());
                    p.setString(13, next.ma());
                    p.executeUpdate();
                }
                if (pages != null) {
                    TrangDocThuDAO.luu(c, user, next.ma(), version, pages);
                }
                if (doiTon) {
                    try (PreparedStatement p = c.prepareStatement(
                            "UPDATE tai_lieu SET so_luong = ? WHERE ma_tai_lieu = ?")) {
                        p.setInt(1, tonMoi);
                        p.setString(2, next.ma());
                        p.executeUpdate();
                    }
                }
                log(c, user, old, next, reason + "\nTồn kho: "
                        + tonHienTai + " -> " + (doiTon ? tonMoi : tonHienTai));
                c.commit();
            } catch (SQLException | RuntimeException error) {
                c.rollback();
                throw error;
            }
        }
    }

    public String xoa(int user, Sach expected, String note) throws SQLException {
        if (expected == null) {
            throw new IllegalArgumentException("Chọn sách cần xóa.");
        }
        String reason = text(note, 1000, "Lý do xóa", true);
        try (Connection c = DatabaseConnection.getConnection()) {
            c.setTransactionIsolation(Connection.TRANSACTION_SERIALIZABLE);
            c.setAutoCommit(false);
            try {
                if (!quyen(c, user)) {
                    throw new IllegalArgumentException("Chỉ quản lý được xóa sách.");
                }
                ThongTin old;
                int ton;
                int giu;
                int ban;
                try (PreparedStatement p = c.prepareStatement(
                        "SELECT * FROM tai_lieu WHERE ma_tai_lieu = ? FOR UPDATE")) {
                    p.setString(1, expected.t().ma());
                    try (ResultSet r = p.executeQuery()) {
                        if (!r.next()) {
                            throw new IllegalArgumentException("Sách không còn tồn tại.");
                        }
                        old = doc(r);
                        ton = r.getInt("so_luong");
                        giu = r.getInt("so_luong_giu_cho");
                        ban = r.getInt("so_luong_da_ban");
                    }
                }
                if (!bang(expected.t(), old) || expected.ton() != ton
                        || expected.giu() != giu || expected.ban() != ban) {
                    throw new IllegalArgumentException("Sách đã thay đổi. Vui lòng làm mới trước khi xóa.");
                }
                boolean lienKet = giu > 0 || ban > 0;
                List<String> tables = new ArrayList<>();
                try (PreparedStatement p = c.prepareStatement("""
                        SELECT TABLE_NAME FROM information_schema.COLUMNS
                        WHERE TABLE_SCHEMA = DATABASE() AND COLUMN_NAME = 'ma_tai_lieu'
                        """); ResultSet r = p.executeQuery()) {
                    while (r.next()) {
                        String name = r.getString(1);
                        if (!Set.of("tai_lieu", "anh_tai_lieu", "trang_doc_thu",
                                "lich_su_tai_lieu").contains(name)) {
                            tables.add(name);
                        }
                    }
                }
                for (String name : tables) {
                    String sql = "SELECT ma_tai_lieu FROM `"
                            + name.replace("`", "``") + "` WHERE ma_tai_lieu = ? LIMIT 1 FOR UPDATE";
                    try (PreparedStatement p = c.prepareStatement(sql)) {
                        p.setString(1, old.ma());
                        try (ResultSet r = p.executeQuery()) {
                            lienKet |= r.next();
                        }
                    }
                }
                if (lienKet) {
                    ThongTin next = new ThongTin(old.ma(), old.ten(), old.ke(), old.tacGia(),
                            old.nhaXuatBan(), old.nam(), old.gia(), old.moTa(), old.docThu(),
                            old.bia(), old.soTrang(), old.soChap(), "NGUNG_BAN");
                    try (PreparedStatement p = c.prepareStatement(
                            "UPDATE tai_lieu SET trang_thai = 'NGUNG_BAN' WHERE ma_tai_lieu = ?")) {
                        p.setString(1, old.ma());
                        p.executeUpdate();
                    }
                    log(c, user, old, next, "Ngừng bán thay cho xóa sách có liên kết. " + reason);
                    c.commit();
                    return "Sách có dữ liệu liên kết nên đã chuyển sang Ngừng bán. Lịch sử được giữ nguyên.";
                }
                try (PreparedStatement p = c.prepareStatement("""
                        INSERT INTO lich_su_tai_lieu
                        (ma_tai_lieu, hanh_dong, ly_do, thong_tin_truoc,
                         thong_tin_sau, ma_nguoi_thuc_hien)
                        VALUES (?, 'XOA', ?, ?, NULL, ?)
                        """)) {
                    p.setString(1, old.ma());
                    p.setString(2, reason);
                    p.setString(3, old.toString() + "; Tồn kho: " + ton);
                    p.setInt(4, user);
                    p.executeUpdate();
                }
                for (String name : List.of("trang_doc_thu", "anh_tai_lieu", "tai_lieu")) {
                    try (PreparedStatement p = c.prepareStatement(
                            "DELETE FROM " + name + " WHERE ma_tai_lieu = ?")) {
                        p.setString(1, old.ma());
                        p.executeUpdate();
                    }
                }
                c.commit();
                return "Đã xóa sách và nội dung đọc thử. Nhật ký xóa được giữ lại.";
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
                    SELECT l.thoi_gian, l.hanh_dong, l.ly_do, l.thong_tin_truoc,
                           l.thong_tin_sau, u.ho_ten FROM lich_su_tai_lieu l
                    LEFT JOIN nguoi_dung u ON u.ma_nguoi_dung = l.ma_nguoi_thuc_hien
                    WHERE l.ma_tai_lieu = ? ORDER BY l.ma_lich_su
                    """)) {
                p.setString(1, ma);
                try (ResultSet r = p.executeQuery()) {
                    while (r.next()) {
                        text.append(r.getString(1)).append(" • ").append(r.getString(2))
                                .append(" • ").append(Objects.toString(r.getString(6), "Hệ thống"))
                                .append("\nLý do: ").append(r.getString(3))
                                .append("\nTrước: ").append(r.getString(4))
                                .append("\nSau: ").append(r.getString(5)).append("\n\n");
                    }
                }
            }
            return text.length() == 0 ? "Chưa có lịch sử." : text.toString();
        }
    }
}
