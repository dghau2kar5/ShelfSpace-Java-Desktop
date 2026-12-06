package view;

import dao.GioSachDAO;
import dao.GioSachDAO.Dong;
import dao.KhamPhaDAO;
import dao.DatDonDAO;
import java.awt.*;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

public class GioSachPanel extends JPanel {
	private final int user;
	private final boolean yeuThich;
	private final JPanel rows = new JPanel(new GridBagLayout());
	private final JLabel summary = new JLabel("Đang tải...");
	private boolean busy;
	private int request;
	private final JButton thanhToan = new JButton("Thanh toán sách đã chọn");
	private final JCheckBox tatCa = new JCheckBox("Chọn tất cả sách có thể đặt");
	private final Set<String> chon = new HashSet<>();
	private List<Dong> data = List.of();
	private final Map<String, JCheckBox> checks = new HashMap<>();
	private final Map<String, JSpinner> soLuong = new HashMap<>();

	public GioSachPanel(int user, boolean yeuThich) {
		super(new BorderLayout(0, 16));
		this.user = user;
		this.yeuThich = yeuThich;
		setBackground(new Color(248, 246, 240));
		setBorder(new EmptyBorder(18, 28, 24, 28));
		JPanel header = new JPanel(new BorderLayout());
		header.setOpaque(false);
		JLabel title = new JLabel(yeuThich ? "Những cuốn sách bạn yêu thích" : "Giỏ sách · Chọn cuốn bạn muốn mua");
		title.setFont(new Font("SansSerif", Font.BOLD, 23));
		header.add(title);
		JButton refresh = new JButton("Làm mới");
		refresh.addActionListener(e -> {
			if (!busy)
				lamMoi();
		});
		header.add(refresh, BorderLayout.EAST);
		add(header, BorderLayout.NORTH);
		rows.setOpaque(false);
		JScrollPane scroll = new JScrollPane(new Khung(rows));
		scroll.setBorder(null);
		scroll.getVerticalScrollBar().setUnitIncrement(24);
		scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		add(scroll);
		JPanel footer = new JPanel(new GridLayout(0, 1, 0, 10));
		footer.setOpaque(false);
		tatCa.setOpaque(false);
		if (!yeuThich) {
			footer.add(tatCa);
			tatCa.addActionListener(e -> {
				if (tatCa.isSelected())
					chon.addAll(checks.keySet());
				else
					chon.clear();
				for (var it : checks.entrySet())
					it.getValue().setSelected(chon.contains(it.getKey()));
				tong();
			});
		}
		footer.add(summary);
		if (!yeuThich) {
			thanhToan.setEnabled(false);
			thanhToan.setBackground(new Color(29, 85, 61));
			thanhToan.setForeground(Color.WHITE);
			footer.add(thanhToan);
			thanhToan.addActionListener(e -> {
				if (busy || chon.isEmpty())
					return;
				for (Dong d : data)
					if (chon.contains(d.ma())) {
						try {
							soLuong.get(d.ma()).commitEdit();
						} catch (java.text.ParseException ex) {
							JOptionPane.showMessageDialog(this, "Số lượng phải là số nguyên.");
							return;
						}
						if ((Integer) soLuong.get(d.ma()).getValue() != d.soLuong()) {
							JOptionPane.showMessageDialog(this, "Vui lòng bấm Cập nhật số lượng trước khi thanh toán.");
							return;
						}
					}
				new ThanhToanDialog(SwingUtilities.getWindowAncestor(this), user, DatDonDAO.Nguon.gio(Set.copyOf(chon)),
						() -> {
							chon.clear();
							lamMoi();
						}).setVisible(true);
			});
		}
		add(footer, BorderLayout.SOUTH);
		lamMoi();
	}

