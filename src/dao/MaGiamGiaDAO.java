package dao;

import database.DatabaseConnection;
import java.sql.*;
import java.math.*;
import java.time.*;
import java.util.*;

public class MaGiamGiaDAO {
	public record Ma(String code, String ten, BigDecimal pct, BigDecimal cap, BigDecimal min, LocalDate tu,
			LocalDate den, int limit, int used, String state) {
	}

	public record DuLieu(boolean quanLy, List<Ma> ma) {
	}

	private boolean quyen(Connection c, int user, boolean write) throws SQLException {
		try (PreparedStatement p = c
				.prepareStatement("SELECT vai_tro,trang_thai FROM nguoi_dung WHERE ma_nguoi_dung=? FOR UPDATE")) {
			p.setInt(1, user);
			try (ResultSet r = p.executeQuery()) {
				if (r.next() && "HOAT_DONG".equals(r.getString(2))) {
					String role = r.getString(1);
					if (role.equals("QUAN_LY"))
						return true;
					if (!write && role.equals("NHAN_VIEN"))
						return false;
				}
			}
		}
		throw new IllegalArgumentException("Chỉ quản lý được thay đổi mã giảm giá; nhân viên chỉ được xem.");
	}

	private Ma row(ResultSet r) throws SQLException {
		return new Ma(r.getString("ma_giam_gia"), r.getString("ten_chuong_trinh"), r.getBigDecimal("phan_tram"),
				r.getBigDecimal("giam_toi_da"), r.getBigDecimal("don_toi_thieu"),
				r.getDate("ngay_bat_dau").toLocalDate(), r.getDate("ngay_ket_thuc").toLocalDate(),
				r.getInt("gioi_han_su_dung"), r.getInt("so_lan_da_dung"), r.getString("trang_thai"));
	}

	private Ma mot(Connection c, String code) throws SQLException {
		try (PreparedStatement p = c.prepareStatement("SELECT * FROM ma_giam_gia WHERE ma_giam_gia=? FOR UPDATE")) {
			p.setString(1, code);
			try (ResultSet r = p.executeQuery()) {
				return r.next() ? row(r) : null;
			}
		}
	}

