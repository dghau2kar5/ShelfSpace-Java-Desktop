package model;

import java.math.BigDecimal;

public record SachKhamPha(
        String maTaiLieu, String tenTaiLieu, String maTheLoai,
        String tenTheLoai, String tacGia, String nhaXuatBan,
        int namXuatBan, int soLuongCon, BigDecimal donGia,
        String moTa, String noiDungXemTruoc, String anhBia,
        int soTrang, int soChap, long luotXem,
        BigDecimal saoTrungBinh, int soDanhGia, int soLuongDaBan
) {}
