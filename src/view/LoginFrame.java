package view;

import model.NguoiDung;
import service.DangNhapService;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.concurrent.ExecutionException;

import javax.swing.*;
import javax.swing.border.EmptyBorder;

public class LoginFrame extends JFrame {
	private static final Color XANH = new Color(20, 48, 46);
	private static final Color VANG = new Color(225, 179, 91);
	private static final Color GIAY = new Color(248, 246, 240);
	private static final Color CHU = new Color(36, 53, 51);

	private final JTextField tenDangNhap = new JTextField();
	private final JPasswordField matKhau = new JPasswordField();
	private final JButton dangNhap = new JButton("ĐĂNG NHẬP");
	private final JLabel thongBao = new JLabel(" ");
	private final DangNhapService service = new DangNhapService();

	private final char kyTuAn;
	private boolean dangXuLy;

	public LoginFrame() {
		setTitle("QuanLyThuVien - Đăng nhập");
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setSize(1000, 640);
		setMinimumSize(new Dimension(850, 560));
		setLocationRelativeTo(null);

		kyTuAn = matKhau.getEchoChar();

		JPanel nen = new JPanel(new GridLayout(1, 2));
		nen.add(new KeSachPanel());
		nen.add(taoFormDangNhap());
		setContentPane(nen);

		dangNhap.addActionListener(e -> xuLyDangNhap());
		getRootPane().setDefaultButton(dangNhap);
		SwingUtilities.invokeLater(tenDangNhap::requestFocusInWindow);
	}

