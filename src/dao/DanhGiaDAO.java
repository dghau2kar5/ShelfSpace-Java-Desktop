package dao;

import database.DatabaseConnection;
import java.sql.*;
import java.util.*;

public class DanhGiaDAO {
	public record DanhGia(int ma, int maDocGia, String ten, int sao, String chu, String ngay, int like, int dislike,
			int camXuc) {
	}

	public record TraLoi(int ma, int maDanhGia, int maDocGia, String ten, String tenDuocTraLoi, String chu, String ngay,
			int like, int dislike, int camXuc) {
	}

	public record Bang(int maDocGia, int soDanhGia, double sao, DanhGia cuaToi, List<DanhGia> danhGia,
			List<TraLoi> traLoi) {
	}

	private int docGia(Connection c, int user, boolean ghi) throws SQLException {
		try (PreparedStatement p = c.prepareStatement(
				"SELECT d.ma_doc_gia FROM doc_gia d JOIN nguoi_dung n ON n.ma_nguoi_dung=d.ma_nguoi_dung WHERE n.ma_nguoi_dung=? AND n.vai_tro='DOC_GIA' AND n.trang_thai='HOAT_DONG'"
						+ (ghi ? " FOR UPDATE" : ""))) {
			p.setInt(1, user);
			try (ResultSet r = p.executeQuery()) {
				if (r.next())
					return r.getInt(1);
			}
		}
		if (ghi)
			throw new IllegalArgumentException("Chỉ tài khoản độc giả đang hoạt động mới có thể tương tác.");
		return 0;
	}

