package model;

public record NguoiDung(
        int maNguoiDung,
        String tenDangNhap,
        String matKhauHash,
        String hoTen,
        String vaiTro,
        String trangThai
) {
    @Override
    public String toString() {
        return hoTen + " (" + tenDangNhap + ")";
    }
}