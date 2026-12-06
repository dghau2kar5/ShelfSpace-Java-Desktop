package dao;

import database.DatabaseConnection;
import model.DocGia;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class DocGiaDAO {
	public List<DocGia> layTatCa() throws SQLException {
		String sql = """
				SELECT ma_doc_gia, ma_nguoi_dung, email,
				       so_dien_thoai, dia_chi, ngay_dang_ky
				FROM doc_gia
				ORDER BY ma_doc_gia
				""";

		List<DocGia> danhSach = new ArrayList<>();

		try (Connection connection = DatabaseConnection.getConnection();
				PreparedStatement statement = connection.prepareStatement(sql);
				ResultSet resultSet = statement.executeQuery()) {

			while (resultSet.next()) {
				danhSach.add(docDocGia(resultSet));
			}
		}

		return danhSach;
	}

	public DocGia timTheoMa(int maDocGia) throws SQLException {
		String sql = """
				SELECT ma_doc_gia, ma_nguoi_dung, email,
				       so_dien_thoai, dia_chi, ngay_dang_ky
				FROM doc_gia
				WHERE ma_doc_gia = ?
				""";

		try (Connection connection = DatabaseConnection.getConnection();
				PreparedStatement statement = connection.prepareStatement(sql)) {

			statement.setInt(1, maDocGia);

			try (ResultSet resultSet = statement.executeQuery()) {
				return resultSet.next() ? docDocGia(resultSet) : null;
			}
		}
	}

	public int them(DocGia docGia) throws SQLException {
		String sql = """
				INSERT INTO doc_gia (
				    ma_nguoi_dung, email, so_dien_thoai,
				    dia_chi, ngay_dang_ky
				) VALUES (?, ?, ?, ?, ?)
				""";

		try (Connection connection = DatabaseConnection.getConnection();
				PreparedStatement statement = connection.prepareStatement(sql)) {

			statement.setInt(1, docGia.maNguoiDung());
			statement.setString(2, docGia.email());
			statement.setString(3, docGia.soDienThoai());
			statement.setString(4, docGia.diaChi());
			statement.setDate(5, Date.valueOf(docGia.ngayDangKy()));

			return statement.executeUpdate();
		}
	}

	public int sua(DocGia docGia) throws SQLException {
		String sql = """
				UPDATE doc_gia
				SET email = ?, so_dien_thoai = ?,
				    dia_chi = ?, ngay_dang_ky = ?
				WHERE ma_doc_gia = ?
				""";

		try (Connection connection = DatabaseConnection.getConnection();
				PreparedStatement statement = connection.prepareStatement(sql)) {

			statement.setString(1, docGia.email());
			statement.setString(2, docGia.soDienThoai());
			statement.setString(3, docGia.diaChi());
			statement.setDate(4, Date.valueOf(docGia.ngayDangKy()));
			statement.setInt(5, docGia.maDocGia());

			return statement.executeUpdate();
		}
	}

	private DocGia docDocGia(ResultSet resultSet) throws SQLException {
		return new DocGia(resultSet.getInt("ma_doc_gia"), resultSet.getInt("ma_nguoi_dung"),
				resultSet.getString("email"), resultSet.getString("so_dien_thoai"), resultSet.getString("dia_chi"),
				resultSet.getDate("ngay_dang_ky").toLocalDate());
	}
}