package view;
import dao.TheLoaiDAO;
import dao.ThongKeTrangChuDAO;
import model.NguoiDung;
import model.TheLoai;
import java.awt.*;
import java.text.NumberFormat;
import java.time.Year;
import java.util.List;
import java.util.Locale;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.tree.*;
public class MainFrame extends JFrame {
    private static final Color XANH  =  new Color(20, 48, 46);
    private static final Color GIAY  =  new Color(248, 246, 240);
    private NguoiDung nguoiDung;
    private final boolean laDocGia;
    private final JPanel noiDung = new JPanel(new BorderLayout());
    private final JLabel tieuDe = new JLabel("Tổng quan thư viện");
    private final JButton tenBan = new JButton();
    private int lanDieuHuong;

    private boolean oTrangChu = true;
    private KhamPhaPanel khamPha;
    private GioSachPanel gioSach;
    private DonHangPanel donHang;
    private XuLyDonPanel xuLyDon;
    private HoanTraPanel hoanTra;
    private MaGiamGiaPanel maGiamGia;
    private QuanLyTaiKhoanPanel taiKhoan;
    private UuDaiPanel uuDai;

    private boolean dangKiemTra, ketThucPhien;
    private int canhBaoDaXem;
    private final Timer kiemTraPhien = new Timer(15000, e -> kiemTraPhien());
    private JTree menuKe;
    private JComponent trangDangMo;
    private record Ke(String ma, String ten) {
        @Override public String toString() {
            return ten;
        }
    }
    private record TrangChu(ThongKeTrangChuDAO.TongQuan soLieu, List<TheLoai> ke) {
    }
    public MainFrame(NguoiDung nguoiDung) {
        this.nguoiDung = nguoiDung;
        laDocGia = "DOC_GIA".equals(nguoiDung.vaiTro());
        setTitle("QuanLyThuVien - "+nguoiDung.hoTen());
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1280, 850);
        setMinimumSize(new Dimension(1050, 720));
        setLocationRelativeTo(null);
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(GIAY);
        root.add(thanhBen(), BorderLayout.WEST);
        JPanel right = new JPanel(new BorderLayout());
        right.setOpaque(false);
        JPanel header = new JPanel(new BorderLayout(18, 0));
        header.setOpaque(false);
        header.setBorder(new EmptyBorder(22, 28, 18, 28));
        tieuDe.setFont(new Font("SansSerif", Font.BOLD, 25));
        tieuDe.setForeground(XANH);
        header.add(tieuDe);
        JButton refresh = new JButton("Làm mới");
        refresh.addActionListener(e -> lamMoiTrang());
        header.add(refresh, BorderLayout.EAST);
        right.add(header, BorderLayout.NORTH);
        noiDung.setOpaque(false);
        right.add(noiDung);
        root.add(right);
        setContentPane(root);
        trangChu();
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowOpened(java.awt.event.WindowEvent e) {
                kiemTraPhien.start();
                kiemTraPhien();
            }
            public void windowClosed(java.awt.event.WindowEvent e) {
                kiemTraPhien.stop();
                ketThucPhien = true;
            }
        });
    }

    private void kiemTraPhien() {
        if (dangKiemTra || ketThucPhien || !isDisplayable()) return;
        dangKiemTra = true;
        new SwingWorker<dao.QuanLyTaiKhoanDAO.Phien, Void>() {
            protected dao.QuanLyTaiKhoanDAO.Phien doInBackground() throws Exception {
                return new dao.QuanLyTaiKhoanDAO().kiemTraPhien(nguoiDung.maNguoiDung(), nguoiDung.vaiTro(), nguoiDung.matKhauHash());
            }
            protected void done() {
                dangKiemTra = false;
                if (ketThucPhien || !isDisplayable()) return;
                try {
                    var p = get();
                    if (!p.hopLe()) {
                        ketThucPhien = true;
                        kiemTraPhien.stop();
                        lanDieuHuong++;
                        String why  =  p.lyDo() == null
                                ? "Vai trò, mật khẩu hoặc trạng thái tài khoản đã thay đổi. Vui lòng đăng nhập lại."
                                : p.lyDo();
                        JOptionPane.showMessageDialog(MainFrame.this, why, "Thông báo tài khoản", JOptionPane.WARNING_MESSAGE);
                        new LoginFrame().setVisible(true);
                        dispose();
                    } else if (p.canhBao()>canhBaoDaXem && p.noiDung() != null) {
                        canhBaoDaXem = p.canhBao();
                        JOptionPane.showMessageDialog(MainFrame.this, p.noiDung(), "Cảnh báo từ quản lý", JOptionPane.WARNING_MESSAGE);
                    }
                } catch (Exception ex) {
                    tenBan.setToolTipText("Chưa kiểm tra được trạng thái tài khoản: kiểm tra kết nối MySQL.");
                }
            }
        }.execute();
    }

    private JPanel thanhBen() {
        JPanel side = new JPanel(new BorderLayout(0, 20));
        side.setBackground(XANH);
        side.setPreferredSize(new Dimension(240, 0));
        side.setBorder(new EmptyBorder(24, 18, 22, 18));
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        JLabel logo = new JLabel("THƯ VIỆN");
        logo.setFont(new Font("SansSerif", Font.BOLD, 25));
        logo.setForeground(GIAY);
        top.add(logo);
        JLabel sub = new JLabel("Không gian dành cho người yêu sách");
        sub.setForeground(new Color(225, 179, 91));
        sub.setFont(new Font("SansSerif", Font.PLAIN, 11));
        top.add(Box.createVerticalStrut(10));
        top.add(sub);
        top.add(Box.createVerticalStrut(25));
        JButton home = nut("Tổng quan", true);
        home.addActionListener(e -> trangChu());
        top.add(home);
        top.add(Box.createVerticalStrut(12));
        side.add(top, BorderLayout.NORTH);
        JPanel middle = new JPanel();
        middle.setOpaque(false);
        middle.setLayout(new BoxLayout(middle, BoxLayout.Y_AXIS));
        DefaultMutableTreeNode root = new DefaultMutableTreeNode("Menu");
        DefaultMutableTreeNode explore = new DefaultMutableTreeNode(new Ke(null, "Khám phá sách"));
        root.add(explore);
        DefaultTreeModel treeModel = new DefaultTreeModel(root);
        JTree tree = new JTree(treeModel);
        menuKe = tree;
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.setFont(new Font("SansSerif", Font.PLAIN, 13));
        tree.setRowHeight(30);
        tree.setBackground(XANH);
        DefaultTreeCellRenderer renderer = new DefaultTreeCellRenderer();
        renderer.setTextNonSelectionColor(GIAY);
        renderer.setBackgroundNonSelectionColor(XANH);
        renderer.setBackgroundSelectionColor(new Color(56, 88, 75));
        renderer.setTextSelectionColor(Color.WHITE);
        renderer.setLeafIcon(null);
        renderer.setOpenIcon(null);
        renderer.setClosedIcon(null);
        tree.setCellRenderer(renderer);
        tree.addTreeSelectionListener(e -> {
            var selected = tree.getLastSelectedPathComponent();
            if (selected instanceof DefaultMutableTreeNode node && node.getUserObject() instanceof Ke k)moKhamPha(k.ma());
        });
        JScrollPane treeScroll = new JScrollPane(tree);
        treeScroll.setBorder(null);
        treeScroll.getViewport().setBackground(XANH);
        treeScroll.setPreferredSize(new Dimension(200, 210));
        middle.add(treeScroll);
        middle.add(Box.createVerticalStrut(14));
        String[] items = laDocGia?new String[] {
            "Giỏ sách", "Yêu thích", "Đơn hàng của tôi", "Ưu đãi của tôi"
        }
        :
        new String[] {
            "Quản lý tài liệu", "Nhà cung cấp", "Ngân sách",
            "Phiếu nhập sách", "Đơn bán", "Hoàn trả / Hoàn tiền", "Mã giảm giá"
        }
        ;
        for (String item:items) {
            boolean active  =  laDocGia
                    || item.equals("Quản lý tài liệu")
                    || item.equals("Ngân sách")
                    || item.equals("Phiếu nhập sách")
                    || item.equals("Nhà cung cấp") || item.equals("Đơn bán") || item.equals("Hoàn trả / Hoàn tiền") || item.equals("Mã giảm giá");
            JButton b = nut(item, active);
            if (active)b.addActionListener(e -> {
                lanDieuHuong++;
                oTrangChu = false;
                khamPha = null;
                gioSach = null;
                donHang = null;
                xuLyDon = null;
                hoanTra = null;
                maGiamGia = null;
                taiKhoan = null;
                uuDai = null;
                tieuDe.setText(item);
                if (item.equals("Quản lý tài liệu")) {
                    datNoiDung(new TaiLieuPanel(nguoiDung.maNguoiDung()));
                } else if (item.equals("Ngân sách")) {
                    datNoiDung(new NganSachPanel(nguoiDung.maNguoiDung()));
                } else if (item.equals("Phiếu nhập sách")) {
                    datNoiDung(new PhieuNhapPanel(nguoiDung.maNguoiDung()));
                } else if (item.equals("Nhà cung cấp")) {
                    datNoiDung(new NhaCungCapPanel(nguoiDung.maNguoiDung()));
                } else if (item.equals("Ưu đãi của tôi")) {
                    uuDai = new UuDaiPanel(nguoiDung.maNguoiDung());
                    datNoiDung(uuDai);
                } else if (item.equals("Mã giảm giá")) {
                    maGiamGia = new MaGiamGiaPanel(nguoiDung.maNguoiDung());
                    datNoiDung(maGiamGia);
                } else if (item.equals("Hoàn trả / Hoàn tiền")) {
                    hoanTra = new HoanTraPanel(nguoiDung.maNguoiDung(), true, null);
                    datNoiDung(hoanTra);
                } else if (item.equals("Đơn bán")) {
                    xuLyDon = new XuLyDonPanel(nguoiDung.maNguoiDung());
                    datNoiDung(xuLyDon);
                } else if (item.equals("Đơn hàng của tôi")) {
                    donHang = new DonHangPanel(nguoiDung.maNguoiDung());
                    datNoiDung(donHang);
                } else {
                    gioSach = new GioSachPanel(nguoiDung.maNguoiDung(), item.equals("Yêu thích"));
                    datNoiDung(gioSach);
                }
            });
            middle.add(b);
            middle.add(Box.createVerticalStrut(8));
        }
        if ("QUAN_LY".equals(nguoiDung.vaiTro())) {
            JButton accounts = nut("Quản lý tài khoản", true);
            accounts.addActionListener(e -> {
                lanDieuHuong++;
                oTrangChu = false;
                khamPha = null;
                gioSach = null;
                donHang = null;
                xuLyDon = null;
                hoanTra = null;
                maGiamGia = null;
                uuDai = null;
                tieuDe.setText("Quản lý tài khoản");
                taiKhoan = new QuanLyTaiKhoanPanel(nguoiDung.maNguoiDung());
                datNoiDung(taiKhoan);
            });
            middle.add(accounts);
        }
        JScrollPane menuScroll  =  new JScrollPane(middle);
        menuScroll.setBorder(null);
        menuScroll.getViewport().setBackground(XANH);
        menuScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        menuScroll.getVerticalScrollBar().setUnitIncrement(22);
        side.add(menuScroll);
        JPanel bottom = new JPanel();
        bottom.setOpaque(false);
        bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        tenBan.setText(nguoiDung.hoTen());
        tenBan.setAlignmentX(Component.LEFT_ALIGNMENT);
        tenBan.setForeground(GIAY);
        tenBan.setBackground(new Color(37, 70, 62));
        tenBan.setFocusPainted(false);
        tenBan.setEnabled(laDocGia);
        tenBan.setToolTipText(laDocGia?"Bấm để xem và sửa hồ sơ, địa chỉ nhận hàng":nguoiDung.vaiTro());
        tenBan.addActionListener(e -> new HoSoDocGiaDialog(this, nguoiDung.maNguoiDung(), ten -> {
            nguoiDung  =  new NguoiDung(
                    nguoiDung.maNguoiDung(), nguoiDung.tenDangNhap(), nguoiDung.matKhauHash(), ten, nguoiDung.vaiTro(), nguoiDung.trangThai()
            );
            tenBan.setText(ten);
            setTitle("QuanLyThuVien - "+ten);
        }
        ).setVisible(true));
        bottom.add(tenBan);
        bottom.add(Box.createVerticalStrut(12));
        JButton logout = nut("Đăng xuất", true);
        logout.addActionListener(e -> {
            lanDieuHuong++;
            new LoginFrame().setVisible(true);
            dispose();
        });
        bottom.add(logout);
        side.add(bottom, BorderLayout.SOUTH);
        new SwingWorker<List<TheLoai>, Void>() {
            @Override protected List<TheLoai> doInBackground() throws Exception {
                return new TheLoaiDAO().layTatCa();
            }
            @Override protected void done() {
                if (!isDisplayable()) return;
                try {
                    for (TheLoai k : get()) {
                        if ("HOAT_DONG".equals(k.trangThai())) {
                            explore.add(new DefaultMutableTreeNode(
                                    new Ke(k.maTheLoai(), k.tenTheLoai())
                            ));
                        }
                    }
                    treeModel.reload();
                    tree.expandPath(new TreePath(root.getPath()));
                    tree.collapsePath(new TreePath(explore.getPath()));
                } catch (Exception e) {
                    tree.setToolTipText("Chưa tải được kệ. Có thể dùng bộ lọc trong Khám phá sách.");
                }
            }
        }.execute();
        return side;
    }

    private JButton nut(String text, boolean active) {
        JButton b = new JButton(text);
        b.setFont(new Font("SansSerif", Font.PLAIN, 13));
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setBackground(new Color(37, 70, 62));
        b.setForeground(GIAY);
        b.setBorder(new EmptyBorder(10, 12, 10, 12));
        b.setFocusPainted(false);
        b.setEnabled(active);
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        if (active)b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        else b.setToolTipText("Chức năng sẽ được bật ở bước triển khai tiếp theo.");
        return b;
    }

    private void lamMoiTrang() {
        if (oTrangChu) {
            trangChu();
        } else if (trangDangMo instanceof TaiLieuPanel p) {
            p.lamMoi();
        } else if (trangDangMo instanceof NganSachPanel p) {
            p.lamMoi();
        } else if (trangDangMo instanceof PhieuNhapPanel p) {
            p.lamMoi();
        } else if (trangDangMo instanceof NhaCungCapPanel p) {
            p.lamMoi();
        } else if (trangDangMo instanceof UuDaiPanel p) {
            p.lamMoi();
        } else if (trangDangMo instanceof QuanLyTaiKhoanPanel p) {
            p.lamMoi();
        } else if (trangDangMo instanceof MaGiamGiaPanel p) {
            p.lamMoi();
        } else if (trangDangMo instanceof HoanTraPanel p) {
            p.lamMoi();
        } else if (trangDangMo instanceof XuLyDonPanel p) {
            p.lamMoi();
        } else if (trangDangMo instanceof DonHangPanel p) {
            p.lamMoi();
        } else if (trangDangMo instanceof GioSachPanel p) {
            p.lamMoi();
        } else if (trangDangMo instanceof KhamPhaPanel p) {
            p.lamMoi();
        }
    }

    private void datNoiDung(JComponent view) {
        trangDangMo  =  view;
        if (menuKe != null && !(view instanceof KhamPhaPanel))menuKe.clearSelection();
        noiDung.removeAll();
        noiDung.add(view);
        noiDung.revalidate();
        noiDung.repaint();
    }

    private void moKhamPha(String maKe) {
        xuLyDon = null;
        hoanTra = null;
        maGiamGia = null;
        taiKhoan = null;
        uuDai = null;
        donHang = null;
        gioSach = null;
        lanDieuHuong++;
        oTrangChu = false;
        tieuDe.setText("Không gian khám phá sách");
        khamPha = new KhamPhaPanel(maKe, nguoiDung.maNguoiDung());
        datNoiDung(khamPha);
    }

    private void trangChu() {
        xuLyDon = null;
        hoanTra = null;
        maGiamGia = null;
        taiKhoan = null;
        uuDai = null;
        donHang = null;
        gioSach = null;
        int lan = ++lanDieuHuong;
        oTrangChu = true;
        khamPha = null;
        tieuDe.setText(laDocGia?"Không gian đọc của bạn":"Tổng quan thư viện");
        datNoiDung(new JLabel("Đang tải dữ liệu...", SwingConstants.CENTER));
        new SwingWorker<TrangChu, Void>() {
            @Override protected TrangChu doInBackground() throws Exception {
                return new TrangChu(                     new ThongKeTrangChuDAO().lay(laDocGia), new TheLoaiDAO().layTatCa());
            }
            @Override protected void done() {
                if (lan != lanDieuHuong || !isDisplayable()) return;
                try {
                    hienTrangChu(get());
                } catch (Exception e) {
                    datNoiDung(new JLabel(
                            "Không tải được tổng quan. Kiểm tra MySQL/XAMPP rồi bấm Làm mới.", SwingConstants.CENTER
                    ));
                }
            }
        }.execute();
    }

    private void hienTrangChu(TrangChu data) {
        JPanel page = new JPanel();
        page.setLayout(new BoxLayout(page, BoxLayout.Y_AXIS));
        page.setBackground(GIAY);
        page.setBorder(new EmptyBorder(4, 28, 28, 28));
        JPanel intro = new GioiThieuPanel();
        intro.setAlignmentX(Component.LEFT_ALIGNMENT);
        intro.setMaximumSize(new Dimension(Integer.MAX_VALUE, 180));
        page.add(intro);
        page.add(Box.createVerticalStrut(18));
        JPanel stats = new JPanel(new GridLayout(1, 3, 12, 0));
        stats.setOpaque(false);
        stats.add(theSo("ĐẦU SÁCH", data.soLieu().soSach()+""));
        stats.add(theSo("KỆ SÁCH", data.soLieu().soKe()+""));
        stats.add(theSo(laDocGia?"BẢN TÀI LIỆU":"PHIẾU NHẬP", (laDocGia?data.soLieu().soLuong():data.soLieu().soPhieu())+""));
        stats.setMaximumSize(new Dimension(Integer.MAX_VALUE, 100));
        stats.setAlignmentX(Component.LEFT_ALIGNMENT);
        page.add(stats);
        if (!laDocGia) {
            page.add(Box.createVerticalStrut(18));
            JLabel label = new JLabel("Ngân sách năm "+Year.now().getValue());
            label.setFont(new Font("SansSerif", Font.BOLD, 17));
            page.add(label);
            page.add(new JLabel("Khả dụng chỉ tính nguồn đang mở và đã trừ tiền giữ cho phiếu chờ nhập."));
            JPanel money = new JPanel(new GridLayout(1, 3, 12, 0));
            money.setOpaque(false);
            money.add(theSo("ĐƯỢC CẤP", tien(data.soLieu().duocCap())));
            money.add(theSo("ĐÃ SỬ DỤNG", tien(data.soLieu().daDung())));
            money.add(theSo("KHẢ DỤNG", tien(data.soLieu().conLai())));
            money.setMaximumSize(new Dimension(Integer.MAX_VALUE, 100));
            money.setAlignmentX(Component.LEFT_ALIGNMENT);
            page.add(money);
        }
        page.add(Box.createVerticalStrut(24));
        JLabel title = new JLabel("Chọn một kệ để khám phá");
        title.setFont(new Font("SansSerif", Font.BOLD, 20));
        page.add(title);
        page.add(Box.createVerticalStrut(16));
        JPanel shelves = new JPanel(new GridLayout(0, 3, 12, 12));
        shelves.setOpaque(false);
        shelves.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (TheLoai k:data.ke()) if ("HOAT_DONG".equals(k.trangThai())) {
            JButton b = new JButton("<html><b>"+esc(k.tenTheLoai())+"</b><br><br>"+esc(k.viTriKe())+" • Bấm để xem sách</html>");
            b.setBackground(Color.WHITE);
            b.setForeground(XANH);
            b.setFocusPainted(false);
            b.setBorder(new EmptyBorder(20, 16, 20, 16));
            b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.addActionListener(e -> moKhamPha(k.maTheLoai()));
            shelves.add(b);
        }
        page.add(shelves);
        JScrollPane scroll = new JScrollPane(page);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        datNoiDung(scroll);
    }

    private JPanel theSo(String label, String value) {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setBackground(Color.WHITE);
        p.setBorder(new EmptyBorder(18, 18, 18, 18));
        p.add(new JLabel(label), BorderLayout.NORTH);
        JLabel v = new JLabel(value);
        v.setFont(new Font("SansSerif", Font.BOLD, 20));
        v.setForeground(XANH);
        p.add(v);
        return p;
    }

    private String tien(java.math.BigDecimal n) {
        return NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(n)+" đ";
    }

    private static String esc(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static class GioiThieuPanel extends JPanel {
        private double phase;
        private final Timer animation = new Timer(45, e -> {
            phase+=.03;
            repaint();
        });
        GioiThieuPanel() {
            setPreferredSize(new Dimension(800, 180));
        }
        @Override public void addNotify() {
            super.addNotify();
            animation.start();
        }
        @Override public void removeNotify() {
            animation.stop();
            super.removeNotify();
        }
        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D)graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setPaint(new GradientPaint(0, 0, XANH, getWidth(), getHeight(), new Color(53, 91, 70)));
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                g.setColor(new Color(225, 179, 91, 35));
                int x = getWidth()-200+(int)(20*Math.sin(phase));
                g.fillOval(x, -40, 260, 260);
                g.setColor(GIAY);
                g.setFont(new Font("SansSerif", Font.BOLD, 27));
                g.drawString("Mỗi cuốn sách, một thế giới mới.", 24, 62);
                g.setFont(new Font("SansSerif", Font.PLAIN, 14));
                g.drawString("Khám phá kiến thức, đắm mình trong câu chuyện và lưu những cuốn sách bạn yêu.", 24, 100);
                g.setColor(new Color(225, 179, 91));
                g.drawString("Chọn một kệ bên dưới hoặc mở Khám phá sách để bắt đầu.", 24, 135);
            }
            finally {
                g.dispose();
            }
        }
    }
}
