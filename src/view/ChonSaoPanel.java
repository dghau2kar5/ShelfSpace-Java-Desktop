package view;

import java.awt.*;
import java.awt.geom.Path2D;
import javax.swing.*;

public class ChonSaoPanel extends JPanel {
	private int sao;
	private final JButton[] nuts = new JButton[5];
	private final JLabel chu = new JLabel("Chọn số sao của bạn");

	public ChonSaoPanel() {
		super(new FlowLayout(FlowLayout.LEFT, 4, 0));
		setOpaque(false);
		for (int i = 0; i < 5; i++) {
			final int n = i + 1;
			JButton b = new JButton();
			b.setPreferredSize(new Dimension(38, 38));
			b.setBorderPainted(false);
			b.setContentAreaFilled(false);
			b.setFocusPainted(true);
			b.setToolTipText(n + " sao");
			b.getAccessibleContext().setAccessibleName(n + " sao");
			b.addActionListener(e -> datSao(n));
			nuts[i] = b;
			add(b);
		}
		add(chu);
		datSao(0);
	}

	public int laySao() {
		return sao;
	}

	public void datSao(int n) {
		sao = Math.max(0, Math.min(5, n));
		for (int i = 0; i < 5; i++) {
			final Color color = i < sao ? new Color(231, 165, 43) : new Color(206, 213, 206);
			nuts[i].setIcon(new Icon() {
				public int getIconWidth() {
					return 28;
				}

				public int getIconHeight() {
					return 28;
				}

				public void paintIcon(Component c, Graphics gg, int x, int y) {
					Graphics2D g = (Graphics2D) gg.create();
					g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
					Path2D p = new Path2D.Double();
					for (int j = 0; j < 10; j++) {
						double a = -Math.PI / 2 + j * Math.PI / 5, r = j % 2 == 0 ? 13 : 6;
						double xx = x + 14 + Math.cos(a) * r, yy = y + 14 + Math.sin(a) * r;
						if (j == 0)
							p.moveTo(xx, yy);
						else
							p.lineTo(xx, yy);
					}
					p.closePath();
					g.setColor(color);
					g.fill(p);
					g.dispose();
				}
			});
		}
		chu.setText(sao == 0 ? "Chọn số sao của bạn" : sao + " / 5 sao");
	}
}
