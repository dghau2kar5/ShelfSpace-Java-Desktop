package dao;

import database.DatabaseConnection;
import model.SachKhamPha;
import java.sql.*;
import java.util.*;

public class KhamPhaDAO {
	public enum SapXep {
		TEN_AZ("Tên A–Z"), TEN_ZA("Tên Z–A"), GIA_TANG("Giá tăng dần"), GIA_GIAM("Giá giảm dần"),
		NOI_TIENG("Lượt xem, sao và đánh giá");

		private final String ten;

		SapXep(String ten) {
			this.ten = ten;
		}

		@Override
		public String toString() {
			return ten;
		}
	}

	public List<SachKhamPha> tim(String tuKhoa, String maTheLoai, boolean locTheoChap, Integer tu, Integer den,
			SapXep sapXep) throws SQLException {
		StringBuilder sql = new StringBuilder("""
				SELECT t.*, l.ten_the_loai,
				       COALESCE(d.sao, 0) AS sao_thuc,
				       COALESCE(d.so_luot, 0) AS so_danh_gia
				FROM tai_lieu t JOIN the_loai l ON l.ma_the_loai=t.ma_the_loai
				LEFT JOIN (SELECT ma_tai_lieu, AVG(so_sao) AS sao, COUNT(*) AS so_luot
				           FROM danh_gia GROUP BY ma_tai_lieu) d ON d.ma_tai_lieu=t.ma_tai_lieu
				WHERE t.trang_thai='DANG_BAN' AND l.trang_thai='HOAT_DONG'
				""");
		List<Object> args = new ArrayList<>();
		if (tuKhoa != null && !tuKhoa.isBlank()) {
			sql.append(" AND t.ten_tai_lieu LIKE ? ESCAPE '!' ");
			args.add("%" + tuKhoa.trim().replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%");
		}
		if (maTheLoai != null && !maTheLoai.isBlank()) {
			sql.append(" AND t.ma_the_loai=? ");
			args.add(maTheLoai);
		}
		String cot = locTheoChap ? "t.so_chap" : "t.so_trang";
		if (tu != null || den != null) {
			sql.append(" AND ").append(cot).append(">0 ");
		}
		if (tu != null) {
			sql.append(" AND ").append(cot).append(">=? ");
			args.add(tu);
		}
		if (den != null) {
			sql.append(" AND ").append(cot).append("<=? ");
			args.add(den);
		}
		sql.append(" ORDER BY ").append(switch (sapXep == null ? SapXep.TEN_AZ : sapXep) {
		case TEN_AZ -> "t.ten_tai_lieu ASC";
		case TEN_ZA -> "t.ten_tai_lieu DESC";
		case GIA_TANG -> "t.don_gia ASC,t.ten_tai_lieu ASC";
		case GIA_GIAM -> "t.don_gia DESC,t.ten_tai_lieu ASC";
		case NOI_TIENG -> "t.luot_xem DESC,sao_thuc DESC,so_danh_gia DESC,t.ten_tai_lieu ASC";
		}).append(",t.ma_tai_lieu ASC");
		List<SachKhamPha> result = new ArrayList<>();
		try (Connection c = DatabaseConnection.getConnection();
				PreparedStatement p = c.prepareStatement(sql.toString())) {
			for (int i = 0; i < args.size(); i++)
				p.setObject(i + 1, args.get(i));
			try (ResultSet r = p.executeQuery()) {
				while (r.next())
					result.add(new SachKhamPha(r.getString("ma_tai_lieu"), r.getString("ten_tai_lieu"),
							r.getString("ma_the_loai"), r.getString("ten_the_loai"), r.getString("tac_gia"),
							r.getString("nha_xuat_ban"), r.getInt("nam_xuat_ban"),
							Math.max(0, r.getInt("so_luong") - r.getInt("so_luong_giu_cho")),
							r.getBigDecimal("don_gia"), r.getString("mo_ta"), r.getString("noi_dung_xem_truoc"),
							r.getString("anh_bia"), r.getInt("so_trang"), r.getInt("so_chap"), r.getLong("luot_xem"),
							r.getBigDecimal("sao_thuc"), r.getInt("so_danh_gia"), r.getInt("so_luong_da_ban")));
			}
		}
		return result;
	}

	public void tangLuotXem(String maTaiLieu) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection();
				PreparedStatement p = c
						.prepareStatement("UPDATE tai_lieu SET luot_xem=luot_xem+1 WHERE ma_tai_lieu=?")) {
			p.setString(1, maTaiLieu);
			p.executeUpdate();
		}
	}
}
