package dao;

import database.DatabaseConnection;
import dao.DenBuDAO.UuDai;
import dao.DatDonDAO.BaoGia;
import dao.DatDonDAO.Nguon;
import java.sql.*;
import java.math.*;
import java.time.*;
import java.util.*;

public class UuDaiDAO {
	public record Vi(List<UuDai> ma, LocalDate ngay) {
	}

	public record LuaChon(UuDai ma, BigDecimal giam) {
	}

	public record DanhSachChon(BaoGia baoGia, List<LuaChon> ma, LocalDate ngay) {
	}

	public Vi lay(int user) throws SQLException {
		List<UuDai> a = new ArrayList<>(new DenBuDAO().lay(user));
		LocalDate ngay;
		try (Connection c = DatabaseConnection.getConnection()) {
			try (PreparedStatement p = c.prepareStatement(
					"SELECT CURDATE() FROM nguoi_dung WHERE ma_nguoi_dung=? AND vai_tro='DOC_GIA' AND trang_thai='HOAT_DONG'")) {
				p.setInt(1, user);
				try (ResultSet r = p.executeQuery()) {
					if (!r.next())
						throw new IllegalArgumentException("Tài khoản độc giả không còn hoạt động.");
					ngay = r.getDate(1).toLocalDate();
				}
			}
			try (PreparedStatement p = c.prepareStatement(
					"SELECT m.* FROM ma_giam_gia m WHERE m.ma_giam_gia NOT LIKE 'DENBU%' AND NOT EXISTS(SELECT 1 FROM phieu_giam_gia_doc_gia p WHERE p.ma_giam_gia=m.ma_giam_gia) ORDER BY m.ngay_ket_thuc,m.ma_giam_gia")) {
				try (ResultSet r = p.executeQuery()) {
					while (r.next())
						a.add(new UuDai(0, r.getString("ma_giam_gia"), r.getString("ten_chuong_trinh"),
								r.getBigDecimal("phan_tram"), r.getBigDecimal("giam_toi_da"),
								r.getBigDecimal("don_toi_thieu"), r.getDate("ngay_bat_dau").toLocalDate(),
								r.getDate("ngay_ket_thuc").toLocalDate(), false, null, null, r.getString("trang_thai"),
								r.getInt("gioi_han_su_dung"), r.getInt("so_lan_da_dung")));
				}
			}
		}
		return new Vi(List.copyOf(a), ngay);
	}

	public static List<LuaChon> loc(Vi vi, BigDecimal tienHang) {
		Map<String, LuaChon> codes = new HashMap<>();
		for (UuDai u : vi.ma()) {
			if (!DenBuDAO.tinhTrang(u, vi.ngay()).equals("Có thể dùng") || tienHang.compareTo(u.min()) < 0)
				continue;
			BigDecimal save = DatDonDAO.tinhGiam(tienHang, u.pct(), u.cap());
			if (save.signum() <= 0)
				continue;
			LuaChon item = new LuaChon(u, save);
			LuaChon old = codes.get(u.code());
			if (old == null || u.id() > 0 && u.id() < old.ma().id())
				codes.put(u.code(), item);
		}
		List<LuaChon> a = new ArrayList<>(codes.values());
		a.sort(Comparator.comparing(LuaChon::giam).reversed().thenComparing(x -> x.ma().den())
				.thenComparing(x -> x.ma().code()));
		return List.copyOf(a);
	}

	public DanhSachChon hopLe(int user, String tinh, Nguon nguon) throws SQLException {
		BaoGia quote = new DatDonDAO().baoGia(user, "", tinh, nguon);
		Vi vi = lay(user);
		return new DanhSachChon(quote, loc(vi, quote.tienHang()), vi.ngay());
	}
}
