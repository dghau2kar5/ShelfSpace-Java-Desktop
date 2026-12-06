package view;

import dao.DatDonDAO;
import dao.DatDonDAO.*;
import service.GiaoHangService;
import java.awt.*;
import java.text.NumberFormat;
import java.util.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.*;

public class ThanhToanDialog extends JDialog {
	private final JTextField ten = new JTextField(), phone = new JTextField(), diaChi = new JTextField(),
			voucher = new JTextField();
	private final JComboBox<String> phuongThuc = new JComboBox<>(
			new String[] { "COD · Trả tiền khi nhận", "Chuyển khoản · Nhân viên xác minh" });
	private final JComboBox<GiaoHangService.Tinh> tinh = new JComboBox<>(
			GiaoHangService.danhSach().toArray(new GiaoHangService.Tinh[0]));
	private final Nguon nguon;

	private final JCheckBox luu = new JCheckBox("Lưu làm địa chỉ giao hàng mặc định", true);
	private final JTextArea bill = new JTextArea();
	private final JButton chonMa = new JButton("Chọn ưu đãi"), boMa = new JButton("Bỏ mã");
	private final JButton tinhTien = new JButton("Tính lại tổng tiền"), dat = new JButton("Xác nhận đặt đơn");
	private BaoGia baoGia;
	private boolean busy;
	private final String token = UUID.randomUUID().toString();
	private final int user;
	private final Runnable thanhCong;

	public ThanhToanDialog(Window owner, int user, Nguon nguon, Runnable thanhCong) {
		super(owner, nguon.muaNgay().isEmpty() ? "Thanh toán sách đã chọn" : "Thanh toán sách mua ngay",
				ModalityType.APPLICATION_MODAL);
		this.user = user;
		this.nguon = nguon;
		this.thanhCong = thanhCong;
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		GraphicsConfiguration gc = owner == null
				? GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration()
				: owner.getGraphicsConfiguration();
		Rectangle screen = gc.getBounds();
		Insets inset = Toolkit.getDefaultToolkit().getScreenInsets(gc);
		setSize(Math.min(790, screen.width - inset.left - inset.right - 32),
				Math.min(790, screen.height - inset.top - inset.bottom - 32));
		setLocationRelativeTo(owner);
		JPanel page = new JPanel(new GridBagLayout());
		page.setBackground(new Color(247, 247, 240));
		page.setBorder(new EmptyBorder(22, 28, 22, 28));
		int row = 0;
		JLabel title = new JLabel("HOÀN TẤT LỰA CHỌN CỦA BẠN");
		title.setFont(new Font("SansSerif", Font.BOLD, 24));
		put(page, title, row++, 2);
		put(page, new JLabel("Người nhận"), row, 1);
		putField(page, ten, row++);
		put(page, new JLabel("Điện thoại"), row, 1);
		putField(page, phone, row++);
		put(page, new JLabel("Số nhà, đường, phường/xã"), row, 1);
		putField(page, diaChi, row++);
		put(page, new JLabel("Tỉnh/thành"), row, 1);
		putField(page, tinh, row++);
		put(page, new JLabel("Thanh toán"), row, 1);
		putField(page, phuongThuc, row++);
		put(page, new JLabel("Mã giảm giá"), row, 1);
		JPanel voucherBox = new JPanel(new BorderLayout(8, 0));
		voucherBox.setOpaque(false);
		voucherBox.add(voucher);
		JPanel voucherTools = new JPanel(new GridLayout(1, 2, 6, 0));
		voucherTools.setOpaque(false);
		voucherTools.add(chonMa);
		voucherTools.add(boMa);
		voucherBox.add(voucherTools, BorderLayout.EAST);
		putField(page, voucherBox, row++);
		luu.setOpaque(false);
		put(page, luu, row++, 2);
		JTextArea note = new JTextArea(
				"Gửi từ Thanh Hóa, Việt Nam. Khoảng cách ước tính theo trung tâm tỉnh/thành, không phải quãng đường đến số nhà. Phí và thời gian là mức mô phỏng BTL. Chuyển khoản hiện mô phỏng BTL, chưa cấu hình tài khoản nhận tiền và không tự xác nhận đã thanh toán.");
		note.setEditable(false);
		note.setLineWrap(true);
		note.setWrapStyleWord(true);
		note.setOpaque(false);
		note.setRows(3);
		put(page, note, row++, 2);
		bill.setEditable(false);
		bill.setLineWrap(true);
		bill.setWrapStyleWord(true);
		bill.setFont(new Font("SansSerif", Font.PLAIN, 15));
		bill.setBorder(new EmptyBorder(12, 12, 12, 12));
		JScrollPane preview = new JScrollPane(bill);
		preview.setPreferredSize(new Dimension(600, 215));
		put(page, preview, row++, 2);
		JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		actions.setOpaque(false);
		JButton cancel = new JButton("Quay lại");
		cancel.addActionListener(e -> {
			if (!busy)
				dispose();
		});
		actions.add(cancel);
		actions.add(tinhTien);
		actions.add(dat);
		put(page, actions, row, 2);
		dat.setEnabled(false);
		dat.setBackground(new Color(29, 85, 61));
		dat.setForeground(Color.WHITE);
		dat.setFont(new Font("SansSerif", Font.BOLD, 14));
		JScrollPane outer = new JScrollPane(page);
		outer.setBorder(null);
		outer.getVerticalScrollBar().setUnitIncrement(24);
		setContentPane(outer);
		voucher.getDocument().addDocumentListener(new DocumentListener() {
			public void insertUpdate(DocumentEvent e) {
				doi();
			}

			public void removeUpdate(DocumentEvent e) {
				doi();
			}

			public void changedUpdate(DocumentEvent e) {
				doi();
			}
		});
		tinh.setSelectedItem(GiaoHangService.tim("Thanh Hóa"));
		tinh.addActionListener(e -> doi());
		voucher.setEditable(false);
		voucher.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		voucher.setToolTipText("Bấm để chọn mã đủ điều kiện cho sách đang mua");
		voucher.addMouseListener(new java.awt.event.MouseAdapter() {
			public void mouseClicked(java.awt.event.MouseEvent e) {
				if (voucher.isEnabled())
					chonUuDai();
			}
		});
		voucher.addActionListener(e -> chonUuDai());
		chonMa.addActionListener(e -> chonUuDai());
		boMa.addActionListener(e -> {
			if (!busy) {
				voucher.setText("");
				taiGia();
			}
		});
		tinhTien.addActionListener(e -> taiGia());
		dat.addActionListener(e -> datDon());
		new SwingWorker<DatDonDAO.DiaChi, Void>() {
			protected DatDonDAO.DiaChi doInBackground() throws Exception {
				return new DatDonDAO().layDiaChi(user);
			}

			protected void done() {
				try {
					var h = get();
					if (h != null) {
						ten.setText(h.ten());
						phone.setText(h.phone());
						diaChi.setText(h.diaChi());
						try {
							tinh.setSelectedItem(GiaoHangService.tim(h.tinh()));
						} catch (IllegalArgumentException ex) {
							tinh.setSelectedIndex(-1);
						}
					}
				} catch (Exception e) {
					bill.setText("Bạn có thể tự nhập địa chỉ nhận hàng.");
				}
				taiGia();
			}
		}.execute();
	}

