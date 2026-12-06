package view;

import dao.MaGiamGiaDAO;
import dao.MaGiamGiaDAO.Ma;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.math.*;
import java.time.*;
import java.text.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.*;
import javax.swing.table.*;

public class MaGiamGiaPanel extends JPanel {
	private final int user;
	private boolean busy, admin;
	private List<Ma> all = List.of(), shown = List.of();
	private final JLabel status = new JLabel("Đang tải...");
	private final JTextField search = new JTextField();
	private final JComboBox<String> filter = new JComboBox<>(
			new String[] { "Tất cả", "Đang áp dụng", "Sắp bắt đầu", "Hết hạn", "Hết lượt", "Ngừng áp dụng" });
	private final DefaultTableModel model = new DefaultTableModel(
			new String[] { "Mã", "Chương trình", "Giảm (%)", "Hiệu lực", "Lượt dùng", "Tình trạng" }, 0) {
		public boolean isCellEditable(int r, int c) {
			return false;
		}
	};
	private final JTable table = new JTable(model);
	private final JTextArea detail = new JTextArea(5, 30);
	private final JButton add = new JButton("Thêm mã"), edit = new JButton("Sửa mã"),
			del = new JButton("Xóa / Ngừng áp dụng"), history = new JButton("Lịch sử"),
			copy = new JButton("Sao chép mã"), refresh = new JButton("Làm mới");

