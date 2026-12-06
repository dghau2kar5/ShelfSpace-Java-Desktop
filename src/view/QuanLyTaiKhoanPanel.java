package view;

import dao.QuanLyTaiKhoanDAO;
import dao.QuanLyTaiKhoanDAO.TaiKhoan;
import dao.QuanLyTaiKhoanDAO.ThongTin;
import java.awt.*;
import java.util.*;
import java.util.List;
import java.text.Normalizer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.*;
import javax.swing.table.*;

public class QuanLyTaiKhoanPanel extends JPanel {
	private final int user;
	private boolean busy;
	private List<TaiKhoan> all = List.of(), shown = List.of();
	private final JLabel status = new JLabel("Đang tải...");
	private final JTextField search = new JTextField();
	private final JComboBox<String> role = new JComboBox<>(
			new String[] { "Tất cả vai trò", "Nhân viên", "Độc giả", "Quản lý" }),
			state = new JComboBox<>(new String[] { "Tất cả trạng thái", "Hoạt động", "Đã khóa", "Cần xem xét" });
	private final DefaultTableModel model = new DefaultTableModel(
			new String[] { "Tài khoản", "Họ tên", "Vai trò", "Trạng thái", "Đơn 30 ngày", "Hủy", "Hoàn trả", "Gợi ý" },
			0) {
		public boolean isCellEditable(int r, int c) {
			return false;
		}
	};
	private final JTable table = new JTable(model);
	private final JTextArea detail = new JTextArea(5, 30);
	private final JButton add = new JButton("Thêm tài khoản"), edit = new JButton("Sửa / Phân quyền"),
			warn = new JButton("Cảnh báo"), lock = new JButton("Khóa tài khoản"), unlock = new JButton("Mở khóa"),
			remove = new JButton("Xóa / Vô hiệu hóa"), pass = new JButton("Đặt lại mật khẩu"),
			history = new JButton("Lịch sử"), refresh = new JButton("Làm mới");

