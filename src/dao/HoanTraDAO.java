package dao;

import database.DatabaseConnection;
import java.sql.*;
import java.math.*;
import java.util.*;

public class HoanTraDAO {
	public record Sach(String ma, String ten, int daMua, int conTra) {
		public String toString() {
			return ten + " • còn được trả " + conTra + " cuốn";
		}
	}

	public record YeuCau(int id, String don, String sach, int qty, String reason, String state, BigDecimal money,
			String ten, String time, String anh) {
	}

	private void quyen(Connection c, int user, boolean staff) throws SQLException {
		try (PreparedStatement p = c
				.prepareStatement("SELECT vai_tro,trang_thai FROM nguoi_dung WHERE ma_nguoi_dung=? FOR UPDATE")) {
			p.setInt(1, user);
			try (ResultSet r = p.executeQuery()) {
				if (r.next() && "HOAT_DONG".equals(r.getString(2))
						&& (staff ? Set.of("NHAN_VIEN", "QUAN_LY").contains(r.getString(1))
								: "DOC_GIA".equals(r.getString(1))))
					return;
			}
		}
		throw new IllegalArgumentException("Tài khoản không có quyền sử dụng hoàn trả.");
	}

	private void don(Connection c, int user, String order, boolean staff) throws SQLException {
		String sql = "SELECT d.trang_thai FROM don_hang d WHERE d.ma_don=?"
				+ (staff ? ""
						: " AND EXISTS(SELECT 1 FROM doc_gia g WHERE g.ma_doc_gia=d.ma_doc_gia AND g.ma_nguoi_dung=?)")
				+ " FOR UPDATE";
		try (PreparedStatement p = c.prepareStatement(sql)) {
			p.setString(1, order);
			if (!staff)
				p.setInt(2, user);
			try (ResultSet r = p.executeQuery()) {
				if (!r.next() || !"DA_NHAN".equals(r.getString(1)))
					throw new IllegalArgumentException(
							"Chỉ yêu cầu hoàn trả sau khi xác nhận đã nhận sách; đơn phải thuộc tài khoản của bạn.");
			}
		}
	}

