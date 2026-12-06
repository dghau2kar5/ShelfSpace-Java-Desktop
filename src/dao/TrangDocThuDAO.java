package dao;

import database.DatabaseConnection;
import java.sql.*;
import java.util.*;

public class TrangDocThuDAO {
    public record Trang(String anh, String chu) {}
    public record Bang(int phienBan, List<Trang> trang) {}

    public static List<Trang> tuVanBan(String input) {
        String text = Objects.toString(input, "");
        return text.isBlank() ? List.of() : List.of(new Trang("", text));
    }

    public Bang lay(String ma) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection()) {
            c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            c.setAutoCommit(false);
            try {
                String text;
                String cover;
                int version;
                try (PreparedStatement p = c.prepareStatement("""
                        SELECT phien_ban_doc_thu, noi_dung_xem_truoc, anh_bia
                        FROM tai_lieu WHERE ma_tai_lieu = ?
                        """)) {
                    p.setString(1, ma);
                    try (ResultSet r = p.executeQuery()) {
                        if (!r.next()) {
                            throw new IllegalArgumentException("Sách không còn tồn tại.");
                        }
                        version = r.getInt(1);
                        text = r.getString(2);
                        cover = Objects.toString(r.getString(3), "").replace('\\', '/');
                    }
                }
                List<Trang> pages = new ArrayList<>();
                if (version > 0) {
                    try (PreparedStatement p = c.prepareStatement("""
                            SELECT duong_dan_anh, noi_dung FROM trang_doc_thu
                            WHERE ma_tai_lieu = ? ORDER BY thu_tu
                            """)) {
                        p.setString(1, ma);
                        try (ResultSet r = p.executeQuery()) {
                            while (r.next()) {
                                pages.add(new Trang(r.getString(1), r.getString(2)));
                            }
                        }
                    }
                } else {
                    // Chi giu anh noi dung cu doc duoc; khong lay anh bia thu_tu = 1.
                    try (PreparedStatement p = c.prepareStatement("""
                            SELECT duong_dan_anh FROM anh_tai_lieu
                            WHERE ma_tai_lieu = ? AND thu_tu > 1 ORDER BY thu_tu
                            """)) {
                        p.setString(1, ma);
                        try (ResultSet r = p.executeQuery()) {
                            while (r.next()) {
                                String path = Objects.toString(r.getString(1), "");
                                if (!path.replace('\\', '/').equals(cover)
                                        && view.BiaSachPanel.docAnh(path) != null) {
                                    pages.add(new Trang(path, ""));
                                }
                            }
                        }
                    }
                    pages.addAll(tuVanBan(text));
                }
                c.commit();
                return new Bang(version, List.copyOf(pages));
            } catch (SQLException | RuntimeException error) {
                c.rollback();
                throw error;
            }
        }
    }

    public static List<Trang> kiemTra(List<Trang> input) {
        if (input == null) {
            throw new IllegalArgumentException("Chưa có dữ liệu trang đọc thử.");
        }
        List<Trang> pages = new ArrayList<>();
        for (int i = 0; i < input.size(); i++) {
            Trang t = input.get(i);
            String image = t == null ? "" : Objects.toString(t.anh(), "").trim();
            String text = t == null ? "" : Objects.toString(t.chu(), "");
            if (image.length() > 255) {
                throw new IllegalArgumentException("Đường dẫn ảnh không hợp lệ.");
            }
            if (image.isEmpty() && text.isBlank()) {
                throw new IllegalArgumentException("Trang " + (i + 1) + ": cần ảnh hoặc nội dung.");
            }
            pages.add(new Trang(image, text));
        }
        return List.copyOf(pages);
    }

    public static void luu(Connection c, int user, String ma, int expected, List<Trang> input)
            throws SQLException {
        List<Trang> pages = kiemTra(input);
        boolean allowed = false;
        try (PreparedStatement p = c.prepareStatement("""
                SELECT vai_tro, trang_thai FROM nguoi_dung
                WHERE ma_nguoi_dung = ? FOR UPDATE
                """)) {
            p.setInt(1, user);
            try (ResultSet r = p.executeQuery()) {
                allowed = r.next() && "HOAT_DONG".equals(r.getString(2))
                        && Set.of("QUAN_LY", "NHAN_VIEN").contains(r.getString(1));
            }
        }
        if (!allowed) {
            throw new IllegalArgumentException("Không có quyền sửa trang đọc thử.");
        }
        try (PreparedStatement p = c.prepareStatement("""
                UPDATE tai_lieu SET phien_ban_doc_thu = phien_ban_doc_thu + 1
                WHERE ma_tai_lieu = ? AND phien_ban_doc_thu = ?
                  AND phien_ban_doc_thu < 2147483647
                """)) {
            p.setString(1, ma);
            p.setInt(2, expected);
            if (p.executeUpdate() != 1) {
                throw new IllegalArgumentException("Trang đọc thử đã thay đổi. Làm mới sách trước khi sửa tiếp.");
            }
        }
        StringBuilder before = new StringBuilder();
        try (PreparedStatement p = c.prepareStatement("""
                SELECT thu_tu, duong_dan_anh, noi_dung FROM trang_doc_thu
                WHERE ma_tai_lieu = ? ORDER BY thu_tu
                """)) {
            p.setString(1, ma);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    before.append(r.getInt(1)).append(": ").append(r.getString(2))
                            .append("\n").append(r.getString(3)).append("\n\n");
                }
            }
        }
        try (PreparedStatement p = c.prepareStatement("DELETE FROM trang_doc_thu WHERE ma_tai_lieu = ?")) {
            p.setString(1, ma);
            p.executeUpdate();
        }
        StringBuilder after = new StringBuilder();
        for (int i = 0; i < pages.size(); i++) {
            Trang t = pages.get(i);
            try (PreparedStatement p = c.prepareStatement("""
                    INSERT INTO trang_doc_thu (ma_tai_lieu, thu_tu, duong_dan_anh, noi_dung)
                    VALUES (?, ?, ?, ?)
                    """)) {
                p.setString(1, ma);
                p.setInt(2, i + 1);
                p.setString(3, t.anh());
                p.setString(4, t.chu());
                p.executeUpdate();
            }
            after.append(i + 1).append(": ").append(t.anh()).append("\n")
                    .append(t.chu()).append("\n\n");
        }
        try (PreparedStatement p = c.prepareStatement("""
                INSERT INTO lich_su_tai_lieu
                (ma_tai_lieu, hanh_dong, ly_do, thong_tin_truoc, thong_tin_sau, ma_nguoi_thuc_hien)
                VALUES (?, 'SUA_TRANG', 'Cập nhật trang đọc thử', ?, ?, ?)
                """)) {
            p.setString(1, ma);
            p.setString(2, before.toString());
            p.setString(3, after.toString());
            p.setInt(4, user);
            p.executeUpdate();
        }
    }
}
