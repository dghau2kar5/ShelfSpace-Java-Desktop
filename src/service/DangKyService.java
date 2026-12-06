package service;

import database.DatabaseConnection;
import java.security.*;
import java.sql.*;
import java.util.*;
import java.util.regex.Pattern;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class DangKyService {
	private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

	public String dangKy(String hoTen, String email, String soDienThoai, char[] matKhau) throws SQLException {
		String emailHopLe = kiemTraEmail(email);
		kiemTraMatKhau(matKhau);
		if (hoTen == null || hoTen.isBlank() || hoTen.trim().length() > 120)
			throw new IllegalArgumentException("Họ tên phải có từ 1 đến 120 ký tự.");
		String dienThoai = soDienThoai == null ? "" : soDienThoai.trim();
		if (!dienThoai.isEmpty() && !dienThoai.matches("[0-9]{9,15}"))
			throw new IllegalArgumentException("Số điện thoại phải có 9–15 chữ số hoặc để trống.");
		String hash = bamMatKhau(matKhau);
		String tenDangNhap = "dg_" + UUID.randomUUID().toString().replace("-", "");
		try (Connection c = DatabaseConnection.getConnection()) {
			c.setAutoCommit(false);
			try {
				String sql = """
						INSERT INTO nguoi_dung
						(ten_dang_nhap, mat_khau_hash, ho_ten, vai_tro, trang_thai)
						VALUES (?, ?, ?, 'DOC_GIA', 'HOAT_DONG')
						""";
				int maNguoiDung;
				try (PreparedStatement p = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
					p.setString(1, tenDangNhap);
					p.setString(2, hash);
					p.setString(3, hoTen.trim());
					if (p.executeUpdate() != 1)
						throw new SQLException("Không tạo được tài khoản.");
					try (ResultSet keys = p.getGeneratedKeys()) {
						if (!keys.next())
							throw new SQLException("Không lấy được mã tài khoản.");
						maNguoiDung = keys.getInt(1);
					}
				}
				try (PreparedStatement p = c.prepareStatement("""
						INSERT INTO doc_gia
						(ma_nguoi_dung, email, so_dien_thoai, dia_chi, ngay_dang_ky)
						VALUES (?, ?, ?, '', CURRENT_DATE)
						""")) {
					p.setInt(1, maNguoiDung);
					p.setString(2, emailHopLe);
					p.setString(3, dienThoai);
					p.executeUpdate();
				}
				c.commit();
				return emailHopLe;
			} catch (SQLException | RuntimeException e) {
				try {
					c.rollback();
				} catch (SQLException rollbackError) {
					e.addSuppressed(rollbackError);
				}
				if (e instanceof SQLException sqlError && sqlError.getErrorCode() == 1062)
					throw new IllegalArgumentException("Email này đã được đăng ký.");
				throw e;
			}
		}
	}

	public static String kiemTraEmail(String email) {
		String giaTri = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
		if (giaTri.length() > 150 || !EMAIL.matcher(giaTri).matches())
			throw new IllegalArgumentException("Email không đúng định dạng. Ví dụ: ten@gmail.com.");
		return giaTri;
	}

	public static void kiemTraMatKhau(char[] matKhau) {
		if (matKhau == null || matKhau.length < 6 || matKhau.length > 128)
			throw new IllegalArgumentException("Mật khẩu phải có từ 6 đến 128 ký tự.");
		boolean coChu = false, coSo = false;
		for (char kyTu : matKhau) {
			coChu |= Character.isLetter(kyTu);
			coSo |= Character.isDigit(kyTu);
		}
		if (!coChu || !coSo)
			throw new IllegalArgumentException("Mật khẩu phải có cả chữ và số.");
	}

	private String bamMatKhau(char[] matKhau) {
		byte[] salt = new byte[16];
		new SecureRandom().nextBytes(salt);
		PBEKeySpec spec = new PBEKeySpec(matKhau, salt, 120000, 256);
		try {
			byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
			try {
				return "pbkdf2_sha256$120000$" + HexFormat.of().formatHex(salt) + "$" + HexFormat.of().formatHex(hash);
			} finally {
				Arrays.fill(hash, (byte) 0);
			}
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("Không tạo được mã băm mật khẩu.", e);
		} finally {
			spec.clearPassword();
			Arrays.fill(salt, (byte) 0);
		}
	}
}
