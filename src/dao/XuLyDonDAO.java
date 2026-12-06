package dao;

import database.DatabaseConnection;
import java.sql.*;
import java.math.BigDecimal;
import java.util.*;

public class XuLyDonDAO {
	public record Don(String ma, String ten, String sach, String state, String pay, String mode, BigDecimal tong,
			String diaChi, String hen) {
	}

	private void quyen(Connection c, int user, boolean docGia) throws SQLException {
		try (PreparedStatement p = c
				.prepareStatement("SELECT vai_tro,trang_thai FROM nguoi_dung WHERE ma_nguoi_dung=? FOR UPDATE")) {
			p.setInt(1, user);
			try (ResultSet r = p.executeQuery()) {
				if (r.next() && "HOAT_DONG".equals(r.getString(2)) && (docGia ? "DOC_GIA".equals(r.getString(1))
						: Set.of("NHAN_VIEN", "QUAN_LY").contains(r.getString(1))))
					return;
			}
		}
		throw new IllegalArgumentException("Tài khoản không có quyền thực hiện thao tác này.");
	}

	public List<Don> lay(int user) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			quyen(c, user, false);
			List<Don> a = new ArrayList<>();
			try (PreparedStatement p = c.prepareStatement(
					"SELECT d.*,(SELECT GROUP_CONCAT(CONCAT(x.ten_tai_lieu_luc_mua,' × ',x.so_luong) SEPARATOR ' | ') FROM chi_tiet_don_hang x WHERE x.ma_don=d.ma_don) AS sach FROM don_hang d ORDER BY d.ngay_dat DESC,d.ma_don")) {
				try (ResultSet r = p.executeQuery()) {
					while (r.next())
						a.add(new Don(r.getString("ma_don"), r.getString("ten_nguoi_nhan"), r.getString("sach"),
								r.getString("trang_thai"), r.getString("trang_thai_thanh_toan"),
								r.getString("phuong_thuc_thanh_toan"), r.getBigDecimal("tong_thanh_toan"),
								r.getString("dia_chi_nhan"), r.getString("ngay_giao_du_kien")));
				}
			}
			return a;
		}
	}

	public static boolean duoc(String state, String pay, String mode, String action) {
		return switch (action) {
		case "DUYET_TIEN", "TU_CHOI_TIEN" ->
			state.equals("CHO_XAC_NHAN") && mode.equals("CHUYEN_KHOAN") && pay.equals("CHO_KIEM_TRA");
		case "XAC_NHAN" -> state.equals("CHO_XAC_NHAN") && (mode.equals("COD") || pay.equals("DA_THANH_TOAN"));
		case "GUI_HANG" -> state.equals("DA_XAC_NHAN") && (mode.equals("COD") || pay.equals("DA_THANH_TOAN"));
		case "DA_GIAO" -> state.equals("DANG_VAN_CHUYEN") && (mode.equals("COD") || pay.equals("DA_THANH_TOAN"));
		case "HUY" -> Set.of("CHO_XAC_NHAN", "DA_XAC_NHAN").contains(state) && pay.equals("CHUA_THANH_TOAN");
		case "DA_NHAN" -> state.equals("DA_GIAO") && pay.equals("DA_THANH_TOAN");
		default -> false;
		};
	}

	public void xuLy(int user, String order, String action, String note) throws SQLException {
		thucHien(user, order, action, note, false);
	}

	public void nhanHang(int user, String order) throws SQLException {
		thucHien(user, order, "DA_NHAN", "Độc giả xác nhận đã nhận đủ sách.", true);
	}

	private void thucHien(int user, String order, String action, String note, boolean reader) throws SQLException {
		if (note == null || note.trim().isEmpty() || note.length() > 500)
			throw new IllegalArgumentException("Nhập ghi chú/lý do từ 1 đến 500 ký tự.");
		if (reader && !action.equals("DA_NHAN") || !reader && action.equals("DA_NHAN"))
			throw new IllegalArgumentException("Độc giả phải tự xác nhận nhận hàng.");
		try (Connection c = DatabaseConnection.getConnection()) {
			c.setAutoCommit(false);
			try {
				quyen(c, user, reader);
				String old, pay, mode, voucher;
				BigDecimal total;
				String sql = "SELECT d.trang_thai,d.trang_thai_thanh_toan,d.phuong_thuc_thanh_toan,d.ma_giam_gia,d.tong_thanh_toan FROM don_hang d WHERE d.ma_don=?"
						+ (reader
								? " AND EXISTS(SELECT 1 FROM doc_gia g WHERE g.ma_doc_gia=d.ma_doc_gia AND g.ma_nguoi_dung=?)"
								: "")
						+ " FOR UPDATE";
				try (PreparedStatement p = c.prepareStatement(sql)) {
					p.setString(1, order);
					if (reader)
						p.setInt(2, user);
					try (ResultSet r = p.executeQuery()) {
						if (!r.next())
							throw new IllegalArgumentException("Không tìm thấy đơn thuộc quyền xử lý.");
						old = r.getString(1);
						pay = r.getString(2);
						mode = r.getString(3);
						voucher = r.getString(4);
						total = r.getBigDecimal(5);
					}
				}
				if (!duoc(old, pay, mode, action))
					throw new IllegalArgumentException(
							"Trạng thái đã thay đổi hoặc thao tác chưa phù hợp. Hãy làm mới.");
				String next = old, newPay = pay, extra = "";
				if (action.equals("DUYET_TIEN") || action.equals("TU_CHOI_TIEN")) {
					int id;
					try (PreparedStatement p = c.prepareStatement(
							"SELECT ma_thanh_toan,so_tien FROM xac_nhan_thanh_toan WHERE ma_don=? AND trang_thai='CHO_KIEM_TRA' ORDER BY ma_thanh_toan DESC LIMIT 1 FOR UPDATE")) {
						p.setString(1, order);
						try (ResultSet r = p.executeQuery()) {
							if (!r.next())
								throw new IllegalArgumentException("Không có báo cáo chuyển khoản chờ kiểm tra.");
							id = r.getInt(1);
							if (action.equals("DUYET_TIEN") && total.compareTo(r.getBigDecimal(2)) != 0)
								throw new IllegalArgumentException("Số tiền báo cáo không khớp đơn hàng.");
						}
					}
					newPay = action.equals("DUYET_TIEN") ? "DA_THANH_TOAN" : "CHUA_THANH_TOAN";
					try (PreparedStatement p = c.prepareStatement(
							"UPDATE xac_nhan_thanh_toan SET trang_thai=?,ma_nguoi_xac_nhan=?,ngay_xac_nhan=NOW() WHERE ma_thanh_toan=?")) {
						p.setString(1, action.equals("DUYET_TIEN") ? "DA_XAC_NHAN" : "TU_CHOI");
						p.setInt(2, user);
						p.setInt(3, id);
						p.executeUpdate();
					}
				} else if (action.equals("XAC_NHAN")) {
					next = "DA_XAC_NHAN";
					kiemKho(c, order, false, false);
				} else if (action.equals("GUI_HANG")) {
					next = "DANG_VAN_CHUYEN";
					kiemKho(c, order, true, false);
				} else if (action.equals("DA_GIAO")) {
					next = "DA_GIAO";
					newPay = "DA_THANH_TOAN";
					extra = ",ngay_giao_thuc_te=NOW()";
				} else if (action.equals("DA_NHAN")) {
					next = "DA_NHAN";
					extra = ",ngay_xac_nhan_nhan=NOW()";
					kiemKho(c, order, false, true);
				} else if (action.equals("HUY")) {
					next = "DA_HUY";
					kiemKho(c, order, true, true);
					if (voucher != null)
						try (PreparedStatement p = c.prepareStatement(
								"UPDATE ma_giam_gia SET so_lan_da_dung=so_lan_da_dung-1 WHERE ma_giam_gia=? AND so_lan_da_dung>0")) {
							p.setString(1, voucher);
							if (p.executeUpdate() != 1)
								throw new IllegalArgumentException("Lượt giảm giá không khớp.");
						}
					DenBuDAO.traLai(c, order, voucher);
					extra = ",ly_do_huy=?";
				}
				try (PreparedStatement p = c.prepareStatement(
						"UPDATE don_hang SET trang_thai=?,trang_thai_thanh_toan=?" + extra + " WHERE ma_don=?")) {
					p.setString(1, next);
					p.setString(2, newPay);
					if (action.equals("HUY")) {
						p.setString(3, note.trim());
						p.setString(4, order);
					} else
						p.setString(3, order);
					if (p.executeUpdate() != 1)
						throw new SQLException("Không cập nhật được đơn.");
				}
				try (PreparedStatement p = c.prepareStatement(
						"INSERT INTO lich_su_don_hang(ma_don,trang_thai_cu,trang_thai_moi,noi_dung,ma_nguoi_thuc_hien) VALUES (?,?,?,?,?)")) {
					p.setString(1, order);
					p.setString(2, old);
					p.setString(3, next);
					p.setString(4, action + ": " + note.trim());
					p.setInt(5, user);
					p.executeUpdate();
				}
				if (action.equals("DA_GIAO"))
					DenBuDAO.capTrongGiao(c, order, user);
				c.commit();
			} catch (SQLException | RuntimeException e) {
				c.rollback();
				throw e;
			}
		}
	}

	private void kiemKho(Connection c, String order, boolean mutate, boolean finish) throws SQLException {
		Map<String, Integer> lines = new TreeMap<>();
		try (PreparedStatement p = c.prepareStatement(
				"SELECT ma_tai_lieu,so_luong FROM chi_tiet_don_hang WHERE ma_don=? ORDER BY ma_tai_lieu")) {
			p.setString(1, order);
			try (ResultSet r = p.executeQuery()) {
				while (r.next())
					lines.put(r.getString(1), r.getInt(2));
			}
		}
		if (lines.isEmpty())
			throw new IllegalArgumentException("Đơn chưa có sách.");
		for (var e : lines.entrySet()) {
			if (finish && !mutate) {
				try (PreparedStatement p = c.prepareStatement(
						"UPDATE tai_lieu SET so_luong_da_ban=so_luong_da_ban+? WHERE ma_tai_lieu=?")) {
					p.setInt(1, e.getValue());
					p.setString(2, e.getKey());
					if (p.executeUpdate() != 1)
						throw new SQLException("Không tìm thấy sách.");
				}
				continue;
			}
			try (PreparedStatement p = c.prepareStatement(
					"SELECT so_luong,so_luong_giu_cho FROM tai_lieu WHERE ma_tai_lieu=? FOR UPDATE")) {
				p.setString(1, e.getKey());
				try (ResultSet r = p.executeQuery()) {
					if (!r.next() || r.getInt(2) < e.getValue() || (!finish && r.getInt(1) < r.getInt(2)))
						throw new IllegalArgumentException(
								"Tồn kho/giữ chỗ không khớp cho " + e.getKey() + ". Cần kiểm tra dữ liệu.");
				}
			}
			if (mutate)
				try (PreparedStatement p = c.prepareStatement(finish
						? "UPDATE tai_lieu SET so_luong_giu_cho=so_luong_giu_cho-? WHERE ma_tai_lieu=?"
						: "UPDATE tai_lieu SET so_luong_giu_cho=so_luong_giu_cho-?,so_luong=so_luong-? WHERE ma_tai_lieu=?")) {
					p.setInt(1, e.getValue());
					if (finish)
						p.setString(2, e.getKey());
					else {
						p.setInt(2, e.getValue());
						p.setString(3, e.getKey());
					}
					p.executeUpdate();
				}
		}
	}

	public String chiTiet(int user, String order) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			quyen(c, user, false);
			StringBuilder b = new StringBuilder();
			try (PreparedStatement p = c.prepareStatement(
					"SELECT ma_giao_dich,so_tien,trang_thai FROM xac_nhan_thanh_toan WHERE ma_don=? ORDER BY ma_thanh_toan")) {
				p.setString(1, order);
				try (ResultSet r = p.executeQuery()) {
					b.append("BÁO CÁO CHUYỂN KHOẢN\n");
					while (r.next())
						b.append(r.getString(1)).append(" • ").append(r.getBigDecimal(2)).append(" đ • ")
								.append(r.getString(3)).append('\n');
				}
			}
			try (PreparedStatement p = c.prepareStatement(
					"SELECT thoi_gian,noi_dung FROM lich_su_don_hang WHERE ma_don=? ORDER BY ma_lich_su")) {
				p.setString(1, order);
				try (ResultSet r = p.executeQuery()) {
					b.append("\nLỊCH SỬ\n");
					while (r.next())
						b.append(r.getString(1)).append(" • ").append(r.getString(2)).append('\n');
				}
			}
			return b.toString();
		}
	}
}
