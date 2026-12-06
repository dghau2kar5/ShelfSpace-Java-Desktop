package model;

import java.time.LocalDate;

public record DocGia(
        int maDocGia,
        int maNguoiDung,
        String email,
        String soDienThoai,
        String diaChi,
        LocalDate ngayDangKy
) {
}