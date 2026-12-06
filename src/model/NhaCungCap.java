package model;

public record NhaCungCap(
        String maNhaCungCap,
        String tenNhaCungCap,
        String diaChi,
        String soDienThoai,
        String email,
        String nguoiLienHe,
        String ghiChu
) {
    @Override
    public String toString() {
        return tenNhaCungCap;
    }
}