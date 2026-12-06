package view;

import dao.GioSachDAO;
import java.awt.*;
import javax.swing.*;

public class ChonMuaSachPanel extends JPanel {
	private final JSpinner qty = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
	private final JButton add = new JButton("Thêm vào giỏ"), like = new JButton("Lưu yêu thích");
	private final JTextArea status = new JTextArea(2, 20);
	private boolean busy;
	private final boolean coTon;

	public ChonMuaSachPanel(int user, String book, int ton) {
		super(new BorderLayout(0, 8));
		coTon = ton > 0;
		setOpaque(false);
		JPanel bar = new JPanel(new GridLayout(2, 1, 0, 8));
		bar.setOpaque(false);
		JPanel quantity = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
		quantity.setOpaque(false);
		quantity.add(new JLabel("Số lượng:"));
		qty.setPreferredSize(new Dimension(64, 30));
		quantity.add(qty);
		bar.add(quantity);
		JPanel buttons = new JPanel(new GridLayout(1, 2, 8, 0));
		buttons.setOpaque(false);
		buttons.add(add);
		buttons.add(like);
		bar.add(buttons);
		add(bar);
		status.setEditable(false);
		status.setOpaque(false);
		status.setLineWrap(true);
		status.setWrapStyleWord(true);
		add(status, BorderLayout.SOUTH);
		add.setEnabled(false);
		like.setEnabled(false);
		new SwingWorker<Boolean, Void>() {
			protected Boolean doInBackground() throws Exception {
				return new GioSachDAO().coQuyen(user);
			}

			protected void done() {
				try {
					boolean ok = get();
					add.setEnabled(ok && ton > 0);
					like.setEnabled(ok);
				} catch (Exception e) {
					status.setText("Chưa kiểm tra được tài khoản. Hãy mở lại sách sau.");
				}
			}
		}.execute();
		add.addActionListener(e -> {
			try {
				qty.commitEdit();
				int n = (Integer) qty.getValue();
				gui(() -> new GioSachDAO().luuGio(user, book, n, true), "Đã thêm vào giỏ sách.");
			} catch (java.text.ParseException ex) {
				status.setText("Nhập số lượng nguyên từ 1 đến 999.");
			}
		});
		like.addActionListener(e -> gui(() -> new GioSachDAO().yeuThich(user, book), "Đã lưu vào yêu thích."));
	}

	private interface Viec {
		void run() throws Exception;
	}

	private void gui(Viec action, String message) {
		if (busy)
			return;
		busy = true;
		add.setEnabled(false);
		like.setEnabled(false);
		status.setText("Đang lưu...");
		new SwingWorker<Void, Void>() {
			protected Void doInBackground() throws Exception {
				action.run();
				return null;
			}

			protected void done() {
				busy = false;
				add.setEnabled(coTon);
				like.setEnabled(true);
				try {
					get();
					status.setText(message);
				} catch (Exception e) {
					Throwable t = e;
					while (t.getCause() != null)
						t = t.getCause();
					status.setText(t instanceof IllegalArgumentException ? t.getMessage()
							: "Chưa lưu được. Kiểm tra kết nối CSDL.");
				}
			}
		}.execute();
	}
}