	private JPanel taoFormDangNhap() {
		JPanel khung = new JPanel(new GridBagLayout());
		khung.setBackground(GIAY);
		khung.setBorder(new EmptyBorder(35, 40, 35, 40));

		JPanel form = new JPanel();
		form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
		form.setOpaque(false);

		JLabel nhan = taoNhan("LIBRARY MANAGEMENT", 12, VANG);
		JLabel tieuDe = taoNhan("Chào mừng trở lại", 28, CHU);
		JLabel moTa = taoNhan("Đăng nhập để mở không gian thư viện của bạn.", 13, new Color(104, 116, 112));

		form.add(nhan);
		form.add(Box.createVerticalStrut(14));
		form.add(tieuDe);
		form.add(Box.createVerticalStrut(8));
		form.add(moTa);
		form.add(Box.createVerticalStrut(32));

		form.add(taoNhan("Tên đăng nhập hoặc email", 14, CHU));
		form.add(Box.createVerticalStrut(8));
		trangTriO(tenDangNhap);
		form.add(tenDangNhap);

		form.add(Box.createVerticalStrut(18));
		form.add(taoNhan("Mật khẩu", 14, CHU));
		form.add(Box.createVerticalStrut(8));
		trangTriO(matKhau);
		form.add(matKhau);

		JCheckBox hienMatKhau = new JCheckBox("Hiện mật khẩu");
		hienMatKhau.setOpaque(false);
		hienMatKhau.setForeground(CHU);
		hienMatKhau.setFont(new Font("SansSerif", Font.PLAIN, 13));
		hienMatKhau.setAlignmentX(Component.LEFT_ALIGNMENT);
		hienMatKhau.addActionListener(e -> matKhau.setEchoChar(hienMatKhau.isSelected() ? '\0' : kyTuAn));

		form.add(Box.createVerticalStrut(10));
		form.add(hienMatKhau);
		form.add(Box.createVerticalStrut(22));

		dangNhap.setFont(new Font("SansSerif", Font.BOLD, 14));
		dangNhap.setForeground(Color.WHITE);
		dangNhap.setBackground(XANH);
		dangNhap.setOpaque(true);
		dangNhap.setContentAreaFilled(true);
		dangNhap.setBorderPainted(false);
		dangNhap.setFocusPainted(false);
		dangNhap.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		dangNhap.setAlignmentX(Component.LEFT_ALIGNMENT);
		dangNhap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
		dangNhap.setPreferredSize(new Dimension(360, 48));

		dangNhap.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseEntered(MouseEvent e) {
				if (dangNhap.isEnabled()) {
					dangNhap.setBackground(new Color(38, 79, 71));
				}
			}

			@Override
			public void mouseExited(MouseEvent e) {
				dangNhap.setBackground(XANH);
			}
		});

		form.add(dangNhap);
		form.add(Box.createVerticalStrut(12));

		thongBao.setFont(new Font("SansSerif", Font.PLAIN, 12));
		thongBao.setForeground(new Color(177, 55, 55));
		thongBao.setAlignmentX(Component.LEFT_ALIGNMENT);
		form.add(thongBao);

		form.add(Box.createVerticalStrut(25));
		form.add(taoNhan("Tài liệu • Kệ sách • Mua sắm • Ngân sách", 12, new Color(117, 125, 120)));

		form.add(Box.createVerticalStrut(14));

		JButton dangKyTk = new JButton("Chưa có tài khoản? Đăng ký độc giả");

		dangKyTk.setAlignmentX(Component.LEFT_ALIGNMENT);
		dangKyTk.setForeground(XANH);
		dangKyTk.setFocusPainted(false);
		dangKyTk.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

		dangKyTk.addActionListener(e -> {
			if (dangXuLy) {
				return;
			}

			new DangKyDialog(this, emailDaTao -> {
				tenDangNhap.setText(emailDaTao);
				matKhau.setText("");
				matKhau.requestFocusInWindow();
			}).setVisible(true);
		});

		form.add(dangKyTk);

		khung.add(form);
		return khung;
	}

	private JLabel taoNhan(String noiDung, int kichThuoc, Color mau) {
		JLabel label = new JLabel(noiDung);
		label.setFont(new Font("SansSerif", Font.PLAIN, kichThuoc));
		label.setForeground(mau);
		label.setAlignmentX(Component.LEFT_ALIGNMENT);
		return label;
	}

	private void trangTriO(JTextField field) {
		field.setFont(new Font("SansSerif", Font.PLAIN, 15));
		field.setForeground(CHU);
		field.setBackground(Color.WHITE);
		field.setCaretColor(XANH);
		field.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(217, 221, 211)),
				new EmptyBorder(10, 12, 10, 12)));
		field.setAlignmentX(Component.LEFT_ALIGNMENT);
		field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
		field.setPreferredSize(new Dimension(360, 46));
	}

	private void xuLyDangNhap() {
		if (dangXuLy) {
			return;
		}

		String taiKhoan = tenDangNhap.getText().trim();
		char[] password = matKhau.getPassword();

		if (taiKhoan.isBlank() || password.length == 0) {
			Arrays.fill(password, '\0');
			thongBao.setText("Vui lòng nhập tài khoản và mật khẩu.");
			return;
		}

		dangXuLy = true;
		dangNhap.setEnabled(false);
		dangNhap.setText("ĐANG KẾT NỐI...");
		thongBao.setText(" ");
		tenDangNhap.setEnabled(false);
		matKhau.setEnabled(false);

		SwingWorker<NguoiDung, Void> worker = new SwingWorker<>() {
			@Override
			protected NguoiDung doInBackground() throws Exception {
				try {
					return service.dangNhap(taiKhoan, password);
				} finally {
					Arrays.fill(password, '\0');
				}
			}

			@Override
			protected void done() {
				dangXuLy = false;
				dangNhap.setEnabled(true);
				dangNhap.setText("ĐĂNG NHẬP");
				tenDangNhap.setEnabled(true);
				matKhau.setEnabled(true);

				try {
					NguoiDung nguoiDung = get();
					matKhau.setText("");

					new MainFrame(nguoiDung).setVisible(true);
					dispose();
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					thongBao.setText("Quá trình đăng nhập bị gián đoạn.");
				} catch (ExecutionException e) {
					Throwable loi = e.getCause();

					if (loi instanceof IllegalArgumentException) {
						thongBao.setText(loi.getMessage());
					} else if (loi instanceof SQLException) {
						thongBao.setText("Không kết nối được CSDL. " + "Hãy kiểm tra MySQL/XAMPP.");
					} else {
						thongBao.setText("Đăng nhập gặp lỗi. Vui lòng thử lại.");
					}
				}
			}
		};

		worker.execute();
	}

	private static class KeSachPanel extends JPanel {
		KeSachPanel() {
			setBackground(XANH);
		}

		@Override
		protected void paintComponent(Graphics graphics) {
			super.paintComponent(graphics);
			Graphics2D g = (Graphics2D) graphics.create();

			try {
				g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

				int w = getWidth();
				int h = getHeight();

				g.setPaint(new GradientPaint(0, 0, XANH, w, h, new Color(37, 77, 66)));
				g.fillRect(0, 0, w, h);

				g.setColor(new Color(255, 255, 255, 12));
				g.fillOval(w - 180, -80, 300, 300);
				g.fillOval(-100, h - 230, 280, 280);

				g.setColor(VANG);
				g.setFont(new Font("SansSerif", Font.BOLD, 14));
				g.drawString("QUẢN LÝ THƯ VIỆN", 38, 65);

				g.setColor(GIAY);
				g.setFont(new Font("SansSerif", Font.BOLD, 30));
				g.drawString("Mỗi cuốn sách,", 38, 135);
				g.drawString("một thế giới mới.", 38, 178);

				g.setFont(new Font("SansSerif", Font.PLAIN, 14));
				g.setColor(new Color(204, 220, 209));
				g.drawString("Kết nối tri thức, quản lý nguồn tài liệu.", 38, 220);

				Color[] mauSach = { new Color(222, 173, 90), new Color(181, 102, 86), new Color(115, 159, 144),
						new Color(211, 201, 167), new Color(97, 135, 156) };

				int shelfY = h - 120;
				int bookX = 45;
				int bookWidth = Math.max(24, (w - 100) / 9);

				for (int i = 0; i < 8; i++) {
					int bookHeight = 100 + (i % 3) * 28;
					g.setColor(mauSach[i % mauSach.length]);
					g.fillRoundRect(bookX, shelfY - bookHeight, bookWidth - 6, bookHeight, 5, 5);

					g.setColor(new Color(255, 255, 255, 95));
					g.fillRect(bookX + 5, shelfY - bookHeight + 18, bookWidth - 16, 3);
					bookX += bookWidth;
				}

				g.setColor(new Color(165, 124, 74));
				g.fillRoundRect(30, shelfY, w - 60, 12, 6, 6);

				g.setColor(new Color(204, 220, 209));
				g.setFont(new Font("SansSerif", Font.PLAIN, 12));
				g.drawString("Không gian dành cho những người yêu sách.", 38, h - 40);
			} finally {
				g.dispose();
			}
		}
	}
}