	private void doi() {
		if (!busy) {
			baoGia = null;
			dat.setEnabled(false);
			bill.setText("Mã hoặc tỉnh/thành đã đổi. Bấm Tính lại tổng tiền.");
		}
	}

	private String tien(java.math.BigDecimal n) {
		return NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(n) + " đ";
	}

	private void khoa(boolean b) {
		busy = b;
		tinhTien.setEnabled(!b);
		chonMa.setEnabled(!b);
		boMa.setEnabled(!b);
		dat.setEnabled(!b && baoGia != null);
		voucher.setEnabled(!b);
		tinh.setEnabled(!b);
		phuongThuc.setEnabled(!b);
		ten.setEditable(!b);
		phone.setEditable(!b);
		diaChi.setEditable(!b);
		luu.setEnabled(!b);
		setDefaultCloseOperation(b ? DO_NOTHING_ON_CLOSE : DISPOSE_ON_CLOSE);
	}

	private void chonUuDai() {
		if (busy)
			return;
		GiaoHangService.Tinh selected = (GiaoHangService.Tinh) tinh.getSelectedItem();
		if (selected == null) {
			JOptionPane.showMessageDialog(this, "Chọn tỉnh/thành nhận hàng trước nhé.");
			return;
		}
		String province = selected.ten(), current = voucher.getText().trim().toUpperCase(Locale.ROOT);
		khoa(true);
		new SwingWorker<dao.UuDaiDAO.DanhSachChon, Void>() {
			protected dao.UuDaiDAO.DanhSachChon doInBackground() throws Exception {
				return new dao.UuDaiDAO().hopLe(user, province, nguon);
			}

			protected void done() {
				khoa(false);
				try {
					var data = get();
					ChonUuDaiDialog dialog = new ChonUuDaiDialog(ThanhToanDialog.this, data, current);
					dialog.setVisible(true);
					var result = dialog.ketQua();
					if (result.doi()) {
						voucher.setText(result.code());
						taiGia();
					}
				} catch (Exception e) {
					bao(e);
				}
			}
		}.execute();
	}

