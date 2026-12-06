package view;

import dao.DanhGiaDAO;
import dao.DanhGiaDAO.*;
import java.awt.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

public class BinhLuanPanel extends JPanel {
	private final String book;
	private final int user;
	private final java.util.function.Consumer<Bang> khiTai;
	private final ChonSaoPanel stars = new ChonSaoPanel();
	private final JTextArea noiDung = new JTextArea(3, 30);
	private final JButton gui = new JButton("Gửi đánh giá"), lamMoi = new JButton("Làm mới bình luận");
	private final JLabel status = new JLabel("Đang tải bình luận...");
	private final JPanel list = new JPanel(new GridBagLayout());
	private boolean duocGhi, busy, khoiTao;
	private int lanTai;

	public BinhLuanPanel(String book, int user, java.util.function.Consumer<Bang> khiTai) {
		super(new GridBagLayout());
		this.book = book;
		this.user = user;
		this.khiTai = khiTai;
		setBackground(Color.WHITE);
		setBorder(new EmptyBorder(22, 24, 24, 24));
		put(this, chu("ĐÁNH GIÁ & BÌNH LUẬN", 22, true), 0, 0);
		put(this, stars, 1, 0);
		noiDung.setLineWrap(true);
		noiDung.setWrapStyleWord(true);
		noiDung.setFont(new Font("SansSerif", Font.PLAIN, 15));
		noiDung.setBorder(new EmptyBorder(10, 10, 10, 10));
		noiDung.setToolTipText("Chia sẻ cảm nhận của bạn · tối đa 2.000 ký tự");
		JScrollPane editor = new JScrollPane(noiDung);
		editor.setPreferredSize(new Dimension(400, 100));
		put(this, editor, 2, 0);
		JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
		controls.setOpaque(false);
		controls.add(gui);
		controls.add(lamMoi);
		controls.add(status);
		put(this, controls, 3, 0);
		list.setOpaque(false);
		put(this, list, 4, 0);
		gui.setEnabled(false);
		gui.addActionListener(e -> {
			if (!duocGhi)
				return;
			int n = stars.laySao();
			String text;
			try {
				if (n < 1)
					throw new IllegalArgumentException("Hãy chọn từ 1 đến 5 sao.");
				text = DanhGiaDAO.kiemTra(noiDung.getText(), 2000);
			} catch (IllegalArgumentException ex) {
				bao(ex);
				return;
			}
			thucHien(() -> new DanhGiaDAO().luuDanhGia(book, user, n, text), () -> {
				status.setText("Đã lưu cảm nhận của bạn.");
				gui.setText("Cập nhật đánh giá");
			});
		});
		lamMoi.addActionListener(e -> {
			if (!busy)
				tai();
		});
		tai();
	}

	private void tai() {
		int request = ++lanTai;
		status.setText("Đang tải bình luận...");
		new SwingWorker<Bang, Void>() {
			protected Bang doInBackground() throws Exception {
				return new DanhGiaDAO().lay(book, user);
			}

			protected void done() {
				if (request != lanTai)
					return;
				try {
					Bang b = get();
					duocGhi = b.maDocGia() > 0;
					gui.setEnabled(duocGhi && !busy);
					noiDung.setEditable(duocGhi);
					stars.setVisible(duocGhi);
					if (!khoiTao) {
						if (b.cuaToi() != null) {
							stars.datSao(b.cuaToi().sao());
							noiDung.setText(b.cuaToi().chu());
							gui.setText("Cập nhật đánh giá");
						}
						khoiTao = true;
					}
					status.setText(duocGhi ? "Mỗi độc giả có một đánh giá cho mỗi sách."
							: "Đăng nhập tài khoản độc giả để viết và tương tác.");
					hien(b);
					khiTai.accept(b);
				} catch (Exception e) {
					status.setText("Chưa tải được. Kiểm tra kết nối và import SQL bản 04.");
				}
			}
		}.execute();
	}

