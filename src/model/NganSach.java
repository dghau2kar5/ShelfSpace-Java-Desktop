package model;

import java.math.BigDecimal;

public record NganSach(
        String maNganSach,
        int nam,
        String ky,
        String nguonNganSach,
        BigDecimal soTienDuocCap,
        String ghiChu
) {
    @Override
    public String toString() {
        return maNganSach + " - " + nguonNganSach;
    }
}