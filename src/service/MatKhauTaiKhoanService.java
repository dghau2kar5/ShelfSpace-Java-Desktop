package service;

import java.security.*;
import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class MatKhauTaiKhoanService {
	public static String bam(char[] pass) {
		DangKyService.kiemTraMatKhau(pass);
		byte[] salt = new byte[16];
		new SecureRandom().nextBytes(salt);
		PBEKeySpec spec = new PBEKeySpec(pass, salt, 120000, 256);
		try {
			byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
			try {
				return "pbkdf2_sha256$120000$" + HexFormat.of().formatHex(salt) + "$" + HexFormat.of().formatHex(hash);
			} finally {
				Arrays.fill(hash, (byte) 0);
			}
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("Không băm được mật khẩu.", e);
		} finally {
			spec.clearPassword();
			Arrays.fill(salt, (byte) 0);
		}
	}
}
