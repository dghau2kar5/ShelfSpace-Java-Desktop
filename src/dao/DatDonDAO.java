package dao;

import database.DatabaseConnection;
import java.sql.*;
import java.math.*;
import java.util.*;
import service.GiaoHangService;

public class DatDonDAO {
	public record Dong(String ma, String ten, int soLuong, BigDecimal gia) {
	}

	public record Nguon(Set<String> tuGio, Map<String, Integer> muaNgay) {
		public Nguon {
			tuGio = Set.copyOf(tuGio);
			muaNgay = Collections.unmodifiableMap(new TreeMap<>(muaNgay));
			if (tuGio.isEmpty() == muaNgay.isEmpty())
				throw new IllegalArgumentException("Chọn sách trong giỏ hoặc mua ngay một sách.");
			for (var e : muaNgay.entrySet())
				if (e.getValue() < 1 || e.getValue() > 999)
					throw new IllegalArgumentException("Số lượng từ 1 đến 999.");
		}

		public static Nguon gio(Set<String> ma) {
			return new Nguon(ma, Map.of());
		}

		public static Nguon ngay(String ma, int qty) {
			return new Nguon(Set.of(), Map.of(ma, qty));
		}
	}

	public record BaoGia(List<Dong> dong, BigDecimal tienHang, BigDecimal giam, BigDecimal phi, BigDecimal tong,
			String voucher, int ngay, BigDecimal km, String tinh, Nguon nguon, Integer phieu) {
	}

	public record ThongTin(String ten, String phone, String diaChi, String tinh, String phuongThuc, boolean luu) {
	}

	public record Don(String ma, String ngay, String ten, String diaChi, String trangThai, String thanhToan,
			String phuongThuc, BigDecimal tong, String duKien, String lyDo, String sach, boolean hoanTra) {
	}