	public Bang lay(String book, int user) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			int me = docGia(c, user, false), count = 0;
			double avg = 0;
			try (PreparedStatement p = c
					.prepareStatement("SELECT COUNT(*),COALESCE(AVG(so_sao),0) FROM danh_gia WHERE ma_tai_lieu=?")) {
				p.setString(1, book);
				try (ResultSet r = p.executeQuery()) {
					r.next();
					count = r.getInt(1);
					avg = r.getDouble(2);
				}
			}
			List<DanhGia> comments = new ArrayList<>();
			DanhGia mine = null;
			String select = """
					SELECT d.*,n.ho_ten,
					(SELECT COUNT(*) FROM cam_xuc_danh_gia x WHERE x.ma_danh_gia=d.ma_danh_gia AND x.loai_cam_xuc=1) AS likes,
					(SELECT COUNT(*) FROM cam_xuc_danh_gia x WHERE x.ma_danh_gia=d.ma_danh_gia AND x.loai_cam_xuc=-1) AS dislikes,
					COALESCE((SELECT x.loai_cam_xuc FROM cam_xuc_danh_gia x WHERE x.ma_danh_gia=d.ma_danh_gia AND x.ma_doc_gia=?),0) AS mine
					FROM danh_gia d JOIN doc_gia g ON g.ma_doc_gia=d.ma_doc_gia JOIN nguoi_dung n ON n.ma_nguoi_dung=g.ma_nguoi_dung
					WHERE d.ma_tai_lieu=?
					""";
			try (PreparedStatement p = c
					.prepareStatement(select + " ORDER BY d.ngay_danh_gia DESC,d.ma_danh_gia DESC LIMIT 100")) {
				p.setInt(1, me);
				p.setString(2, book);
				try (ResultSet r = p.executeQuery()) {
					while (r.next()) {
						DanhGia d = map(r);
						comments.add(d);
						if (d.maDocGia() == me)
							mine = d;
					}
				}
			}
			if (me > 0 && mine == null)
				try (PreparedStatement p = c.prepareStatement(select + " AND d.ma_doc_gia=?")) {
					p.setInt(1, me);
					p.setString(2, book);
					p.setInt(3, me);
					try (ResultSet r = p.executeQuery()) {
						if (r.next())
							mine = map(r);
					}
				}
			List<TraLoi> replies = new ArrayList<>();
			if (!comments.isEmpty()) {
				String ids = String.join(",", Collections.nCopies(comments.size(), "?"));
				String sql = """
						SELECT t.*,n.ho_ten,COALESCE(n2.ho_ten,n0.ho_ten) AS ten_dich,
						(SELECT COUNT(*) FROM cam_xuc_tra_loi x WHERE x.ma_tra_loi=t.ma_tra_loi AND x.loai_cam_xuc=1) AS likes,
						(SELECT COUNT(*) FROM cam_xuc_tra_loi x WHERE x.ma_tra_loi=t.ma_tra_loi AND x.loai_cam_xuc=-1) AS dislikes,
						COALESCE((SELECT x.loai_cam_xuc FROM cam_xuc_tra_loi x WHERE x.ma_tra_loi=t.ma_tra_loi AND x.ma_doc_gia=?),0) AS mine
						FROM tra_loi_danh_gia t JOIN doc_gia g ON g.ma_doc_gia=t.ma_doc_gia JOIN nguoi_dung n ON n.ma_nguoi_dung=g.ma_nguoi_dung
						JOIN danh_gia d ON d.ma_danh_gia=t.ma_danh_gia JOIN doc_gia g0 ON g0.ma_doc_gia=d.ma_doc_gia JOIN nguoi_dung n0 ON n0.ma_nguoi_dung=g0.ma_nguoi_dung
						LEFT JOIN tra_loi_danh_gia t2 ON t2.ma_tra_loi=t.tra_loi_cho
						LEFT JOIN doc_gia g2 ON g2.ma_doc_gia=t2.ma_doc_gia LEFT JOIN nguoi_dung n2 ON n2.ma_nguoi_dung=g2.ma_nguoi_dung
						WHERE t.ma_danh_gia IN (
						"""
						+ ids + ") ORDER BY t.ngay_tra_loi,t.ma_tra_loi";
				try (PreparedStatement p = c.prepareStatement(sql)) {
					p.setInt(1, me);
					for (int i = 0; i < comments.size(); i++)
						p.setInt(i + 2, comments.get(i).ma());
					try (ResultSet r = p.executeQuery()) {
						while (r.next())
							replies.add(new TraLoi(r.getInt("ma_tra_loi"), r.getInt("ma_danh_gia"),
									r.getInt("ma_doc_gia"), r.getString("ho_ten"), r.getString("ten_dich"),
									r.getString("noi_dung"), r.getString("ngay_tra_loi"), r.getInt("likes"),
									r.getInt("dislikes"), r.getInt("mine")));
					}
				}
			}
			return new Bang(me, count, avg, mine, comments, replies);
		}
	}

	private DanhGia map(ResultSet r) throws SQLException {
		return new DanhGia(r.getInt("ma_danh_gia"), r.getInt("ma_doc_gia"), r.getString("ho_ten"), r.getInt("so_sao"),
				r.getString("binh_luan"), r.getString("ngay_danh_gia"), r.getInt("likes"), r.getInt("dislikes"),
				r.getInt("mine"));
	}

	private interface Viec {
		void run(Connection c, int reader) throws SQLException;
	}

	private void ghi(int user, Viec job) throws SQLException {
		try (Connection c = DatabaseConnection.getConnection()) {
			c.setAutoCommit(false);
			try {
				int reader = docGia(c, user, true);
				job.run(c, reader);
				c.commit();
			} catch (SQLException | RuntimeException e) {
				c.rollback();
				throw e;
			}
		}
	}

	public void luuDanhGia(String book, int user, int stars, String text) throws SQLException {
		if (stars < 1 || stars > 5)
			throw new IllegalArgumentException("Anh hãy chọn từ 1 đến 5 sao.");
		String chu = kiemTra(text, 2000);
		ghi(user, (c, reader) -> {
			try (PreparedStatement p = c.prepareStatement("SELECT ma_tai_lieu FROM tai_lieu WHERE ma_tai_lieu=?")) {
				p.setString(1, book);
				try (ResultSet r = p.executeQuery()) {
					if (!r.next())
						throw new IllegalArgumentException("Cuốn sách không còn tồn tại.");
				}
			}
			try (PreparedStatement p = c.prepareStatement(
					"INSERT INTO danh_gia(ma_doc_gia,ma_tai_lieu,so_sao,binh_luan) VALUES (?,?,?,?) ON DUPLICATE KEY UPDATE so_sao=VALUES(so_sao),binh_luan=VALUES(binh_luan),ngay_danh_gia=CURRENT_TIMESTAMP")) {
				p.setInt(1, reader);
				p.setString(2, book);
				p.setInt(3, stars);
				p.setString(4, chu);
				p.executeUpdate();
			}
		});
	}

	private void checkRoot(Connection c, String book, int root) throws SQLException {
		try (PreparedStatement p = c.prepareStatement(
				"SELECT ma_danh_gia FROM danh_gia WHERE ma_danh_gia=? AND ma_tai_lieu=? FOR UPDATE")) {
			p.setInt(1, root);
			p.setString(2, book);
			try (ResultSet r = p.executeQuery()) {
				if (!r.next())
					throw new IllegalArgumentException("Bình luận không thuộc cuốn sách này hoặc đã bị xóa.");
			}
		}
	}

	public void traLoi(String book, int user, int root, Integer target, String text) throws SQLException {
		String chu = kiemTra(text, 1000);
		ghi(user, (c, reader) -> {
			checkRoot(c, book, root);
			if (target != null)
				try (PreparedStatement p = c.prepareStatement(
						"SELECT ma_tra_loi FROM tra_loi_danh_gia WHERE ma_tra_loi=? AND ma_danh_gia=? FOR UPDATE")) {
					p.setInt(1, target);
					p.setInt(2, root);
					try (ResultSet r = p.executeQuery()) {
						if (!r.next())
							throw new IllegalArgumentException("Câu trả lời không thuộc bình luận này.");
					}
				}
			try (PreparedStatement p = c.prepareStatement(
					"INSERT INTO tra_loi_danh_gia(ma_danh_gia,ma_doc_gia,tra_loi_cho,noi_dung) VALUES (?,?,?,?)")) {
				p.setInt(1, root);
				p.setInt(2, reader);
				if (target == null)
					p.setNull(3, Types.INTEGER);
				else
					p.setInt(3, target);
				p.setString(4, chu);
				p.executeUpdate();
			}
		});
	}

	public void camXuc(String book, int user, int root, Integer reply, int value) throws SQLException {
		if (value != 1 && value != -1)
			throw new IllegalArgumentException("Cảm xúc không hợp lệ.");
		ghi(user, (c, reader) -> {
			checkRoot(c, book, root);
			String table = reply == null ? "cam_xuc_danh_gia" : "cam_xuc_tra_loi",
					key = reply == null ? "ma_danh_gia" : "ma_tra_loi";
			int id = reply == null ? root : reply;
			if (reply != null)
				try (PreparedStatement p = c.prepareStatement(
						"SELECT ma_tra_loi FROM tra_loi_danh_gia WHERE ma_tra_loi=? AND ma_danh_gia=? FOR UPDATE")) {
					p.setInt(1, reply);
					p.setInt(2, root);
					try (ResultSet r = p.executeQuery()) {
						if (!r.next())
							throw new IllegalArgumentException("Không tìm thấy câu trả lời.");
					}
				}
			int old = 0;
			try (PreparedStatement p = c
					.prepareStatement("SELECT loai_cam_xuc FROM " + table + " WHERE " + key + "=? AND ma_doc_gia=?")) {
				p.setInt(1, id);
				p.setInt(2, reader);
				try (ResultSet r = p.executeQuery()) {
					if (r.next())
						old = r.getInt(1);
				}
			}
			if (old == value) {
				try (PreparedStatement p = c
						.prepareStatement("DELETE FROM " + table + " WHERE " + key + "=? AND ma_doc_gia=?")) {
					p.setInt(1, id);
					p.setInt(2, reader);
					p.executeUpdate();
				}
			} else
				try (PreparedStatement p = c.prepareStatement("INSERT INTO " + table + "(" + key
						+ ",ma_doc_gia,loai_cam_xuc) VALUES (?,?,?) ON DUPLICATE KEY UPDATE loai_cam_xuc=VALUES(loai_cam_xuc)")) {
					p.setInt(1, id);
					p.setInt(2, reader);
					p.setInt(3, value);
					p.executeUpdate();
				}
		});
	}

	public static String kiemTra(String text, int max) {
		String s = text == null ? "" : text.trim();
		if (s.isEmpty())
			throw new IllegalArgumentException("Hãy nhập nội dung trước khi gửi.");
		if (s.length() > max)
			throw new IllegalArgumentException("Nội dung tối đa " + max + " ký tự.");
		return s;
	}
}
