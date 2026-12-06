package model;

import java.math.BigDecimal;

public record ChiTietPhieuMua(
        int maChiTiet,
        String maPhieu,
        String maTaiLieu,
        int soLuong,
        BigDecimal donGiaMua,
        BigDecimal thanhTien
) {
}