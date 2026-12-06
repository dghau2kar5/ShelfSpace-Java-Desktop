package dao;

import database.DatabaseConnection;
import model.ChiTietPhieuMua;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ChiTietPhieuMuaDAO {
	public List<ChiTietPhieuMua> layTheoPhieu(String maPhieu) throws SQLException {
		String sql = """
				SELECT ma_chi_tiet, ma_phieu, ma_tai_lieu,
				       so_luong, don_gia_mua, thanh_tien
				FROM chi_tiet_phieu_mua
				WHERE ma_phieu = ?
				ORDER BY ma_chi_tiet
				""";

		List<ChiTietPhieuMua> danhSach = new ArrayList<>();

		try (Connection connection = DatabaseConnection.getConnection();
				PreparedStatement statement = connection.prepareStatement(sql)) {

			statement.setString(1, maPhieu);

			try (ResultSet resultSet = statement.executeQuery()) {
				while (resultSet.next()) {
					danhSach.add(docChiTiet(resultSet));
				}
			}
		}

		return danhSach;
	}

	public int them(Connection connection, ChiTietPhieuMua chiTiet) throws SQLException {
		String sql = """
				INSERT INTO chi_tiet_phieu_mua (
				    ma_phieu, ma_tai_lieu, so_luong,
				    don_gia_mua, thanh_tien
				) VALUES (?, ?, ?, ?, ?)
				""";

		try (PreparedStatement statement = connection.prepareStatement(sql)) {

			statement.setString(1, chiTiet.maPhieu());
			statement.setString(2, chiTiet.maTaiLieu());
			statement.setInt(3, chiTiet.soLuong());
			statement.setBigDecimal(4, chiTiet.donGiaMua());
			statement.setBigDecimal(5, chiTiet.thanhTien());

			return statement.executeUpdate();
		}
	}

	private ChiTietPhieuMua docChiTiet(ResultSet resultSet) throws SQLException {
		return new ChiTietPhieuMua(resultSet.getInt("ma_chi_tiet"), resultSet.getString("ma_phieu"),
				resultSet.getString("ma_tai_lieu"), resultSet.getInt("so_luong"),
				resultSet.getBigDecimal("don_gia_mua"), resultSet.getBigDecimal("thanh_tien"));
	}
}