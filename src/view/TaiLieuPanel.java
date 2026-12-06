package view;

import dao.TaiLieuDAO;
import dao.TaiLieuDAO.*;
import java.awt.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.text.Normalizer;
import java.time.Year;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

public class TaiLieuPanel extends JPanel {
    private final int user;
    private DanhSach data;
    private List<Sach> shown = List.of();
    private boolean busy;
    private boolean doiKe;
    private final JTextField search = new JTextField();
    private final JComboBox<Object> shelf = new JComboBox<>(new Object[]{"Tất cả kệ"});
    private final JComboBox<String> state = new JComboBox<>(new String[]{"Tất cả", "Đang bán", "Ngừng bán"});
    private final JLabel status = new JLabel("Đang tải...");
    private final JTextArea detail = new JTextArea(5, 30);
    private final JButton add = new JButton("Thêm sách");
    private final JButton edit = new JButton("Sửa thông tin / Trạng thái");
    private final JButton delete = new JButton("Xóa sách");
    private final JButton history = new JButton("Lịch sử thay đổi");
    private final JButton refresh = new JButton("Làm mới");
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Mã", "Tên sách", "Kệ", "Giá bán", "Tồn kho", "Trạng thái"}, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);

    public TaiLieuPanel(int user) {
        super(new BorderLayout(0, 14));
        this.user = user;
        setBackground(new Color(248, 246, 240));
        setBorder(new EmptyBorder(14, 24, 20, 24));
        JPanel header = new JPanel(new BorderLayout(10, 12));
        header.setOpaque(false);
        JLabel title = new JLabel("Quản lý sách • Mỗi kệ, một thế giới");
        title.setFont(new Font("SansSerif", Font.BOLD, 24));
        title.setForeground(new Color(20, 48, 46));
        header.add(title, BorderLayout.NORTH);
        JPanel filters = new JPanel(new GridLayout(1, 2, 8, 0));
        filters.setOpaque(false);
        filters.add(shelf);
        filters.add(state);
        JPanel line = new JPanel(new BorderLayout(10, 0));
        line.setOpaque(false);
        line.add(filters, BorderLayout.WEST);
        line.add(search);
        search.setToolTipText("Tìm không dấu theo mã, tên sách, tác giả hoặc tên kệ");
        header.add(line);
        header.add(status, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
        table.setRowHeight(39);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setShowVerticalLines(false);
        table.setSelectionBackground(new Color(220, 237, 223));
        int[] widths = {95, 280, 155, 110, 70, 100};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            table.getColumnModel().getColumn(i).setMinWidth(35);
        }
        JScrollPane scroll = new JScrollPane(table);
        scroll.setColumnHeaderView(table.getTableHeader());
        add(scroll);
        JPanel bottom = new JPanel(new BorderLayout(0, 10));
        bottom.setOpaque(false);
        detail.setEditable(false);
        detail.setFocusable(false);
        detail.setLineWrap(true);
        detail.setWrapStyleWord(true);
        detail.setFont(new Font("SansSerif", Font.PLAIN, 14));
        detail.setBorder(new EmptyBorder(10, 12, 10, 12));
        bottom.add(new JScrollPane(detail));
        JPanel buttons = new JPanel(new GridLayout(2, 3, 8, 8));
        buttons.setOpaque(false);
        for (JButton b : new JButton[]{add, edit, delete, history, refresh}) {
            buttons.add(b);
        }
        bottom.add(buttons, BorderLayout.SOUTH);
        add(bottom, BorderLayout.SOUTH);
        add.addActionListener(e -> form(null));
        edit.addActionListener(e -> {
            if (selected() != null) {
                form(selected());
            }
        });
        delete.addActionListener(e -> xoaSach());
        history.addActionListener(e -> lichSu());
        refresh.addActionListener(e -> lamMoi());
        shelf.addActionListener(e -> {
            if (!doiKe) {
                hien();
            }
        });
        state.addActionListener(e -> hien());
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                hien();
            }
            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                hien();
            }
            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                hien();
            }
        });
        table.getSelectionModel().addListSelectionListener(e -> chiTiet());
        lamMoi();
    }

    private String key(String text) {
        return Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replace('đ', 'd');
    }

    private String tien(BigDecimal value) {
        return java.text.NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(value) + " đ";
    }

    private Sach selected() {
        int row = table.getSelectedRow();
        return row >= 0 && row < shown.size() ? shown.get(row) : null;
    }

    public void lamMoi() {
        if (busy) {
            return;
        }
        busy = true;
        chiTiet();
        new SwingWorker<DanhSach, Void>() {
            @Override
            protected DanhSach doInBackground() throws Exception {
                return new TaiLieuDAO().lay(user);
            }
            @Override
            protected void done() {
                busy = false;
                try {
                    data = get();
                    Object old = shelf.getSelectedItem();
                    doiKe = true;
                    shelf.removeAllItems();
                    shelf.addItem("Tất cả kệ");
                    for (Ke k : data.ke()) {
                        shelf.addItem(k);
                        if (k.equals(old)) {
                            shelf.setSelectedItem(k);
                        }
                    }
                    doiKe = false;
                    hien();
                } catch (Exception error) {
                    doiKe = false;
                    bao(error);
                }
                chiTiet();
            }
        }.execute();
    }

    private void hien() {
        if (data == null) {
            return;
        }
        String keyword = key(search.getText().trim());
        Object chosen = shelf.getSelectedItem();
        List<Sach> rows = new ArrayList<>();
        for (Sach s : data.sach()) {
            ThongTin t = s.t();
            boolean sameShelf = !(chosen instanceof Ke k) || k.ma().equals(t.ke());
            boolean sameState = state.getSelectedIndex() == 0
                    || state.getSelectedIndex() == 1 && t.trangThai().equals("DANG_BAN")
                    || state.getSelectedIndex() == 2 && t.trangThai().equals("NGUNG_BAN");
            if (sameShelf && sameState && key(t.ma() + " " + t.ten() + " "
                    + t.tacGia() + " " + s.tenKe()).contains(keyword)) {
                rows.add(s);
            }
        }
        shown = List.copyOf(rows);
        model.setRowCount(0);
        for (Sach s : shown) {
            model.addRow(new Object[]{s.t().ma(), s.t().ten(), s.tenKe(), tien(s.t().gia()),
                    s.ton(), s.t().trangThai().equals("DANG_BAN") ? "Đang bán" : "Ngừng bán"});
        }
        status.setText(shown.size() + " sách • Có thể điều chỉnh tồn kho trong Sửa sách • "
                + (data.quanLy() ? "Quản lý" : "Nhân viên"));
        if (!shown.isEmpty()) {
            table.setRowSelectionInterval(0, 0);
        }
        chiTiet();
        SwingUtilities.invokeLater(() -> {
            if (table.getRowCount() > 0) {
                table.scrollRectToVisible(table.getCellRect(0, 0, true));
            }
        });
    }

    private void chiTiet() {
        Sach s = selected();
        add.setEnabled(!busy && data != null && !data.ke().isEmpty());
        edit.setEnabled(!busy && s != null);
        delete.setEnabled(!busy && s != null && data != null && data.quanLy());
        history.setEnabled(!busy && s != null);
        refresh.setEnabled(!busy);
        detail.setText(s == null ? "Chọn sách để xem thông tin." : s.t().ten()
                + " • " + s.t().tacGia() + " • " + s.t().nhaXuatBan() + " • " + s.t().nam()
                + "\nTồn: " + s.ton() + " • Đang giữ: " + s.giu()
                + " • Có thể bán: " + Math.max(0, s.ton() - s.giu())
                + " • Đã bán: " + s.ban() + " • Lượt xem: " + s.xem()
                + "\n" + s.t().soTrang() + " trang / " + s.t().soChap() + " chap"
                + "\n" + s.t().moTa());
        detail.setCaretPosition(0);
    }

    private JTextArea area(String text) {
        JTextArea a = new JTextArea(text, 15, 50);
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        a.setFont(new Font("SansSerif", Font.PLAIN, 15));
        a.setCaretPosition(0);
        return a;
    }

    public static void chonAnh(Component parent, JTextField path) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Ảnh PNG/JPG", "png", "jpg", "jpeg"));
        if (chooser.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        try {
            Path source = chooser.getSelectedFile().toPath();
            if (Files.size(source) > 10 * 1024 * 1024) {
                throw new IllegalArgumentException("Ảnh tối đa 10 MB.");
            }
            String format;
            try (var input = javax.imageio.ImageIO.createImageInputStream(source.toFile())) {
                var readers = javax.imageio.ImageIO.getImageReaders(input);
                if (!readers.hasNext()) {
                    throw new IllegalArgumentException("Không đọc được định dạng ảnh.");
                }
                var reader = readers.next();
                try {
                    reader.setInput(input);
                    format = reader.getFormatName().toLowerCase(Locale.ROOT);
                    if (!Set.of("png", "jpeg", "jpg").contains(format)
                            || (long) reader.getWidth(0) * reader.getHeight(0) > 10000000) {
                        throw new IllegalArgumentException("Chọn PNG/JPG tối đa 10 triệu điểm ảnh.");
                    }
                } finally {
                    reader.dispose();
                }
            }
            Path dir = Paths.get("images", "sach_them");
            Files.createDirectories(dir);
            Path target = dir.resolve(UUID.randomUUID() + "." + format);
            Files.copy(source, target);
            path.setText(target.toString().replace('\\', '/'));
        } catch (Exception error) {
            JOptionPane.showMessageDialog(parent, error instanceof IllegalArgumentException
                    ? error.getMessage() : "Không sao chép được ảnh. Kiểm tra quyền ghi thư mục dự án.");
        }
    }

    private void form(Sach original) {
        ThongTin old = original == null ? null : original.t();
        if (busy || data == null) {
            return;
        }
        JTextField ma = new JTextField(old == null ? "" : old.ma());
        ma.setEditable(old == null);
        JTextField ten = new JTextField(old == null ? "" : old.ten());
        JComboBox<Ke> ke = new JComboBox<>(data.ke().toArray(Ke[]::new));
        if (old != null) {
            for (Ke k : data.ke()) {
                if (k.ma().equals(old.ke())) {
                    ke.setSelectedItem(k);
                }
            }
        }
        JTextField tacGia = new JTextField(old == null ? "" : old.tacGia());
        JTextField nxb = new JTextField(old == null ? "" : old.nhaXuatBan());
        JTextField nam = new JTextField(Integer.toString(old == null ? Year.now().getValue() : old.nam()));
        JTextField gia = new JTextField(old == null ? "50000" : old.gia().toPlainString());
        JTextField ton = new JTextField(Integer.toString(original == null ? 0 : original.ton()));
        ton.setToolTipText("Tổng tồn kho, gồm cả số sách đang giữ cho đơn hàng.");
        JTextField trang = new JTextField(Integer.toString(old == null ? 100 : old.soTrang()));
        JTextField chap = new JTextField(Integer.toString(old == null ? 0 : old.soChap()));
        JTextField bia = new JTextField(old == null ? "" : old.bia());
        JButton choose = new JButton("Chọn ảnh từ máy");
        choose.addActionListener(e -> chonAnh(this, bia));
        JPanel image = new JPanel(new BorderLayout(8, 0));
        image.add(bia);
        image.add(choose, BorderLayout.EAST);
        JComboBox<String> status = new JComboBox<>(new String[]{"DANG_BAN", "NGUNG_BAN"});
        status.setSelectedItem(old == null ? "DANG_BAN" : old.trangThai());
        status.setEnabled(data.quanLy());
        JTextField reason = new JTextField();
        JTextArea moTa = area(old == null ? "" : old.moTa());
        ChinhSuaTrangPanel docThu = new ChinhSuaTrangPanel(old == null ? null : old.ma(),
                old == null ? "" : old.docThu());
        JPanel info = new JPanel(new GridLayout(0, 2, 10, 10));
        String[] labels = {"Mã", "Tên sách", "Kệ / Thể loại", "Tác giả", "Nhà xuất bản", "Năm",
                "Giá bán (không dấu hàng nghìn)", "Số lượng tồn kho", "Số trang", "Số chap", "Ảnh bìa", "Trạng thái", "Lý do lưu"};
        JComponent[] fields = {ma, ten, ke, tacGia, nxb, nam, gia, ton, trang, chap, image, status, reason};
        for (int i = 0; i < labels.length; i++) {
            info.add(new JLabel(labels[i]));
            info.add(fields[i]);
        }
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Thông tin", info);
        tabs.addTab("Giới thiệu sách", new JScrollPane(moTa));
        tabs.addTab("Các trang đọc thử", docThu);
        tabs.setPreferredSize(new Dimension(760, 480));
        while (JOptionPane.showConfirmDialog(this, tabs, old == null ? "Thêm sách" : "Sửa sách",
                JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
            try {
                Ke selected = (Ke) ke.getSelectedItem();
                if (selected == null) {
                    throw new IllegalArgumentException("Chọn kệ sách đang hoạt động.");
                }
                ThongTin next = new TaiLieuDAO().kiemTra(new ThongTin(
                        ma.getText(), ten.getText(), selected.ma(), tacGia.getText(), nxb.getText(),
                        Integer.parseInt(nam.getText().trim()), new BigDecimal(gia.getText().trim()),
                        moTa.getText(), old == null ? "Nội dung đọc thử được quản lý theo từng trang." : old.docThu(), bia.getText(), Integer.parseInt(trang.getText().trim()),
                        Integer.parseInt(chap.getText().trim()), (String) status.getSelectedItem()
                ));
                if (reason.getText().isBlank() || reason.getText().trim().length() > 1000) {
                    throw new IllegalArgumentException("Nhập lý do từ 1–1000 ký tự.");
                }
                int soLuongTon = Integer.parseInt(ton.getText().trim());
                if (soLuongTon < 0 || original != null && soLuongTon < original.giu()) {
                    throw new IllegalArgumentException(
                            "Tồn kho phải không âm và không nhỏ hơn số sách đang giữ cho đơn hàng.");
                }
                var pages = docThu.layTrang();
                int version = docThu.phienBan();
                String why = reason.getText();
                busy = true;
                chiTiet();
                new SwingWorker<Void, Void>() {
                    @Override
                    protected Void doInBackground() throws Exception {
                        new TaiLieuDAO().luu(user, old, next, why, pages, version,
                                original == null ? null : original.ton(), soLuongTon);
                        return null;
                    }
                    @Override
                    protected void done() {
                        busy = false;
                        try {
                            get();
                            JOptionPane.showMessageDialog(TaiLieuPanel.this, "Đã lưu sách và lịch sử thay đổi.");
                        } catch (Exception error) {
                            bao(error);
                        }
                        lamMoi();
                    }
                }.execute();
                return;
            } catch (Exception error) {
                JOptionPane.showMessageDialog(this, error instanceof NumberFormatException
                        ? "Năm, tồn kho, trang, chap và giá cần là số hợp lệ."
                        : error instanceof IllegalArgumentException ? error.getMessage() : "Chưa đọc được thông tin sách.");
            }
        }
    }

    private void xoaSach() {
        Sach sach = selected();
        if (busy || sach == null || data == null || !data.quanLy()) {
            return;
        }
        String reason = JOptionPane.showInputDialog(this,
                "Xóa sách: " + sach.t().ten()
                + "\nSách có liên kết sẽ chuyển sang Ngừng bán để giữ lịch sử."
                + "\nSách chưa có liên kết sẽ bị xóa cùng nội dung đọc thử."
                + "\nNhập lý do xóa:",
                "Xóa sách", JOptionPane.WARNING_MESSAGE);
        if (reason == null) {
            return;
        }
        if (reason.isBlank() || reason.trim().length() > 1000) {
            JOptionPane.showMessageDialog(this, "Nhập lý do từ 1–1000 ký tự.");
            return;
        }
        busy = true;
        chiTiet();
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return new TaiLieuDAO().xoa(user, sach, reason);
            }

            @Override
            protected void done() {
                busy = false;
                try {
                    JOptionPane.showMessageDialog(TaiLieuPanel.this, get());
                } catch (Exception error) {
                    bao(error);
                }
                lamMoi();
            }
        }.execute();
    }

    private void lichSu() {
        Sach s = selected();
        if (busy || s == null) {
            return;
        }
        busy = true;
        chiTiet();
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return new TaiLieuDAO().lichSu(user, s.t().ma());
            }
            @Override
            protected void done() {
                busy = false;
                chiTiet();
                try {
                    JOptionPane.showMessageDialog(TaiLieuPanel.this, new JScrollPane(area(get())),
                            "Lịch sử " + s.t().ma(), JOptionPane.PLAIN_MESSAGE);
                } catch (Exception error) {
                    bao(error);
                }
            }
        }.execute();
    }

    private void bao(Throwable error) {
        while (error.getCause() != null) {
            error = error.getCause();
        }
        error.printStackTrace();
        status.setText("Chưa thực hiện được thao tác.");
        JOptionPane.showMessageDialog(this, error instanceof IllegalArgumentException
                ? error.getMessage() : "Không lưu được thay đổi. Kiểm tra kết nối, mã sách và dữ liệu liên kết; xem Console để biết chi tiết.");
    }
}
