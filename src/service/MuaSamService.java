package service;

import dao.ChiTietPhieuMuaDAO;
import dao.PhieuMuaDAO;
import database.DatabaseConnection;
import model.ChiTietPhieuMua;
import model.PhieuMua;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MuaSamService {
	public record DongMua(String maTaiLieu, int soLuong, BigDecimal donGiaMua) {
	}

	private final PhieuMuaDAO phieuMuaDAO = new PhieuMuaDAO();
	private final ChiTietPhieuMuaDAO chiTietDAO = new ChiTietPhieuMuaDAO();

	public PhieuMua lapPhieu(String maPhieu, LocalDate ngayMua, String maNhaCungCap, String maNganSach, int maNguoiDung,
			String ghiChu, List<DongMua> cacDong) throws SQLException {
		kiemTraThongTinChung(maPhieu, ngayMua, maNhaCungCap, maNganSach, maNguoiDung, cacDong);

		BigDecimal tongTien = tinhTongVaKiemTraDong(cacDong);

		try (Connection connection = DatabaseConnection.getConnection()) {

			connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
			connection.setAutoCommit(false);

			try {
				kiemTraNguoiLap(connection, maNguoiDung);

				BigDecimal soTienDuocCap = khoaVaLayMucCap(connection, maNganSach);

				BigDecimal daSuDung = laySoTienDaSuDung(connection, maNganSach);

				BigDecimal conLai = soTienDuocCap.subtract(daSuDung);

				if (tongTien.compareTo(conLai) > 0) {
					throw new IllegalArgumentException("Ngân sách không đủ để thực hiện giao dịch này. " + "Còn lại: "
							+ conLai + ", cần: " + tongTien);
				}

				PhieuMua phieu = new PhieuMua(maPhieu.trim(), ngayMua, maNhaCungCap.trim(), maNganSach.trim(),
						maNguoiDung, tongTien, "DA_LUU", ghiChu == null ? "" : ghiChu.trim());

				phieuMuaDAO.them(connection, phieu);

				for (DongMua dong : cacDong) {
					BigDecimal donGia = chuanHoaTien(dong.donGiaMua());
					BigDecimal thanhTien = donGia.multiply(BigDecimal.valueOf(dong.soLuong()));

					ChiTietPhieuMua chiTiet = new ChiTietPhieuMua(0, phieu.maPhieu(), dong.maTaiLieu().trim(),
							dong.soLuong(), donGia, thanhTien);

					chiTietDAO.them(connection, chiTiet);
					congSoLuongTaiLieu(connection, dong);
				}

				connection.commit();
				return phieu;
			} catch (SQLException | RuntimeException e) {
				try {
					connection.rollback();
				} catch (SQLException rollbackError) {
					e.addSuppressed(rollbackError);
				}
				throw e;
			}
		}
	}

	private void kiemTraThongTinChung(String maPhieu, LocalDate ngayMua, String maNhaCungCap, String maNganSach,
			int maNguoiDung, List<DongMua> cacDong) {
		if (rong(maPhieu) || maPhieu.trim().length() > 16) {
			throw new IllegalArgumentException("Mã phiếu không được rỗng và tối đa 16 ký tự.");
		}
		if (ngayMua == null) {
			throw new IllegalArgumentException("Vui lòng chọn ngày mua.");
		}
		if (rong(maNhaCungCap)) {
			throw new IllegalArgumentException("Vui lòng chọn nhà cung cấp.");
		}
		if (rong(maNganSach)) {
			throw new IllegalArgumentException("Vui lòng chọn ngân sách.");
		}
		if (maNguoiDung <= 0) {
			throw new IllegalArgumentException("Người lập phiếu không hợp lệ.");
		}
		if (cacDong == null || cacDong.isEmpty()) {
			throw new IllegalArgumentException("Phiếu mua phải có ít nhất một tài liệu.");
		}
	}

	private BigDecimal tinhTongVaKiemTraDong(List<DongMua> cacDong) {
		BigDecimal tongTien = BigDecimal.ZERO;
		Set<String> maDaChon = new HashSet<>();

		for (DongMua dong : cacDong) {
			if (dong == null || rong(dong.maTaiLieu())) {
				throw new IllegalArgumentException("Có dòng chưa chọn tài liệu.");
			}

			String maTaiLieu = dong.maTaiLieu().trim();

			if (!maDaChon.add(maTaiLieu)) {
				throw new IllegalArgumentException("Tài liệu " + maTaiLieu + " bị chọn trùng trong phiếu.");
			}

			if (dong.soLuong() <= 0) {
				throw new IllegalArgumentException("Số lượng mua phải lớn hơn 0.");
			}

			BigDecimal donGia = chuanHoaTien(dong.donGiaMua());

			BigDecimal thanhTien = donGia.multiply(BigDecimal.valueOf(dong.soLuong()));

			kiemTraGioiHanTien(thanhTien);
			tongTien = tongTien.add(thanhTien);
			kiemTraGioiHanTien(tongTien);
		}

		return tongTien;
	}

	private BigDecimal chuanHoaTien(BigDecimal soTien) {
		if (soTien == null || soTien.signum() < 0) {
			throw new IllegalArgumentException("Đơn giá mua phải lớn hơn hoặc bằng 0.");
		}

		try {
			BigDecimal ketQua = soTien.setScale(2, RoundingMode.UNNECESSARY);
			kiemTraGioiHanTien(ketQua);
			return ketQua;
		} catch (ArithmeticException e) {
			throw new IllegalArgumentException("Đơn giá chỉ được có tối đa hai chữ số thập phân.");
		}
	}

	private void kiemTraGioiHanTien(BigDecimal soTien) {
		if (soTien.precision() - soTien.scale() > 13) {
			throw new IllegalArgumentException("Số tiền vượt giới hạn lưu trữ của database.");
		}
	}

	private void kiemTraNguoiLap(Connection connection, int maNguoiDung) throws SQLException {
		String sql = """
				SELECT vai_tro, trang_thai
				FROM nguoi_dung
				WHERE ma_nguoi_dung = ?
				""";

		try (PreparedStatement statement = connection.prepareStatement(sql)) {

			statement.setInt(1, maNguoiDung);

			try (ResultSet resultSet = statement.executeQuery()) {
				if (!resultSet.next()) {
					throw new IllegalArgumentException("Không tìm thấy người lập phiếu.");
				}

				String vaiTro = resultSet.getString("vai_tro");
				String trangThai = resultSet.getString("trang_thai");

				boolean coQuyen = "QUAN_LY".equals(vaiTro) || "NHAN_VIEN".equals(vaiTro);

				if (!coQuyen || !"HOAT_DONG".equals(trangThai)) {
					throw new IllegalArgumentException("Tài khoản này không có quyền lập phiếu mua.");
				}
			}
		}
	}

	private BigDecimal khoaVaLayMucCap(Connection connection, String maNganSach) throws SQLException {
		String sql = """
				SELECT so_tien_duoc_cap
				FROM ngan_sach
				WHERE ma_ngan_sach = ?
				FOR UPDATE
				""";

		try (PreparedStatement statement = connection.prepareStatement(sql)) {

			statement.setString(1, maNganSach.trim());

			try (ResultSet resultSet = statement.executeQuery()) {
				if (!resultSet.next()) {
					throw new IllegalArgumentException("Không tìm thấy ngân sách đã chọn.");
				}

				return resultSet.getBigDecimal("so_tien_duoc_cap");
			}
		}
	}

	private BigDecimal laySoTienDaSuDung(Connection connection, String maNganSach) throws SQLException {
		String sql = """
				SELECT COALESCE(SUM(tong_tien), 0) AS da_su_dung
				FROM phieu_mua
				WHERE ma_ngan_sach = ?
				  AND trang_thai = 'DA_LUU'
				""";

		try (PreparedStatement statement = connection.prepareStatement(sql)) {

			statement.setString(1, maNganSach.trim());

			try (ResultSet resultSet = statement.executeQuery()) {
				resultSet.next();
				return resultSet.getBigDecimal("da_su_dung");
			}
		}
	}

	private void congSoLuongTaiLieu(Connection connection, DongMua dong) throws SQLException {
		String sql = """
				UPDATE tai_lieu
				SET so_luong = so_luong + ?
				WHERE ma_tai_lieu = ?
				  AND trang_thai = 'DANG_BAN'
				""";

		try (PreparedStatement statement = connection.prepareStatement(sql)) {

			statement.setInt(1, dong.soLuong());
			statement.setString(2, dong.maTaiLieu().trim());

			if (statement.executeUpdate() != 1) {
				throw new IllegalArgumentException(
						"Tài liệu " + dong.maTaiLieu() + " không tồn tại hoặc đã ngừng bán.");
			}
		}
	}

	private boolean rong(String value) {
		return value == null || value.isBlank();
	}
}