	private void hien(Bang b) {
		list.removeAll();
		int row = 0;
		put(list, new SaoDanhGiaPanel(b.sao(), b.soDanhGia() + " đánh giá"), row++, 0);
		if (b.danhGia().size() < b.soDanhGia())
			put(list, chu("Hiển thị 100 đánh giá mới nhất", 13, false), row++, 0);
		for (DanhGia d : b.danhGia()) {
			JPanel group = new JPanel(new GridBagLayout());
			group.setOpaque(false);
			JPanel root = the(d.ten() + (d.maDocGia() == b.maDocGia() ? " · Bạn" : ""), d.ngay(), d.chu());
			put(root, new SaoDanhGiaPanel(d.sao(), "/ 5 sao"), 1, 0);
			put(group, root, 0, 0);
			JPanel rootActions = hanhDong(d.ma(), null, d.ten(), d.like(), d.dislike(), d.camXuc(), group, 1);
			put(group, rootActions, 1, 0);
			int rr = 2;
			for (TraLoi t : b.traLoi())
				if (t.maDanhGia() == d.ma()) {
					JPanel reply = the(t.ten() + (t.maDocGia() == b.maDocGia() ? " · Bạn" : ""), t.ngay(), t.chu());
					put(reply, chu("@" + t.tenDuocTraLoi(), 13, true), 1, 0);
					put(reply, hanhDong(d.ma(), t.ma(), t.ten(), t.like(), t.dislike(), t.camXuc(), reply, 3), 3, 0);
					put(group, reply, rr++, 42);
				}
			put(list, group, row++, 0);
		}
		if (b.danhGia().isEmpty())
			put(list, chu("Chưa có cảm nhận nào. Bạn có thể mở đầu câu chuyện nhé!", 15, false), row, 0);
		list.revalidate();
		list.repaint();
	}

	private JPanel the(String ten, String ngay, String text) {
		JPanel card = new JPanel(new GridBagLayout());
		card.setBackground(new Color(247, 249, 246));
		card.setBorder(new EmptyBorder(14, 16, 8, 16));
		put(card, chu(ten + "  ·  " + ngay, 14, true), 0, 0);
		put(card, chu(text, 15, false), 2, 0);
		return card;
	}

	private JPanel hanhDong(int root, Integer reply, String ten, int likes, int dislikes, int selected, JPanel holder,
			int after) {
		JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		actions.setOpaque(false);
		JButton like = nut("Thích · " + likes, selected == 1),
				dislike = nut("Không thích · " + dislikes, selected == -1), answer = nut("Trả lời", false);
		like.setIcon(new CamXucIcon(false));
		dislike.setIcon(new CamXucIcon(true));
		for (JButton b : new JButton[] { like, dislike, answer }) {
			b.setEnabled(duocGhi);
			actions.add(b);
		}
		like.addActionListener(e -> thucHien(() -> new DanhGiaDAO().camXuc(book, user, root, reply, 1), () -> {
		}));
		dislike.addActionListener(e -> thucHien(() -> new DanhGiaDAO().camXuc(book, user, root, reply, -1), () -> {
		}));
		JPanel form = new JPanel(new BorderLayout(8, 8));
		form.setOpaque(false);
		form.setVisible(false);
		JLabel mention = new JLabel("Đang trả lời @" + ten);
		mention.setForeground(new Color(29, 101, 78));
		form.add(mention, BorderLayout.NORTH);
		JTextArea text = new JTextArea(2, 25);
		text.setLineWrap(true);
		text.setWrapStyleWord(true);
		text.setFont(new Font("SansSerif", Font.PLAIN, 14));
		form.add(new JScrollPane(text));
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		buttons.setOpaque(false);
		JButton send = new JButton("Gửi trả lời"), cancel = new JButton("Hủy");
		buttons.add(cancel);
		buttons.add(send);
		form.add(buttons, BorderLayout.SOUTH);
		// root actions nam trong khung rieng de editor khong de len cac cau tra loi
		JPanel wrap = new JPanel(new BorderLayout(0, 10));
		wrap.setOpaque(false);
		wrap.add(actions, BorderLayout.NORTH);
		wrap.add(form);
		actions.putClientProperty("wrapper", wrap);
		answer.addActionListener(e -> {
			form.setVisible(!form.isVisible());
			holder.revalidate();
			revalidate();
			if (form.isVisible())
				text.requestFocusInWindow();
		});
		cancel.addActionListener(e -> {
			form.setVisible(false);
			holder.revalidate();
			revalidate();
		});
		send.addActionListener(e -> {
			String content;
			try {
				content = DanhGiaDAO.kiemTra(text.getText(), 1000);
			} catch (IllegalArgumentException ex) {
				bao(ex);
				return;
			}
			thucHien(() -> new DanhGiaDAO().traLoi(book, user, root, reply, content), () -> text.setText(""));
		});
		return wrap;
	}

