package dao;

import database.DatabaseConnection;
import model.NguoiDung;
import java.sql.*;
import java.util.Locale;

public class NguoiDungDAO {
    public NguoiDung timTheoTenDangNhap(String giaTri) throws SQLException {
        if (giaTri == null || giaTri.isBlank()) return null;
        String taiKhoan = giaTri.trim();
        boolean laEmail = taiKhoan.contains("@");
        String sql = """
                SELECT n.ma_nguoi_dung, n.ten_dang_nhap, n.mat_khau_hash,
                       n.ho_ten, n.vai_tro, n.trang_thai
                FROM nguoi_dung n
                LEFT JOIN doc_gia d ON d.ma_nguoi_dung = n.ma_nguoi_dung
                WHERE
                """ + (laEmail ? "d.email = ?" : "n.ten_dang_nhap = ?");
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, laEmail ? taiKhoan.toLowerCase(Locale.ROOT) : taiKhoan);
            try (ResultSet r = p.executeQuery()) {
                if (!r.next()) return null;
                return new NguoiDung(r.getInt("ma_nguoi_dung"),
                        r.getString("ten_dang_nhap"), r.getString("mat_khau_hash"),
                        r.getString("ho_ten"), r.getString("vai_tro"),
                        r.getString("trang_thai"));
            }
        }
    }
}