	public QuanLyTaiKhoanPanel(int user) {
		super(new BorderLayout(0, 14));
		this.user = user;
		setBackground(new Color(248, 246, 240));
		setBorder(new EmptyBorder(12, 24, 20, 24));
		JPanel head = new JPanel(new BorderLayout(10, 12));
		head.setOpaque(false);
		JLabel title = new JLabel("Quản lý tài khoản");
		title.setFont(new Font("SansSerif", Font.BOLD, 24));
		head.add(title, BorderLayout.NORTH);
		JPanel line = new JPanel(new GridLayout(1, 3, 10, 0));
		line.setOpaque(false);
		line.add(role);
		line.add(state);
		line.add(search);
		search.setToolTipText("Tìm tên đăng nhập, họ tên hoặc email");
		head.add(line);
		head.add(status, BorderLayout.SOUTH);
		add(head, BorderLayout.NORTH);
		table.setRowHeight(37);
		table.setFont(new Font("SansSerif", Font.PLAIN, 13));
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		table.setShowVerticalLines(false);
		table.setFillsViewportHeight(true);
		table.setSelectionBackground(new Color(220, 237, 223));
		table.setSelectionForeground(new Color(20, 48, 46));
		table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
			public Component getTableCellRendererComponent(JTable t, Object v, boolean select, boolean focus, int r,
					int c) {
				Component p = super.getTableCellRendererComponent(t, v, select, focus, r, c);
				if (!select)
					p.setBackground(r % 2 == 0 ? Color.WHITE : new Color(246, 249, 245));
				setToolTipText(Objects.toString(v, ""));
				return p;
			}
		});
		int[] widths = { 130, 170, 90, 90, 80, 45, 60, 120 };
		for (int i = 0; i < widths.length; i++) {
			table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
			table.getColumnModel().getColumn(i).setMinWidth(30);
		}
		JScrollPane scroll = new JScrollPane(table);
		scroll.setColumnHeaderView(table.getTableHeader());
		add(scroll);
		JPanel bottom = new JPanel(new BorderLayout(0, 10));
		bottom.setOpaque(false);
		detail.setEditable(false);
		detail.setFocusable(false);
		detail.setLineWrap(true);
		detail.setWrapStyleWord(true);
		detail.setFont(new Font("SansSerif", Font.PLAIN, 13));
		detail.setBorder(new EmptyBorder(10, 12, 10, 12));
		bottom.add(new JScrollPane(detail));
		JPanel buttons = new JPanel(new GridLayout(0, 3, 8, 8));
		buttons.setOpaque(false);
		for (JButton b : new JButton[] { add, edit, warn, lock, unlock, remove, pass, history, refresh })
			buttons.add(b);
		bottom.add(buttons, BorderLayout.SOUTH);
		add(bottom, BorderLayout.SOUTH);
		add.addActionListener(e -> form(null));
		edit.addActionListener(e -> {
			TaiKhoan t = selected();
			if (t != null)
				form(t);
		});
		warn.addActionListener(e -> action("CANH_BAO", "Cảnh báo"));
		lock.addActionListener(e -> action("KHOA", "Khóa tài khoản"));
		unlock.addActionListener(e -> action("MO_KHOA", "Mở khóa sau xác minh"));
		remove.addActionListener(e -> action("VO_HIEU_HOA", "Vô hiệu hóa, giữ lịch sử"));
		pass.addActionListener(e -> password());
		history.addActionListener(e -> history());
		refresh.addActionListener(e -> lamMoi());
		role.addActionListener(e -> hien());
		state.addActionListener(e -> hien());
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
		status.setText("Đang tải...");
		new SwingWorker<List<TaiKhoan>, Void>() {
			protected List<TaiKhoan> doInBackground() throws Exception {
				return new QuanLyTaiKhoanDAO().lay(user);
			}

			protected void done() {
				try {
					all = get();
					hien();
				} catch (Exception e) {
					bao(e);
				} finally {
					khoa(false);
				}
			}
		}.execute();
	}

	private String key(String s) {
		return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace('đ', 'd')
				.toLowerCase(Locale.ROOT);
	}

	private void hien() {
		model.setRowCount(0);
		List<TaiKhoan> a = new ArrayList<>();
		String[] roles = { "", "NHAN_VIEN", "DOC_GIA", "QUAN_LY" };
		for (TaiKhoan t : all)
			if ((role.getSelectedIndex() == 0 || t.role().equals(roles[role.getSelectedIndex()]))
					&& (state.getSelectedIndex() == 0 || state.getSelectedIndex() == 1 && t.state().equals("HOAT_DONG")
							|| state.getSelectedIndex() == 2 && t.state().equals("KHOA")
							|| state.getSelectedIndex() == 3 && QuanLyTaiKhoanDAO.goiY(t).equals("Cần xem xét"))
					&& key(t.ten() + " " + t.hoTen() + " " + Objects.toString(t.email(), ""))
							.contains(key(search.getText().trim())))
				a.add(t);
		shown = List.copyOf(a);
		for (TaiKhoan t : shown)
			model.addRow(new Object[] { t.ten(), t.hoTen(), tenRole(t.role()),
					t.state().equals("HOAT_DONG") ? "Hoạt động" : "Đã khóa", t.don(), t.huy(), t.hoan(),
					QuanLyTaiKhoanDAO.goiY(t) });
		status.setText(
				shown.size() + " tài khoản · Gợi ý theo 30 ngày gần nhất, không tự kết luận vi phạm hoặc tự khóa.");
		if (!shown.isEmpty())
			table.setRowSelectionInterval(0, 0);
		else
			chiTiet();
		SwingUtilities.invokeLater(() -> {
			if (table.getRowCount() > 0)
				table.scrollRectToVisible(table.getCellRect(0, 0, true));
		});
	}

	private TaiKhoan selected() {
		int i = table.getSelectedRow();
		return i >= 0 && i < shown.size() ? shown.get(i) : null;
	}

	private void chiTiet() {
		TaiKhoan t = selected();
		detail.setText(t == null ? "Chọn tài khoản để xem thông tin."
				: t.ten() + " — " + t.hoTen() + " • " + tenRole(t.role()) + "\nEmail: "
						+ Objects.toString(t.email(), "Chưa có hồ sơ độc giả") + " • Điện thoại: "
						+ Objects.toString(t.phone(), "") + "\nĐịa chỉ hồ sơ: " + Objects.toString(t.address(), "")
						+ "\n30 ngày: " + t.don() + " đơn đặt; " + t.huy() + " đơn hủy; " + t.hoan()
						+ " đơn có yêu cầu trả chưa bị từ chối.\n"
						+ (t.lyDo() == null ? "Chỉ cảnh báo/khóa sau khi đối chiếu lịch sử và lý do cụ thể."
								: "Lý do khóa: " + t.lyDo()));
		detail.setCaretPosition(0);
		khoa(busy);
	}

	private void khoa(boolean yes) {
		busy = yes;
		TaiKhoan t = selected();
		boolean target = !yes && t != null && t.id() != user && !t.role().equals("QUAN_LY");
		add.setEnabled(!yes);
		edit.setEnabled(target);
		warn.setEnabled(target);
		lock.setEnabled(target && t.state().equals("HOAT_DONG"));
		remove.setEnabled(target && t.state().equals("HOAT_DONG"));
		unlock.setEnabled(target && t.state().equals("KHOA"));
		pass.setEnabled(target);
		history.setEnabled(!yes && t != null);
		refresh.setEnabled(!yes);
		role.setEnabled(!yes);
		state.setEnabled(!yes);
		search.setEnabled(!yes);
		table.setEnabled(!yes);
	}

	private void form(TaiKhoan old) {
		if (busy)
			return;
		JTextField login = new JTextField(old == null ? "" : old.ten()),
				name = new JTextField(old == null ? "" : old.hoTen()),
				email = new JTextField(old == null ? "" : Objects.toString(old.email(), "")),
				phone = new JTextField(old == null ? "" : Objects.toString(old.phone(), "")),
				address = new JTextField(old == null ? "" : Objects.toString(old.address(), "")),
				note = new JTextField();
		JPasswordField pwd = new JPasswordField();
		JComboBox<String> r = new JComboBox<>(new String[] { "DOC_GIA", "NHAN_VIEN" });
		if (old != null)
			r.setSelectedItem(old.role());
		login.setEditable(old == null);
		Runnable enabled = () -> {
			boolean has = r.getSelectedItem().equals("DOC_GIA") || old != null && old.docGia() != null;
			email.setEnabled(has);
			phone.setEnabled(has);
			address.setEnabled(has);
		};
		r.addActionListener(e -> enabled.run());
		enabled.run();
		JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));
		String[] labels = { "Tên đăng nhập", "Họ tên", "Vai trò", "Email độc giả", "Điện thoại", "Địa chỉ hồ sơ",
				"Lý do" };
		JComponent[] values = { login, name, r, email, phone, address, note };
		for (int i = 0; i < labels.length; i++) {
			form.add(new JLabel(labels[i]));
			form.add(values[i]);
		}
		if (old == null) {
			form.add(new JLabel("Mật khẩu (chữ + số, ≥6)"));
			form.add(pwd);
		}
		form.setPreferredSize(new Dimension(620, 340));
		while (true) {
			if (JOptionPane.showConfirmDialog(this, form, old == null ? "Thêm tài khoản" : "Cập nhật " + old.ten(),
					JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION)
				return;
			char[] chars = pwd.getPassword();
			try {
				ThongTin x = QuanLyTaiKhoanDAO
						.kiemTra(
								new ThongTin(login.getText(), name.getText(), (String) r.getSelectedItem(),
										email.getText(), phone.getText(), address.getText()),
								old != null && old.docGia() != null);
				if (old == null)
					service.DangKyService.kiemTraMatKhau(chars);
				String why = note.getText();
				if (why.trim().isEmpty())
					throw new IllegalArgumentException("Nhập lý do thay đổi.");
				char[] save = chars.clone();
				run(() -> {
					try {
						new QuanLyTaiKhoanDAO().luu(user, old, x, save, why);
						return "Đã lưu tài khoản.";
					} finally {
						Arrays.fill(save, '\0');
					}
				});
				return;
			} catch (Exception e) {
				JOptionPane.showMessageDialog(this, e.getMessage());
			} finally {
				Arrays.fill(chars, '\0');
				pwd.setText("");
			}
		}
	}

	private void action(String action, String title) {
		TaiKhoan t = selected();
		if (t == null || busy)
			return;
		JTextArea note = new JTextArea(4, 38);
		note.setLineWrap(true);
		note.setWrapStyleWord(true);
		JPanel form = new JPanel(new BorderLayout(0, 10));
		form.add(new JLabel("Lý do xử lý " + t.ten() + ":"), BorderLayout.NORTH);
		form.add(new JScrollPane(note));
		JCheckBox verified = new JCheckBox("Đã đối chiếu thông tin xác minh hợp lệ để mở khóa");
		if (action.equals("MO_KHOA"))
			form.add(verified, BorderLayout.SOUTH);
		if (JOptionPane.showConfirmDialog(this, form, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION)
			return;
		if (action.equals("MO_KHOA") && !verified.isSelected()) {
			JOptionPane.showMessageDialog(this, "Cần xác minh trước khi mở khóa.");
			return;
		}
		String why = note.getText();
		run(() -> {
			new QuanLyTaiKhoanDAO().xuLy(user, t, action, why);
			return "Đã cập nhật tài khoản.";
		});
	}

	private void password() {
		TaiKhoan t = selected();
		if (t == null || busy)
			return;
		JPasswordField p = new JPasswordField();
		JTextField why = new JTextField();
		JPanel form = new JPanel(new GridLayout(2, 2, 8, 8));
		form.add(new JLabel("Mật khẩu mới"));
		form.add(p);
		form.add(new JLabel("Lý do / xác minh"));
		form.add(why);
		if (JOptionPane.showConfirmDialog(this, form, "Đặt lại mật khẩu",
				JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION)
			return;
		char[] chars = p.getPassword();
		try {
			service.DangKyService.kiemTraMatKhau(chars);
		} catch (Exception e) {
			Arrays.fill(chars, '\0');
			JOptionPane.showMessageDialog(this, e.getMessage());
			return;
		}
		String note = why.getText();
		run(() -> {
			try {
				new QuanLyTaiKhoanDAO().doiMatKhau(user, t, chars, note);
				return "Đã đặt lại mật khẩu.";
			} finally {
				Arrays.fill(chars, '\0');
			}
		});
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
					JOptionPane.showMessageDialog(QuanLyTaiKhoanPanel.this, get());
					lamMoi();
				} catch (Exception e) {
					bao(e);
					lamMoi();
				}
			}
		}.execute();
	}

	private void history() {
		TaiKhoan t = selected();
		if (t == null || busy)
			return;
		khoa(true);
		new SwingWorker<String, Void>() {
			protected String doInBackground() throws Exception {
				return new QuanLyTaiKhoanDAO().lichSu(user, t.id());
			}

			protected void done() {
				khoa(false);
				try {
					JTextArea a = new JTextArea(get(), 20, 65);
					a.setEditable(false);
					a.setLineWrap(true);
					a.setWrapStyleWord(true);
					a.setCaretPosition(0);
					JOptionPane.showMessageDialog(QuanLyTaiKhoanPanel.this, new JScrollPane(a), "Lịch sử tài khoản",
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
				: "Kiểm tra MySQL và dữ liệu tài khoản rồi thử lại.");
	}

	private String tenRole(String s) {
		return switch (s) {
		case "QUAN_LY" -> "Quản lý";
		case "NHAN_VIEN" -> "Nhân viên";
		case "DOC_GIA" -> "Độc giả";
		default -> s;
		};
	}
}
