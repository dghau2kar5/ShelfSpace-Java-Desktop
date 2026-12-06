package dao;

import database.DatabaseConnection;
import java.sql.*;

public class HoSoDocGiaDAO {
	public record HoSo(int maDocGia, String hoTen, String email, String soDienThoai, String diaChi, String tinhThanh) {
	}

	public HoSo lay(int maNguoiDung) throws SQLException {
		String sql = """
				SELECT d.ma_doc_gia,n.ho_ten,d.email,
				       COALESCE(a.so_dien_thoai,d.so_dien_thoai) AS dien_thoai,
				       COALESCE(a.dia_chi_chi_tiet,d.dia_chi) AS dia_chi,
				       COALESCE(a.tinh_thanh,'') AS tinh_thanh
				FROM doc_gia d JOIN nguoi_dung n ON n.ma_nguoi_dung=d.ma_nguoi_dung
				LEFT JOIN dia_chi_giao_hang a ON a.ma_doc_gia=d.ma_doc_gia AND a.mac_dinh=TRUE
				WHERE d.ma_nguoi_dung=? ORDER BY a.ma_dia_chi LIMIT 1
				""";
		try (Connection c = DatabaseConnection.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
			p.setInt(1, maNguoiDung);
			try (ResultSet r = p.executeQuery()) {
				return r.next()
						? new HoSo(r.getInt("ma_doc_gia"), r.getString("ho_ten"), r.getString("email"),
								r.getString("dien_thoai"), r.getString("dia_chi"), r.getString("tinh_thanh"))
						: null;
			}
		}
	}

	public void luu(int maNguoiDung, String hoTen, String soDienThoai, String diaChi, String tinhThanh)
			throws SQLException {
		hoTen = batBuoc(hoTen, "Họ tên", 120);
		diaChi = batBuoc(diaChi, "Địa chỉ chi tiết", 255);
		tinhThanh = batBuoc(tinhThanh, "Tỉnh/thành", 100);
		if ((diaChi + ", " + tinhThanh).length() > 255)
			throw new IllegalArgumentException("Địa chỉ đầy đủ tối đa 255 ký tự.");
		String phone = soDienThoai == null ? "" : soDienThoai.trim();
		if (!phone.matches("[0-9]{9,15}"))
			throw new IllegalArgumentException("Số điện thoại phải có 9–15 chữ số.");
		try (Connection c = DatabaseConnection.getConnection()) {
			c.setAutoCommit(false);
			try {
				try (PreparedStatement p = c.prepareStatement("""
						SELECT ma_nguoi_dung FROM nguoi_dung
						WHERE ma_nguoi_dung=? AND vai_tro='DOC_GIA' AND trang_thai='HOAT_DONG'
						FOR UPDATE
						""")) {
					p.setInt(1, maNguoiDung);
					try (ResultSet r = p.executeQuery()) {
						if (!r.next())
							throw new IllegalArgumentException("Tài khoản không thể cập nhật hồ sơ.");
					}
				}
				int maDocGia;
				try (PreparedStatement p = c.prepareStatement("SELECT ma_doc_gia FROM doc_gia WHERE ma_nguoi_dung=?")) {
					p.setInt(1, maNguoiDung);
					try (ResultSet r = p.executeQuery()) {
						if (!r.next())
							throw new IllegalArgumentException("Không tìm thấy hồ sơ độc giả.");
						maDocGia = r.getInt(1);
					}
				}
				try (PreparedStatement p = c.prepareStatement("UPDATE nguoi_dung SET ho_ten=? WHERE ma_nguoi_dung=?")) {
					p.setString(1, hoTen);
					p.setInt(2, maNguoiDung);
					p.executeUpdate();
				}
				try (PreparedStatement p = c
						.prepareStatement("UPDATE doc_gia SET so_dien_thoai=?,dia_chi=? WHERE ma_doc_gia=?")) {
					p.setString(1, phone);
					p.setString(2, diaChi + ", " + tinhThanh);
					p.setInt(3, maDocGia);
					p.executeUpdate();
				}
				Integer maDiaChi = null;
				try (PreparedStatement p = c.prepareStatement(
						"SELECT ma_dia_chi FROM dia_chi_giao_hang WHERE ma_doc_gia=? AND mac_dinh=TRUE ORDER BY ma_dia_chi LIMIT 1")) {
					p.setInt(1, maDocGia);
					try (ResultSet r = p.executeQuery()) {
						if (r.next())
							maDiaChi = r.getInt(1);
					}
				}
				try (PreparedStatement p = c
						.prepareStatement("UPDATE dia_chi_giao_hang SET mac_dinh=FALSE WHERE ma_doc_gia=?")) {
					p.setInt(1, maDocGia);
					p.executeUpdate();
				}
				String sql = maDiaChi == null ? """
						INSERT INTO dia_chi_giao_hang
						(ten_nguoi_nhan,so_dien_thoai,dia_chi_chi_tiet,tinh_thanh,mac_dinh,ma_doc_gia)
						VALUES (?,?,?,?,TRUE,?)
						""" : """
						UPDATE dia_chi_giao_hang SET ten_nguoi_nhan=?,so_dien_thoai=?,
						dia_chi_chi_tiet=?,tinh_thanh=?,mac_dinh=TRUE,khoang_cach_km=NULL
						WHERE ma_doc_gia=? AND ma_dia_chi=?
						""";
				try (PreparedStatement p = c.prepareStatement(sql)) {
					p.setString(1, hoTen);
					p.setString(2, phone);
					p.setString(3, diaChi);
					p.setString(4, tinhThanh);
					p.setInt(5, maDocGia);
					if (maDiaChi != null)
						p.setInt(6, maDiaChi);
					p.executeUpdate();
				}
				c.commit();
			} catch (SQLException | RuntimeException e) {
				try {
					c.rollback();
				} catch (SQLException rollback) {
					e.addSuppressed(rollback);
				}
				throw e;
			}
		}
	}

	private String batBuoc(String s, String ten, int max) {
		if (s == null || s.isBlank() || s.trim().length() > max)
			throw new IllegalArgumentException(ten + " không được rỗng và tối đa " + max + " ký tự.");
		return s.trim();
	}
}
