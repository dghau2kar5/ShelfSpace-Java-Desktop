package service;

import dao.NguoiDungDAO;
import model.NguoiDung;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.sql.SQLException;
import java.util.Arrays;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class DangNhapService {
    private final NguoiDungDAO nguoiDungDAO = new NguoiDungDAO();

    public NguoiDung dangNhap(String tenDangNhap, char[] matKhau)
            throws SQLException {
        if (tenDangNhap == null || tenDangNhap.isBlank()
                || matKhau == null || matKhau.length == 0) {
            throw new IllegalArgumentException(
                    "Vui lòng nhập tên đăng nhập và mật khẩu."
            );
        }

        NguoiDung nguoiDung = nguoiDungDAO.timTheoTenDangNhap(
                tenDangNhap.trim()
        );

        if (nguoiDung == null
                || !kiemTraMatKhau(matKhau, nguoiDung.matKhauHash())) {
            throw new IllegalArgumentException(
                    "Tên đăng nhập hoặc mật khẩu không đúng."
            );
        }

        if (!"HOAT_DONG".equals(nguoiDung.trangThai())) {
            throw new IllegalArgumentException(
                    "Tài khoản đã bị ngừng hoạt động."
            );
        }

        return nguoiDung;
    }

    private boolean kiemTraMatKhau(char[] matKhau, String chuoiHash) {
        try {
            String[] phan = chuoiHash.split("\\$", -1);

            if (phan.length != 4
                    || !"pbkdf2_sha256".equals(phan[0])) {
                return false;
            }

            int soLanLap = Integer.parseInt(phan[1]);

            if (soLanLap < 10000 || soLanLap > 1000000) {
                return false;
            }

            byte[] salt = chuyenHexThanhBytes(phan[2]);
            byte[] hashDaLuu = chuyenHexThanhBytes(phan[3]);

            if (salt.length == 0 || hashDaLuu.length == 0) {
                return false;
            }

            PBEKeySpec spec = new PBEKeySpec(
                    matKhau,
                    salt,
                    soLanLap,
                    hashDaLuu.length * 8
            );

            try {
                SecretKeyFactory factory =
                        SecretKeyFactory.getInstance(
                                "PBKDF2WithHmacSHA256"
                        );

                byte[] hashNhap =
                        factory.generateSecret(spec).getEncoded();

                try {
                    return MessageDigest.isEqual(
                            hashNhap, hashDaLuu
                    );
                } finally {
                    Arrays.fill(hashNhap, (byte) 0);
                }
            } finally {
                spec.clearPassword();
                Arrays.fill(salt, (byte) 0);
            }
        } catch (IllegalArgumentException
                | NoSuchAlgorithmException
                | InvalidKeySpecException e) {
           return false;
       }
    }

    private byte[] chuyenHexThanhBytes(String hex) {
        if (hex == null || hex.length() % 2 != 0) {
            throw new IllegalArgumentException(
                    "Định dạng mã băm không hợp lệ."
            );
        }

        byte[] ketQua = new byte[hex.length() / 2];

        for (int i = 0; i < ketQua.length; i++) {
            int viTri = i * 2;
            int giaTri = Integer.parseInt(
                    hex.substring(viTri, viTri + 2), 16
            );
            ketQua[i] = (byte) giaTri;
        }

        return ketQua;
    }
}