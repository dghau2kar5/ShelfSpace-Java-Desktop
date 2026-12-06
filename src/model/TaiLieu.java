package model;

import java.math.BigDecimal;

public record TaiLieu(
        String maTaiLieu,
        String tenTaiLieu,
        String maTheLoai,
        String tacGia,
        String nhaXuatBan,
        int namXuatBan,
        int soLuong,
        BigDecimal donGia,
        String moTa,
        String noiDungXemTruoc,
        String anhBia,
        BigDecimal danhGiaSao,
        int soLuongDaBan,
        String trangThai
) {
    @Override
    public String toString() {
        return tenTaiLieu + " (" + maTaiLieu + ")";
    }
}