package view;

import java.awt.*;
import javax.swing.*;

/** Luoi luon bam chieu rong viewport, khong phu thuoc do dai ten sach. */
public class LuoiSachPanel extends JPanel implements Scrollable {
	public LuoiSachPanel() {
		setOpaque(false);
		setLayout(new GridLayout(0, 1, 16, 16));
		setMinimumSize(new Dimension(0, 0));
	}

	@Override
	public void doLayout() {
		int w = getWidth();
		((GridLayout) getLayout()).setColumns(Math.max(1, (w + 16) / 256));
		super.doLayout();
	}

	@Override
	public Dimension getPreferredSize() {
		int w = getParent() instanceof JViewport ? getParent().getWidth() : 800;
		int cols = Math.max(1, (w + 16) / 256);
		int rows = (getComponentCount() + cols - 1) / cols;
		return new Dimension(w, Math.max(1, rows * 625 + Math.max(0, rows - 1) * 16));
	}

	public Dimension getPreferredScrollableViewportSize() {
		return new Dimension(800, 600);
	}

	public int getScrollableUnitIncrement(Rectangle r, int o, int d) {
		return 24;
	}

	public int getScrollableBlockIncrement(Rectangle r, int o, int d) {
		return Math.max(24, r.height - 48);
	}

	public boolean getScrollableTracksViewportWidth() {
		return true;
	}

	public boolean getScrollableTracksViewportHeight() {
		return false;
	}
}
