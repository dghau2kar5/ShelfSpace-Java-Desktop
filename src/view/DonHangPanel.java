package view;

import dao.DatDonDAO;
import dao.DatDonDAO.Don;
import java.awt.*;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.*;

public class DonHangPanel extends JPanel {
	private JScrollPane scroll;
	private int lanCuon;
	private final int user;
	private List<Don> all = List.of();
	private final JLabel status = new JLabel("Đang tải...");
	private boolean busy;
	private final String[] names = { "Tất cả", "Chờ thanh toán", "Vận chuyển", "Chờ giao hàng", "Hoàn thành", "Đã hủy",
			"Trả hàng/Hoàn tiền" };
	private final JTabbedPane tabs = new JTabbedPane(JTabbedPane.TOP, JTabbedPane.SCROLL_TAB_LAYOUT);
	private final JTextField search = new JTextField();
	private final JPanel rows = new JPanel(new GridBagLayout());

	public DonHangPanel(int user) {
		super(new BorderLayout(0, 14));
		this.user = user;
		setBackground(new Color(248, 246, 240));
		setBorder(new EmptyBorder(12, 24, 20, 24));
		JPanel header = new JPanel(new BorderLayout(0, 12));
		header.setOpaque(false);
		JLabel title = new JLabel("Đơn hàng của tôi");
		title.setFont(new Font("SansSerif", Font.BOLD, 25));
		header.add(title, BorderLayout.NORTH);
		tabs.setFont(new Font("SansSerif", Font.PLAIN, 14));
		tabs.setBackground(Color.WHITE);
		tabs.setUI(new javax.swing.plaf.basic.BasicTabbedPaneUI() {
			protected Insets getContentBorderInsets(int placement) {
				return new Insets(0, 0, 0, 0);
			}

			protected Insets getTabInsets(int placement, int index) {
				return new Insets(10, 14, 10, 14);
			}

			protected void paintContentBorder(Graphics g, int placement, int selected) {
			}

			protected void paintTabBackground(Graphics g, int placement, int index, int x, int y, int w, int h,
					boolean selected) {
				g.setColor(Color.WHITE);
				g.fillRect(x, y, w, h);
			}

			protected void paintTabBorder(Graphics g, int placement, int index, int x, int y, int w, int h,
					boolean selected) {
				if (selected) {
					g.setColor(new Color(220, 94, 50));
					g.fillRect(x, y + h - 3, w, 3);
				}
			}
		});
		for (String name : names) {
			JPanel empty = new JPanel();
			empty.setBackground(Color.WHITE);
			tabs.addTab(name, empty);
		}
		tabs.setPreferredSize(new Dimension(800, 53));
		header.add(tabs);
		JPanel line = new JPanel(new BorderLayout(10, 0));
		line.setOpaque(false);
		search.setToolTipText("Tìm theo mã đơn hoặc tên sách");
		search.putClientProperty("JTextField.placeholderText", "Tìm theo mã đơn hoặc tên sách");
		line.add(new JLabel("Tìm đơn / sách:"), BorderLayout.WEST);
		line.add(search);
		JButton refresh = new JButton("Làm mới");
		refresh.addActionListener(e -> lamMoi());
		line.add(refresh, BorderLayout.EAST);
		header.add(line, BorderLayout.SOUTH);
		add(header, BorderLayout.NORTH);
		rows.setOpaque(false);
		scroll = new JScrollPane(new Khung(rows));
		scroll.setBorder(null);
		scroll.getVerticalScrollBar().setUnitIncrement(26);
		scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		add(scroll);
		add(status, BorderLayout.SOUTH);
		tabs.addChangeListener(e -> hien());
		search.getDocument().addDocumentListener(new DocumentListener() {
			public void insertUpdate(DocumentEvent e) {
				hien();
			}

			public void removeUpdate(DocumentEvent e) {
				hien();
			}

			public void changedUpdate(DocumentEvent e) {
				hien();
			}
		});
		lamMoi();
	}

	public static int nhom(Don d) {
		if (d.hoanTra())
			return 6;
		if ("DA_HUY".equals(d.trangThai()))
			return 5;
		if ("DA_NHAN".equals(d.trangThai()))
			return 4;
		if (Set.of("DANG_VAN_CHUYEN", "DA_GIAO").contains(d.trangThai()))
			return 3;
		if ("CHUYEN_KHOAN".equals(d.phuongThuc()) && Set.of("CHUA_THANH_TOAN", "CHO_KIEM_TRA").contains(d.thanhToan()))
			return 1;
		return 2;
	}

	private static String key(String s) {
		return Normalizer.normalize(Objects.toString(s, ""), Normalizer.Form.NFD).replaceAll("\\p{M}", "")
				.replace('đ', 'd').toLowerCase(Locale.ROOT).trim();
	}

