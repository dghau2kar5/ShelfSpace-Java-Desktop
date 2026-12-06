package dao;

import database.DatabaseConnection;
import model.PhieuMua;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class PhieuMuaDAO {
    private static final String CAC_COT = """
            ma_phieu, ngay_mua, ma_nha_cung_cap, ma_ngan_sach,
            ma_nguoi_dung, tong_tien, trang_thai, ghi_chu
            """;

    public List<PhieuMua> layTatCa() throws SQLException {
        String sql = "SELECT " + CAC_COT
                + " FROM phieu_mua ORDER BY ngay_mua DESC, ma_phieu DESC";

        List<PhieuMua> danhSach = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                danhSach.add(docPhieuMua(resultSet));
            }
        }

        return danhSach;
    }

    public PhieuMua timTheoMa(String maPhieu) throws SQLException {
        String sql = "SELECT " + CAC_COT
                + " FROM phieu_mua WHERE ma_phieu = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, maPhieu);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? docPhieuMua(resultSet) : null;
            }
        }
    }

    public List<PhieuMua> layTheoNganSach(String maNganSach)
            throws SQLException {
        String sql = "SELECT " + CAC_COT + """
                FROM phieu_mua
                WHERE ma_ngan_sach = ?
                ORDER BY ngay_mua DESC, ma_phieu DESC
                """;

        List<PhieuMua> danhSach = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, maNganSach);

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    danhSach.add(docPhieuMua(resultSet));
                }
            }
        }

        return danhSach;
    }

    public int them(Connection connection, PhieuMua phieuMua)
            throws SQLException {
        String sql = """
                INSERT INTO phieu_mua (
                    ma_phieu, ngay_mua, ma_nha_cung_cap,
                    ma_ngan_sach, ma_nguoi_dung, tong_tien,
                    trang_thai, ghi_chu
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, phieuMua.maPhieu());
            statement.setDate(2, Date.valueOf(phieuMua.ngayMua()));
            statement.setString(3, phieuMua.maNhaCungCap());
            statement.setString(4, phieuMua.maNganSach());
            statement.setInt(5, phieuMua.maNguoiDung());
            statement.setBigDecimal(6, phieuMua.tongTien());
            statement.setString(7, phieuMua.trangThai());
            statement.setString(8, phieuMua.ghiChu());

            return statement.executeUpdate();
        }
    }

    private PhieuMua docPhieuMua(ResultSet resultSet)
            throws SQLException {
        return new PhieuMua(
                resultSet.getString("ma_phieu"),
                resultSet.getDate("ngay_mua").toLocalDate(),
                resultSet.getString("ma_nha_cung_cap"),
                resultSet.getString("ma_ngan_sach"),
                resultSet.getInt("ma_nguoi_dung"),
                resultSet.getBigDecimal("tong_tien"),
                resultSet.getString("trang_thai"),
                resultSet.getString("ghi_chu")
        );
    }
}