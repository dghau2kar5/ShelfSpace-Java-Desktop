package view;

import dao.HoanTraDAO;
import dao.HoanTraDAO.YeuCau;
import java.awt.*;
import java.util.*;
import java.util.List;
import java.text.NumberFormat;
import java.text.Normalizer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.*;

public class HoanTraPanel extends JPanel {
	private final int user;
	private final boolean staff;
	private final String order;
	private boolean busy;
	private List<YeuCau> all = List.of();
	private final JPanel rows = new JPanel(new GridBagLayout());
	private final JLabel status = new JLabel("Đang tải...");
	private final JTextField search = new JTextField();
	private final JComboBox<String> filter = new JComboBox<>(
			new String[] { "Tất cả", "Chờ duyệt", "Chờ nhận sách trả", "Đã hoàn tiền", "Từ chối" });
	private final JScrollPane scroll = new JScrollPane(new Khung(rows));
	private int lan;

	public HoanTraPanel(int user, boolean staff, String order) {
		super(new BorderLayout(0, 14));
		this.user = user;
		this.staff = staff;
		this.order = order;
		setBackground(new Color(248, 246, 240));
		setBorder(new EmptyBorder(16, 20, 18, 20));
		JPanel top = new JPanel(new BorderLayout(12, 12));
		top.setOpaque(false);
		JLabel title = new JLabel(staff ? "Hoàn trả / Hoàn tiền" : "Yêu cầu hoàn trả của bạn");
		title.setFont(new Font("SansSerif", Font.BOLD, 23));
		top.add(title, BorderLayout.NORTH);
		JPanel line = new JPanel(new BorderLayout(8, 0));
		line.setOpaque(false);
		line.add(filter, BorderLayout.WEST);
		line.add(search);
		search.setToolTipText("Tìm theo mã đơn, tên sách, người gửi");
		JButton refresh = new JButton("Làm mới");
		refresh.addActionListener(e -> lamMoi());
		line.add(refresh, BorderLayout.EAST);
		top.add(line);
		add(top, BorderLayout.NORTH);
		rows.setOpaque(false);
		scroll.setBorder(null);
		scroll.getVerticalScrollBar().setUnitIncrement(25);
		scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		add(scroll);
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
		new SwingWorker<List<YeuCau>, Void>() {
			protected List<YeuCau> doInBackground() throws Exception {
				return new HoanTraDAO().lay(user, staff, order);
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
		return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace('đ', 'd')
				.toLowerCase(Locale.ROOT);
	}

	private void hien() {
		rows.removeAll();
		int n = 0;
		String[] states = { "", "CHO_XAC_NHAN", "CHO_NHAN_SACH", "DA_HOAN_TIEN", "TU_CHOI" };
		for (YeuCau y : all)
			if ((filter.getSelectedIndex() == 0 || states[filter.getSelectedIndex()].equals(y.state()))
					&& key(y.don() + " " + y.sach() + " " + y.ten()).contains(key(search.getText().trim()))) {
				JPanel card = new JPanel(new BorderLayout(0, 12));
				card.setBackground(Color.WHITE);
				card.setBorder(new EmptyBorder(18, 18, 18, 18));
				JLabel title = new JLabel("#" + y.id() + " · " + ten(y.state()));
				title.setForeground(new Color(30, 90, 65));
				title.setFont(new Font("SansSerif", Font.BOLD, 17));
				card.add(title, BorderLayout.NORTH);
				JTextArea text = new JTextArea(y.sach() + " × " + y.qty() + "\nĐơn " + y.don() + " • " + y.ten()
						+ "\nNgày gửi: " + y.time() + "\nLý do: " + y.reason() + "\n"
						+ (y.state().equals("CHO_XAC_NHAN") ? "Tiền hoàn: chờ nhân viên duyệt."
								: "Số tiền "
										+ (y.state().equals("DA_HOAN_TIEN") ? "đã hoàn: " : "dự kiến: ") + NumberFormat
												.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(y.money())
										+ " đ"));
				text.setRows(6);
				text.setEditable(false);
				text.setFocusable(false);
				text.setLineWrap(true);
				text.setWrapStyleWord(true);
				text.setFont(new Font("SansSerif", Font.PLAIN, 14));
				card.add(text);
				JPanel buttons = new JPanel(new GridLayout(0, 3, 8, 8));
				buttons.setOpaque(false);
				JButton history = new JButton("Lịch sử / Phản hồi");
				history.addActionListener(e -> history(y));
				buttons.add(history);
				JButton image = new JButton("Ảnh minh chứng");
				image.setEnabled(y.anh() != null && !y.anh().isBlank());
				image.addActionListener(e -> anh(y.anh()));
				buttons.add(image);
				if (staff) {
					String[] acts = { "DUYET", "TU_CHOI", "HOAN_TIEN" },
							labels = { "Duyệt trả sách", "Từ chối", "Đã nhận sách / Hoàn tiền" };
					for (int i = 0; i < acts.length; i++) {
						String action = acts[i], label = labels[i];
						JButton b = new JButton(label);
						b.setEnabled(HoanTraDAO.duoc(y.state(), action));
						b.addActionListener(e -> xuLy(y, action, label));
						buttons.add(b);
					}
				}
				card.add(buttons, BorderLayout.SOUTH);
				GridBagConstraints c = new GridBagConstraints();
				c.gridx = 0;
				c.gridy = n++;
				c.weightx = 1;
				c.fill = GridBagConstraints.HORIZONTAL;
				c.insets = new Insets(0, 0, 14, 0);
				rows.add(card, c);
			}
		if (n == 0)
			rows.add(new JLabel("Chưa có yêu cầu phù hợp."));
		status.setText(n + " yêu cầu · Tiền hoàn tính theo giá lúc mua sau giảm giá, không gồm phí giao hàng.");
		rows.revalidate();
		rows.repaint();
		int token = ++lan;
		SwingUtilities.invokeLater(() -> {
			if (token == lan) {
				scroll.getViewport().setViewPosition(new Point(0, 0));
				scroll.getVerticalScrollBar().setValue(0);
			}
		});
	}

	private void xuLy(YeuCau y, String action, String label) {
		if (busy)
			return;
		JTextArea note = new JTextArea(4, 40);
		note.setLineWrap(true);
		note.setWrapStyleWord(true);
		JCheckBox received = new JCheckBox("Đã nhận sách trả và đã hoàn đủ tiền thực tế"),
				stock = new JCheckBox("Sách còn đạt chất lượng: nhập lại kho bán");
		JPanel form = new JPanel(new BorderLayout(0, 8));
		form.add(new JLabel("Ghi chú / lý do (bắt buộc):"), BorderLayout.NORTH);
		form.add(new JScrollPane(note));
		if (action.equals("HOAN_TIEN")) {
			JPanel checks = new JPanel(new GridLayout(2, 1));
			checks.add(received);
			checks.add(stock);
			form.add(checks, BorderLayout.SOUTH);
		}
		if (JOptionPane.showConfirmDialog(this, form, label, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION)
			return;
		if (action.equals("HOAN_TIEN") && !received.isSelected()) {
			JOptionPane.showMessageDialog(this, "Chỉ hoàn tất sau khi nhận lại sách và thực hiện hoàn tiền.");
			return;
		}
		busy = true;
		new SwingWorker<Void, Void>() {
			protected Void doInBackground() throws Exception {
				new HoanTraDAO().xuLy(user, y.id(), action, note.getText(), stock.isSelected());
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

	private void history(YeuCau y) {
		if (busy)
			return;
		busy = true;
		new SwingWorker<String, Void>() {
			protected String doInBackground() throws Exception {
				return new HoanTraDAO().lichSu(user, y.id(), staff);
			}

			protected void done() {
				busy = false;
				try {
					JTextArea a = new JTextArea(get(), 18, 60);
					a.setEditable(false);
					a.setLineWrap(true);
					a.setWrapStyleWord(true);
					a.setCaretPosition(0);
					JOptionPane.showMessageDialog(HoanTraPanel.this, new JScrollPane(a), "Lịch sử / Phản hồi",
							JOptionPane.INFORMATION_MESSAGE);
				} catch (Exception e) {
					bao(e);
				}
			}
		}.execute();
	}

	private void anh(String path) {
		if (busy)
			return;
		busy = true;
		new SwingWorker<java.awt.image.BufferedImage, Void>() {
			protected java.awt.image.BufferedImage doInBackground() throws Exception {
				java.io.File f = new java.io.File(path);
				if (!f.isFile() || f.length() > 10 * 1024 * 1024)
					throw new IllegalArgumentException("Ảnh không tồn tại trên máy này hoặc lớn hơn 10 MB.");
				var img = javax.imageio.ImageIO.read(f);
				if (img == null)
					throw new IllegalArgumentException("Không đọc được ảnh; dùng PNG/JPG.");
				return img;
			}

			protected void done() {
				busy = false;
				try {
					var img = get();
					double ratio = Math.min(1, Math.min(760.0 / img.getWidth(), 540.0 / img.getHeight()));
					JLabel a = new JLabel(
							new ImageIcon(img.getScaledInstance(Math.max(1, (int) (img.getWidth() * ratio)),
									Math.max(1, (int) (img.getHeight() * ratio)), Image.SCALE_SMOOTH)));
					JOptionPane.showMessageDialog(HoanTraPanel.this, a, "Ảnh minh chứng", JOptionPane.PLAIN_MESSAGE);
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
		JOptionPane.showMessageDialog(this, e instanceof IllegalArgumentException ? e.getMessage()
				: "Kiểm tra MySQL và import SQL bản 08 rồi thử lại.");
	}

	private static String ten(String s) {
		return switch (s) {
		case "CHO_XAC_NHAN" -> "Chờ duyệt";
		case "CHO_NHAN_SACH" -> "Đã duyệt, chờ nhận sách trả";
		case "DA_HOAN_TIEN" -> "Đã hoàn tiền";
		case "TU_CHOI" -> "Đã từ chối";
		default -> s;
		};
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
			return 25;
		}

		public int getScrollableBlockIncrement(Rectangle r, int o, int d) {
			return Math.max(25, r.height - 48);
		}

		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		public boolean getScrollableTracksViewportHeight() {
			return false;
		}
	}
}
