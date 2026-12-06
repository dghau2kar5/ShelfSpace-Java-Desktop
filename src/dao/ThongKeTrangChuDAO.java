package dao;

import database.DatabaseConnection;
import java.math.BigDecimal;
import java.sql.*;
import java.time.Year;

public class ThongKeTrangChuDAO {
    public record TongQuan(
            int soSach, int soKe, int soLuong, int soPhieu,
            BigDecimal duocCap, BigDecimal daDung, BigDecimal conLai
    ) {}

    public TongQuan lay(boolean docGia) throws SQLException {
        int sach = 0;
        int ke = 0;
        int soLuong = 0;
        int phieu = 0;
        BigDecimal cap = BigDecimal.ZERO;
        BigDecimal dung = BigDecimal.ZERO;
        BigDecimal dungNguonMo = BigDecimal.ZERO;
        BigDecimal capNguonMo = BigDecimal.ZERO;
        try (Connection c = DatabaseConnection.getConnection()) {
            try (PreparedStatement p = c.prepareStatement(
                    "SELECT COUNT(*), COALESCE(SUM(so_luong), 0) FROM tai_lieu"
            ); ResultSet r = p.executeQuery()) {
                r.next();
                sach = r.getInt(1);
                soLuong = r.getInt(2);
            }
            try (PreparedStatement p = c.prepareStatement(
                    "SELECT COUNT(*) FROM the_loai WHERE trang_thai = 'HOAT_DONG'"
            ); ResultSet r = p.executeQuery()) {
                r.next();
                ke = r.getInt(1);
            }
            if (!docGia) {
                try (PreparedStatement p = c.prepareStatement("""
                        SELECT COUNT(*) FROM phieu_mua
                        WHERE trang_thai IN ('DA_LUU', 'DA_NHAP')
                        """); ResultSet r = p.executeQuery()) {
                    r.next();
                    phieu = r.getInt(1);
                }
                try (PreparedStatement p = c.prepareStatement("""
                        SELECT COALESCE(SUM(so_tien_duoc_cap), 0),
                               COALESCE(SUM(CASE WHEN trang_thai = 'HOAT_DONG'
                                   THEN so_tien_duoc_cap ELSE 0 END), 0)
                        FROM ngan_sach WHERE nam = ?
                        """)) {
                    p.setInt(1, Year.now().getValue());
                    try (ResultSet r = p.executeQuery()) {
                        r.next();
                        cap = r.getBigDecimal(1);
                        capNguonMo = r.getBigDecimal(2);
                    }
                }
                try (PreparedStatement p = c.prepareStatement("""
                        SELECT
                            COALESCE(SUM(CASE WHEN p.trang_thai IN ('DA_LUU', 'DA_NHAP')
                                THEN p.tong_tien ELSE 0 END), 0),
                            COALESCE(SUM(CASE WHEN n.trang_thai = 'HOAT_DONG'
                                AND p.trang_thai IN ('CHO_NHAP', 'DA_NHAP', 'DA_LUU')
                                THEN p.tong_tien ELSE 0 END), 0)
                        FROM phieu_mua p
                        JOIN ngan_sach n ON n.ma_ngan_sach = p.ma_ngan_sach
                        WHERE n.nam = ?
                        """)) {
                    p.setInt(1, Year.now().getValue());
                    try (ResultSet r = p.executeQuery()) {
                        r.next();
                        dung = r.getBigDecimal(1);
                        dungNguonMo = r.getBigDecimal(2);
                    }
                }
            }
        }
        return new TongQuan(sach, ke, soLuong, phieu, cap, dung, capNguonMo.subtract(dungNguonMo));
    }
}
