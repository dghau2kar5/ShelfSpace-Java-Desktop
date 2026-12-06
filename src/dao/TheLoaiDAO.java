package dao;

import database.DatabaseConnection;
import model.TheLoai;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class TheLoaiDAO {
    public List<TheLoai> layTatCa() throws SQLException {
        String sql = """
                SELECT ma_the_loai, ten_the_loai, vi_tri_ke, mo_ta, trang_thai
                FROM the_loai
                ORDER BY ten_the_loai
                """;

        List<TheLoai> danhSach = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                danhSach.add(new TheLoai(
                        resultSet.getString("ma_the_loai"),
                        resultSet.getString("ten_the_loai"),
                        resultSet.getString("vi_tri_ke"),
                        resultSet.getString("mo_ta"),
                        resultSet.getString("trang_thai")
                ));
            }
        }

        return danhSach;
    }

    public TheLoai timTheoMa(String maTheLoai) throws SQLException {
        String sql = """
                SELECT ma_the_loai, ten_the_loai, vi_tri_ke, mo_ta, trang_thai
                FROM the_loai
                WHERE ma_the_loai = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, maTheLoai);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return new TheLoai(
                            resultSet.getString("ma_the_loai"),
                            resultSet.getString("ten_the_loai"),
                            resultSet.getString("vi_tri_ke"),
                            resultSet.getString("mo_ta"),
                            resultSet.getString("trang_thai")
                    );
                }
            }
        }

        return null;
    }
}