package model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PhieuMua(
        String maPhieu,
        LocalDate ngayMua,
        String maNhaCungCap,
        String maNganSach,
        int maNguoiDung,
        BigDecimal tongTien,
        String trangThai,
        String ghiChu
) {
}