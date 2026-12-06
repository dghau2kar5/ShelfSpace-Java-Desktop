package dao;

import database.DatabaseConnection;
import java.sql.*;
import java.math.BigDecimal;
import java.util.*;

public class GioSachDAO {
	public record Dong(String ma, String ten, String tacGia, String bia, BigDecimal gia, int soLuong, int ton,
			String trangThai) {
	}

	private int docGia(Connection c, int user) throws SQLException {
		try (PreparedStatement p = c.prepareStatement(
				"SELECT d.ma_doc_gia FROM doc_gia d JOIN nguoi_dung n ON n.ma_nguoi_dung=d.ma_nguoi_dung WHERE n.ma_nguoi_dung=? AND n.vai_tro='DOC_GIA' AND n.trang_thai='HOAT_DONG' FOR UPDATE")) {
			p.setInt(1, user);
			try (ResultSet r = p.executeQuery()) {
				if (r.next())
					return r.getInt(1);
			}
		}
		throw new IllegalArgumentException("Chức năng này dành cho độc giả đang hoạt động.");
	}

	public boolean coQuyen(int user) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			try {
				docGia(c, user);
				return true;
			} catch (IllegalArgumentException e) {
				return false;
			}
		}
	}

	public List<Dong> lay(int user, boolean yeuThich) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			int reader = docGia(c, user);
			String table = yeuThich ? "yeu_thich" : "gio_sach";
			List<Dong> rows = new ArrayList<>();
			String sql = "SELECT t.*, " + (yeuThich ? "1" : "g.so_luong") + " AS sl FROM " + table
					+ " g JOIN tai_lieu t ON t.ma_tai_lieu=g.ma_tai_lieu WHERE g.ma_doc_gia=? ORDER BY t.ten_tai_lieu";
			try (PreparedStatement p = c.prepareStatement(sql)) {
				p.setInt(1, reader);
				try (ResultSet r = p.executeQuery()) {
					while (r.next())
						rows.add(new Dong(r.getString("ma_tai_lieu"), r.getString("ten_tai_lieu"),
								r.getString("tac_gia"), r.getString("anh_bia"), r.getBigDecimal("don_gia"),
								r.getInt("sl"), Math.max(0, r.getInt("so_luong") - r.getInt("so_luong_giu_cho")),
								r.getString("trang_thai")));
				}
			}
			return rows;
		}
	}

	private interface Viec {
		void run(Connection c, int reader) throws SQLException;
	}

	private void ghi(int user, Viec job) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			c.setAutoCommit(false);
			try {
				job.run(c, docGia(c, user));
				c.commit();
			} catch (SQLException | RuntimeException e) {
				c.rollback();
				throw e;
			}
		}
	}

	public void luuGio(int user, String book, int qty, boolean congThem) throws SQLException {
		if (qty < 1 || qty > 999)
			throw new IllegalArgumentException("Số lượng từ 1 đến 999.");
		ghi(user, (c, reader) -> {
			int ton;
			try (PreparedStatement p = c.prepareStatement(
					"SELECT so_luong-so_luong_giu_cho FROM tai_lieu WHERE ma_tai_lieu=? AND trang_thai='DANG_BAN' FOR UPDATE")) {
				p.setString(1, book);
				try (ResultSet r = p.executeQuery()) {
					if (!r.next())
						throw new IllegalArgumentException("Sách không còn mở bán.");
					ton = r.getInt(1);
				}
			}
			int old = 0;
			try (PreparedStatement p = c
					.prepareStatement("SELECT so_luong FROM gio_sach WHERE ma_doc_gia=? AND ma_tai_lieu=?")) {
				p.setInt(1, reader);
				p.setString(2, book);
				try (ResultSet r = p.executeQuery()) {
					if (r.next())
						old = r.getInt(1);
				}
			}
			long total = congThem ? (long) old + qty : qty;
			if (total > 999 || total > ton)
				throw new IllegalArgumentException(
						"Chỉ còn " + Math.max(0, ton) + " cuốn có thể đặt. Giỏ hiện có " + old + " cuốn.");
			try (PreparedStatement p = c.prepareStatement(
					"INSERT INTO gio_sach(ma_doc_gia,ma_tai_lieu,so_luong) VALUES (?,?,?) ON DUPLICATE KEY UPDATE so_luong=VALUES(so_luong)")) {
				p.setInt(1, reader);
				p.setString(2, book);
				p.setInt(3, (int) total);
				p.executeUpdate();
			}
		});
	}

	public void yeuThich(int user, String book) throws SQLException {
		ghi(user, (c, reader) -> {
			try (PreparedStatement p = c.prepareStatement("SELECT ma_tai_lieu FROM tai_lieu WHERE ma_tai_lieu=?")) {
				p.setString(1, book);
				try (ResultSet r = p.executeQuery()) {
					if (!r.next())
						throw new IllegalArgumentException("Sách không còn tồn tại.");
				}
			}
			try (PreparedStatement p = c.prepareStatement(
					"INSERT IGNORE INTO yeu_thich(ma_doc_gia,ma_tai_lieu) SELECT ?,ma_tai_lieu FROM tai_lieu WHERE ma_tai_lieu=?")) {
				p.setInt(1, reader);
				p.setString(2, book);
				p.executeUpdate();
			}
		});
	}

	public void xoa(int user, String book, boolean yeuThich) throws SQLException {
		ghi(user, (c, reader) -> {
			try (PreparedStatement p = c.prepareStatement(
					"DELETE FROM " + (yeuThich ? "yeu_thich" : "gio_sach") + " WHERE ma_doc_gia=? AND ma_tai_lieu=?")) {
				p.setInt(1, reader);
				p.setString(2, book);
				p.executeUpdate();
			}
		});
	}
}