	public List<Sach> sach(int user, String order) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			quyen(c, user, false);
			don(c, user, order, false);
			List<Sach> a = new ArrayList<>();
			try (PreparedStatement p = c.prepareStatement(
					"SELECT x.ma_tai_lieu,x.ten_tai_lieu_luc_mua,x.so_luong-COALESCE((SELECT SUM(h.so_luong) FROM yeu_cau_hoan_tra h WHERE h.ma_don=x.ma_don AND h.ma_tai_lieu=x.ma_tai_lieu AND h.trang_thai<>'TU_CHOI'),0) AS con,x.so_luong FROM chi_tiet_don_hang x WHERE x.ma_don=? ORDER BY x.ma_tai_lieu")) {
				p.setString(1, order);
				try (ResultSet r = p.executeQuery()) {
					while (r.next())
						a.add(new Sach(r.getString(1), r.getString(2), r.getInt(4), Math.max(0, r.getInt(3))));
				}
			}
			return a;
		}
	}

	public void gui(int user, String order, String book, int qty, String reason, String image) throws SQLException {
		String why = can(reason, 1000, "Lý do");
		String path = image == null ? "" : image.trim();
		if (path.length() > 255)
			throw new IllegalArgumentException("Đường dẫn ảnh tối đa 255 ký tự.");
		if (qty < 1 || qty > 999)
			throw new IllegalArgumentException("Số lượng từ 1 đến 999.");
		try (Connection c = DatabaseConnection.getConnection()) {
			c.setAutoCommit(false);
			try {
				quyen(c, user, false);
				don(c, user, order, false);
				int bought;
				try (PreparedStatement p = c
						.prepareStatement("SELECT so_luong FROM chi_tiet_don_hang WHERE ma_don=? AND ma_tai_lieu=?")) {
					p.setString(1, order);
					p.setString(2, book);
					try (ResultSet r = p.executeQuery()) {
						if (!r.next())
							throw new IllegalArgumentException("Sách không thuộc đơn hàng.");
						bought = r.getInt(1);
					}
				}
				int used;
				try (PreparedStatement p = c.prepareStatement(
						"SELECT COALESCE(SUM(so_luong),0) FROM yeu_cau_hoan_tra WHERE ma_don=? AND ma_tai_lieu=? AND trang_thai<>'TU_CHOI'")) {
					p.setString(1, order);
					p.setString(2, book);
					try (ResultSet r = p.executeQuery()) {
						r.next();
						used = r.getInt(1);
					}
				}
				if (qty > bought - used)
					throw new IllegalArgumentException("Số lượng còn được hoàn trả không đủ; hãy tải lại danh sách.");
				int id;
				try (PreparedStatement p = c.prepareStatement(
						"INSERT INTO yeu_cau_hoan_tra(ma_don,ma_tai_lieu,so_luong,ly_do,anh_minh_chung,trang_thai) VALUES (?,?,?,?,?,'CHO_XAC_NHAN')",
						Statement.RETURN_GENERATED_KEYS)) {
					p.setString(1, order);
					p.setString(2, book);
					p.setInt(3, qty);
					p.setString(4, why);
					if (path.isEmpty())
						p.setNull(5, Types.VARCHAR);
					else
						p.setString(5, path);
					p.executeUpdate();
					try (ResultSet r = p.getGeneratedKeys()) {
						if (!r.next())
							throw new SQLException("Không lấy được mã yêu cầu.");
						id = r.getInt(1);
					}
				}
				history(c, id, user, null, "CHO_XAC_NHAN", "Độc giả gửi yêu cầu: " + why);
				c.commit();
			} catch (SQLException | RuntimeException e) {
				c.rollback();
				throw e;
			}
		}
	}

	public List<YeuCau> lay(int user, boolean staff, String order) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			quyen(c, user, staff);
			String sql = "SELECT h.*,x.ten_tai_lieu_luc_mua,n.ho_ten FROM yeu_cau_hoan_tra h JOIN chi_tiet_don_hang x ON x.ma_don=h.ma_don AND x.ma_tai_lieu=h.ma_tai_lieu JOIN don_hang d ON d.ma_don=h.ma_don JOIN doc_gia g ON g.ma_doc_gia=d.ma_doc_gia JOIN nguoi_dung n ON n.ma_nguoi_dung=g.ma_nguoi_dung WHERE 1=1"
					+ (staff ? "" : " AND g.ma_nguoi_dung=?") + (order == null ? "" : " AND h.ma_don=?")
					+ " ORDER BY h.ngay_yeu_cau DESC,h.ma_hoan_tra DESC";
			List<YeuCau> a = new ArrayList<>();
			try (PreparedStatement p = c.prepareStatement(sql)) {
				int i = 1;
				if (!staff)
					p.setInt(i++, user);
				if (order != null)
					p.setString(i, order);
				try (ResultSet r = p.executeQuery()) {
					while (r.next())
						a.add(new YeuCau(r.getInt("ma_hoan_tra"), r.getString("ma_don"),
								r.getString("ten_tai_lieu_luc_mua"), r.getInt("so_luong"), r.getString("ly_do"),
								r.getString("trang_thai"), r.getBigDecimal("so_tien_hoan"), r.getString("ho_ten"),
								r.getString("ngay_yeu_cau"), r.getString("anh_minh_chung")));
				}
			}
			return a;
		}
	}

	public static BigDecimal tinhTien(BigDecimal price, int qty, BigDecimal subtotal, BigDecimal discount) {
		if (subtotal.signum() <= 0)
			return BigDecimal.ZERO;
		return price.multiply(BigDecimal.valueOf(qty)).multiply(subtotal.subtract(discount)).divide(subtotal, 2,
				RoundingMode.DOWN);
	}

	public static boolean duoc(String state, String action) {
		return state.equals("CHO_XAC_NHAN") && Set.of("DUYET", "TU_CHOI").contains(action)
				|| state.equals("CHO_NHAN_SACH") && action.equals("HOAN_TIEN");
	}

	public void xuLy(int user, int id, String action, String note, boolean nhapKho) throws SQLException {
		String why = can(note, 1000, "Ghi chú");
		try (Connection c = DatabaseConnection.getConnection()) {
			c.setAutoCommit(false);
			try {
				quyen(c, user, true);
				String order;
				try (PreparedStatement p = c
						.prepareStatement("SELECT ma_don FROM yeu_cau_hoan_tra WHERE ma_hoan_tra=?")) {
					p.setInt(1, id);
					try (ResultSet r = p.executeQuery()) {
						if (!r.next())
							throw new IllegalArgumentException("Không tìm thấy yêu cầu.");
						order = r.getString(1);
					}
				}
				don(c, user, order, true);
				String old, book;
				int qty;
				BigDecimal oldMoney;
				try (PreparedStatement p = c.prepareStatement(
						"SELECT trang_thai,ma_tai_lieu,so_luong,so_tien_hoan FROM yeu_cau_hoan_tra WHERE ma_hoan_tra=? FOR UPDATE")) {
					p.setInt(1, id);
					try (ResultSet r = p.executeQuery()) {
						r.next();
						old = r.getString(1);
						book = r.getString(2);
						qty = r.getInt(3);
						oldMoney = r.getBigDecimal(4);
					}
				}
				if (!duoc(old, action))
					throw new IllegalArgumentException("Yêu cầu đã thay đổi; thao tác không phù hợp hoặc đã xử lý.");
				String next;
				BigDecimal amount = oldMoney;
				if (action.equals("TU_CHOI")) {
					next = "TU_CHOI";
					amount = BigDecimal.ZERO;
				} else if (action.equals("DUYET")) {
					next = "CHO_NHAN_SACH";
					try (PreparedStatement p = c.prepareStatement(
							"SELECT x.don_gia,d.tong_tien_hang,d.so_tien_giam FROM chi_tiet_don_hang x JOIN don_hang d ON d.ma_don=x.ma_don WHERE x.ma_don=? AND x.ma_tai_lieu=?")) {
						p.setString(1, order);
						p.setString(2, book);
						try (ResultSet r = p.executeQuery()) {
							if (!r.next())
								throw new SQLException("Thiếu dòng sách.");
							amount = tinhTien(r.getBigDecimal(1), qty, r.getBigDecimal(2), r.getBigDecimal(3));
						}
					}
				} else {
					next = "DA_HOAN_TIEN";
					try (PreparedStatement p = c
							.prepareStatement("UPDATE tai_lieu SET so_luong_da_ban=so_luong_da_ban-?"
									+ (nhapKho ? ",so_luong=so_luong+?" : "")
									+ " WHERE ma_tai_lieu=? AND so_luong_da_ban>=?")) {
						p.setInt(1, qty);
						int i = 2;
						if (nhapKho)
							p.setInt(i++, qty);
						p.setString(i++, book);
						p.setInt(i, qty);
						if (p.executeUpdate() != 1)
							throw new IllegalArgumentException(
									"Số lượng đã bán không khớp; cần kiểm tra trước khi hoàn trả.");
					}
				}
				try (PreparedStatement p = c.prepareStatement(
						"UPDATE yeu_cau_hoan_tra SET trang_thai=?,so_tien_hoan=? WHERE ma_hoan_tra=?")) {
					p.setString(1, next);
					p.setBigDecimal(2, amount);
					p.setInt(3, id);
					p.executeUpdate();
				}
				history(c, id, user, old, next, action + ": " + why + (action.equals("HOAN_TIEN")
						? (nhapKho ? " • Sách đạt chất lượng, nhập lại kho." : " • Sách hư hỏng, không nhập lại kho.")
						: ""));
				try (PreparedStatement p = c.prepareStatement(
						"INSERT INTO lich_su_don_hang(ma_don,trang_thai_cu,trang_thai_moi,noi_dung,ma_nguoi_thuc_hien) VALUES (?,'DA_NHAN','DA_NHAN',?,?)")) {
					p.setString(1, order);
					p.setString(2, "Hoàn trả #" + id + ": " + next + " • " + why);
					p.setInt(3, user);
					p.executeUpdate();
				}
				c.commit();
			} catch (SQLException | RuntimeException e) {
				c.rollback();
				throw e;
			}
		}
	}

	public String lichSu(int user, int id, boolean staff) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			quyen(c, user, staff);
			try (PreparedStatement p = c.prepareStatement(
					"SELECT h.ma_hoan_tra FROM yeu_cau_hoan_tra h JOIN don_hang d ON d.ma_don=h.ma_don JOIN doc_gia g ON g.ma_doc_gia=d.ma_doc_gia WHERE h.ma_hoan_tra=?"
							+ (staff ? "" : " AND g.ma_nguoi_dung=?"))) {
				p.setInt(1, id);
				if (!staff)
					p.setInt(2, user);
				try (ResultSet r = p.executeQuery()) {
					if (!r.next())
						throw new IllegalArgumentException("Yêu cầu không thuộc quyền xem.");
				}
			}
			StringBuilder b = new StringBuilder();
			try (PreparedStatement p = c.prepareStatement(
					"SELECT l.thoi_gian,l.noi_dung,n.ho_ten FROM lich_su_hoan_tra l LEFT JOIN nguoi_dung n ON n.ma_nguoi_dung=l.ma_nguoi_thuc_hien WHERE l.ma_hoan_tra=? ORDER BY l.ma_lich_su")) {
				p.setInt(1, id);
				try (ResultSet r = p.executeQuery()) {
					while (r.next())
						b.append(r.getString(1)).append(" • ").append(r.getString(3)).append("\n")
								.append(r.getString(2)).append("\n\n");
				}
			}
			return b.length() == 0 ? "Chưa có lịch sử xử lý." : b.toString();
		}
	}

	private void history(Connection c, int id, int user, String old, String state, String text) throws SQLException {
		try (PreparedStatement p = c.prepareStatement(
				"INSERT INTO lich_su_hoan_tra(ma_hoan_tra,trang_thai_cu,trang_thai_moi,noi_dung,ma_nguoi_thuc_hien) VALUES (?,?,?,?,?)")) {
			p.setInt(1, id);
			p.setString(2, old);
			p.setString(3, state);
			p.setString(4, text);
			p.setInt(5, user);
			p.executeUpdate();
		}
	}

	private String can(String s, int max, String name) {
		if (s == null || s.trim().isEmpty() || s.trim().length() > max)
			throw new IllegalArgumentException(name + " cần từ 1 đến " + max + " ký tự.");
		return s.trim();
	}
}
