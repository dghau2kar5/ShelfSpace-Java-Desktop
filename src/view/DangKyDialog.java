package view;

import service.DangKyService;
import java.awt.*;
import java.awt.event.*;
import java.util.Arrays;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

public class DangKyDialog extends JDialog {
	private final JTextField hoTen = new JTextField();
	private final JTextField email = new JTextField();
	private final JTextField dienThoai = new JTextField();
	private final JPasswordField matKhau = new JPasswordField();
	private final JPasswordField nhapLai = new JPasswordField();
	private final JLabel thongBao = new JLabel(" ");
	private final JButton dangKy = new JButton("TẠO TÀI KHOẢN ĐỘC GIẢ");
	private final JButton quayLai = new JButton("Quay lại đăng nhập");
	private final Consumer<String> khiThanhCong;
	private boolean dangXuLy;

	public DangKyDialog(Window owner, Consumer<String> khiThanhCong) {
		super(owner, "Đăng ký độc giả", ModalityType.APPLICATION_MODAL);
		this.khiThanhCong = khiThanhCong;
		setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				if (!dangXuLy)
					dispose();
			}
		});
		JPanel form = new JPanel();
		form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
		form.setBackground(new Color(248, 246, 240));
		form.setBorder(new EmptyBorder(24, 30, 24, 30));
		JLabel title = new JLabel("Mở tài khoản, mở thế giới sách");
		title.setFont(new Font("SansSerif", Font.BOLD, 21));
		title.setForeground(new Color(20, 48, 46));
		title.setAlignmentX(Component.LEFT_ALIGNMENT);
		form.add(title);
		form.add(Box.createVerticalStrut(18));
		themO(form, "Họ và tên", hoTen);
		themO(form, "Email dùng để đăng nhập", email);
		themO(form, "Số điện thoại (có thể để trống)", dienThoai);
		themO(form, "Mật khẩu: ít nhất 6 ký tự, có chữ và số", matKhau);
		themO(form, "Nhập lại mật khẩu", nhapLai);
		thongBao.setForeground(new Color(177, 55, 55));
		thongBao.setAlignmentX(Component.LEFT_ALIGNMENT);
		thongBao.setFont(new Font("SansSerif", Font.PLAIN, 12));
		form.add(thongBao);
		form.add(Box.createVerticalStrut(12));
		dangKy.setAlignmentX(Component.LEFT_ALIGNMENT);
		dangKy.setMaximumSize(new Dimension(Integer.MAX_VALUE, 45));
		dangKy.setBackground(new Color(20, 48, 46));
		dangKy.setForeground(Color.WHITE);
		dangKy.setFocusPainted(false);
		dangKy.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		dangKy.addActionListener(e -> xuLyDangKy());
		form.add(dangKy);
		form.add(Box.createVerticalStrut(10));
		quayLai.setAlignmentX(Component.LEFT_ALIGNMENT);
		quayLai.addActionListener(e -> dispose());
		form.add(quayLai);
		setContentPane(form);
		setSize(540, 660);
		setResizable(false);
		setLocationRelativeTo(owner);
		getRootPane().setDefaultButton(dangKy);
	}

	private void themO(JPanel form, String ten, JTextField field) {
		JLabel label = new JLabel(ten);
		label.setFont(new Font("SansSerif", Font.PLAIN, 13));
		label.setAlignmentX(Component.LEFT_ALIGNMENT);
		form.add(label);
		form.add(Box.createVerticalStrut(5));
		field.setFont(new Font("SansSerif", Font.PLAIN, 14));
		field.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(217, 221, 211)),
				new EmptyBorder(8, 10, 8, 10)));
		field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
		field.setAlignmentX(Component.LEFT_ALIGNMENT);
		form.add(field);
		form.add(Box.createVerticalStrut(12));
	}

	private void xuLyDangKy() {
		if (dangXuLy)
			return;
		char[] password = matKhau.getPassword();
		char[] confirm = nhapLai.getPassword();
		boolean khop = Arrays.equals(password, confirm);
		Arrays.fill(confirm, '\0');
		if (!khop) {
			Arrays.fill(password, '\0');
			thongBao.setText("Hai mật khẩu không khớp.");
			return;
		}
		String ten = hoTen.getText();
		String mail = email.getText();
		String phone = dienThoai.getText();
		batTat(false);
		thongBao.setText(" ");
		new SwingWorker<String, Void>() {
			@Override
			protected String doInBackground() throws Exception {
				try {
					return new DangKyService().dangKy(ten, mail, phone, password);
				} finally {
					Arrays.fill(password, '\0');
				}
			}

			@Override
			protected void done() {
				batTat(true);
				matKhau.setText("");
				nhapLai.setText("");
				try {
					String emailDaTao = get();
					JOptionPane.showMessageDialog(DangKyDialog.this,
							"Đăng ký thành công! Bạn có thể đăng nhập bằng email vừa tạo.");
					dispose();
					khiThanhCong.accept(emailDaTao);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					thongBao.setText("Đăng ký bị gián đoạn. Vui lòng thử lại.");
				} catch (ExecutionException e) {
					Throwable cause = e.getCause();
					thongBao.setText(cause instanceof IllegalArgumentException ? cause.getMessage()
							: "Không đăng ký được. Vui lòng kiểm tra kết nối CSDL.");
				}
			}
		}.execute();
	}

	private void batTat(boolean bat) {
		dangXuLy = !bat;
		for (JTextField field : new JTextField[] { hoTen, email, dienThoai, matKhau, nhapLai })
			field.setEnabled(bat);
		dangKy.setEnabled(bat);
		quayLai.setEnabled(bat);
		dangKy.setText(bat ? "TẠO TÀI KHOẢN ĐỘC GIẢ" : "ĐANG ĐĂNG KÝ...");
	}
}
