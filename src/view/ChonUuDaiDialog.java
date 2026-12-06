package view;

import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import dao.UuDaiDAO.DanhSachChon;

public class ChonUuDaiDialog extends JDialog {
	public record KetQua(boolean doi, String code) {
	}

	private KetQua result = new KetQua(false, "");

	public ChonUuDaiDialog(Window owner, DanhSachChon data, String current) {
		super(owner, "Chọn mã ưu đãi", ModalityType.APPLICATION_MODAL);
		ChonUuDaiPanel options = new ChonUuDaiPanel(data, current);
		JPanel root = new JPanel(new BorderLayout());
		root.add(options);
		JPanel buttons = new JPanel(new GridLayout(1, 3, 8, 0));
		buttons.setBorder(new EmptyBorder(10, 18, 16, 18));
		JButton close = new JButton("Đóng"), clear = new JButton("Không dùng mã"),
				apply = new JButton("Áp dụng mã đã chọn");
		apply.setEnabled(!data.ma().isEmpty());
		close.addActionListener(e -> dispose());
		clear.addActionListener(e -> {
			result = new KetQua(true, "");
			dispose();
		});
		apply.addActionListener(e -> {
			if (options.maDaChon() == null) {
				JOptionPane.showMessageDialog(this, "Anh tích chọn một mã muốn dùng nhé.");
				return;
			}
			result = new KetQua(true, options.maDaChon());
			dispose();
		});
		buttons.add(close);
		buttons.add(clear);
		buttons.add(apply);
		root.add(buttons, BorderLayout.SOUTH);
		setContentPane(root);
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		GraphicsConfiguration gc = owner == null
				? GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration()
				: owner.getGraphicsConfiguration();
		Rectangle r = gc.getBounds();
		Insets in = Toolkit.getDefaultToolkit().getScreenInsets(gc);
		setSize(Math.min(850, r.width - in.left - in.right - 40), Math.min(700, r.height - in.top - in.bottom - 40));
		setLocationRelativeTo(owner);
	}

	public KetQua ketQua() {
		return result;
	}
}
