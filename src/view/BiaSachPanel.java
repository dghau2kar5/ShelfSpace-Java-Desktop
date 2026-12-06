package view;

import model.SachKhamPha;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import javax.swing.*;

public class BiaSachPanel extends JPanel {
    private final SachKhamPha sach;
    private BufferedImage anh;
    private SwingWorker<BufferedImage, Void> taiAnh;

    public BiaSachPanel(SachKhamPha sach, BufferedImage anh) {
        this.sach = sach;
        this.anh = anh;
        setPreferredSize(new Dimension(180, 220));
        setBackground(new Color(248, 246, 240));
        if (anh == null && sach.anhBia() != null && !sach.anhBia().isBlank()) {
            taiAnh = new SwingWorker<BufferedImage, Void>() {
                @Override
                protected BufferedImage doInBackground() {
                    return docAnh(sach.anhBia());
                }

                @Override
                protected void done() {
                    // Khong ghi de anh moi neu doiAnh da duoc goi khi dang tai.
                    if (isCancelled() || taiAnh != this) {
                        return;
                    }
                    taiAnh = null;
                    try {
                        BufferedImage loaded = get();
                        if (loaded != null) {
                            BiaSachPanel.this.anh = loaded;
                            repaint();
                        }
                    } catch (Exception error) {
                        // Giu bia minh hoa khi tep anh khong doc duoc.
                    }
                }
            };
            taiAnh.execute();
        }
    }

    public void doiAnh(BufferedImage anh) {
        if (taiAnh != null) {
            taiAnh.cancel(true);
            taiAnh = null;
        }
        this.anh = anh;
        repaint();
    }

    public static BufferedImage docAnh(String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        try {
            File file = new File(path);
            if (file.isFile()) {
                return ImageIO.read(file);
            }
            String resource = path.startsWith("/") ? path : "/" + path;
            var url = BiaSachPanel.class.getResource(resource);
            return url == null ? null : ImageIO.read(url);
        } catch (Exception error) {
            return null;
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int maxW = Math.max(1, getWidth() - 28);
            int maxH = Math.max(1, getHeight() - 24);
            if (anh != null) {
                double ratio = Math.min((double) maxW / anh.getWidth(),
                        (double) maxH / anh.getHeight());
                int w = Math.max(1, (int) (anh.getWidth() * ratio));
                int h = Math.max(1, (int) (anh.getHeight() * ratio));
                g.drawImage(anh, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
                return;
            }
            int w = Math.min(maxW, 160);
            int h = Math.min(maxH, 205);
            int x = (getWidth() - w) / 2;
            int y = (getHeight() - h) / 2;
            int index = Math.floorMod(sach.maTheLoai().hashCode(), 4);
            Color[] colors = {
                new Color(20, 65, 57), new Color(86, 59, 84),
                new Color(47, 77, 112), new Color(133, 76, 52)
            };
            g.setColor(new Color(0, 0, 0, 25));
            g.fillRoundRect(x + 5, y + 6, w, h, 8, 8);
            g.setPaint(new GradientPaint(x, y, colors[index], x + w, y + h, colors[index].brighter()));
            g.fillRoundRect(x, y, w, h, 8, 8);
            g.setColor(new Color(225, 179, 91));
            g.fillRect(x + 8, y + 12, 3, h - 24);
            g.setFont(new Font("SansSerif", Font.BOLD, 14));
            g.setColor(Color.WHITE);
            FontMetrics fm = g.getFontMetrics();
            String line = "";
            int yy = y + 50;
            for (String word : sach.tenTaiLieu().split("\\s+")) {
                if (fm.stringWidth(line + word) > w - 36 && !line.isEmpty()) {
                    g.drawString(line, x + 20, yy);
                    yy += 20;
                    line = "";
                }
                if (yy > y + h - 55) {
                    break;
                }
                line += word + " ";
            }
            if (yy <= y + h - 55) {
                g.drawString(line, x + 20, yy);
            }
            g.setFont(new Font("SansSerif", Font.PLAIN, 10));
            g.setColor(new Color(225, 211, 172));
            g.drawString("BÌA MINH HỌA", x + 20, y + h - 22);
        } finally {
            g.dispose();
        }
    }
}