	public MaGiamGiaPanel(int user) {
		super(new BorderLayout(0, 16));
		this.user = user;
		setBackground(new Color(248, 246, 240));
		setBorder(new EmptyBorder(12, 24, 20, 24));
		JPanel head = new JPanel(new BorderLayout(12, 12));
		head.setOpaque(false);
		JLabel title = new JLabel("Ưu đãi cho người yêu sách");
		title.setFont(new Font("SansSerif", Font.BOLD, 24));
		head.add(title, BorderLayout.NORTH);
		JPanel line = new JPanel(new BorderLayout(8, 0));
		line.setOpaque(false);
		line.add(filter, BorderLayout.WEST);
		line.add(search);
		search.setToolTipText("Tìm mã hoặc tên chương trình, không phân biệt dấu");
		head.add(line);
		head.add(status, BorderLayout.SOUTH);
		add(head, BorderLayout.NORTH);
		table.setRowHeight(38);
		table.setFont(new Font("SansSerif", Font.PLAIN, 13));
		table.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 13));
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		table.setFillsViewportHeight(true);
		table.setShowVerticalLines(false);
		table.setGridColor(new Color(235, 237, 232));
		table.setSelectionBackground(new Color(220, 237, 223));
		table.setSelectionForeground(new Color(20, 48, 46));
		table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
			public Component getTableCellRendererComponent(JTable t, Object v, boolean selected, boolean focus, int r,
					int c) {
				Component x = super.getTableCellRendererComponent(t, v, selected, focus, r, c);
				if (!selected)
					x.setBackground(r % 2 == 0 ? Color.WHITE : new Color(247, 249, 245));
				setToolTipText(Objects.toString(v, ""));
				return x;
			}
		});
		int[] widths = { 110, 240, 70, 180, 80, 130 };
		for (int i = 0; i < widths.length; i++) {
			table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
			table.getColumnModel().getColumn(i).setMinWidth(35);
		}
		JScrollPane sc = new JScrollPane(table);
		sc.setColumnHeaderView(table.getTableHeader());
		sc.setBorder(BorderFactory.createLineBorder(new Color(222, 229, 220)));
		add(sc);
		JPanel bottom = new JPanel(new BorderLayout(0, 12));
		bottom.setOpaque(false);
		detail.setEditable(false);
		detail.setFocusable(false);
		detail.setLineWrap(true);
		detail.setWrapStyleWord(true);
		detail.setFont(new Font("SansSerif", Font.PLAIN, 14));
		detail.setBorder(new EmptyBorder(12, 14, 12, 14));
		bottom.add(new JScrollPane(detail));
		JPanel buttons = new JPanel(new GridLayout(0, 3, 8, 8));
		buttons.setOpaque(false);
		for (JButton b : new JButton[] { add, edit, del, history, copy, refresh })
			buttons.add(b);
		bottom.add(buttons, BorderLayout.SOUTH);
		add(bottom, BorderLayout.SOUTH);
		add.setEnabled(false);
		edit.setEnabled(false);
		del.setEnabled(false);
		history.setEnabled(false);
		copy.setEnabled(false);
		add.addActionListener(e -> form(null));
		edit.addActionListener(e -> {
			Ma m = selected();
			if (m != null)
				form(m);
		});
		del.addActionListener(e -> xoa());
		copy.addActionListener(e -> {
			Ma m = selected();
			if (m != null)
				try {
					Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(m.code()), null);
					status.setText("Đã sao chép " + m.code());
				} catch (Exception ex) {
					JOptionPane.showMessageDialog(this, m.code(), "Mã giảm giá", JOptionPane.INFORMATION_MESSAGE);
				}
		});
		history.addActionListener(e -> lichSu());
		refresh.addActionListener(e -> lamMoi());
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
		table.getSelectionModel().addListSelectionListener(e -> {
			if (!e.getValueIsAdjusting())
				chiTiet();
		});
		lamMoi();
	}

	public void lamMoi() {
		if (busy)
			return;
		khoa(true);
		status.setText("Đang tải mã...");
		new SwingWorker<MaGiamGiaDAO.DuLieu, Void>() {
			protected MaGiamGiaDAO.DuLieu doInBackground() throws Exception {
				return new MaGiamGiaDAO().lay(user);
			}

			protected void done() {
				try {
					var d = get();
					admin = d.quanLy();
					all = d.ma();
					hien();
				} catch (Exception e) {
					bao(e);
				} finally {
					khoa(false);
				}
			}
		}.execute();
	}

	private static String key(String s) {
		return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace('đ', 'd')
				.toLowerCase(Locale.ROOT);
	}

	private void hien() {
		List<Ma> a = new ArrayList<>();
		model.setRowCount(0);
		for (Ma m : all) {
			String st = MaGiamGiaDAO.tinhTrang(m, LocalDate.now());
			if ((filter.getSelectedIndex() == 0 || filter.getSelectedItem().equals(st))
					&& key(m.code() + " " + m.ten()).contains(key(search.getText().trim())))
				a.add(m);
		}
		shown = List.copyOf(a);
		for (Ma m : shown)
			model.addRow(new Object[] { m.code(), m.ten(), m.pct().stripTrailingZeros().toPlainString(),
					m.tu() + " → " + m.den(), m.used() + " / " + m.limit(),
					MaGiamGiaDAO.tinhTrang(m, LocalDate.now()) });
		status.setText(shown.size() + " mã · "
				+ (admin ? "Quản lý: thêm, sửa, xóa / ngừng áp dụng" : "Nhân viên: xem và tra cứu"));
		if (!shown.isEmpty())
			table.setRowSelectionInterval(0, 0);
		else
			chiTiet();
		SwingUtilities.invokeLater(() -> {
			if (table.getRowCount() > 0)
				table.scrollRectToVisible(table.getCellRect(0, 0, true));
		});
	}

	private Ma selected() {
		int i = table.getSelectedRow();
		return i >= 0 && i < shown.size() ? shown.get(i) : null;
	}

	private void chiTiet() {
		Ma m = selected();
		detail.setText(m == null ? "Chọn một mã để xem điều kiện áp dụng."
				: m.code() + " — " + m.ten() + "\nGiảm " + m.pct().stripTrailingZeros().toPlainString() + "%, tối đa "
						+ tien(m.cap()) + "; đơn từ " + tien(m.min()) + ".\nHiệu lực " + m.tu() + " đến " + m.den()
						+ " (bao gồm hai ngày); còn " + Math.max(0, m.limit() - m.used()) + " lượt.\n"
						+ MaGiamGiaDAO.tinhTrang(m, LocalDate.now())
						+ (m.code().startsWith("DENBU")
								? " · Mã cá nhân: chỉ tài khoản được cấp phiếu mới sử dụng được."
								: ""));
		detail.setCaretPosition(0);
		khoa(busy);
	}

	private void khoa(boolean yes) {
		busy = yes;
		add.setEnabled(!yes && admin);
		edit.setEnabled(!yes && admin && selected() != null);
		del.setEnabled(!yes && admin && selected() != null);
		history.setEnabled(!yes && selected() != null);
		copy.setEnabled(!yes && selected() != null);
		refresh.setEnabled(!yes);
		filter.setEnabled(!yes);
		search.setEnabled(!yes);
		table.setEnabled(!yes);
	}

	private void form(Ma old) {
		if (busy || !admin)
			return;
		JTextField code = new JTextField(old == null ? "" : old.code()),
				name = new JTextField(old == null ? "" : old.ten()),
				pct = new JTextField(old == null ? "10" : old.pct().toPlainString()),
				cap = new JTextField(old == null ? "50000" : old.cap().toPlainString()),
				min = new JTextField(old == null ? "100000" : old.min().toPlainString()),
				start = new JTextField(old == null ? LocalDate.now().toString() : old.tu().toString()),
				end = new JTextField(old == null ? LocalDate.now().plusDays(90).toString() : old.den().toString()),
				note = new JTextField();
		code.setEditable(old == null);
		JSpinner limit = new JSpinner(new SpinnerNumberModel(old == null ? 100 : old.limit(), 1, Integer.MAX_VALUE, 1));
		JComboBox<String> state = new JComboBox<>(new String[] { "HOAT_DONG", "NGUNG_AP_DUNG" });
		if (old != null)
			state.setSelectedItem(old.state());
		JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));
		String[] labels = { "Mã (3–24 ký tự)", "Tên chương trình", "Phần trăm (0–100)", "Giảm tối đa (đ)",
				"Đơn tối thiểu (đ)", "Từ ngày (yyyy-MM-dd)", "Đến ngày (yyyy-MM-dd)", "Giới hạn lượt", "Trạng thái",
				"Lý do thay đổi" };
		JComponent[] values = { code, name, pct, cap, min, start, end, limit, state, note };
		for (int i = 0; i < labels.length; i++) {
			form.add(new JLabel(labels[i]));
			form.add(values[i]);
		}
		form.setPreferredSize(new Dimension(620, 390));
		while (true) {
			if (JOptionPane.showConfirmDialog(this, form, old == null ? "Thêm ưu đãi mới" : "Sửa " + old.code(),
					JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION)
				return;
			try {
				limit.commitEdit();
				Ma next = MaGiamGiaDAO.kiemTra(new Ma(code.getText(), name.getText(), number(pct.getText()),
						number(cap.getText()), number(min.getText()), LocalDate.parse(start.getText().trim()),
						LocalDate.parse(end.getText().trim()), (Integer) limit.getValue(), old == null ? 0 : old.used(),
						(String) state.getSelectedItem()));
				String why = note.getText();
				if (why.trim().isEmpty() || why.trim().length() > 500)
					throw new IllegalArgumentException("Nhập lý do từ 1–500 ký tự.");
				run(() -> {
					new MaGiamGiaDAO().luu(user, next, old, why);
					return "Đã lưu mã " + next.code() + ".";
				});
				return;
			} catch (Exception e) {
				JOptionPane.showMessageDialog(this,
						e instanceof IllegalArgumentException ? e.getMessage() : "Kiểm tra số và ngày yyyy-MM-dd.");
			}
		}
	}

	private BigDecimal number(String s) {
		try {
			return new BigDecimal(s.trim().replace(',', '.'));
		} catch (Exception e) {
			throw new IllegalArgumentException("Nhập số không có phân cách hàng nghìn; ví dụ 50000 hoặc 7.5.");
		}
	}

	private void xoa() {
		Ma m = selected();
		if (busy || !admin || m == null)
			return;
		String reason = JOptionPane.showInputDialog(this, "Lý do xóa / ngừng áp dụng " + m.code()
				+ ":\nMã có liên kết hoặc lượt dùng sẽ được giữ lại và ngừng áp dụng.");
		if (reason != null)
			run(() -> new MaGiamGiaDAO().xoa(user, m, reason));
	}

	private interface Viec {
		String run() throws Exception;
	}

	private void run(Viec v) {
		khoa(true);
		new SwingWorker<String, Void>() {
			protected String doInBackground() throws Exception {
				return v.run();
			}

			protected void done() {
				khoa(false);
				try {
					JOptionPane.showMessageDialog(MaGiamGiaPanel.this, get());
					lamMoi();
				} catch (Exception e) {
					bao(e);
					lamMoi();
				}
			}
		}.execute();
	}

	private void lichSu() {
		Ma m = selected();
		if (m == null || busy)
			return;
		khoa(true);
		new SwingWorker<String, Void>() {
			protected String doInBackground() throws Exception {
				return new MaGiamGiaDAO().lichSu(user, m.code());
			}

			protected void done() {
				khoa(false);
				try {
					JTextArea a = new JTextArea(get(), 20, 65);
					a.setEditable(false);
					a.setLineWrap(true);
					a.setWrapStyleWord(true);
					a.setCaretPosition(0);
					JOptionPane.showMessageDialog(MaGiamGiaPanel.this, new JScrollPane(a), "Lịch sử " + m.code(),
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
		status.setText("Chưa thực hiện được.");
		JOptionPane.showMessageDialog(this, e instanceof IllegalArgumentException ? e.getMessage()
				: "Kiểm tra MySQL, mã trùng và SQL bản 09 rồi thử lại.");
	}

	private String tien(BigDecimal n) {
		return NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(n) + " đ";
	}
}
