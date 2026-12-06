package dao;

import database.DatabaseConnection;
import java.sql.*;
import java.math.*;
import java.time.*;
import java.util.*;

public class DenBuDAO {
	public record UuDai(int id, String code, String ten, BigDecimal pct, BigDecimal cap, BigDecimal min, LocalDate tu,
			LocalDate den, boolean daDung, String donBu, String donDung, String state, int limit, int used) {
	}

	private int docGia(Connection c, int user) throws SQLException {
		try (PreparedStatement p = c.prepareStatement(
				"SELECT g.ma_doc_gia FROM doc_gia g JOIN nguoi_dung n ON n.ma_nguoi_dung=g.ma_nguoi_dung WHERE n.ma_nguoi_dung=? AND n.vai_tro='DOC_GIA' AND n.trang_thai='HOAT_DONG'")) {
			p.setInt(1, user);
			try (ResultSet r = p.executeQuery()) {
				if (r.next())
					return r.getInt(1);
			}
		}
		throw new IllegalArgumentException("Chỉ độc giả đang hoạt động được xem ưu đãi cá nhân.");
	}

	private void nhanVien(Connection c, int user) throws SQLException {
		try (PreparedStatement p = c
				.prepareStatement("SELECT vai_tro,trang_thai FROM nguoi_dung WHERE ma_nguoi_dung=? FOR UPDATE")) {
			p.setInt(1, user);
			try (ResultSet r = p.executeQuery()) {
				if (r.next() && Set.of("NHAN_VIEN", "QUAN_LY").contains(r.getString(1))
						&& r.getString(2).equals("HOAT_DONG"))
					return;
			}
		}
		throw new IllegalArgumentException("Chỉ nhân viên/quản lý được cấp bù đơn cũ.");
	}

