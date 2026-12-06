package dao;

import database.DatabaseConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import service.DangKyService;

public class NhaCungCapDAO {

    public record NhaCungCap(
            String ma,
            String ten,
            String diaChi,
            String dienThoai,
            String email,
            String lienHe,
            String ghiChu,
            String trangThai,
            int soPhieu
    ) {}

    public record DanhSach(boolean quanLy, List<NhaCungCap> nhaCungCap) {}

    private static final String SELECT = """
            SELECT n.*,
                   (SELECT COUNT(*) FROM phieu_mua p
                    WHERE p.ma_nha_cung_cap = n.ma_nha_cung_cap) AS so_phieu
            FROM nha_cung_cap n
            """;

    private boolean quyen(Connection connection, int user, boolean ghi)
            throws SQLException {
        String sql = """
                SELECT vai_tro, trang_thai
                FROM nguoi_dung
                WHERE ma_nguoi_dung = ?
                FOR UPDATE
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, user);

            try (ResultSet result = statement.executeQuery()) {
                if (result.next() && "HOAT_DONG".equals(result.getString(2))) {
                    String role = result.getString(1);

                    if ("QUAN_LY".equals(role)) {
                        return true;
                    }

                    if (!ghi && "NHAN_VIEN".equals(role)) {
                        return false;
                    }
                }
            }
        }

        throw new IllegalArgumentException(
                "Không có quyền thực hiện thao tác với nhà cung cấp."
        );
    }

    private NhaCungCap doc(ResultSet result) throws SQLException {
        return new NhaCungCap(
                result.getString("ma_nha_cung_cap"),
                result.getString("ten_nha_cung_cap"),
                result.getString("dia_chi"),
                result.getString("so_dien_thoai"),
                result.getString("email"),
                result.getString("nguoi_lien_he"),
                result.getString("ghi_chu"),
                result.getString("trang_thai"),
                result.getInt("so_phieu")
        );
    }

    public DanhSach lay(int user) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            boolean quanLy = quyen(connection, user, false);
            List<NhaCungCap> rows = new ArrayList<>();

            try (PreparedStatement statement = connection.prepareStatement(
                    SELECT + " ORDER BY n.ten_nha_cung_cap, n.ma_nha_cung_cap"
            ); ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    rows.add(doc(result));
                }
            }

            return new DanhSach(quanLy, List.copyOf(rows));
        }
    }

    private NhaCungCap mot(Connection connection, String ma) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                SELECT + " WHERE n.ma_nha_cung_cap = ? FOR UPDATE"
        )) {
            statement.setString(1, ma);

            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? doc(result) : null;
            }
        }
    }

    private static String chu(String value, int max, String label, boolean batBuoc) {
        String text = Objects.toString(value, "").trim();

        if (text.length() > max || batBuoc && text.isEmpty()) {
            throw new IllegalArgumentException(label + " không hợp lệ, tối đa " + max + " ký tự.");
        }

        return text;
    }

    public static NhaCungCap kiemTra(NhaCungCap input) {
        String ma = chu(input.ma(), 12, "Mã nhà cung cấp", true)
                .toUpperCase(Locale.ROOT);

        if (!ma.matches("[A-Z0-9_]{3,12}")) {
            throw new IllegalArgumentException("Mã cần 3–12 chữ A–Z, số hoặc gạch dưới.");
        }

        String ten = chu(input.ten(), 160, "Tên nhà cung cấp", true);
        String diaChi = chu(input.diaChi(), 255, "Địa chỉ", true);
        String phone = chu(input.dienThoai(), 20, "Điện thoại", true);
        String email = chu(input.email(), 150, "Email", false);
        String lienHe = chu(input.lienHe(), 120, "Người liên hệ", true);
        String ghiChu = chu(input.ghiChu(), 2000, "Ghi chú", false);

        if (!phone.matches("[0-9]{9,15}")) {
            throw new IllegalArgumentException("Điện thoại cần 9–15 chữ số.");
        }

        if (!email.isEmpty()) {
            email = DangKyService.kiemTraEmail(email);
        }

        if (!Set.of("HOAT_DONG", "NGUNG_HOP_TAC").contains(input.trangThai())) {
            throw new IllegalArgumentException("Trạng thái không hợp lệ.");
        }

        return new NhaCungCap(
                ma, ten, diaChi, phone, email, lienHe, ghiChu,
                input.trangThai(), input.soPhieu()
        );
    }

    private String lyDo(String text) {
        return chu(text, 1000, "Lý do thay đổi", true);
    }

    public void luu(int user, NhaCungCap expected, NhaCungCap input, String note)
            throws SQLException {
        NhaCungCap next = kiemTra(input);
        String reason = lyDo(note);

        if (expected != null && !expected.ma().equals(next.ma())) {
            throw new IllegalArgumentException("Không đổi mã định danh khi sửa nhà cung cấp.");
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);

            try {
                quyen(connection, user, true);
                NhaCungCap old = mot(connection, next.ma());

                if (expected == null && old != null) {
                    throw new IllegalArgumentException("Mã nhà cung cấp đã tồn tại.");
                }

                if (expected != null && !expected.equals(old)) {
                    throw new IllegalArgumentException("Dữ liệu đã thay đổi. Vui lòng làm mới.");
                }

                String sql = old == null ? """
                        INSERT INTO nha_cung_cap
                        (ten_nha_cung_cap, dia_chi, so_dien_thoai, email,
                         nguoi_lien_he, ghi_chu, trang_thai, ma_nha_cung_cap)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        """ : """
                        UPDATE nha_cung_cap
                        SET ten_nha_cung_cap = ?, dia_chi = ?, so_dien_thoai = ?,
                            email = ?, nguoi_lien_he = ?, ghi_chu = ?, trang_thai = ?
                        WHERE ma_nha_cung_cap = ?
                        """;

                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, next.ten());
                    statement.setString(2, next.diaChi());
                    statement.setString(3, next.dienThoai());
                    statement.setString(4, next.email());
                    statement.setString(5, next.lienHe());
                    statement.setString(6, next.ghiChu());
                    statement.setString(7, next.trangThai());
                    statement.setString(8, next.ma());
                    statement.executeUpdate();
                }

                lichSu(connection, user, next.ma(), old == null ? "THEM" : "SUA",
                        reason, old, next);
                connection.commit();
            } catch (SQLException | RuntimeException error) {
                connection.rollback();
                throw error;
            }
        }
    }

    public String xoa(int user, NhaCungCap expected, String note) throws SQLException {
        String reason = lyDo(note);

        if (expected == null) {
            throw new IllegalArgumentException("Chọn nhà cung cấp cần xử lý.");
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);

            try {
                quyen(connection, user, true);
                NhaCungCap old = mot(connection, expected.ma());

                if (!expected.equals(old)) {
                    throw new IllegalArgumentException("Dữ liệu đã thay đổi. Vui lòng làm mới.");
                }

                boolean archive = old.soPhieu() > 0;
                String sql = archive ? """
                        UPDATE nha_cung_cap SET trang_thai = 'NGUNG_HOP_TAC'
                        WHERE ma_nha_cung_cap = ?
                        """ : "DELETE FROM nha_cung_cap WHERE ma_nha_cung_cap = ?";

                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, old.ma());
                    statement.executeUpdate();
                }

                NhaCungCap next = archive ? new NhaCungCap(
                        old.ma(), old.ten(), old.diaChi(), old.dienThoai(), old.email(),
                        old.lienHe(), old.ghiChu(), "NGUNG_HOP_TAC", old.soPhieu()
                ) : null;

                lichSu(connection, user, old.ma(), archive ? "NGUNG_HOP_TAC" : "XOA",
                        reason, old, next);
                connection.commit();

                return archive
                        ? "Đã ngừng hợp tác và giữ lịch sử phiếu nhập."
                        : "Đã xóa nhà cung cấp chưa có phiếu nhập.";
            } catch (SQLException | RuntimeException error) {
                connection.rollback();
                throw error;
            }
        }
    }

    private void lichSu(Connection connection, int user, String ma, String action,
                        String reason, NhaCungCap old, NhaCungCap next) throws SQLException {
        String sql = """
                INSERT INTO lich_su_nha_cung_cap
                (ma_nha_cung_cap, hanh_dong, ly_do, thong_tin_truoc,
                 thong_tin_sau, ma_nguoi_thuc_hien)
                VALUES (?, ?, ?, ?, ?, ?)
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, ma);
            statement.setString(2, action);
            statement.setString(3, reason);
            statement.setString(4, old == null ? null : old.toString());
            statement.setString(5, next == null ? null : next.toString());
            statement.setInt(6, user);
            statement.executeUpdate();
        }
    }

    public String lichSu(int user, String ma) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            quyen(connection, user, false);
            StringBuilder text = new StringBuilder();
            String sql = """
                    SELECT l.thoi_gian, l.hanh_dong, l.ly_do,
                           l.thong_tin_truoc, l.thong_tin_sau, n.ho_ten
                    FROM lich_su_nha_cung_cap l
                    LEFT JOIN nguoi_dung n ON n.ma_nguoi_dung = l.ma_nguoi_thuc_hien
                    WHERE l.ma_nha_cung_cap = ?
                    ORDER BY l.ma_lich_su
                    """;

            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, ma);

                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        text.append(result.getString(1)).append(" • ")
                                .append(result.getString(2)).append(" • ")
                                .append(Objects.toString(result.getString(6), "Hệ thống")).append("\n")
                                .append("Lý do: ").append(result.getString(3)).append("\n")
                                .append("Trước: ").append(result.getString(4)).append("\n")
                                .append("Sau: ").append(result.getString(5)).append("\n\n");
                    }
                }
            }

            return text.length() == 0 ? "Chưa có lịch sử." : text.toString();
        }
    }
}
