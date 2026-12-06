package view;

import dao.HoanTraDAO;
import dao.HoanTraDAO.Sach;
import java.awt.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

public class HoanTraDialog extends JDialog {
	private final int user;
	private final String order;
	private final Runnable done;
	private final JComboBox<Sach> book = new JComboBox<>();
	private final JSpinner qty = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
	private final JComboBox<String> reason = new JComboBox<>(
			new String[] { "Sách hư hỏng", "Giao sai sách", "Thiếu / lỗi trang in", "Khác" });
	private final JTextArea note = new JTextArea(3, 35);
	private final JTextField image = new JTextField();
	private final JButton send = new JButton("Gửi yêu cầu"), choose = new JButton("Chọn ảnh");
	private final JLabel status = new JLabel("Đang tải sách...");
	private final HoanTraPanel history;

	public HoanTraDialog(Window owner, int user, String order, Runnable done) {
		super(owner, "Hoàn trả đơn " + order, ModalityType.APPLICATION_MODAL);
		this.user = user;
		this.order = order;
		this.done = done;
		history = new HoanTraPanel(user, false, order);
		JPanel root = new JPanel(new BorderLayout(0, 14));
		root.setBorder(new EmptyBorder(14, 18, 18, 18));
		JPanel form = new JPanel(new GridBagLayout());
		addRow(form, "Sách cần trả", book, 0);
		addRow(form, "Số lượng", qty, 1);
		addRow(form, "Lý do", reason, 2);
		note.setLineWrap(true);
		note.setWrapStyleWord(true);
		addRow(form, "Mô tả cụ thể", new JScrollPane(note), 3);
		JPanel photo = new JPanel(new BorderLayout(8, 0));
		image.setEditable(false);
		photo.add(image);
		photo.add(choose, BorderLayout.EAST);
		addRow(form, "Ảnh (tùy chọn)", photo, 4);
		JPanel foot = new JPanel(new BorderLayout(8, 0));
		foot.add(status);
		foot.add(send, BorderLayout.EAST);
		addRow(form, "", foot, 5);
		root.add(form, BorderLayout.NORTH);
		root.add(history);
		setContentPane(root);
		Dimension size = Toolkit.getDefaultToolkit().getScreenSize();
		setSize(Math.min(1000, size.width - 80), Math.min(820, size.height - 80));
		setLocationRelativeTo(owner);
		send.setEnabled(false);
		choose.addActionListener(e -> {
			JFileChooser fc = new JFileChooser();
			fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Ảnh PNG/JPG", "png", "jpg", "jpeg"));
			if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
				var f = fc.getSelectedFile();
				if (f.length() > 10 * 1024 * 1024) {
					JOptionPane.showMessageDialog(this, "Ảnh tối đa 10 MB.");
					return;
				}
				image.setText(f.getAbsolutePath());
			}
		});
		book.addActionListener(e -> {
			Sach s = (Sach) book.getSelectedItem();
			if (s != null)
				qty.setModel(new SpinnerNumberModel(1, 1, Math.max(1, s.conTra()), 1));
		});
		send.addActionListener(e -> gui());
		tai();
	}

	private void tai() {
		send.setEnabled(false);
		new SwingWorker<List<Sach>, Void>() {
			protected List<Sach> doInBackground() throws Exception {
				return new HoanTraDAO().sach(user, order);
			}

			protected void done() {
				try {
					book.removeAllItems();
					for (Sach s : get())
						if (s.conTra() > 0)
							book.addItem(s);
					send.setEnabled(book.getItemCount() > 0);
					status.setText(book.getItemCount() > 0 ? "Chọn sách và mô tả tình trạng nhận được."
							: "Các sách đã hết số lượng được yêu cầu trả.");
				} catch (Exception e) {
					bao(e);
				}
			}
		}.execute();
	}

	private void gui() {
		Sach s = (Sach) book.getSelectedItem();
		if (s == null)
			return;
		try {
			qty.commitEdit();
		} catch (java.text.ParseException e) {
			JOptionPane.showMessageDialog(this, "Số lượng không hợp lệ.");
			return;
		}
		String detail = note.getText().trim();
		if (detail.isEmpty()) {
			JOptionPane.showMessageDialog(this, "Vui lòng nhập mô tả cụ thể để nhân viên kiểm tra.");
			return;
		}
		String why = reason.getSelectedItem() + ": " + detail;
		int q = (Integer) qty.getValue();
		String path = image.getText();
		send.setEnabled(false);
		new SwingWorker<Void, Void>() {
			protected Void doInBackground() throws Exception {
				new HoanTraDAO().gui(user, order, s.ma(), q, why, path);
				return null;
			}

			protected void done() {
				try {
					get();
					note.setText("");
					image.setText("");
					history.lamMoi();
					HoanTraDialog.this.done.run();
					tai();
					JOptionPane.showMessageDialog(HoanTraDialog.this,
							"Đã gửi yêu cầu. Theo dõi kết quả ở phần bên dưới.");
				} catch (Exception e) {
					bao(e);
					send.setEnabled(book.getItemCount() > 0);
				}
			}
		}.execute();
	}

	private void bao(Throwable e) {
		while (e.getCause() != null)
			e = e.getCause();
		status.setText("Chưa tải / gửi được.");
		JOptionPane.showMessageDialog(this,
				e instanceof IllegalArgumentException ? e.getMessage() : "Kiểm tra MySQL và SQL bản 08.");
	}

	private void addRow(JPanel p, String title, JComponent item, int row) {
		GridBagConstraints c = new GridBagConstraints();
		c.gridx = 0;
		c.gridy = row;
		c.insets = new Insets(4, 0, 4, 14);
		c.anchor = GridBagConstraints.WEST;
		p.add(new JLabel(title), c);
		c.gridx = 1;
		c.weightx = 1;
		c.fill = GridBagConstraints.HORIZONTAL;
		p.add(item, c);
	}
}