	public void lamMoi() {
		if (busy)
			return;
		int lan = ++request;
		thanhToan.setEnabled(false);
		tatCa.setEnabled(false);
		summary.setText("Đang tải...");
		new SwingWorker<List<Dong>, Void>() {
			protected List<Dong> doInBackground() throws Exception {
				return new GioSachDAO().lay(user, yeuThich);
			}

			protected void done() {
				if (lan != request)
					return;
				try {
					hien(get());
				} catch (Exception e) {
					summary.setText("Chưa tải được. Kiểm tra kết nối CSDL.");
				}
			}
		}.execute();
	}

	private String tien(BigDecimal n) {
		return NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(n) + " đ";
	}

	private static boolean hopLe(Dong d) {
		return d.soLuong() <= d.ton() && "DANG_BAN".equals(d.trangThai());
	}

	private void tong() {
		BigDecimal total = BigDecimal.ZERO;
		int qty = 0;
		for (Dong d : data)
			if (chon.contains(d.ma())) {
				total = total.add(d.gia().multiply(BigDecimal.valueOf(d.soLuong())));
				qty += d.soLuong();
			}
		summary.setText(yeuThich ? data.size() + " sách đã lưu"
				: "Đã chọn " + chon.size() + " sách · " + qty + " cuốn · Tạm tính " + tien(total)
						+ " (chưa gồm giao hàng)");
		tatCa.setSelected(!checks.isEmpty() && chon.containsAll(checks.keySet()));
		thanhToan.setEnabled(!busy && !yeuThich && !chon.isEmpty());
	}

	private void hien(List<Dong> list) {
		data = List.copyOf(list);
		rows.removeAll();
		checks.clear();
		soLuong.clear();
		Set<String> allowed = new HashSet<>();
		for (Dong d : list)
			if (hopLe(d))
				allowed.add(d.ma());
		chon.retainAll(allowed);
		int row = 0;
		for (Dong d : list) {
			JPanel card = new JPanel(new BorderLayout(12, 10));
			card.setBackground(Color.WHITE);
			card.setBorder(new EmptyBorder(18, 18, 18, 18));
			JTextArea text = new JTextArea(d.ten() + "\n" + d.tacGia() + "\n" + tien(d.gia()) + " • Còn " + d.ton()
					+ " cuốn" + (!"DANG_BAN".equals(d.trangThai()) ? " • Ngừng bán" : "")
					+ (!yeuThich && d.soLuong() > d.ton() ? " • Hãy giảm số lượng" : ""));
			text.setEditable(false);
			text.setLineWrap(true);
			text.setWrapStyleWord(true);
			text.setFont(new Font("SansSerif", Font.PLAIN, 16));
			text.setRows(4);
			card.add(text);
			if (!yeuThich) {
				JCheckBox check = new JCheckBox();
				check.setOpaque(false);
				check.setToolTipText("Chọn thanh toán: " + d.ten());
				check.setSelected(chon.contains(d.ma()));
				check.setEnabled(hopLe(d));
				if (hopLe(d))
					checks.put(d.ma(), check);
				check.addActionListener(e -> {
					if (check.isSelected())
						chon.add(d.ma());
					else
						chon.remove(d.ma());
					tong();
				});
				card.add(check, BorderLayout.WEST);
			}
			JPanel actions = new JPanel(new GridLayout(0, 2, 8, 8));
			actions.setOpaque(false);
			JButton detail = new JButton("Xem sách");
			detail.addActionListener(e -> moSach(d.ma()));
			actions.add(detail);
			if (yeuThich) {
				JButton add = new JButton("Thêm vào giỏ");
				add.setEnabled(d.ton() > 0 && "DANG_BAN".equals(d.trangThai()));
				add.addActionListener(
						e -> ghi(() -> new GioSachDAO().luuGio(user, d.ma(), 1, true), "Đã thêm vào giỏ."));
				actions.add(add);
			} else {
				JSpinner sl = new JSpinner(new SpinnerNumberModel(d.soLuong(), 1, Math.max(999, d.soLuong()), 1));
				soLuong.put(d.ma(), sl);
				actions.add(sl);
				JButton save = new JButton("Cập nhật số lượng");
				save.addActionListener(e -> {
					try {
						sl.commitEdit();
						int n = (Integer) sl.getValue();
						ghi(() -> new GioSachDAO().luuGio(user, d.ma(), n, false), "Đã cập nhật số lượng.");
					} catch (java.text.ParseException ex) {
						JOptionPane.showMessageDialog(this, "Số lượng phải là số nguyên.");
					}
				});
				actions.add(save);
			}
			JButton remove = new JButton(yeuThich ? "Bỏ yêu thích" : "Xóa khỏi giỏ");
			remove.addActionListener(
					e -> ghi(() -> new GioSachDAO().xoa(user, d.ma(), yeuThich), "Đã xóa khỏi danh sách."));
			actions.add(remove);
			card.add(actions, BorderLayout.SOUTH);
			GridBagConstraints c = new GridBagConstraints();
			c.gridx = 0;
			c.gridy = row++;
			c.weightx = 1;
			c.fill = GridBagConstraints.HORIZONTAL;
			c.insets = new Insets(0, 0, 14, 0);
			rows.add(card, c);
		}
		if (list.isEmpty())
			rows.add(new JLabel(yeuThich ? "Chưa có sách yêu thích. Hãy ghé Khám phá nhé!"
					: "Giỏ đang trống. Hãy chọn sách từ Khám phá."));
		tatCa.setEnabled(!checks.isEmpty());
		tong();
		rows.revalidate();
		rows.repaint();
	}

