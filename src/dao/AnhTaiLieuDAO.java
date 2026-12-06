package dao;

import database.DatabaseConnection;
import model.AnhTaiLieu;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class AnhTaiLieuDAO {
	public List<AnhTaiLieu> layTheoTaiLieu(String maTaiLieu) throws SQLException {
		String sql = """
				SELECT ma_anh, ma_tai_lieu, duong_dan_anh, chu_thich, thu_tu
				FROM anh_tai_lieu
				WHERE ma_tai_lieu = ?
				ORDER BY thu_tu
				""";

		List<AnhTaiLieu> danhSach = new ArrayList<>();

		try (Connection connection = DatabaseConnection.getConnection();
				PreparedStatement statement = connection.prepareStatement(sql)) {

			statement.setString(1, maTaiLieu);

			try (ResultSet resultSet = statement.executeQuery()) {
				while (resultSet.next()) {
					danhSach.add(new AnhTaiLieu(resultSet.getInt("ma_anh"), resultSet.getString("ma_tai_lieu"),
							resultSet.getString("duong_dan_anh"), resultSet.getString("chu_thich"),
							resultSet.getInt("thu_tu")));
				}
			}
		}

		return danhSach;
	}

	public int them(AnhTaiLieu anh) throws SQLException {
		String sql = """
				INSERT INTO anh_tai_lieu (
				    ma_tai_lieu, duong_dan_anh, chu_thich, thu_tu
				) VALUES (?, ?, ?, ?)
				""";

		try (Connection connection = DatabaseConnection.getConnection();
				PreparedStatement statement = connection.prepareStatement(sql)) {

			statement.setString(1, anh.maTaiLieu());
			statement.setString(2, anh.duongDanAnh());
			statement.setString(3, anh.chuThich());
			statement.setInt(4, anh.thuTu());

			return statement.executeUpdate();
		}
	}

	public int xoa(int maAnh) throws SQLException {
		String sql = "DELETE FROM anh_tai_lieu WHERE ma_anh = ?";

		try (Connection connection = DatabaseConnection.getConnection();
				PreparedStatement statement = connection.prepareStatement(sql)) {

			statement.setInt(1, maAnh);
			return statement.executeUpdate();
		}
	}
}