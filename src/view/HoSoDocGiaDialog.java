package view;

import dao.HoSoDocGiaDAO;
import java.awt.*;
import java.awt.event.*;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

public class HoSoDocGiaDialog extends JDialog {
	private final JTextField hoTen = new JTextField(), email = new JTextField(), phone = new JTextField(),
			diaChi = new JTextField(), tinh = new JTextField();
	private final JLabel thongBao = new JLabel("Đang tải hồ sơ...");
	private final JButton luu = new JButton("Lưu hồ sơ và địa chỉ mặc định");
	private final int maNguoiDung;
	private final Consumer<String> khiLuu;
	private boolean dangXuLy;

	public HoSoDocGiaDialog(Window owner, int maNguoiDung, Consumer<String> khiLuu) {
		super(owner, "Hồ sơ và địa chỉ nhận sách", ModalityType.APPLICATION_MODAL);
		this.maNguoiDung = maNguoiDung;
		this.khiLuu = khiLuu;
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
		form.setBorder(new EmptyBorder(24, 28, 24, 28));
		form.setBackground(new Color(248, 246, 240));
		JLabel title = new JLabel("Thông tin của bạn");
		title.setFont(new Font("SansSerif", Font.BOLD, 23));
		form.add(title);
		form.add(Box.createVerticalStrut(18));
		themO(form, "Họ tên", hoTen);
		themO(form, "Email (không đổi ở màn hình này)", email);
		themO(form, "Điện thoại nhận hàng", phone);
		themO(form, "Số nhà, đường, phường/xã", diaChi);
		themO(form, "Tỉnh/thành phố", tinh);
		email.setEditable(false);
		JLabel note = new JLabel("Địa chỉ chỉ được lưu khi bạn bấm nút Lưu.");
		note.setFont(new Font("SansSerif", Font.PLAIN, 12));
		form.add(note);
		form.add(Box.createVerticalStrut(10));
		thongBao.setForeground(new Color(177, 55, 55));
		form.add(thongBao);
		form.add(Box.createVerticalStrut(16));
		luu.setBackground(new Color(20, 48, 46));
		luu.setForeground(Color.WHITE);
		luu.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
		form.add(luu);
		setContentPane(form);
		setSize(560, 610);
		setLocationRelativeTo(owner);
		setResizable(false);
		luu.addActionListener(e -> luu());
		batTat(false);
		new SwingWorker<HoSoDocGiaDAO.HoSo, Void>() {
			@Override
			protected HoSoDocGiaDAO.HoSo doInBackground() throws Exception {
				return new HoSoDocGiaDAO().lay(maNguoiDung);
			}

			@Override
			protected void done() {
				if (!isDisplayable())
					return;
				dangXuLy = false;
				try {
					var h = get();
					if (h == null)
						throw new IllegalArgumentException("Không có hồ sơ độc giả.");
					hoTen.setText(h.hoTen());
					email.setText(h.email());
					phone.setText(h.soDienThoai());
					diaChi.setText(h.diaChi());
					tinh.setText(h.tinhThanh());
					batTat(true);
					thongBao.setText(" ");
				} catch (Exception e) {
					thongBao.setText("Không tải được hồ sơ. Kiểm tra MySQL/XAMPP.");
				}
			}
		}.execute();
	}

	private void themO(JPanel form, String ten, JTextField field) {
		JLabel l = new JLabel(ten);
		l.setFont(new Font("SansSerif", Font.PLAIN, 13));
		form.add(l);
		form.add(Box.createVerticalStrut(5));
		field.setFont(new Font("SansSerif", Font.PLAIN, 14));
		field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
		form.add(field);
		form.add(Box.createVerticalStrut(14));
	}

	private void batTat(boolean bat) {
		dangXuLy = !bat;
		for (JTextField f : new JTextField[] { hoTen, phone, diaChi, tinh })
			f.setEnabled(bat);
		luu.setEnabled(bat);
	}

	private void luu() {
		String ten = hoTen.getText(), dt = phone.getText(), dc = diaChi.getText(), tt = tinh.getText();
		batTat(false);
		thongBao.setText("Đang lưu...");
		new SwingWorker<Void, Void>() {
			@Override
			protected Void doInBackground() throws Exception {
				new HoSoDocGiaDAO().luu(maNguoiDung, ten, dt, dc, tt);
				return null;
			}

			@Override
			protected void done() {
				batTat(true);
				try {
					get();
					khiLuu.accept(ten.trim());
					JOptionPane.showMessageDialog(HoSoDocGiaDialog.this, "Đã lưu hồ sơ và địa chỉ mặc định.");
					dispose();
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					thongBao.setText("Lưu bị gián đoạn.");
				} catch (ExecutionException e) {
					thongBao.setText(e.getCause() instanceof IllegalArgumentException ? e.getCause().getMessage()
							: "Không lưu được hồ sơ. Kiểm tra kết nối CSDL.");
				}
			}
		}.execute();
	}
}