	public DuLieu lay(int user) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			boolean admin = quyen(c, user, false);
			List<Ma> a = new ArrayList<>();
			try (PreparedStatement p = c
					.prepareStatement("SELECT * FROM ma_giam_gia ORDER BY ngay_ket_thuc DESC,ma_giam_gia")) {
				try (ResultSet r = p.executeQuery()) {
					while (r.next())
						a.add(row(r));
				}
			}
			return new DuLieu(admin, List.copyOf(a));
		}
	}

	public static Ma kiemTra(Ma m) {
		String code = m.code() == null ? "" : m.code().trim().toUpperCase(Locale.ROOT),
				ten = m.ten() == null ? "" : m.ten().trim();
		if (!code.matches("[A-Z0-9_]{3,24}"))
			throw new IllegalArgumentException("Mã cần 3–24 ký tự A–Z, 0–9 hoặc dấu gạch dưới.");
		if (ten.isEmpty() || ten.length() > 160)
			throw new IllegalArgumentException("Tên chương trình cần 1–160 ký tự.");
		BigDecimal pct = so(m.pct(), "Phần trăm"), cap = so(m.cap(), "Giảm tối đa"), min = so(m.min(), "Đơn tối thiểu");
		if (pct.signum() <= 0 || pct.compareTo(new BigDecimal("100")) > 0)
			throw new IllegalArgumentException("Phần trăm phải lớn hơn 0 và không quá 100.");
		if (m.tu() == null || m.den() == null || m.den().isBefore(m.tu()))
			throw new IllegalArgumentException("Ngày kết thúc không được trước ngày bắt đầu.");
		if (m.tu().getYear() < 1900 || m.den().getYear() > 9999)
			throw new IllegalArgumentException("Ngày cần nằm trong năm 1900–9999.");
		if (m.limit() < 1 || m.used() < 0 || m.limit() < m.used())
			throw new IllegalArgumentException("Giới hạn lượt phải ít nhất bằng lượt đã dùng và lớn hơn 0.");
		if (!Set.of("HOAT_DONG", "NGUNG_AP_DUNG").contains(m.state()))
			throw new IllegalArgumentException("Trạng thái không hợp lệ.");
		return new Ma(code, ten, pct, cap, min, m.tu(), m.den(), m.limit(), m.used(), m.state());
	}

	private static BigDecimal so(BigDecimal n, String name) {
		if (n == null || n.signum() < 0 || n.compareTo(new BigDecimal("9999999999999.99")) > 0)
			throw new IllegalArgumentException(name + " không hợp lệ hoặc vượt giới hạn.");
		try {
			return n.setScale(2, RoundingMode.UNNECESSARY);
		} catch (ArithmeticException e) {
			throw new IllegalArgumentException(name + " chỉ nhận tối đa 2 chữ số thập phân.");
		}
	}

	private static boolean giong(Ma a, Ma b) {
		return a != null && b != null && a.code().equals(b.code()) && a.ten().equals(b.ten())
				&& a.pct().compareTo(b.pct()) == 0 && a.cap().compareTo(b.cap()) == 0 && a.min().compareTo(b.min()) == 0
				&& a.tu().equals(b.tu()) && a.den().equals(b.den()) && a.limit() == b.limit() && a.used() == b.used()
				&& a.state().equals(b.state());
	}

	public void luu(int user, Ma input, Ma expected, String note) throws SQLException {
		Ma m = kiemTra(input);
		String why = lyDo(note);
		if (expected == null && m.code().startsWith("DENBU"))
			throw new IllegalArgumentException("Tiền tố DENBU dành cho mã đền bù cá nhân ở bước giao muộn.");
		if (expected != null && !expected.code().equals(m.code()))
			throw new IllegalArgumentException("Không đổi mã định danh; hãy tạo mã mới.");
		try (Connection c = DatabaseConnection.getConnection()) {
			c.setAutoCommit(false);
			try {
				quyen(c, user, true);
				Ma old = mot(c, m.code());
				if (expected == null && old != null)
					throw new IllegalArgumentException("Mã đã tồn tại, hãy dùng mã khác.");
				if (expected != null && !giong(old, expected))
					throw new IllegalArgumentException("Mã hoặc lượt dùng đã thay đổi; hãy làm mới rồi sửa lại.");
				int used = old == null ? 0 : old.used();
				if (m.used() != used)
					throw new IllegalArgumentException("Lượt đã dùng được hệ thống quản lý, không được sửa thủ công.");
				if (m.limit() < used)
					throw new IllegalArgumentException("Giới hạn không được thấp hơn lượt đã dùng.");
				String sql = old == null
						? "INSERT INTO ma_giam_gia(ten_chuong_trinh,phan_tram,giam_toi_da,don_toi_thieu,ngay_bat_dau,ngay_ket_thuc,gioi_han_su_dung,trang_thai,ma_giam_gia) VALUES (?,?,?,?,?,?,?,?,?)"
						: "UPDATE ma_giam_gia SET ten_chuong_trinh=?,phan_tram=?,giam_toi_da=?,don_toi_thieu=?,ngay_bat_dau=?,ngay_ket_thuc=?,gioi_han_su_dung=?,trang_thai=? WHERE ma_giam_gia=?";
				try (PreparedStatement p = c.prepareStatement(sql)) {
					p.setString(1, m.ten());
					p.setBigDecimal(2, m.pct());
					p.setBigDecimal(3, m.cap());
					p.setBigDecimal(4, m.min());
					p.setDate(5, java.sql.Date.valueOf(m.tu()));
					p.setDate(6, java.sql.Date.valueOf(m.den()));
					p.setInt(7, m.limit());
					p.setString(8, m.state());
					p.setString(9, m.code());
					p.executeUpdate();
				}
				history(c, user, m.code(), old == null ? "THEM" : "SUA", why, old, m);
				c.commit();
			} catch (SQLException | RuntimeException e) {
				c.rollback();
				throw e;
			}
		}
	}

	public String xoa(int user, Ma expected, String note) throws SQLException {
		if (expected == null)
			throw new IllegalArgumentException("Chọn một mã.");
		String why = lyDo(note);
		try (Connection c = DatabaseConnection.getConnection()) {
			c.setAutoCommit(false);
			try {
				quyen(c, user, true);
				Ma old = mot(c, expected.code());
				if (!giong(old, expected))
					throw new IllegalArgumentException("Mã đã thay đổi; hãy làm mới trước khi xóa.");
				boolean linked;
				try (PreparedStatement p = c.prepareStatement(
						"SELECT EXISTS(SELECT 1 FROM don_hang WHERE ma_giam_gia=?) OR EXISTS(SELECT 1 FROM phieu_giam_gia_doc_gia WHERE ma_giam_gia=?)")) {
					p.setString(1, old.code());
					p.setString(2, old.code());
					try (ResultSet r = p.executeQuery()) {
						r.next();
						linked = r.getBoolean(1);
					}
				}
				boolean archive = linked || old.used() > 0;
				try (PreparedStatement p = c.prepareStatement(
						archive ? "UPDATE ma_giam_gia SET trang_thai='NGUNG_AP_DUNG' WHERE ma_giam_gia=?"
								: "DELETE FROM ma_giam_gia WHERE ma_giam_gia=?")) {
					p.setString(1, old.code());
					p.executeUpdate();
				}
				Ma next = archive
						? new Ma(old.code(), old.ten(), old.pct(), old.cap(), old.min(), old.tu(), old.den(),
								old.limit(), old.used(), "NGUNG_AP_DUNG")
						: null;
				history(c, user, old.code(), archive ? "NGUNG_AP_DUNG" : "XOA", why, old, next);
				c.commit();
				return archive ? "Mã đã gắn với dữ liệu hoặc có lượt dùng: đã ngừng áp dụng, giữ lịch sử."
						: "Đã xóa mã chưa sử dụng.";
			} catch (SQLException | RuntimeException e) {
				c.rollback();
				throw e;
			}
		}
	}

	public String lichSu(int user, String code) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			quyen(c, user, false);
			StringBuilder b = new StringBuilder();
			try (PreparedStatement p = c.prepareStatement(
					"SELECT l.thoi_gian,l.hanh_dong,l.ly_do,l.thong_tin_truoc,l.thong_tin_sau,n.ho_ten FROM lich_su_ma_giam_gia l LEFT JOIN nguoi_dung n ON n.ma_nguoi_dung=l.ma_nguoi_thuc_hien WHERE l.ma_giam_gia=? ORDER BY l.ma_lich_su")) {
				p.setString(1, code);
				try (ResultSet r = p.executeQuery()) {
					while (r.next())
						b.append(r.getString(1)).append(" • ").append(r.getString(2)).append(" • ")
								.append(r.getString(6)).append("\nLý do: ").append(r.getString(3)).append("\nTrước: ")
								.append(r.getString(4)).append("\nSau: ").append(r.getString(5)).append("\n\n");
				}
			}
			return b.length() == 0 ? "Chưa có lịch sử." : b.toString();
		}
	}

	private String lyDo(String s) {
		if (s == null || s.trim().isEmpty() || s.trim().length() > 500)
			throw new IllegalArgumentException("Lý do cần 1–500 ký tự.");
		return s.trim();
	}

	private void history(Connection c, int user, String code, String action, String why, Ma old, Ma next)
			throws SQLException {
		try (PreparedStatement p = c.prepareStatement(
				"INSERT INTO lich_su_ma_giam_gia(ma_giam_gia,hanh_dong,ly_do,thong_tin_truoc,thong_tin_sau,ma_nguoi_thuc_hien) VALUES (?,?,?,?,?,?)")) {
			p.setString(1, code);
			p.setString(2, action);
			p.setString(3, why);
			p.setString(4, old == null ? null : old.toString());
			p.setString(5, next == null ? null : next.toString());
			p.setInt(6, user);
			p.executeUpdate();
		}
	}

	public static String tinhTrang(Ma m, LocalDate today) {
		if (!m.state().equals("HOAT_DONG"))
			return "Ngừng áp dụng";
		if (today.isBefore(m.tu()))
			return "Sắp bắt đầu";
		if (today.isAfter(m.den()))
			return "Hết hạn";
		if (m.used() >= m.limit())
			return "Hết lượt";
		return "Đang áp dụng";
	}
}
