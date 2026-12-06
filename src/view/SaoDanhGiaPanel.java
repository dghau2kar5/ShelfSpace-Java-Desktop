package view;

import java.awt.*;
import java.awt.geom.*;
import javax.swing.*;

public class SaoDanhGiaPanel extends JPanel {
	private final double sao;
	private final String chu;

	public SaoDanhGiaPanel(double sao, String chu) {
		this.sao = Math.max(0, Math.min(5, sao));
		this.chu = chu;
		setOpaque(false);
		setPreferredSize(new Dimension(230, 28));
		setToolTipText(String.format(java.util.Locale.ROOT, "%.1f / 5 sao", this.sao));
	}

	protected void paintComponent(Graphics gg) {
		super.paintComponent(gg);
		Graphics2D g = (Graphics2D) gg.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		for (int i = 0; i < 5; i++) {
			Path2D p = new Path2D.Double();
			for (int j = 0; j < 10; j++) {
				double a = -Math.PI / 2 + j * Math.PI / 5, r = j % 2 == 0 ? 9 : 4;
				double x = 11 + i * 22 + Math.cos(a) * r, y = 13 + Math.sin(a) * r;
				if (j == 0)
					p.moveTo(x, y);
				else
					p.lineTo(x, y);
			}
			p.closePath();
			g.setColor(new Color(220, 224, 221));
			g.fill(p);
			Shape clip = g.getClip();
			g.clip(new Rectangle2D.Double(i * 22, 0, 22 * Math.max(0, Math.min(1, sao - i)), 28));
			g.setColor(new Color(231, 165, 43));
			g.fill(p);
			g.setClip(clip);
		}
		g.setColor(new Color(70, 85, 77));
		g.setFont(new Font("SansSerif", Font.PLAIN, 12));
		g.drawString(String.format(java.util.Locale.ROOT, "%.1f", sao) + " • " + chu, 116, 18);
		g.dispose();
	}
}