	private interface Viec {
		void run() throws Exception;
	}

	private void ghi(Viec job, String message) {
		if (busy)
			return;
		busy = true;
		thanhToan.setEnabled(false);
		new SwingWorker<Void, Void>() {
			protected Void doInBackground() throws Exception {
				job.run();
				return null;
			}

			protected void done() {
				busy = false;
				try {
					get();
					lamMoi();
					JOptionPane.showMessageDialog(GioSachPanel.this, message);
				} catch (Exception e) {
					tong();
					Throwable cause = e;
					while (cause.getCause() != null)
						cause = cause.getCause();
					JOptionPane.showMessageDialog(GioSachPanel.this,
							cause instanceof IllegalArgumentException ? cause.getMessage()
									: "Không lưu được. Kiểm tra CSDL.");
				}
			}
		}.execute();
	}

	private void moSach(String ma) {
		if (busy)
			return;
		busy = true;
		new SwingWorker<model.SachKhamPha, Void>() {
			protected model.SachKhamPha doInBackground() throws Exception {
				return new KhamPhaDAO().tim("", null, false, null, null, KhamPhaDAO.SapXep.TEN_AZ).stream()
						.filter(s -> s.maTaiLieu().equals(ma)).findFirst().orElse(null);
			}

			protected void done() {
				busy = false;
				try {
					var s = get();
					if (s == null) {
						JOptionPane.showMessageDialog(GioSachPanel.this, "Sách không còn hiển thị trong khám phá.");
						return;
					}
					new ChiTietSachDialog(SwingUtilities.getWindowAncestor(GioSachPanel.this), s, null, user,
							() -> lamMoi()).setVisible(true);
				} catch (Exception e) {
					JOptionPane.showMessageDialog(GioSachPanel.this, "Chưa mở được sách.");
				}
			}
		}.execute();
	}

	private static class Khung extends JPanel implements Scrollable {
		Khung(JPanel p) {
			super(new BorderLayout());
			setOpaque(false);
			add(p, BorderLayout.NORTH);
		}

		public Dimension getPreferredScrollableViewportSize() {
			return new Dimension(800, 600);
		}

		public int getScrollableUnitIncrement(Rectangle r, int o, int d) {
			return 24;
		}

		public int getScrollableBlockIncrement(Rectangle r, int o, int d) {
			return Math.max(24, r.height - 48);
		}

		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		public boolean getScrollableTracksViewportHeight() {
			return false;
		}
	}
}
