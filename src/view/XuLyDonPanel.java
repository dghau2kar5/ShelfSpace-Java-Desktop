package view;

import dao.XuLyDonDAO;
import dao.XuLyDonDAO.Don;
import java.awt.*;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.*;

public class XuLyDonPanel extends JPanel {
	private final int user;
	private boolean busy;
	private List<Don> all = List.of();
	private JScrollPane sc;
	private int lanCuon;
	private final JPanel rows = new JPanel();
	private final JLabel status = new JLabel("Đang tải...");
	private final JTextField search = new JTextField();
	private final String[] filters = { "Tất cả", "Chờ xác minh tiền", "Chờ xác nhận đơn", "Chuẩn bị hàng", "Đang giao",
			"Đã giao", "Hoàn thành", "Đã hủy" };
	private final JComboBox<String> filter = new JComboBox<>(filters);
	private static final String[] actions = { "DUYET_TIEN", "TU_CHOI_TIEN", "XAC_NHAN", "GUI_HANG", "DA_GIAO", "HUY" };
	private static final String[] labels = { "Duyệt chuyển khoản", "Từ chối chuyển khoản", "Xác nhận đơn", "Gửi hàng",
			"Đã giao / Thu COD", "Hủy đơn" };

	public XuLyDonPanel(int user) {
		super(new BorderLayout(0, 16));
		this.user = user;
		setBackground(new Color(248, 246, 240));
		setBorder(new EmptyBorder(8, 24, 18, 24));
		JPanel head = new JPanel(new BorderLayout(8, 12));
		head.setOpaque(false);
		JLabel title = new JLabel("Bàn xử lý đơn sách");
		title.setFont(new Font("SansSerif", Font.BOLD, 24));
		head.add(title, BorderLayout.NORTH);
		JPanel line = new JPanel(new BorderLayout(10, 0));
		line.setOpaque(false);
		line.add(filter, BorderLayout.WEST);
		line.add(search);
		search.setToolTipText("Tìm mã đơn, tên sách, người nhận");
		JButton refresh = new JButton("Làm mới");
		refresh.addActionListener(e -> lamMoi());
		JPanel tools = new JPanel(new GridLayout(1, 2, 8, 0));
		tools.setOpaque(false);
		tools.add(refresh);
		JButton compensate = new JButton("Cấp bù đơn giao muộn");
		compensate.addActionListener(e -> capBu());
		tools.add(compensate);
		line.add(tools, BorderLayout.EAST);
		head.add(line);
		head.add(new JLabel("Xác minh tiền → xác nhận đơn → gửi hàng → giao hàng → độc giả nhận sách"),
				BorderLayout.SOUTH);
		add(head, BorderLayout.NORTH);
		rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
		rows.setOpaque(false);
		sc = new JScrollPane(new Khung(rows));
		sc.setBorder(null);
		sc.getVerticalScrollBar().setUnitIncrement(24);
		sc.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		add(sc);
		add(status, BorderLayout.SOUTH);
		filter.addActionListener(e -> hien());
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

	public void lamMoi() {
		if (busy)
			return;
		busy = true;
		status.setText("Đang tải...");
		new SwingWorker<List<Don>, Void>() {
			protected List<Don> doInBackground() throws Exception {
				return new XuLyDonDAO().lay(user);
			}

			protected void done() {
				busy = false;
				try {
					all = get();
					hien();
				} catch (Exception e) {
					bao(e);
				}
			}
		}.execute();
	}

	private static String key(String s) {
		return Normalizer.normalize(Objects.toString(s, ""), Normalizer.Form.NFD).replaceAll("\\p{M}", "")
				.replace('đ', 'd').toLowerCase(Locale.ROOT);
	}

	private boolean hop(Don d) {
		return switch (filter.getSelectedIndex()) {
		case 1 -> d.state().equals("CHO_XAC_NHAN") && d.pay().equals("CHO_KIEM_TRA");
		case 2 -> d.state().equals("CHO_XAC_NHAN");
		case 3 -> d.state().equals("DA_XAC_NHAN");
		case 4 -> d.state().equals("DANG_VAN_CHUYEN");
		case 5 -> d.state().equals("DA_GIAO");
		case 6 -> d.state().equals("DA_NHAN");
		case 7 -> d.state().equals("DA_HUY");
		default -> true;
		};
	}

	private void hien() {
		rows.removeAll();
		int count = 0;
		for (Don d : all)
			if (hop(d) && key(d.ma() + " " + d.ten() + " " + d.sach()).contains(key(search.getText().trim()))) {
				count++;
				JPanel card = new JPanel(new BorderLayout(0, 12));
				card.setAlignmentX(LEFT_ALIGNMENT);
				card.setBackground(Color.WHITE);
				card.setBorder(new EmptyBorder(18, 18, 18, 18));
				JLabel top = new JLabel("ĐƠN " + d.ma() + " · " + d.ten());
				top.setFont(new Font("SansSerif", Font.BOLD, 16));
				card.add(top, BorderLayout.NORTH);
				JTextArea text = new JTextArea(Objects.toString(d.sach(), "") + "\n\n" + d.diaChi() + "\nHẹn giao: "
						+ d.hen() + "\n" + ten(d.state()) + " • " + ten(d.pay()) + " • " + d.mode() + "\nTổng: "
						+ NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(d.tong()) + " đ");
				text.setEditable(false);
				text.setFocusable(false);
				text.setLineWrap(true);
				text.setWrapStyleWord(true);
				text.setRows(7);
				text.setFont(new Font("SansSerif", Font.PLAIN, 14));
				card.add(text);
				JPanel buttons = new JPanel(new GridLayout(0, 3, 8, 8));
				buttons.setOpaque(false);
				for (int i = 0; i < actions.length; i++) {
					String action = actions[i], label = labels[i];
					JButton b = new JButton(label);
					b.setEnabled(XuLyDonDAO.duoc(d.state(), d.pay(), d.mode(), action));
					b.addActionListener(e -> xuLy(d, action, label));
					buttons.add(b);
				}
				JButton detail = new JButton("Giao dịch / Lịch sử");
				detail.addActionListener(e -> detail(d));
				buttons.add(detail);
				card.add(buttons, BorderLayout.SOUTH);
				card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 330));
				rows.add(card);
				rows.add(Box.createVerticalStrut(14));
			}
		status.setText(count + " đơn phù hợp · " + all.size() + " đơn toàn hệ thống");
		rows.revalidate();
		rows.repaint();
		veDau();
	}

	private void veDau() {
		int lan = ++lanCuon;
		sc.getVerticalScrollBar().setValue(0);
		SwingUtilities.invokeLater(() -> {
			if (lan != lanCuon)
				return;
			sc.getViewport().setViewPosition(new Point(0, 0));
			sc.getVerticalScrollBar().setValue(0);
			SwingUtilities.invokeLater(() -> {
				if (lan == lanCuon) {
					sc.getViewport().setViewPosition(new Point(0, 0));
					sc.getVerticalScrollBar().setValue(0);
				}
			});
		});
	}

	private void capBu() {
		if (busy)
			return;
		busy = true;
		status.setText("Đang rà soát đơn đã giao...");
		new SwingWorker<Integer, Void>() {
			protected Integer doInBackground() throws Exception {
				return new dao.DenBuDAO().capBuDonCu(user);
			}

			protected void done() {
				busy = false;
				try {
					JOptionPane.showMessageDialog(XuLyDonPanel.this, "Đã cấp " + get()
							+ " mã mới cho các đơn giao sau ngày hẹn. Không cấp lặp đơn đã có phiếu.");
					lamMoi();
				} catch (Exception e) {
					bao(e);
				}
			}
		}.execute();
	}

	private void xuLy(Don d, String action, String label) {
		if (busy)
			return;
		String note = JOptionPane.showInputDialog(this, "Ghi chú / lý do cho đơn " + d.ma() + ":", label);
		if (note == null)
			return;
		if (action.equals("DUYET_TIEN") || action.equals("DA_GIAO")) {
			String warning = action.equals("DUYET_TIEN") ? "Bạn đã đối chiếu giao dịch và nhận đủ tiền thực tế?"
					: "Sách đã giao thành công và đã thu đủ tiền COD (nếu có)?";
			if (JOptionPane.showConfirmDialog(this, warning, label,
					JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
				return;
		}
		busy = true;
		status.setText("Đang xử lý...");
		new SwingWorker<Void, Void>() {
			protected Void doInBackground() throws Exception {
				new XuLyDonDAO().xuLy(user, d.ma(), action, note);
				return null;
			}

			protected void done() {
				busy = false;
				try {
					get();
					lamMoi();
				} catch (Exception e) {
					bao(e);
					lamMoi();
				}
			}
		}.execute();
	}

	private void detail(Don d) {
		if (busy)
			return;
		busy = true;
		new SwingWorker<String, Void>() {
			protected String doInBackground() throws Exception {
				return new XuLyDonDAO().chiTiet(user, d.ma());
			}

			protected void done() {
				busy = false;
				try {
					JTextArea a = new JTextArea(get(), 20, 65);
					a.setEditable(false);
					a.setLineWrap(true);
					a.setWrapStyleWord(true);
					a.setCaretPosition(0);
					JOptionPane.showMessageDialog(XuLyDonPanel.this, new JScrollPane(a), "Giao dịch / Lịch sử",
							JOptionPane.INFORMATION_MESSAGE);
				} catch (Exception e) {
					bao(e);
				}
			}
		}.execute();
	}

	private void bao(Throwable e) {
		while (e.getCause() != null)
			e = e.getCause();
		status.setText("Chưa xử lý được.");
		JOptionPane.showMessageDialog(this, e instanceof IllegalArgumentException ? e.getMessage()
				: "Không truy cập được dữ liệu. Kiểm tra MySQL rồi thử lại.");
	}

	private static class Khung extends JPanel implements Scrollable {
		Khung(JPanel p) {
			super(new BorderLayout());
			setOpaque(false);
			add(p, BorderLayout.NORTH);
		}

		public Dimension getPreferredScrollableViewportSize() {
			return new Dimension(850, 650);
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

	private static String ten(String code) {
		return switch (code) {
		case "CHO_XAC_NHAN" -> "Chờ xác nhận";
		case "DA_XAC_NHAN" -> "Chuẩn bị hàng";
		case "DANG_VAN_CHUYEN" -> "Đang giao";
		case "DA_GIAO" -> "Đã giao, chờ độc giả nhận";
		case "DA_NHAN" -> "Hoàn thành";
		case "DA_HUY" -> "Đã hủy";
		case "CHUA_THANH_TOAN" -> "Chưa thanh toán";
		case "CHO_KIEM_TRA" -> "Chờ xác minh tiền";
		case "DA_THANH_TOAN" -> "Đã thanh toán";
		default -> code;
		};
	}
}
