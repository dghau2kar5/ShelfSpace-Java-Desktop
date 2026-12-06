package view;

import dao.UuDaiDAO.DanhSachChon;
import dao.UuDaiDAO.LuaChon;
import java.awt.*;
import java.text.*;
import java.util.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

public class ChonUuDaiPanel extends JPanel {
	private String code;
	private final ButtonGroup group = new ButtonGroup();

	public ChonUuDaiPanel(DanhSachChon data, String current) {
		super(new BorderLayout(0, 14));
		setBackground(new Color(248, 246, 240));
		setBorder(new EmptyBorder(14, 18, 14, 18));
		JTextArea title = new JTextArea("Chọn ưu đãi cho "
				+ data.baoGia().dong().stream().mapToInt(d -> d.soLuong()).sum() + " cuốn sách\nTiền sách: "
				+ tien(data.baoGia().tienHang())
				+ " · Đã lọc theo điều kiện, ngày hiệu lực và lượt còn lại.\nMã giảm nhiều nhất ở đầu danh sách; mỗi đơn dùng một mã.");
		title.setEditable(false);
		title.setFocusable(false);
		title.setLineWrap(true);
		title.setWrapStyleWord(true);
		title.setRows(3);
		title.setFont(new Font("SansSerif", Font.PLAIN, 14));
		title.setOpaque(false);
		add(title, BorderLayout.NORTH);
		JPanel rows = new JPanel(new GridBagLayout());
		rows.setOpaque(false);
		int row = 0;
		for (LuaChon item : data.ma()) {
			var u = item.ma();
			JPanel card = new JPanel(new BorderLayout(12, 0));
			card.setBackground(Color.WHITE);
			card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(214, 229, 211)),
					new EmptyBorder(16, 16, 16, 16)));
			JRadioButton radio = new JRadioButton();
			radio.setOpaque(false);
			group.add(radio);
			radio.addActionListener(e -> code = u.code());
			if (u.code().equals(current)) {
				radio.setSelected(true);
				code = u.code();
			}
			card.add(radio, BorderLayout.WEST);
			JTextArea text = new JTextArea(u.code() + " · " + (u.id() == 0 ? "Mã chung" : "Mã riêng của bạn") + "\n"
					+ u.ten() + "\nGiảm " + u.pct().stripTrailingZeros().toPlainString() + "%, tối đa " + tien(u.cap())
					+ "; đơn từ " + tien(u.min()) + "\nHạn dùng: " + u.den());
			text.setEditable(false);
			text.setFocusable(false);
			text.setLineWrap(true);
			text.setWrapStyleWord(true);
			text.setRows(4);
			text.setFont(new Font("SansSerif", Font.PLAIN, 14));
			card.add(text);
			JLabel save = new JLabel("−" + tien(item.giam()));
			save.setFont(new Font("SansSerif", Font.BOLD, 18));
			save.setForeground(new Color(28, 87, 60));
			card.add(save, BorderLayout.EAST);
			java.awt.event.MouseAdapter choose = new java.awt.event.MouseAdapter() {
				public void mouseClicked(java.awt.event.MouseEvent e) {
					radio.doClick();
				}
			};
			for (JComponent clickable : new JComponent[] { card, text, save }) {
				clickable.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
				clickable.addMouseListener(choose);
			}
			GridBagConstraints c = new GridBagConstraints();
			c.gridy = row++;
			c.gridx = 0;
			c.weightx = 1;
			c.fill = GridBagConstraints.HORIZONTAL;
			c.insets = new Insets(0, 0, 12, 0);
			rows.add(card, c);
		}
		if (row == 0)
			rows.add(new JLabel("Chưa có mã đủ điều kiện cho các sách đang mua."));
		JScrollPane scroll = new JScrollPane(new Khung(rows));
		scroll.setBorder(null);
		scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.getVerticalScrollBar().setUnitIncrement(26);
		add(scroll);
		add(new JLabel(data.ma().size() + " mã đủ điều kiện · Việc chọn mã chưa giữ hoặc trừ lượt."),
				BorderLayout.SOUTH);
		setPreferredSize(new Dimension(760, 520));
	}

	public String maDaChon() {
		return code;
	}

	private static String tien(java.math.BigDecimal n) {
		return NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(n) + " đ";
	}

	private static class Khung extends JPanel implements Scrollable {
		Khung(JPanel p) {
			super(new BorderLayout());
			setOpaque(false);
			add(p, BorderLayout.NORTH);
		}

		public Dimension getPreferredScrollableViewportSize() {
			return new Dimension(720, 400);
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