	private JButton nut(String text, boolean chosen) {
		JButton b = new JButton(text);
		b.setFocusPainted(false);
		b.setBackground(chosen ? new Color(207, 233, 217) : Color.WHITE);
		b.setForeground(new Color(31, 83, 62));
		b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		return b;
	}

	private interface TacVu {
		void run() throws Exception;
	}

	private void thucHien(TacVu job, Runnable done) {
		if (busy)
			return;
		busy = true;
		gui.setEnabled(false);
		lamMoi.setEnabled(false);
		status.setText("Đang lưu...");
		new SwingWorker<Void, Void>() {
			protected Void doInBackground() throws Exception {
				job.run();
				return null;
			}

			protected void done() {
				busy = false;
				gui.setEnabled(duocGhi);
				lamMoi.setEnabled(true);
				try {
					get();
					done.run();
					tai();
				} catch (Exception e) {
					status.setText("Chưa lưu được, nội dung đã nhập vẫn được giữ.");
					bao(e);
				}
			}
		}.execute();
	}

	private void bao(Throwable error) {
		while (error.getCause() != null)
			error = error.getCause();
		JOptionPane.showMessageDialog(this,
				error instanceof IllegalArgumentException ? error.getMessage()
						: "Không lưu được. Kiểm tra MySQL và việc import du_lieu_mau_04.sql.",
				"Thông báo", JOptionPane.INFORMATION_MESSAGE);
	}

	private static void put(JPanel p, Component item, int y, int indent) {
		GridBagConstraints c = new GridBagConstraints();
		c.gridy = y;
		c.gridx = 0;
		c.weightx = 1;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.anchor = GridBagConstraints.NORTHWEST;
		c.insets = new Insets(0, indent, 12, 0);
		p.add(item, c);
	}

	private static JTextArea chu(String text, int size, boolean bold) {
		JTextArea a = new JTextArea(text == null ? "" : text) {
			public Dimension getPreferredSize() {
				int w = getWidth() > 0 ? getWidth() : 500;
				javax.swing.text.View v = getUI().getRootView(this);
				v.setSize(Math.max(1, w), Float.MAX_VALUE);
				return new Dimension(w, (int) Math.ceil(v.getPreferredSpan(javax.swing.text.View.Y_AXIS)) + 4);
			}
		};
		a.setEditable(false);
		a.setOpaque(false);
		a.setLineWrap(true);
		a.setWrapStyleWord(true);
		a.setFont(new Font("SansSerif", bold ? Font.BOLD : Font.PLAIN, size));
		a.setMinimumSize(new Dimension(0, 24));
		return a;
	}

	private static class CamXucIcon implements Icon {
		private final boolean down;

		CamXucIcon(boolean down) {
			this.down = down;
		}

		public int getIconWidth() {
			return 18;
		}

		public int getIconHeight() {
			return 18;
		}

		public void paintIcon(Component c, Graphics gg, int x, int y) {
			Graphics2D g = (Graphics2D) gg.create();
			g.translate(x, y);
			if (down) {
				g.translate(18, 18);
				g.rotate(Math.PI);
			}
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setColor(c.isEnabled() ? new Color(47, 105, 78) : Color.GRAY);
			g.setStroke(new BasicStroke(1.5f));
			g.drawRect(1, 8, 3, 8);
			g.drawPolygon(new int[] { 5, 8, 9, 11, 11, 16, 15, 13, 5 }, new int[] { 8, 4, 1, 2, 7, 7, 14, 16, 16 }, 9);
			g.dispose();
		}
	}
}