	public static BigDecimal tinhGiam(BigDecimal tong, BigDecimal pct, BigDecimal cap) {
		return tong.multiply(pct).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP).min(cap).min(tong);
	}

	private int actor(Connection c, int user) throws SQLException {
		try (PreparedStatement p = c.prepareStatement(
				"SELECT g.ma_doc_gia FROM doc_gia g JOIN nguoi_dung n ON n.ma_nguoi_dung=g.ma_nguoi_dung WHERE n.ma_nguoi_dung=? AND n.vai_tro='DOC_GIA' AND n.trang_thai='HOAT_DONG' FOR UPDATE")) {
			p.setInt(1, user);
			try (ResultSet r = p.executeQuery()) {
				if (r.next())
					return r.getInt(1);
			}
		}
		throw new IllegalArgumentException("Tài khoản độc giả không thể đặt đơn.");
	}

	private BaoGia quote(Connection c, int reader, String code, String tinh, Nguon nguon, boolean lock)
			throws SQLException {
		List<Dong> rows = new ArrayList<>();
		Map<String, Integer> cart = new TreeMap<>();
		if (!nguon.muaNgay().isEmpty())
			cart.putAll(nguon.muaNgay());
		else {
			try (PreparedStatement p = c.prepareStatement(
					"SELECT ma_tai_lieu,so_luong FROM gio_sach WHERE ma_doc_gia=? ORDER BY ma_tai_lieu"
							+ (lock ? " FOR UPDATE" : ""))) {
				p.setInt(1, reader);
				try (ResultSet r = p.executeQuery()) {
					while (r.next())
						if (nguon.tuGio().contains(r.getString(1)))
							cart.put(r.getString(1), r.getInt(2));
				}
			}
			if (!cart.keySet().equals(nguon.tuGio()))
				throw new IllegalArgumentException("Một sách đã bị xóa khỏi giỏ. Hãy chọn lại.");
		}
		if (cart.isEmpty())
			throw new IllegalArgumentException("Giỏ sách đang trống.");
		BigDecimal total = BigDecimal.ZERO;
		for (var entry : cart.entrySet())
			try (PreparedStatement p = c.prepareStatement(
					"SELECT ten_tai_lieu,don_gia,so_luong-so_luong_giu_cho,trang_thai FROM tai_lieu WHERE ma_tai_lieu=?"
							+ (lock ? " FOR UPDATE" : ""))) {
				p.setString(1, entry.getKey());
				try (ResultSet r = p.executeQuery()) {
					if (!r.next() || !"DANG_BAN".equals(r.getString(4)))
						throw new IllegalArgumentException("Một sách đã ngừng bán. Hãy chỉnh lại giỏ.");
					int qty = entry.getValue();
					if (qty < 1 || qty > 999 || qty > r.getInt(3))
						throw new IllegalArgumentException(
								"Không đủ hàng cho " + r.getString(1) + ". Còn " + Math.max(0, r.getInt(3)) + " cuốn.");
					BigDecimal price = r.getBigDecimal(2);
					rows.add(new Dong(entry.getKey(), r.getString(1), qty, price));
					total = total.add(price.multiply(BigDecimal.valueOf(qty)));
				}
			}
		String voucher = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
		if (voucher.length() > 24)
			throw new IllegalArgumentException("Mã giảm giá tối đa 24 ký tự.");
		BigDecimal discount = BigDecimal.ZERO;
		Integer phieu = null;
		if (!voucher.isEmpty()) {
			try (PreparedStatement p = c.prepareStatement(
					"SELECT phan_tram,giam_toi_da,don_toi_thieu FROM ma_giam_gia WHERE ma_giam_gia=? AND trang_thai='HOAT_DONG' AND CURDATE() BETWEEN ngay_bat_dau AND ngay_ket_thuc AND so_lan_da_dung<gioi_han_su_dung"
							+ (lock ? " FOR UPDATE" : ""))) {
				p.setString(1, voucher);
				try (ResultSet r = p.executeQuery()) {
					if (!r.next())
						throw new IllegalArgumentException("Mã không hợp lệ, hết hạn hoặc hết lượt.");
					if (total.compareTo(r.getBigDecimal(3)) < 0)
						throw new IllegalArgumentException("Đơn chưa đạt giá trị tối thiểu của mã.");
					discount = tinhGiam(total, r.getBigDecimal(1), r.getBigDecimal(2));
				}
			}
			if (voucher.startsWith("DENBU"))
				try (PreparedStatement p = c.prepareStatement(
						"SELECT ma_phieu FROM phieu_giam_gia_doc_gia WHERE ma_doc_gia=? AND ma_giam_gia=? AND da_su_dung=FALSE ORDER BY ma_phieu LIMIT 1"
								+ (lock ? " FOR UPDATE" : ""))) {
					p.setInt(1, reader);
					p.setString(2, voucher);
					try (ResultSet r = p.executeQuery()) {
						if (!r.next())
							throw new IllegalArgumentException(
									"Mã này không thuộc bạn hoặc đã sử dụng. Xem Ưu đãi của tôi.");
						phieu = r.getInt(1);
					}
				}
		}
		GiaoHangService.UocTinh giao = GiaoHangService.uocTinh(tinh);
		BigDecimal shipping = giao.phi();
		return new BaoGia(List.copyOf(rows), total, discount, shipping, total.subtract(discount).add(shipping), voucher,
				giao.ngay(), giao.km(), giao.noiNhan(), nguon, phieu);
	}

	public BaoGia baoGia(int user, String voucher, String tinh, Nguon nguon) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			return quote(c, actor(c, user), voucher, tinh, nguon, false);
		}
	}

	public static void kiemTra(ThongTin x) {
		can(x.ten(), 120, "Tên người nhận");
		can(x.diaChi(), 200, "Địa chỉ chi tiết");
		can(x.tinh(), 50, "Tỉnh/thành");
		if (x.phone() == null || !x.phone().trim().matches("[0-9]{9,15}"))
			throw new IllegalArgumentException("Số điện thoại gồm 9–15 chữ số.");
		if (!Set.of("COD", "CHUYEN_KHOAN").contains(x.phuongThuc()))
			throw new IllegalArgumentException("Phương thức thanh toán không hợp lệ.");
		GiaoHangService.tim(x.tinh());
	}

	private static String can(String s, int max, String name) {
		if (s == null || s.trim().isEmpty() || s.trim().length() > max)
			throw new IllegalArgumentException(name + " cần nhập đủ, tối đa " + max + " ký tự.");
		return s.trim();
	}

	public String dat(int user, ThongTin info, BaoGia shown, String token) throws SQLException {
		kiemTra(info);
		UUID.fromString(token);
		if (shown == null)
			throw new IllegalArgumentException("Hãy xem lại tổng tiền trước khi đặt.");
		try (Connection c = DatabaseConnection.getConnection()) {
			c.setAutoCommit(false);
			try {
				int reader = actor(c, user);
				try (PreparedStatement p = c.prepareStatement("SELECT ma_doc_gia FROM don_hang WHERE ma_don=?")) {
					p.setString(1, token);
					try (ResultSet r = p.executeQuery()) {
						if (r.next()) {
							if (r.getInt(1) != reader)
								throw new IllegalArgumentException("Mã đặt đơn không hợp lệ.");
							c.commit();
							return token;
						}
					}
				}
				BaoGia real = quote(c, reader, shown.voucher(), info.tinh(), shown.nguon(), true);
				if (!real.equals(shown))
					throw new IllegalArgumentException("Giỏ, giá hoặc phí đã thay đổi. Hãy bấm Tính lại tổng tiền.");
				try (PreparedStatement p = c.prepareStatement(
						"INSERT INTO don_hang(ma_don,ma_doc_gia,ten_nguoi_nhan,so_dien_thoai_nhan,dia_chi_nhan,khoang_cach_km,ngay_giao_du_kien,phuong_thuc_thanh_toan,trang_thai_thanh_toan,trang_thai,tong_tien_hang,so_tien_giam,phi_giao_hang,tong_thanh_toan,ma_giam_gia) VALUES (?,?,?,?,?,?,DATE_ADD(NOW(),INTERVAL ? DAY),?,'CHUA_THANH_TOAN','CHO_XAC_NHAN',?,?,?,?,?)")) {
					p.setString(1, token);
					p.setInt(2, reader);
					p.setString(3, info.ten().trim());
					p.setString(4, info.phone().trim());
					p.setString(5, info.diaChi().trim() + ", " + info.tinh().trim());
					p.setBigDecimal(6, real.km());
					p.setInt(7, real.ngay());
					p.setString(8, info.phuongThuc());
					p.setBigDecimal(9, real.tienHang());
					p.setBigDecimal(10, real.giam());
					p.setBigDecimal(11, real.phi());
					p.setBigDecimal(12, real.tong());
					if (real.voucher().isEmpty())
						p.setNull(13, Types.VARCHAR);
					else
						p.setString(13, real.voucher());
					p.executeUpdate();
				}
				for (Dong d : real.dong()) {
					try (PreparedStatement p = c
							.prepareStatement("INSERT INTO chi_tiet_don_hang VALUES (?,?,?,?,?,?)")) {
						p.setString(1, token);
						p.setString(2, d.ma());
						p.setString(3, d.ten());
						p.setInt(4, d.soLuong());
						p.setBigDecimal(5, d.gia());
						p.setBigDecimal(6, d.gia().multiply(BigDecimal.valueOf(d.soLuong())));
						p.executeUpdate();
					}
					try (PreparedStatement p = c.prepareStatement(
							"UPDATE tai_lieu SET so_luong_giu_cho=so_luong_giu_cho+? WHERE ma_tai_lieu=? AND so_luong-so_luong_giu_cho>=?")) {
						p.setInt(1, d.soLuong());
						p.setString(2, d.ma());
						p.setInt(3, d.soLuong());
						if (p.executeUpdate() != 1)
							throw new IllegalArgumentException("Tồn kho vừa thay đổi, hãy thử lại.");
					}
				}
				if (!real.voucher().isEmpty())
					try (PreparedStatement p = c.prepareStatement(
							"UPDATE ma_giam_gia SET so_lan_da_dung=so_lan_da_dung+1 WHERE ma_giam_gia=? AND so_lan_da_dung<gioi_han_su_dung")) {
						p.setString(1, real.voucher());
						if (p.executeUpdate() != 1)
							throw new IllegalArgumentException("Mã đã hết lượt.");
					}
				if (real.phieu() != null)
					try (PreparedStatement p = c.prepareStatement(
							"UPDATE phieu_giam_gia_doc_gia SET da_su_dung=TRUE,ma_don_su_dung=? WHERE ma_phieu=? AND ma_doc_gia=? AND ma_giam_gia=? AND da_su_dung=FALSE")) {
						p.setString(1, token);
						p.setInt(2, real.phieu());
						p.setInt(3, reader);
						p.setString(4, real.voucher());
						if (p.executeUpdate() != 1)
							throw new IllegalArgumentException("Ưu đãi vừa được sử dụng, hãy tính lại báo giá.");
					}
				if (info.luu())
					luuDiaChi(c, reader, info, real.km());
				history(c, token, null, "CHO_XAC_NHAN", "Độc giả tạo đơn; đã giữ số lượng sách.", user);
				if (!real.nguon().tuGio().isEmpty())
					for (Dong d : real.dong())
						try (PreparedStatement p = c
								.prepareStatement("DELETE FROM gio_sach WHERE ma_doc_gia=? AND ma_tai_lieu=?")) {
							p.setInt(1, reader);
							p.setString(2, d.ma());
							if (p.executeUpdate() != 1)
								throw new IllegalArgumentException("Giỏ thay đổi, hãy thử lại.");
						}
				c.commit();
				return token;
			} catch (SQLException | RuntimeException e) {
				c.rollback();
				throw e;
			}
		}
	}

	private void luuDiaChi(Connection c, int reader, ThongTin x, BigDecimal km) throws SQLException {
		Integer id = null;
		try (PreparedStatement p = c.prepareStatement(
				"SELECT ma_dia_chi FROM dia_chi_giao_hang WHERE ma_doc_gia=? AND mac_dinh=TRUE ORDER BY ma_dia_chi LIMIT 1 FOR UPDATE")) {
			p.setInt(1, reader);
			try (ResultSet r = p.executeQuery()) {
				if (r.next())
					id = r.getInt(1);
			}
		}
		try (PreparedStatement p = c
				.prepareStatement("UPDATE dia_chi_giao_hang SET mac_dinh=FALSE WHERE ma_doc_gia=?")) {
			p.setInt(1, reader);
			p.executeUpdate();
		}
		String sql = id == null
				? "INSERT INTO dia_chi_giao_hang(ten_nguoi_nhan,so_dien_thoai,dia_chi_chi_tiet,tinh_thanh,khoang_cach_km,mac_dinh,ma_doc_gia) VALUES (?,?,?,?,?,TRUE,?)"
				: "UPDATE dia_chi_giao_hang SET ten_nguoi_nhan=?,so_dien_thoai=?,dia_chi_chi_tiet=?,tinh_thanh=?,mac_dinh=TRUE,khoang_cach_km=? WHERE ma_doc_gia=? AND ma_dia_chi=?";
		try (PreparedStatement p = c.prepareStatement(sql)) {
			p.setString(1, x.ten().trim());
			p.setString(2, x.phone().trim());
			p.setString(3, x.diaChi().trim());
			p.setString(4, x.tinh().trim());
			p.setBigDecimal(5, km);
			p.setInt(6, reader);
			if (id != null)
				p.setInt(7, id);
			p.executeUpdate();
		}
	}

	private void history(Connection c, String order, String old, String state, String text, int user)
			throws SQLException {
		try (PreparedStatement p = c.prepareStatement(
				"INSERT INTO lich_su_don_hang(ma_don,trang_thai_cu,trang_thai_moi,noi_dung,ma_nguoi_thuc_hien) VALUES (?,?,?,?,?)")) {
			p.setString(1, order);
			p.setString(2, old);
			p.setString(3, state);
			p.setString(4, text);
			p.setInt(5, user);
			p.executeUpdate();
		}
	}

	public record DiaChi(String ten, String phone, String diaChi, String tinh) {
	}

	public DiaChi layDiaChi(int user) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			int reader = actor(c, user);
			try (PreparedStatement p = c.prepareStatement(
					"SELECT COALESCE(a.ten_nguoi_nhan,n.ho_ten),COALESCE(a.so_dien_thoai,g.so_dien_thoai),COALESCE(a.dia_chi_chi_tiet,g.dia_chi),COALESCE(a.tinh_thanh,'') FROM doc_gia g JOIN nguoi_dung n ON n.ma_nguoi_dung=g.ma_nguoi_dung LEFT JOIN dia_chi_giao_hang a ON a.ma_doc_gia=g.ma_doc_gia AND a.mac_dinh=TRUE WHERE g.ma_doc_gia=? ORDER BY a.ma_dia_chi LIMIT 1")) {
				p.setInt(1, reader);
				try (ResultSet r = p.executeQuery()) {
					return r.next() ? new DiaChi(r.getString(1), r.getString(2), r.getString(3), r.getString(4)) : null;
				}
			}
		}
	}

	public List<Don> layDon(int user) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			int reader = actor(c, user);
			List<Don> list = new ArrayList<>();
			try (PreparedStatement p = c.prepareStatement(
					"SELECT d.*,(SELECT GROUP_CONCAT(c.ten_tai_lieu_luc_mua SEPARATOR ' | ') FROM chi_tiet_don_hang c WHERE c.ma_don=d.ma_don) AS sach,EXISTS(SELECT 1 FROM yeu_cau_hoan_tra h WHERE h.ma_don=d.ma_don) AS co_hoan FROM don_hang d WHERE d.ma_doc_gia=? ORDER BY d.ngay_dat DESC,d.ma_don DESC")) {
				p.setInt(1, reader);
				try (ResultSet r = p.executeQuery()) {
					while (r.next())
						list.add(new Don(r.getString("ma_don"), r.getString("ngay_dat"), r.getString("ten_nguoi_nhan"),
								r.getString("dia_chi_nhan"), r.getString("trang_thai"),
								r.getString("trang_thai_thanh_toan"), r.getString("phuong_thuc_thanh_toan"),
								r.getBigDecimal("tong_thanh_toan"), r.getString("ngay_giao_du_kien"),
								r.getString("ly_do_huy"), r.getString("sach"), r.getBoolean("co_hoan")));
				}
			}
			return list;
		}
	}

	public String chiTiet(int user, String order) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			int reader = actor(c, user);
			StringBuilder b = new StringBuilder();
			try (PreparedStatement p = c.prepareStatement(
					"SELECT so_dien_thoai_nhan,tong_tien_hang,so_tien_giam,phi_giao_hang,tong_thanh_toan,phuong_thuc_thanh_toan FROM don_hang WHERE ma_don=? AND ma_doc_gia=?")) {
				p.setString(1, order);
				p.setInt(2, reader);
				try (ResultSet r = p.executeQuery()) {
					if (!r.next())
						throw new IllegalArgumentException("Không tìm thấy đơn của bạn.");
					b.append("Điện thoại: ").append(r.getString(1)).append("\nTiền sách: ").append(r.getBigDecimal(2))
							.append(" đ\nGiảm: ").append(r.getBigDecimal(3)).append(" đ\nGiao hàng: ")
							.append(r.getBigDecimal(4)).append(" đ\nTổng thanh toán: ").append(r.getBigDecimal(5))
							.append(" đ\nPhương thức: ").append(r.getString(6)).append("\n\nSÁCH TRONG ĐƠN\n");
				}
			}
			try (PreparedStatement p = c.prepareStatement("SELECT * FROM chi_tiet_don_hang WHERE ma_don=?")) {
				p.setString(1, order);
				try (ResultSet r = p.executeQuery()) {
					while (r.next())
						b.append(r.getString("ten_tai_lieu_luc_mua")).append(" × ").append(r.getInt("so_luong"))
								.append(" • ").append(r.getBigDecimal("thanh_tien")).append(" đ\n");
				}
			}
			try (PreparedStatement p = c.prepareStatement(
					"SELECT thoi_gian,noi_dung FROM lich_su_don_hang WHERE ma_don=? ORDER BY thoi_gian,ma_lich_su")) {
				p.setString(1, order);
				try (ResultSet r = p.executeQuery()) {
					b.append("\nLỊCH SỬ XỬ LÝ\n");
					while (r.next())
						b.append(r.getString(1)).append(" • ").append(r.getString(2)).append("\n");
				}
			}
			return b.toString();
		}
	}

	public void baoChuyenKhoan(int user, String order, String giaoDich) throws SQLException {
		String ref = can(giaoDich, 100, "Mã giao dịch");
		try (Connection c = DatabaseConnection.getConnection()) {
			c.setAutoCommit(false);
			try {
				int reader = actor(c, user);
				BigDecimal total;
				try (PreparedStatement p = c.prepareStatement(
						"SELECT tong_thanh_toan FROM don_hang WHERE ma_don=? AND ma_doc_gia=? AND phuong_thuc_thanh_toan='CHUYEN_KHOAN' AND trang_thai='CHO_XAC_NHAN' AND trang_thai_thanh_toan='CHUA_THANH_TOAN' FOR UPDATE")) {
					p.setString(1, order);
					p.setInt(2, reader);
					try (ResultSet r = p.executeQuery()) {
						if (!r.next())
							throw new IllegalArgumentException("Đơn không thể gửi xác nhận chuyển khoản lúc này.");
						total = r.getBigDecimal(1);
					}
				}
				try (PreparedStatement p = c.prepareStatement(
						"INSERT INTO xac_nhan_thanh_toan(ma_don,ma_giao_dich,so_tien,trang_thai) VALUES (?,?,?,'CHO_KIEM_TRA')")) {
					p.setString(1, order);
					p.setString(2, ref);
					p.setBigDecimal(3, total);
					p.executeUpdate();
				}
				try (PreparedStatement p = c
						.prepareStatement("UPDATE don_hang SET trang_thai_thanh_toan='CHO_KIEM_TRA' WHERE ma_don=?")) {
					p.setString(1, order);
					p.executeUpdate();
				}
				history(c, order, "CHO_XAC_NHAN", "CHO_XAC_NHAN",
						"Độc giả báo đã chuyển khoản; chờ nhân viên kiểm tra.", user);
				c.commit();
			} catch (SQLException | RuntimeException e) {
				c.rollback();
				throw e;
			}
		}
	}

	public void huy(int user, String order, String reason) throws SQLException {
		String why = can(reason, 500, "Lý do hủy");
		try (Connection c = DatabaseConnection.getConnection()) {
			c.setAutoCommit(false);
			try {
				int reader = actor(c, user);
				String voucher;
				try (PreparedStatement p = c.prepareStatement(
						"SELECT ma_giam_gia FROM don_hang WHERE ma_don=? AND ma_doc_gia=? AND trang_thai='CHO_XAC_NHAN' AND trang_thai_thanh_toan='CHUA_THANH_TOAN' FOR UPDATE")) {
					p.setString(1, order);
					p.setInt(2, reader);
					try (ResultSet r = p.executeQuery()) {
						if (!r.next())
							throw new IllegalArgumentException(
									"Chỉ tự hủy đơn chờ xác nhận, chưa báo chuyển khoản. Đơn khác cần nhân viên xử lý.");
						voucher = r.getString(1);
					}
				}
				List<Dong> lines = new ArrayList<>();
				try (PreparedStatement p = c.prepareStatement(
						"SELECT ma_tai_lieu,so_luong FROM chi_tiet_don_hang WHERE ma_don=? ORDER BY ma_tai_lieu")) {
					p.setString(1, order);
					try (ResultSet r = p.executeQuery()) {
						while (r.next())
							lines.add(new Dong(r.getString(1), "", r.getInt(2), BigDecimal.ZERO));
					}
				}
				for (Dong d : lines)
					try (PreparedStatement p = c.prepareStatement(
							"UPDATE tai_lieu SET so_luong_giu_cho=so_luong_giu_cho-? WHERE ma_tai_lieu=? AND so_luong_giu_cho>=?")) {
						p.setInt(1, d.soLuong());
						p.setString(2, d.ma());
						p.setInt(3, d.soLuong());
						if (p.executeUpdate() != 1)
							throw new IllegalArgumentException("Số lượng giữ chỗ không khớp; cần nhân viên kiểm tra.");
					}
				if (voucher != null)
					try (PreparedStatement p = c.prepareStatement(
							"UPDATE ma_giam_gia SET so_lan_da_dung=so_lan_da_dung-1 WHERE ma_giam_gia=? AND so_lan_da_dung>0")) {
						p.setString(1, voucher);
						if (p.executeUpdate() != 1)
							throw new IllegalArgumentException("Lượt mã không khớp; cần kiểm tra.");
					}
				DenBuDAO.traLai(c, order, voucher);
				try (PreparedStatement p = c
						.prepareStatement("UPDATE don_hang SET trang_thai='DA_HUY',ly_do_huy=? WHERE ma_don=?")) {
					p.setString(1, why);
					p.setString(2, order);
					p.executeUpdate();
				}
				history(c, order, "CHO_XAC_NHAN", "DA_HUY", why, user);
				c.commit();
			} catch (SQLException | RuntimeException e) {
				c.rollback();
				throw e;
			}
		}
	}
}
