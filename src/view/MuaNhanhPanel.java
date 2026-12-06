package view;

import dao.GioSachDAO;
import dao.DatDonDAO;
import java.awt.*;
import javax.swing.*;

public class MuaNhanhPanel extends JPanel {
	private boolean busy;
	private final JButton buy = new JButton("Mua ngay"), cart = new JButton("Thêm vào giỏ"),
			like = new JButton("Yêu thích");
	private final JLabel status = new JLabel(" ");
	private final boolean muaDuoc;

	public MuaNhanhPanel(int user, String book, int ton, boolean coQuyen, Runnable khiMua) {
		super(new BorderLayout(0, 5));
		setOpaque(false);
		muaDuoc = coQuyen && ton > 0;
		JPanel buttons = new JPanel(new GridLayout(2, 1, 0, 5));
		buttons.setOpaque(false);
		JPanel pair = new JPanel(new GridLayout(1, 2, 5, 0));
		pair.setOpaque(false);
		pair.add(buy);
		pair.add(cart);
		buttons.add(pair);
		buttons.add(like);
		add(buttons);
		status.setFont(new Font("SansSerif", Font.PLAIN, 11));
		add(status, BorderLayout.SOUTH);
		buy.setBackground(new Color(208, 86, 46));
		buy.setForeground(Color.WHITE);
		buy.setEnabled(muaDuoc);
		cart.setEnabled(muaDuoc);
		like.setEnabled(coQuyen);
		buy.addActionListener(e -> {
			if (!busy)
				new ThanhToanDialog(SwingUtilities.getWindowAncestor(this), user, DatDonDAO.Nguon.ngay(book, 1), khiMua)
						.setVisible(true);
		});
		cart.addActionListener(
				e -> gui(() -> new GioSachDAO().luuGio(user, book, 1, true), "Đã thêm 1 cuốn vào giỏ", coQuyen));
		like.addActionListener(e -> gui(() -> new GioSachDAO().yeuThich(user, book), "Đã lưu yêu thích", coQuyen));
	}

	private interface Viec {
		void run() throws Exception;
	}

	private void gui(Viec job, String message, boolean coQuyen) {
		if (busy)
			return;
		busy = true;
		buy.setEnabled(false);
		cart.setEnabled(false);
		like.setEnabled(false);
		new SwingWorker<Void, Void>() {
			protected Void doInBackground() throws Exception {
				job.run();
				return null;
			}

			protected void done() {
				busy = false;
				buy.setEnabled(muaDuoc);
				cart.setEnabled(muaDuoc);
				like.setEnabled(coQuyen);
				try {
					get();
					status.setText(message);
				} catch (Exception e) {
					Throwable t = e;
					while (t.getCause() != null)
						t = t.getCause();
					JOptionPane.showMessageDialog(MuaNhanhPanel.this,
							t instanceof IllegalArgumentException ? t.getMessage() : "Chưa lưu được. Kiểm tra CSDL.");
				}
			}
		}.execute();
	}
}