	public void lamMoi() {
		if (busy)
			return;
		busy = true;
		status.setText("Đang tải...");
		new SwingWorker<List<Don>, Void>() {
			protected List<Don> doInBackground() throws Exception {
				return new DatDonDAO().layDon(user);
			}

			protected void done() {
				busy = false;
				try {
					all = get();
					int[] count = new int[7];
					count[0] = all.size();
					for (Don d : all)
						count[nhom(d)]++;
					for (int i = 0; i < 7; i++)
						tabs.setTitleAt(i, names[i] + " (" + count[i] + ")");
					hien();
				} catch (Exception e) {
					bao(e);
				}
			}
		}.execute();
	}

	private void hien() {
		rows.removeAll();
		int row = 0, index = tabs.getSelectedIndex();
		String term = key(search.getText());
		for (Don d : all)
			if ((index == 0 || nhom(d) == index) && key(d.ma() + " " + d.sach()).contains(term)) {
				JPanel card = new JPanel(new GridBagLayout());
				card.setBackground(Color.WHITE);
				card.setBorder(BorderFactory.createCompoundBorder(
						BorderFactory.createLineBorder(new Color(223, 229, 219)), new EmptyBorder(18, 20, 18, 20)));
				put(card, text("THƯ VIỆN · Thanh Hóa\nĐơn " + d.ma() + " · " + d.ngay(), 14, true), 0);
				JLabel state = new JLabel(ten(d.trangThai()) + " • " + ten(d.thanhToan()));
				state.setForeground(new Color(180, 83, 44));
				put(card, state, 1);
				put(card, text(Objects.toString(d.sach(), "Chưa có dòng sách").replace(" | ", "\n"), 16, true), 2);
				put(card,
						text("Người nhận: " + d.ten() + "\n" + d.diaChi() + "\nDự kiến: "
								+ Objects.toString(d.duKien(), "Chưa có")
								+ (d.lyDo() == null ? "" : "\nLý do hủy: " + d.lyDo()), 13, false),
						3);
				JLabel total = new JLabel("Thành tiền: "
						+ NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(d.tong()) + " đ",
						SwingConstants.RIGHT);
				total.setFont(new Font("SansSerif", Font.BOLD, 18));
				total.setForeground(new Color(29, 85, 61));
				put(card, total, 4);
				JPanel actions = new JPanel(new GridLayout(0, 2, 8, 8));
				actions.setOpaque(false);
				JButton detail = new JButton("Xem chi tiết"), bank = new JButton("Báo chuyển khoản"),
						cancel = new JButton("Hủy đơn");
				actions.add(detail);
				actions.add(bank);
				actions.add(cancel);
				JButton received = new JButton("Đã nhận sách");
				received.setEnabled("DA_GIAO".equals(d.trangThai()) && "DA_THANH_TOAN".equals(d.thanhToan()));
				received.addActionListener(e -> {
					if (busy)
						return;
					if (JOptionPane.showConfirmDialog(this, "Bạn đã nhận đầy đủ sách của đơn này?",
							"Xác nhận nhận hàng", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION)
						viec(() -> {
							new dao.XuLyDonDAO().nhanHang(user, d.ma());
							return "Đã xác nhận nhận sách. Cảm ơn bạn!";
						}, false);
				});
				actions.add(received);
				JButton returns = new JButton("Yêu cầu / Xem hoàn trả");
				returns.setEnabled("DA_NHAN".equals(d.trangThai()) || d.hoanTra());
				returns.addActionListener(e -> {
					if (!busy)
						new HoanTraDialog(SwingUtilities.getWindowAncestor(this), user, d.ma(), () -> lamMoi())
								.setVisible(true);
				});
				actions.add(returns);
				put(card, actions, 5);
				bank.setEnabled("CHUYEN_KHOAN".equals(d.phuongThuc()) && "CHUA_THANH_TOAN".equals(d.thanhToan())
						&& "CHO_XAC_NHAN".equals(d.trangThai()));
				cancel.setEnabled("CHO_XAC_NHAN".equals(d.trangThai()) && "CHUA_THANH_TOAN".equals(d.thanhToan()));
				detail.addActionListener(e -> viec(() -> new DatDonDAO().chiTiet(user, d.ma()), true));
				bank.addActionListener(e -> {
					if (busy)
						return;
					String ref = JOptionPane.showInputDialog(this, "Mã giao dịch đã chuyển (chờ nhân viên kiểm tra):");
					if (ref != null)
						viec(() -> {
							new DatDonDAO().baoChuyenKhoan(user, d.ma(), ref);
							return "Đã gửi, chờ nhân viên xác minh.";
						}, false);
				});
				cancel.addActionListener(e -> {
					if (busy)
						return;
					String[] opts = { "Đổi nhu cầu mua", "Đặt nhầm sách/số lượng", "Muốn thay đổi địa chỉ",
							"Lý do khác" };
					String pick = (String) JOptionPane.showInputDialog(this, "Lý do hủy:", "Hủy đơn",
							JOptionPane.QUESTION_MESSAGE, null, opts, opts[0]);
					if (pick == null)
						return;
					String why = pick.equals("Lý do khác") ? JOptionPane.showInputDialog(this, "Nhập lý do:") : pick;
					if (why != null)
						viec(() -> {
							new DatDonDAO().huy(user, d.ma(), why);
							return "Đã hủy và trả lại lượng giữ chỗ.";
						}, false);
				});
				GridBagConstraints c = new GridBagConstraints();
				c.gridx = 0;
				c.gridy = row++;
				c.weightx = 1;
				c.fill = GridBagConstraints.HORIZONTAL;
				c.insets = new Insets(0, 0, 16, 0);
				rows.add(card, c);
			}
		if (row == 0)
			rows.add(new JLabel("Chưa có đơn phù hợp trong mục này."));
		status.setText(row + " đơn phù hợp · Tìm theo mã đơn hoặc tên sách");
		rows.revalidate();
		rows.repaint();
		int token = ++lanCuon;
		SwingUtilities.invokeLater(() -> {
			if (token == lanCuon) {
				scroll.getViewport().setViewPosition(new Point(0, 0));
				scroll.getVerticalScrollBar().setValue(0);
			}
		});
	}

	private String ten(String code) {
		return switch (code) {
		case "CHO_XAC_NHAN" -> "Chờ xác nhận";
		case "DA_XAC_NHAN" -> "Đã xác nhận";
		case "DANG_VAN_CHUYEN" -> "Đang vận chuyển";
		case "DA_GIAO" -> "Đã giao, chờ nhận";
		case "DA_NHAN" -> "Hoàn thành";
		case "DA_HUY" -> "Đã hủy";
		case "CHUA_THANH_TOAN" -> "Chưa thanh toán";
		case "CHO_KIEM_TRA" -> "Đang xác minh";
		case "DA_THANH_TOAN" -> "Đã thanh toán";
		default -> code;
		};
	}

	private interface Viec {
		String run() throws Exception;
	}

	private void viec(Viec action, boolean detail) {
		if (busy)
			return;
		busy = true;
		new SwingWorker<String, Void>() {
			protected String doInBackground() throws Exception {
				return action.run();
			}

			protected void done() {
				busy = false;
				try {
					String message = get();
					if (detail) {
						JTextArea a = new JTextArea(message, 22, 65);
						a.setEditable(false);
						a.setFocusable(false);
						a.setLineWrap(true);
						a.setWrapStyleWord(true);
						a.setCaretPosition(0);
						JOptionPane.showMessageDialog(DonHangPanel.this, new JScrollPane(a), "Chi tiết đơn",
								JOptionPane.INFORMATION_MESSAGE);
					} else {
						JOptionPane.showMessageDialog(DonHangPanel.this, message);
						lamMoi();
					}
				} catch (Exception e) {
					bao(e);
				}
			}
		}.execute();
	}

	private void bao(Throwable e) {
		while (e.getCause() != null)
			e = e.getCause();
		status.setText("Chưa thực hiện được.");
		JOptionPane.showMessageDialog(this,
				e instanceof IllegalArgumentException ? e.getMessage() : "Kiểm tra CSDL rồi thử lại.");
	}

	private static void put(JPanel p, Component item, int row) {
		GridBagConstraints c = new GridBagConstraints();
		c.gridy = row;
		c.gridx = 0;
		c.weightx = 1;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.insets = new Insets(0, 0, 10, 0);
		p.add(item, c);
	}

	private static JTextArea text(String s, int size, boolean bold) {
		JTextArea a = new JTextArea(s) {
			public Dimension getPreferredSize() {
				int w = getWidth() > 0 ? getWidth() : 600;
				javax.swing.text.View v = getUI().getRootView(this);
				v.setSize(Math.max(1, w), Float.MAX_VALUE);
				return new Dimension(w, (int) Math.ceil(v.getPreferredSpan(javax.swing.text.View.Y_AXIS)) + 4);
			}
		};
		a.setOpaque(false);
		a.setEditable(false);
		a.setFocusable(false);
		a.setLineWrap(true);
		a.setWrapStyleWord(true);
		a.setFont(new Font("SansSerif", bold ? Font.BOLD : Font.PLAIN, size));
		a.setMinimumSize(new Dimension(0, 24));
		return a;
	}

	private static class Khung extends JPanel implements Scrollable {
		Khung(JPanel p) {
			super(new BorderLayout());
			setOpaque(false);
			add(p, BorderLayout.NORTH);
		}

		public Dimension getPreferredScrollableViewportSize() {
			return new Dimension(900, 650);
		}

		public int getScrollableUnitIncrement(Rectangle r, int o, int d) {
			return 26;
		}

		public int getScrollableBlockIncrement(Rectangle r, int o, int d) {
			return Math.max(26, r.height - 48);
		}

		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		public boolean getScrollableTracksViewportHeight() {
			return false;
		}
	}
}
