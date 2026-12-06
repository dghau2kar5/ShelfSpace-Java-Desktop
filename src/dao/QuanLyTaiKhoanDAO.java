package dao;

import database.DatabaseConnection;
import service.DangKyService;
import service.MatKhauTaiKhoanService;
import java.sql.*;
import java.util.*;

public class QuanLyTaiKhoanDAO {
	public record TaiKhoan(int id, String ten, String hoTen, String role, String state, Integer docGia, String email,
			String phone, String address, int don, int huy, int hoan, String lyDo) {
	}

	public record ThongTin(String ten, String hoTen, String role, String email, String phone, String address) {
	}

	private void admin(Connection c, int user) throws SQLException {
		try (PreparedStatement p = c
				.prepareStatement("SELECT vai_tro,trang_thai FROM nguoi_dung WHERE ma_nguoi_dung=? FOR UPDATE")) {
			p.setInt(1, user);
			try (ResultSet r = p.executeQuery()) {
				if (r.next() && r.getString(1).equals("QUAN_LY") && r.getString(2).equals("HOAT_DONG"))
					return;
			}
		}
		throw new IllegalArgumentException("Chỉ quản lý đang hoạt động được quản lý tài khoản.");
	}

	public boolean phienHopLe(int user, String role) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection();
				PreparedStatement p = c
						.prepareStatement("SELECT vai_tro,trang_thai FROM nguoi_dung WHERE ma_nguoi_dung=?")) {
			p.setInt(1, user);
			try (ResultSet r = p.executeQuery()) {
				return r.next() && role.equals(r.getString(1)) && "HOAT_DONG".equals(r.getString(2));
			}
		}
	}

	public record Phien(boolean hopLe, String lyDo, int canhBao, String noiDung) {
	}

	public Phien kiemTraPhien(int user, String role) throws SQLException {
		return kiemTraPhien(user, role, null);
	}

	public Phien kiemTraPhien(int user, String role, String hash) throws SQLException {
		String sql = "SELECT n.vai_tro,n.trang_thai,n.ly_do_khoa,(SELECT x.ma_xu_ly FROM xu_ly_tai_khoan x WHERE x.ma_nguoi_dung=n.ma_nguoi_dung AND x.hanh_dong='CANH_BAO' ORDER BY x.ma_xu_ly DESC LIMIT 1),(SELECT x.ly_do FROM xu_ly_tai_khoan x WHERE x.ma_nguoi_dung=n.ma_nguoi_dung AND x.hanh_dong='CANH_BAO' ORDER BY x.ma_xu_ly DESC LIMIT 1),n.mat_khau_hash FROM nguoi_dung n WHERE n.ma_nguoi_dung=?";
		try (Connection c = DatabaseConnection.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
			p.setInt(1, user);
			try (ResultSet r = p.executeQuery()) {
				if (!r.next())
					return new Phien(false, "Tài khoản không còn tồn tại.", 0, null);
				boolean valid = role.equals(r.getString(1)) && "HOAT_DONG".equals(r.getString(2))
						&& (hash == null || Objects.equals(hash, r.getString(6)));
				return new Phien(valid, r.getString(3), r.getInt(4), r.getString(5));
			}
		}
	}

	private TaiKhoan row(ResultSet r) throws SQLException {
		int dg = r.getInt("ma_doc_gia");
		Integer id = r.wasNull() ? null : dg;
		return new TaiKhoan(r.getInt("ma_nguoi_dung"), r.getString("ten_dang_nhap"), r.getString("ho_ten"),
				r.getString("vai_tro"), r.getString("trang_thai"), id, r.getString("email"),
				r.getString("so_dien_thoai"), r.getString("dia_chi"), r.getInt("so_don"), r.getInt("so_huy"),
				r.getInt("so_hoan"), r.getString("ly_do_khoa"));
	}

	private static final String SELECT = "SELECT n.*,g.ma_doc_gia,g.email,g.so_dien_thoai,g.dia_chi,"
			+ "(SELECT COUNT(*) FROM don_hang d WHERE d.ma_doc_gia=g.ma_doc_gia AND d.ngay_dat>=DATE_SUB(NOW(),INTERVAL 30 DAY)) AS so_don,"
			+ "(SELECT COUNT(*) FROM don_hang d WHERE d.ma_doc_gia=g.ma_doc_gia AND d.ngay_dat>=DATE_SUB(NOW(),INTERVAL 30 DAY) AND d.trang_thai='DA_HUY') AS so_huy,"
			+ "(SELECT COUNT(DISTINCT h.ma_don) FROM yeu_cau_hoan_tra h JOIN don_hang d ON d.ma_don=h.ma_don WHERE d.ma_doc_gia=g.ma_doc_gia AND h.ngay_yeu_cau>=DATE_SUB(NOW(),INTERVAL 30 DAY) AND h.trang_thai<>'TU_CHOI') AS so_hoan FROM nguoi_dung n LEFT JOIN doc_gia g ON g.ma_nguoi_dung=n.ma_nguoi_dung";

	public List<TaiKhoan> lay(int user) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			admin(c, user);
			List<TaiKhoan> a = new ArrayList<>();
			try (PreparedStatement p = c.prepareStatement(SELECT + " ORDER BY n.ma_nguoi_dung")) {
				try (ResultSet r = p.executeQuery()) {
					while (r.next())
						a.add(row(r));
				}
			}
			return a;
		}
	}

	private TaiKhoan target(Connection c, int adminId, TaiKhoan expected) throws SQLException {
		if (expected == null || expected.id() == adminId)
			throw new IllegalArgumentException("Không xử lý tài khoản quản lý đang đăng nhập.");
		TaiKhoan t;
		try (PreparedStatement p = c.prepareStatement(SELECT + " WHERE n.ma_nguoi_dung=? FOR UPDATE")) {
			p.setInt(1, expected.id());
			try (ResultSet r = p.executeQuery()) {
				if (!r.next())
					throw new IllegalArgumentException("Không tìm thấy tài khoản.");
				t = row(r);
			}
		}
		if (t.role().equals("QUAN_LY"))
			throw new IllegalArgumentException(
					"Bước này quản lý tài khoản nhân viên và độc giả; tài khoản quản lý được bảo vệ.");
		if (!t.ten().equals(expected.ten()) || !t.hoTen().equals(expected.hoTen()) || !t.role().equals(expected.role())
				|| !t.state().equals(expected.state()) || !Objects.equals(t.email(), expected.email())
				|| !Objects.equals(t.phone(), expected.phone()) || !Objects.equals(t.address(), expected.address())
				|| !Objects.equals(t.lyDo(), expected.lyDo()))
			throw new IllegalArgumentException("Thông tin đã thay đổi; hãy làm mới.");
		return t;
	}

	public static ThongTin kiemTra(ThongTin x, boolean canHoSo) {
		String login = Objects.toString(x.ten(), "").trim().toLowerCase(Locale.ROOT),
				name = Objects.toString(x.hoTen(), "").trim();
		if (!login.matches("[a-z0-9_]{3,50}"))
			throw new IllegalArgumentException("Tên đăng nhập cần 3–50 chữ không dấu, số hoặc gạch dưới.");
		if (name.isEmpty() || name.length() > 120)
			throw new IllegalArgumentException("Họ tên cần 1–120 ký tự.");
		if (!Set.of("NHAN_VIEN", "DOC_GIA").contains(x.role()))
			throw new IllegalArgumentException("Vai trò phải là nhân viên hoặc độc giả.");
		String mail = Objects.toString(x.email(), "").trim(), phone = Objects.toString(x.phone(), "").trim(),
				addr = Objects.toString(x.address(), "").trim();
		if (canHoSo || x.role().equals("DOC_GIA")) {
			mail = DangKyService.kiemTraEmail(mail);
			if (!phone.isEmpty() && !phone.matches("[0-9]{9,15}"))
				throw new IllegalArgumentException("Điện thoại cần 9–15 chữ số hoặc để trống.");
			if (addr.length() > 255)
				throw new IllegalArgumentException("Địa chỉ tối đa 255 ký tự.");
		} else {
			mail = "";
			phone = "";
			addr = "";
		}
		return new ThongTin(login, name, x.role(), mail, phone, addr);
	}

	public void luu(int user, TaiKhoan expected, ThongTin input, char[] password, String note) throws SQLException {
		String why = reason(note);
		try (Connection c = DatabaseConnection.getConnection()) {
			c.setAutoCommit(false);
			try {
				admin(c, user);
				TaiKhoan old = expected == null ? null : target(c, user, expected);
				ThongTin x = kiemTra(input, old != null && old.docGia() != null);
				if (old != null && !old.ten().equals(x.ten()))
					throw new IllegalArgumentException("Không đổi tên đăng nhập; hãy tạo tài khoản mới.");
				int id;
				if (old == null) {
					String hash = MatKhauTaiKhoanService.bam(password);
					try (PreparedStatement p = c.prepareStatement(
							"INSERT INTO nguoi_dung(ten_dang_nhap,mat_khau_hash,ho_ten,vai_tro,trang_thai) VALUES (?,?,?,?,'HOAT_DONG')",
							Statement.RETURN_GENERATED_KEYS)) {
						p.setString(1, x.ten());
						p.setString(2, hash);
						p.setString(3, x.hoTen());
						p.setString(4, x.role());
						p.executeUpdate();
						try (ResultSet r = p.getGeneratedKeys()) {
							if (!r.next())
								throw new SQLException("Không lấy được mã tài khoản.");
							id = r.getInt(1);
						}
					}
				} else {
					id = old.id();
					try (PreparedStatement p = c
							.prepareStatement("UPDATE nguoi_dung SET ho_ten=?,vai_tro=? WHERE ma_nguoi_dung=?")) {
						p.setString(1, x.hoTen());
						p.setString(2, x.role());
						p.setInt(3, id);
						p.executeUpdate();
					}
				}
				if (x.role().equals("DOC_GIA") || old != null && old.docGia() != null) {
					boolean exists = old != null && old.docGia() != null;
					String sql = exists ? "UPDATE doc_gia SET email=?,so_dien_thoai=?,dia_chi=? WHERE ma_nguoi_dung=?"
							: "INSERT INTO doc_gia(email,so_dien_thoai,dia_chi,ma_nguoi_dung,ngay_dang_ky) VALUES (?,?,?,?,CURDATE())";
					try (PreparedStatement p = c.prepareStatement(sql)) {
						p.setString(1, x.email());
						p.setString(2, x.phone());
						p.setString(3, x.address());
						p.setInt(4, id);
						p.executeUpdate();
					}
				}
				history(c, user, id, old == null ? "THEM" : "SUA",
						"Lý do: " + why + " • " + (old == null ? "Tạo mới" : old.hoTen() + " / " + old.role()) + " → "
								+ x.hoTen() + " / " + x.role());
				c.commit();
			} catch (SQLException | RuntimeException e) {
				c.rollback();
				if (e instanceof SQLException s && s.getErrorCode() == 1062)
					throw new IllegalArgumentException("Tên đăng nhập hoặc email đã được sử dụng.");
				throw e;
			}
		}
	}

	public void xuLy(int user, TaiKhoan expected, String action, String note) throws SQLException {
		String why = reason(note);
		if (!Set.of("CANH_BAO", "KHOA", "MO_KHOA", "VO_HIEU_HOA").contains(action))
			throw new IllegalArgumentException("Thao tác không hợp lệ.");
		try (Connection c = DatabaseConnection.getConnection()) {
			c.setAutoCommit(false);
			try {
				admin(c, user);
				TaiKhoan t = target(c, user, expected);
				if (action.equals("MO_KHOA") && !t.state().equals("KHOA")
						|| Set.of("KHOA", "VO_HIEU_HOA").contains(action) && !t.state().equals("HOAT_DONG"))
					throw new IllegalArgumentException("Trạng thái tài khoản không phù hợp.");
				if (action.equals("CANH_BAO")) {
					history(c, user, t.id(), action, "Cảnh báo: " + why);
				} else {
					boolean open = action.equals("MO_KHOA");
					try (PreparedStatement p = c.prepareStatement(open
							? "UPDATE nguoi_dung SET trang_thai='HOAT_DONG',ly_do_khoa=NULL,ngay_khoa=NULL WHERE ma_nguoi_dung=?"
							: "UPDATE nguoi_dung SET trang_thai='KHOA',ly_do_khoa=?,ngay_khoa=NOW() WHERE ma_nguoi_dung=?")) {
						if (open)
							p.setInt(1, t.id());
						else {
							p.setString(1,
									why + ". Liên hệ quản lý và cung cấp thông tin xác minh để được xem xét mở khóa.");
							p.setInt(2, t.id());
						}
						p.executeUpdate();
					}
					history(c, user, t.id(), action, why);
				}
				c.commit();
			} catch (SQLException | RuntimeException e) {
				c.rollback();
				throw e;
			}
		}
	}

	public void doiMatKhau(int user, TaiKhoan expected, char[] pass, String note) throws SQLException {
		String why = reason(note);
		try (Connection c = DatabaseConnection.getConnection()) {
			c.setAutoCommit(false);
			try {
				admin(c, user);
				TaiKhoan t = target(c, user, expected);
				String hash = MatKhauTaiKhoanService.bam(pass);
				try (PreparedStatement p = c
						.prepareStatement("UPDATE nguoi_dung SET mat_khau_hash=? WHERE ma_nguoi_dung=?")) {
					p.setString(1, hash);
					p.setInt(2, t.id());
					p.executeUpdate();
				}
				history(c, user, t.id(), "DAT_LAI_MAT_KHAU", why);
				c.commit();
			} catch (SQLException | RuntimeException e) {
				c.rollback();
				throw e;
			}
		}
	}

	public String lichSu(int user, int target) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			admin(c, user);
			StringBuilder b = new StringBuilder();
			try (PreparedStatement p = c.prepareStatement(
					"SELECT x.thoi_gian,x.hanh_dong,x.ly_do,n.ho_ten FROM xu_ly_tai_khoan x JOIN nguoi_dung n ON n.ma_nguoi_dung=x.ma_admin WHERE x.ma_nguoi_dung=? ORDER BY x.ma_xu_ly")) {
				p.setInt(1, target);
				try (ResultSet r = p.executeQuery()) {
					while (r.next())
						b.append(r.getString(1)).append(" • ").append(r.getString(2)).append(" • ")
								.append(r.getString(4)).append("\n").append(r.getString(3)).append("\n\n");
				}
			}
			return b.length() == 0 ? "Chưa có lịch sử xử lý." : b.toString();
		}
	}

	private String reason(String s) {
		if (s == null || s.trim().isEmpty() || s.trim().length() > 1000)
			throw new IllegalArgumentException("Lý do cần 1–1000 ký tự.");
		return s.trim();
	}

	private void history(Connection c, int admin, int user, String action, String why) throws SQLException {
		try (PreparedStatement p = c.prepareStatement(
				"INSERT INTO xu_ly_tai_khoan(ma_nguoi_dung,ma_admin,hanh_dong,ly_do) VALUES (?,?,?,?)")) {
			p.setInt(1, user);
			p.setInt(2, admin);
			p.setString(3, action);
			p.setString(4, why);
			p.executeUpdate();
		}
	}

	public static String goiY(TaiKhoan t) {
		return t.huy() >= 3 || t.hoan() >= 2 ? "Cần xem xét" : "Bình thường";
	}
}
