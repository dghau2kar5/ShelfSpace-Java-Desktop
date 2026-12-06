package view;

import dao.TrangDocThuDAO;
import dao.TrangDocThuDAO.Trang;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;
import javax.swing.*;

public class DocThuPanel extends JPanel {
    private List<Trang> sources = List.of();
    private record TrangHienThi(String anh, List<String> dong) {}
    private List<TrangHienThi> pages = List.of();
    private int layoutWidth = -1;
    private int layoutHeight = -1;
    private final Font chuTrang = new Font("Serif", Font.PLAIN, 18);
    private final Map<String, BufferedImage> cache = new HashMap<>();
    private final Map<String, BufferedImage> images = new LinkedHashMap<>();
    private int viTri;
    private int dich;
    private int huong;
    private double tienDo;
    private long batDau;
    private final int thoiGian = 1800;
    private final JLabel dem = new JLabel();
    private final JButton truoc = new JButton("← Trang trước");
    private final JButton sau = new JButton("Trang sau →");
    private final javax.swing.Timer timer;
    private final JPanel giay;

    public DocThuPanel(String noiDung) {
        super(new BorderLayout(0, 12));
        setOpaque(false);
        giay = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                veSach((Graphics2D) g);
            }
        };
        giay.setOpaque(false);
        giay.setPreferredSize(new Dimension(750, 670));
        add(giay);
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 4));
        bar.setOpaque(false);
        bar.add(truoc);
        bar.add(dem);
        bar.add(sau);
        add(bar, BorderLayout.SOUTH);
        timer = new javax.swing.Timer(16, e -> {
            double t = Math.min(1, (System.nanoTime() - batDau) / (thoiGian * 1000000.0));
            tienDo = t * t * (3 - 2 * t);
            if (t >= 1) {
                viTri = dich;
                ((javax.swing.Timer) e.getSource()).stop();
                tienDo = 0;
                capNhat();
            }
            giay.repaint();
        });
        truoc.addActionListener(e -> chuyenTrang(-1));
        sau.addActionListener(e -> chuyenTrang(1));
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("RIGHT"), "sau");
        getActionMap().put("sau", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                chuyenTrang(1);
            }
        });
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("LEFT"), "truoc");
        getActionMap().put("truoc", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                chuyenTrang(-1);
            }
        });
        datTrang(TrangDocThuDAO.tuVanBan(noiDung));
    }

    public void datTrang(List<Trang> input) {
        timer.stop();
        sources = input == null ? List.of() : List.copyOf(input);
        layoutWidth = -1;
        boCuc();
        viTri = 0;
        tienDo = 0;
        cache.clear();
        images.clear();
        capNhat();
        giay.repaint();
    }

    private int soTrang() {
        return Math.max(1, pages.size());
    }

    public void chuyenTrang(int delta) {
        boCuc();
        if (timer.isRunning()) {
            return;
        }
        int next = viTri + (delta > 0 ? 2 : -2);
        if (next < 0 || next >= soTrang()) {
            return;
        }
        huong = delta > 0 ? 1 : -1;
        dich = next;
        tienDo = 0;
        batDau = System.nanoTime();
        truoc.setEnabled(false);
        sau.setEnabled(false);
        timer.start();
    }

    private void capNhat() {
        dem.setText(pages.isEmpty() ? "Chưa có trang đọc thử"
                : "Đọc thử · " + (viTri + 1) + "–" + Math.min(viTri + 2, soTrang()) + " / " + soTrang());
        truoc.setEnabled(viTri > 0);
        sau.setEnabled(viTri + 2 < soTrang());
    }

    // Cung khung anh cho moi trang; khong thay doi theo luong noi dung.
    private int caoAnh(int h) {
        return Math.max(1, (int) ((h - 68) * .70));
    }

    private int dauChu(boolean coAnh, int h) {
        return coAnh ? 24 + caoAnh(h) + 18 : 34;
    }

    private void boCuc() {
        int w = Math.max(80, ((giay.getWidth() > 0 ? giay.getWidth() : 750) - 32) / 2);
        int h = Math.max(100, (giay.getHeight() > 0 ? giay.getHeight() : 670) - 32);
        if (w == layoutWidth && h == layoutHeight) {
            return;
        }
        if (timer.isRunning()) {
            timer.stop();
            viTri = dich;
            tienDo = 0;
        }
        layoutWidth = w;
        layoutHeight = h;
        FontMetrics fm = giay.getFontMetrics(chuTrang);
        int lineHeight = fm.getHeight() + 2;
        List<TrangHienThi> result = new ArrayList<>();
        for (Trang source : sources) {
            String path = Objects.toString(source.anh(), "");
            String text = Objects.toString(source.chu(), "");
            List<String> lines = text.isEmpty() ? List.of() : wrap(text, fm, w - 48);
            int offset = 0;
            boolean first = true;
            do {
                String image = first ? path : "";
                int capacity = Math.max(1, (h - 40 - dauChu(!image.isBlank(), h)) / lineHeight);
                int end = Math.min(lines.size(), offset + capacity);
                result.add(new TrangHienThi(image, List.copyOf(lines.subList(offset, end))));
                offset = end;
                first = false;
            } while (offset < lines.size());
        }
        pages = List.copyOf(result);
        viTri = Math.min(viTri, ((soTrang() - 1) / 2) * 2);
        cache.clear();
        capNhat();
    }

    private List<String> wrap(String text, FontMetrics fm, int width) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1)) {
            if (paragraph.isEmpty()) {
                lines.add("");
                continue;
            }
            int start = 0;
            while (start < paragraph.length()) {
                int end = start;
                int space = -1;
                int used = 0;
                while (end < paragraph.length()) {
                    int next = paragraph.offsetByCodePoints(end, 1);
                    int glyph = fm.stringWidth(paragraph.substring(end, next));
                    if (used + glyph > Math.max(1, width) && end > start) {
                        break;
                    }
                    used += glyph;
                    end = next;
                    if (Character.isWhitespace(paragraph.codePointAt(end - 1))) {
                        space = end;
                    }
                }
                if (end < paragraph.length() && space > start) {
                    end = space;
                }
                lines.add(paragraph.substring(start, end));
                start = end;
            }
        }
        return lines;
    }

    private BufferedImage anh(String path) {
        if (path.isBlank()) {
            return null;
        }
        if (!images.containsKey(path)) {
            if (images.size() >= 4) {
                images.remove(images.keySet().iterator().next());
            }
            images.put(path, BiaSachPanel.docAnh(path));
        }
        return images.get(path);
    }

    private BufferedImage trang(int index, int w, int h) {
        String key = index + ":" + w + ":" + h;
        if (cache.containsKey(key)) {
            return cache.get(key);
        }
        if (cache.size() > 12) {
            cache.clear();
        }
        BufferedImage out = new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(255, 252, 241));
            g.fillRect(0, 0, w, h);
            if (index < soTrang()) {
                TrangHienThi page = pages.isEmpty()
                        ? new TrangHienThi("", List.of("Chưa có nội dung đọc thử.")) : pages.get(index);
                String path = page.anh();
                BufferedImage im = anh(path);
                int imageHeight = caoAnh(h);
                int textY = dauChu(!path.isBlank(), h);
                g.setFont(chuTrang);
                if (im != null) {
                    double scale = Math.min(Math.max(1, w - 36.0) / im.getWidth(),
                            imageHeight / (double) im.getHeight());
                    int iw = Math.max(1, (int) (im.getWidth() * scale));
                    int ih = Math.max(1, (int) (im.getHeight() * scale));
                    g.drawImage(im, (w - iw) / 2, 24, iw, ih, null);
                } else if (!path.isBlank()) {
                    g.setColor(new Color(122, 118, 105));
                    g.drawString("Không đọc được ảnh trang", 24, 48);
                }
                g.setColor(new Color(41, 54, 45));
                int y = textY + g.getFontMetrics().getAscent();
                int lineHeight = g.getFontMetrics().getHeight() + 2;
                for (String line : page.dong()) {
                    g.drawString(line, 24, y);
                    y += lineHeight;
                }
                g.setFont(new Font("SansSerif", Font.PLAIN, 11));
                g.setColor(new Color(122, 118, 105));
                g.drawString("— " + (index + 1) + " —", Math.max(10, w / 2 - 16), h - 18);
            }
        } finally {
            g.dispose();
        }
        cache.put(key, out);
        return out;
    }

    private void veSach(Graphics2D original) {
        boCuc();
        Graphics2D g = (Graphics2D) original.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int pw = Math.max(1, (giay.getWidth() - 32) / 2);
            int h = Math.max(1, giay.getHeight() - 32);
            int x = 16;
            int y = 12;
            int spine = x + pw;
            g.setColor(new Color(53, 66, 52, 35));
            g.fillRoundRect(x + 5, y + 7, pw * 2, h, 12, 12);
            boolean running = timer.isRunning();
            int l = running && huong < 0 ? dich : viTri;
            int r = running && huong > 0 ? dich + 1 : viTri + 1;
            g.drawImage(trang(l, pw, h), x, y, null);
            g.drawImage(trang(r, pw, h), spine, y, null);
            g.setPaint(new GradientPaint(spine - 14, 0, new Color(114, 92, 53, 0),
                    spine, 0, new Color(114, 92, 53, 55)));
            g.fillRect(spine - 14, y, 14, h);
            g.setPaint(new GradientPaint(spine, 0, new Color(114, 92, 53, 55),
                    spine + 14, 0, new Color(114, 92, 53, 0)));
            g.fillRect(spine, y, 14, h);
            if (running) {
                double cos = Math.cos(Math.PI * tienDo);
                int width = Math.max(1, (int) (pw * Math.abs(cos)));
                boolean front = tienDo < .5;
                int page = huong > 0 ? (front ? viTri + 1 : dich) : (front ? viTri : dich + 1);
                int side = huong > 0 ? (front ? 1 : -1) : (front ? -1 : 1);
                int sx = side > 0 ? spine : spine - width;
                double bow = Math.sin(Math.PI * tienDo) * 12;
                Path2D outline = new Path2D.Double();
                outline.moveTo(spine, y);
                outline.lineTo(sx + (side > 0 ? width : 0), y - bow);
                outline.lineTo(sx + (side > 0 ? width : 0), y + h + bow);
                outline.lineTo(spine, y + h);
                outline.closePath();
                Shape clip = g.getClip();
                g.setColor(new Color(255, 249, 229));
                g.fill(outline);
                g.clip(outline);
                g.drawImage(trang(page, pw, h), sx, y, width, h, null);
                g.setColor(new Color(255, 244, 215, (int) (Math.sin(Math.PI * tienDo) * 65)));
                g.fillRect(sx, y, width, h);
                g.setClip(clip);
                g.setColor(new Color(189, 171, 130));
                g.draw(outline);
            }
        } finally {
            g.dispose();
        }
    }

    @Override
    public void removeNotify() {
        timer.stop();
        tienDo = 0;
        capNhat();
        super.removeNotify();
    }
}
