package view;

import dao.DenBuDAO;
import dao.UuDaiDAO;
import dao.DenBuDAO.UuDai;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.time.*;
import java.text.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

public class UuDaiPanel extends JPanel {
	private LocalDate ngay = LocalDate.now();
	private final JComboBox<String> loai = new JComboBox<>(new String[] { "Tất cả mã", "Mã riêng", "Mã chung" });
	private final int user;
	private boolean busy;
	private List<UuDai> all = List.of();
	private final JPanel rows = new JPanel(new GridBagLayout());
	private final JLabel status = new JLabel("Đang tải...");
	private final JComboBox<String> filter = new JComboBox<>(new String[] { "Tất cả", "Có thể dùng", "Đã sử dụng",
			"Hết hạn", "Ngừng áp dụng", "Chưa tới hạn", "Hết lượt" });
	private final JScrollPane scroll = new JScrollPane(new Khung(rows));
	private int lan;

	public UuDaiPanel(int user) {
		super(new BorderLayout(0, 16));
		this.user = user;
		setBackground(new Color(248, 246, 240));
		setBorder(new EmptyBorder(12, 24, 20, 24));
		JPanel head = new JPanel(new BorderLayout(10, 12));
		head.setOpaque(false);
		JLabel title = new JLabel("Ưu đãi của tôi");
		title.setFont(new Font("SansSerif", Font.BOLD, 26));
		title.setForeground(new Color(20, 48, 46));
		head.add(title, BorderLayout.NORTH);
		JPanel line = new JPanel(new BorderLayout(10, 0));
		line.setOpaque(false);
		JPanel filters = new JPanel(new GridLayout(1, 2, 8, 0));
		filters.setOpaque(false);
		filters.add(filter);
		filters.add(loai);
		line.add(filters, BorderLayout.WEST);
		JButton refresh = new JButton("Làm mới");
		refresh.addActionListener(e -> lamMoi());
		line.add(refresh, BorderLayout.EAST);
		head.add(line);
		head.add(new JLabel("Mã chung tự hiển thị tại đây · Khi thanh toán bấm Chọn ưu đãi để chọn mã đủ điều kiện."),
				BorderLayout.SOUTH);
		add(head, BorderLayout.NORTH);
		rows.setOpaque(false);
		scroll.setBorder(null);
		scroll.getVerticalScrollBar().setUnitIncrement(26);
		scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		add(scroll);
		add(status, BorderLayout.SOUTH);
		filter.addActionListener(e -> hien());
		loai.addActionListener(e -> hien());
		lamMoi();
	}

	public void lamMoi() {
		if (busy)
			return;
		busy = true;
		status.setText("Đang tải ưu đãi...");
		new SwingWorker<UuDaiDAO.Vi, Void>() {
			protected UuDaiDAO.Vi doInBackground() throws Exception {
				return new UuDaiDAO().lay(user);
			}

			protected void done() {
				busy = false;
				try {
					var vi = get();
					all = vi.ma();
					ngay = vi.ngay();
					hien();
				} catch (Exception e) {
					while (e.getCause() != null)
						e = (Exception) e.getCause();
					status.setText("Chưa tải được ưu đãi.");
					JOptionPane.showMessageDialog(UuDaiPanel.this,
							e instanceof IllegalArgumentException ? e.getMessage() : "Kiểm tra MySQL và SQL bản 11.");
				}
			}
		}.execute();
	}

	private void hien() {
		rows.removeAll();
		int row = 0;
		for (UuDai u : all) {
			String state = DenBuDAO.tinhTrang(u, ngay);
			if (loai.getSelectedIndex() == 1 && u.id() == 0 || loai.getSelectedIndex() == 2 && u.id() != 0)
				continue;
			if (filter.getSelectedIndex() != 0 && !filter.getSelectedItem().equals(state))
				continue;
			JPanel card = new JPanel(new BorderLayout(20, 12));
			card.setBackground(Color.WHITE);
			card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(211, 224, 205)),
					new EmptyBorder(20, 20, 20, 20)));
			JLabel pct = new JLabel("−" + u.pct().stripTrailingZeros().toPlainString() + "%", SwingConstants.CENTER);
			pct.setFont(new Font("SansSerif", Font.BOLD, 34));
			pct.setForeground(new Color(28, 87, 60));
			pct.setPreferredSize(new Dimension(120, 130));
			card.add(pct, BorderLayout.WEST);
			JTextArea detail = new JTextArea(u.ten() + " • " + (u.id() == 0 ? "Mã chung" : "Mã riêng của bạn") + "\n"
					+ u.code() + "\nGiảm tối đa " + tien(u.cap()) + " • Đơn từ " + tien(u.min()) + "\nHiệu lực: "
					+ u.tu() + " → " + u.den()
					+ (u.id() == 0 ? "\nƯu đãi chung của thư viện, tự cập nhật khi quản lý thêm mã."
							: "\nĐền bù đơn: " + Objects.toString(u.donBu(), "Phiếu mẫu, chưa gắn đơn giao muộn thật"))
					+ "\n" + state + (u.donDung() == null ? "" : " • Đã áp dụng đơn " + u.donDung()));
			detail.setEditable(false);
			detail.setFocusable(false);
			detail.setLineWrap(true);
			detail.setWrapStyleWord(true);
			detail.setFont(new Font("SansSerif", Font.PLAIN, 14));
			detail.setRows(7);
			card.add(detail);
			JButton copy = new JButton("Sao chép mã");
			copy.setEnabled(state.equals("Có thể dùng"));
			copy.addActionListener(e -> {
				try {
					Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(u.code()), null);
					status.setText(
							"Đã sao chép " + u.code() + ". Có thể chọn trực tiếp ở nút Chọn ưu đãi khi thanh toán.");
				} catch (Exception ex) {
					JOptionPane.showMessageDialog(this, u.code(), "Mã ưu đãi", JOptionPane.INFORMATION_MESSAGE);
				}
			});
			card.add(copy, BorderLayout.SOUTH);
			GridBagConstraints c = new GridBagConstraints();
			c.gridx = 0;
			c.gridy = row++;
			c.weightx = 1;
			c.fill = GridBagConstraints.HORIZONTAL;
			c.insets = new Insets(0, 0, 16, 0);
			rows.add(card, c);
		}
		if (row == 0)
			rows.add(new JLabel("Chưa có ưu đãi trong mục này. Bấm Làm mới để cập nhật mã chung và mã được cấp."));
		status.setText(row + " ưu đãi · Điều kiện tiền sách được kiểm tra ở thanh toán; mã không bị trừ lượt khi xem.");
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

	private String tien(java.math.BigDecimal n) {
		return NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(n) + " đ";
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
