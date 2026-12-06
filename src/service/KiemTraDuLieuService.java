package service;

import model.NganSach;
import model.NhaCungCap;
import model.TaiLieu;

import java.math.BigDecimal;
import java.time.Year;
import java.util.regex.Pattern;

public class KiemTraDuLieuService {
	private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

	private static final Pattern DIEN_THOAI = Pattern.compile("^[0-9+() .-]{9,20}$");

	public void kiemTraTaiLieu(TaiLieu taiLieu) {
		if (taiLieu == null) {
			throw new IllegalArgumentException("Chưa có thông tin tài liệu.");
		}
		batBuoc(taiLieu.maTaiLieu(), "Mã tài liệu", 12);
		batBuoc(taiLieu.tenTaiLieu(), "Tên tài liệu", 220);
		batBuoc(taiLieu.maTheLoai(), "Thể loại", 8);
		batBuoc(taiLieu.tacGia(), "Tác giả", 120);
		batBuoc(taiLieu.nhaXuatBan(), "Nhà xuất bản", 120);
		batBuoc(taiLieu.moTa(), "Mô tả", 65535);
		batBuoc(taiLieu.noiDungXemTruoc(), "Nội dung xem trước", 65535);

		if (taiLieu.namXuatBan() < 1400 || taiLieu.namXuatBan() > Year.now().getValue() + 1) {
			throw new IllegalArgumentException("Năm xuất bản không hợp lệ.");
		}

		if (taiLieu.soLuong() < 0 || taiLieu.soLuongDaBan() < 0) {
			throw new IllegalArgumentException("Số lượng không được âm.");
		}

		kiemTraTien(taiLieu.donGia(), "Đơn giá");

		if (taiLieu.danhGiaSao() == null || taiLieu.danhGiaSao().compareTo(BigDecimal.ZERO) < 0
				|| taiLieu.danhGiaSao().compareTo(new BigDecimal("5")) > 0 || taiLieu.danhGiaSao().scale() > 1) {
			throw new IllegalArgumentException("Đánh giá sao phải từ 0 đến 5, tối đa một số lẻ.");
		}

		batBuoc(taiLieu.trangThai(), "Trạng thái", 20);
	}

	public void kiemTraNhaCungCap(NhaCungCap nhaCungCap) {
		if (nhaCungCap == null) {
			throw new IllegalArgumentException("Chưa có thông tin nhà cung cấp.");
		}

		batBuoc(nhaCungCap.maNhaCungCap(), "Mã nhà cung cấp", 12);
		batBuoc(nhaCungCap.tenNhaCungCap(), "Tên nhà cung cấp", 160);
		batBuoc(nhaCungCap.diaChi(), "Địa chỉ", 255);
		batBuoc(nhaCungCap.nguoiLienHe(), "Người liên hệ", 120);

		if (nhaCungCap.soDienThoai() == null || !DIEN_THOAI.matcher(nhaCungCap.soDienThoai().trim()).matches()) {
			throw new IllegalArgumentException("Số điện thoại nhà cung cấp không hợp lệ.");
		}

		if (nhaCungCap.email() == null || !EMAIL.matcher(nhaCungCap.email().trim()).matches()
				|| nhaCungCap.email().length() > 150) {
			throw new IllegalArgumentException("Email nhà cung cấp không hợp lệ.");
		}
	}

	public void kiemTraNganSach(NganSach nganSach) {
		if (nganSach == null) {
			throw new IllegalArgumentException("Chưa có thông tin ngân sách.");
		}

		batBuoc(nganSach.maNganSach(), "Mã ngân sách", 12);
		batBuoc(nganSach.ky(), "Kỳ", 30);
		batBuoc(nganSach.nguonNganSach(), "Nguồn ngân sách", 120);

		if (nganSach.nam() < 2000 || nganSach.nam() > Year.now().getValue() + 5) {
			throw new IllegalArgumentException("Năm ngân sách không hợp lệ.");
		}

		kiemTraTien(nganSach.soTienDuocCap(), "Số tiền được cấp");
	}

	private void batBuoc(String giaTri, String tenTruong, int doDaiToiDa) {
		if (giaTri == null || giaTri.isBlank()) {
			throw new IllegalArgumentException(tenTruong + " không được để trống.");
		}

		if (giaTri.length() > doDaiToiDa) {
			throw new IllegalArgumentException(tenTruong + " vượt quá " + doDaiToiDa + " ký tự.");
		}
	}

	private void kiemTraTien(BigDecimal soTien, String tenTruong) {
		if (soTien == null || soTien.signum() < 0) {
			throw new IllegalArgumentException(tenTruong + " không được âm.");
		}

		if (soTien.scale() > 2 || soTien.precision() - soTien.scale() > 13) {
			throw new IllegalArgumentException(tenTruong + " vượt giới hạn DECIMAL(15,2).");
		}
	}
}