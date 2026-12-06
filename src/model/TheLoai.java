package model;

public record TheLoai(
        String maTheLoai,
        String tenTheLoai,
        String viTriKe,
        String moTa,
        String trangThai
) {
    @Override
    public String toString() {
        return tenTheLoai + " - " + viTriKe;
    }
}