	private void taiGia() {
		if (busy)
			return;
		String code = voucher.getText();
		GiaoHangService.Tinh selected = (GiaoHangService.Tinh) tinh.getSelectedItem();
		if (selected == null) {
			JOptionPane.showMessageDialog(this, "Chọn tỉnh/thành nhận hàng.");
			return;
		}
		String province = selected.ten();
		khoa(true);
		bill.setText("Đang kiểm tra giỏ, kho và mã giảm giá...");
		new SwingWorker<BaoGia, Void>() {
			protected BaoGia doInBackground() throws Exception {
				return new DatDonDAO().baoGia(user, code, province, nguon);
			}

			protected void done() {
				try {
					baoGia = get();
					StringBuilder b = new StringBuilder();
					for (Dong d : baoGia.dong())
						b.append(d.ten()).append(" × ").append(d.soLuong()).append(" • ")
								.append(tien(d.gia().multiply(java.math.BigDecimal.valueOf(d.soLuong())))).append("\n");
					b.append("\nTiền sách: ").append(tien(baoGia.tienHang())).append("\nGiảm: ")
							.append(tien(baoGia.giam())).append("\nGiao hàng: ").append(tien(baoGia.phi()))
							.append("\nTỔNG: ").append(tien(baoGia.tong())).append("\nThanh Hóa → ")
							.append(baoGia.tinh()).append(" • ~").append(baoGia.km()).append(" km (ước tính)\nDự kiến ")
							.append(baoGia.ngay()).append(" ngày (mô phỏng)");
					bill.setText(b.toString());
					bill.setCaretPosition(0);
				} catch (Exception e) {
					baoGia = null;
					bill.setText("Chưa có báo giá hợp lệ. Kiểm tra giỏ, mã giảm giá rồi tính lại.");
					bao(e);
				} finally {
					khoa(false);
				}
			}
		}.execute();
	}

	private void datDon() {
		if (busy || baoGia == null)
			return;
		ThongTin info = new ThongTin(ten.getText(), phone.getText(), diaChi.getText(),
				tinh.getSelectedItem() == null ? "" : ((GiaoHangService.Tinh) tinh.getSelectedItem()).ten(),
				phuongThuc.getSelectedIndex() == 0 ? "COD" : "CHUYEN_KHOAN", luu.isSelected());
		try {
			DatDonDAO.kiemTra(info);
		} catch (Exception e) {
			bao(e);
			return;
		}
		BaoGia quote = baoGia;
		khoa(true);
		new SwingWorker<String, Void>() {
			protected String doInBackground() throws Exception {
				return new DatDonDAO().dat(user, info, quote, token);
			}

			protected void done() {
				try {
					String ma = get();
					JOptionPane.showMessageDialog(ThanhToanDialog.this,
							"Đã tạo đơn " + ma + "\nBạn có thể xem chi tiết tại Đơn hàng của tôi.");
					dispose();
					thanhCong.run();
				} catch (Exception e) {
					bao(e);
				} finally {
					khoa(false);
				}
			}
		}.execute();
	}

	private void bao(Throwable e) {
		while (e.getCause() != null)
			e = e.getCause();
		String message = e instanceof IllegalArgumentException ? e.getMessage()
				: "Chưa thực hiện được. Kiểm tra CSDL rồi thử lại; giữ nguyên cửa sổ này để tránh tạo đơn mới.";
		JOptionPane.showMessageDialog(this, message, "Thông báo", JOptionPane.INFORMATION_MESSAGE);
	}

	private static void put(JPanel p, Component item, int row, int span) {
		GridBagConstraints c = new GridBagConstraints();
		c.gridx = 0;
		c.gridy = row;
		c.gridwidth = span;
		c.weightx = span == 2 ? 1 : 0;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.insets = new Insets(0, 0, 10, 12);
		p.add(item, c);
	}

	private static void putField(JPanel p, Component item, int row) {
		GridBagConstraints c = new GridBagConstraints();
		c.gridx = 1;
		c.gridy = row;
		c.weightx = 1;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.insets = new Insets(0, 0, 10, 0);
		p.add(item, c);
	}
}