	public List<UuDai> lay(int user) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			int id = docGia(c, user);
			List<UuDai> a = new ArrayList<>();
			try (PreparedStatement p = c.prepareStatement(
					"SELECT p.*,m.* FROM phieu_giam_gia_doc_gia p JOIN ma_giam_gia m ON m.ma_giam_gia=p.ma_giam_gia WHERE p.ma_doc_gia=? ORDER BY p.ngay_cap DESC,p.ma_phieu DESC")) {
				p.setInt(1, id);
				try (ResultSet r = p.executeQuery()) {
					while (r.next())
						a.add(new UuDai(r.getInt("ma_phieu"), r.getString("ma_giam_gia"),
								r.getString("ten_chuong_trinh"), r.getBigDecimal("phan_tram"),
								r.getBigDecimal("giam_toi_da"), r.getBigDecimal("don_toi_thieu"),
								r.getDate("ngay_bat_dau").toLocalDate(), r.getDate("ngay_ket_thuc").toLocalDate(),
								r.getBoolean("da_su_dung"), r.getString("ma_don_den_bu"), r.getString("ma_don_su_dung"),
								r.getString("trang_thai"), r.getInt("gioi_han_su_dung"), r.getInt("so_lan_da_dung")));
				}
			}
			return a;
		}
	}

	public static String tinhTrang(UuDai u, LocalDate now) {
		if (u.daDung())
			return "Đã sử dụng";
		if (!u.state().equals("HOAT_DONG"))
			return "Ngừng áp dụng";
		if (now.isBefore(u.tu()))
			return "Chưa tới hạn";
		if (now.isAfter(u.den()))
			return "Hết hạn";
		if (u.used() >= u.limit())
			return "Hết lượt";
		return "Có thể dùng";
	}

	public static boolean giaoMuon(LocalDate duKien, LocalDate thucTe) {
		return duKien != null && thucTe != null && thucTe.isAfter(duKien);
	}

	// Goi trong transaction giao hang, don da duoc khoa; khong commit rieng.
	static String capTrongGiao(Connection c, String order, int user) throws SQLException {
		int reader;
		String state;
		boolean late;
		try (PreparedStatement p = c.prepareStatement(
				"SELECT ma_doc_gia,trang_thai,DATE(ngay_giao_thuc_te)>DATE(ngay_giao_du_kien) AS muon FROM don_hang WHERE ma_don=? AND trang_thai IN ('DA_GIAO','DA_NHAN') AND trang_thai_thanh_toan='DA_THANH_TOAN' FOR UPDATE")) {
			p.setString(1, order);
			try (ResultSet r = p.executeQuery()) {
				if (!r.next())
					return null;
				reader = r.getInt(1);
				state = r.getString(2);
				late = r.getBoolean(3);
			}
		}
		if (!late)
			return null;
		try (PreparedStatement p = c
				.prepareStatement("SELECT ma_giam_gia FROM phieu_giam_gia_doc_gia WHERE ma_don_den_bu=?")) {
			p.setString(1, order);
			try (ResultSet r = p.executeQuery()) {
				if (r.next())
					return null;
			}
		}
		String code = "DENBU_"
				+ UUID.randomUUID().toString().replace("-", "").substring(0, 18).toUpperCase(Locale.ROOT);
		try (PreparedStatement p = c.prepareStatement(
				"INSERT INTO ma_giam_gia(ma_giam_gia,ten_chuong_trinh,phan_tram,giam_toi_da,don_toi_thieu,ngay_bat_dau,ngay_ket_thuc,gioi_han_su_dung,so_lan_da_dung,trang_thai) VALUES (?,'Đền bù giao sách muộn',10,50000,100000,CURDATE(),DATE_ADD(CURDATE(),INTERVAL 89 DAY),1,0,'HOAT_DONG')")) {
			p.setString(1, code);
			p.executeUpdate();
		}
		try (PreparedStatement p = c.prepareStatement(
				"INSERT INTO phieu_giam_gia_doc_gia(ma_doc_gia,ma_giam_gia,ma_don_den_bu,da_su_dung) VALUES (?,?,?,FALSE)")) {
			p.setInt(1, reader);
			p.setString(2, code);
			p.setString(3, order);
			p.executeUpdate();
		}
		try (PreparedStatement p = c.prepareStatement(
				"INSERT INTO lich_su_don_hang(ma_don,trang_thai_cu,trang_thai_moi,noi_dung,ma_nguoi_thuc_hien) VALUES (?,?,?,?,?)")) {
			p.setString(1, order);
			p.setString(2, state);
			p.setString(3, state);
			p.setString(4, "Giao sau ngày hẹn: đã cấp mã riêng " + code
					+ ", giảm 10%, tối đa 50.000đ, đơn từ 100.000đ, hiệu lực 90 ngày.");
			p.setInt(5, user);
			p.executeUpdate();
		}
		try (PreparedStatement p = c.prepareStatement(
				"INSERT INTO lich_su_ma_giam_gia(ma_giam_gia,hanh_dong,ly_do,thong_tin_sau,ma_nguoi_thuc_hien) VALUES (?,'CAP_DEN_BU',?,?,?)")) {
			p.setString(1, code);
			p.setString(2, "Đơn giao muộn " + order);
			p.setString(3, "Độc giả " + reader + "; giảm 10%; tối đa 50000; đơn tối thiểu 100000; 1 lượt; 90 ngày.");
			p.setInt(4, user);
			p.executeUpdate();
		}
		return code;
	}

	public int capBuDonCu(int user) throws SQLException {
		List<String> orders = new ArrayList<>();
		try (Connection c = DatabaseConnection.getConnection()) {
			nhanVien(c, user);
			try (PreparedStatement p = c.prepareStatement(
					"SELECT d.ma_don FROM don_hang d WHERE d.trang_thai IN ('DA_GIAO','DA_NHAN') AND d.trang_thai_thanh_toan='DA_THANH_TOAN' AND DATE(d.ngay_giao_thuc_te)>DATE(d.ngay_giao_du_kien) AND NOT EXISTS(SELECT 1 FROM phieu_giam_gia_doc_gia p WHERE p.ma_don_den_bu=d.ma_don) ORDER BY d.ma_don")) {
				try (ResultSet r = p.executeQuery()) {
					while (r.next())
						orders.add(r.getString(1));
				}
			}
		}
		int n = 0;
		for (String order : orders)
			try (Connection c = DatabaseConnection.getConnection()) {
				c.setAutoCommit(false);
				try {
					nhanVien(c, user);
					if (capTrongGiao(c, order, user) != null)
						n++;
					c.commit();
				} catch (SQLException | RuntimeException e) {
					c.rollback();
					throw e;
				}
			}
		return n;
	}

	static void traLai(Connection c, String order, String code) throws SQLException {
		if (code == null || !code.startsWith("DENBU"))
			return;
		try (PreparedStatement p = c.prepareStatement(
				"UPDATE phieu_giam_gia_doc_gia SET da_su_dung=FALSE,ma_don_su_dung=NULL WHERE ma_don_su_dung=? AND da_su_dung=TRUE AND ma_giam_gia=?")) {
			p.setString(1, order);
			p.setString(2, code);
			if (p.executeUpdate() != 1)
				throw new IllegalArgumentException("Phiếu ưu đãi không khớp với đơn; cần kiểm tra trước khi hủy.");
		}
	}
}
