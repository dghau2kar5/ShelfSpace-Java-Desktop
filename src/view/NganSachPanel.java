package view;

import dao.NganSachDAO;
import dao.NganSachDAO.*;
import java.awt.*;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.Year;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

public class NganSachPanel extends JPanel {
    private final int user;
    private DanhSach data;
    private List<Nguon> shown = List.of();
    private boolean busy;
    private boolean doiNam;
    private final JTextField search = new JTextField();
    private final JComboBox<String> nam = new JComboBox<>(new String[]{"Tất cả năm"});
    private final JComboBox<String> state = new JComboBox<>(
            new String[]{"Tất cả trạng thái", "Hoạt động", "Đã đóng"}
    );
    private final JLabel[] tong = new JLabel[4];
    private final JLabel status = new JLabel("Đang tải...");
    private final JTextArea detail = new JTextArea(5, 30);
    private final JButton add = new JButton("Thêm nguồn ngân sách");
    private final JButton edit = new JButton("Sửa / Đóng nguồn");
    private final JButton delete = new JButton("Xóa nguồn chưa có phiếu");
    private final JButton history = new JButton("Lịch sử thay đổi");
    private final JButton refresh = new JButton("Làm mới");
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Mã", "Năm", "Nguồn / Kỳ", "Được cấp", "Khả dụng", "Trạng thái"}, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);

    public NganSachPanel(int user) {
        super(new BorderLayout(0, 14));
        this.user = user;
        setBackground(new Color(248, 246, 240));
        setBorder(new EmptyBorder(12, 24, 20, 24));
        JPanel header = new JPanel(new BorderLayout(0, 12));
        header.setOpaque(false);
        JLabel title = new JLabel("Ngân sách • Nuôi dưỡng những kệ sách");
        title.setFont(new Font("SansSerif", Font.BOLD, 24));
        title.setForeground(new Color(20, 48, 46));
        header.add(title, BorderLayout.NORTH);
        JPanel cards = new JPanel(new GridLayout(1, 4, 10, 0));
        cards.setOpaque(false);
        String[] labels = {"ĐƯỢC CẤP", "ĐÃ CHI", "ĐANG GIỮ", "KHẢ DỤNG"};
        for (int i = 0; i < labels.length; i++) {
            JPanel card = new JPanel(new BorderLayout(0, 8));
            card.setBackground(Color.WHITE);
            card.setBorder(new EmptyBorder(12, 12, 12, 12));
            card.add(new JLabel(labels[i]), BorderLayout.NORTH);
            tong[i] = new JLabel("0 đ");
            tong[i].setFont(new Font("SansSerif", Font.BOLD, 16));
            tong[i].setForeground(new Color(20, 70, 55));
            card.add(tong[i]);
            cards.add(card);
        }
        header.add(cards);
        JPanel find = new JPanel(new BorderLayout(10, 8));
        find.setOpaque(false);
        JPanel filters = new JPanel(new GridLayout(1, 2, 8, 0));
        filters.setOpaque(false);
        filters.add(nam);
        filters.add(state);
        find.add(filters, BorderLayout.WEST);
        find.add(search);
        search.setToolTipText("Tìm mã, tên nguồn hoặc kỳ ngân sách; hỗ trợ không dấu");
        find.add(status, BorderLayout.SOUTH);
        header.add(find, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
        table.setRowHeight(38);
        table.setFillsViewportHeight(true);
        table.setShowVerticalLines(false);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setSelectionBackground(new Color(220, 237, 223));
        int[] widths = {100, 55, 240, 140, 140, 100};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            table.getColumnModel().getColumn(i).setMinWidth(40);
        }
        JScrollPane scroll = new JScrollPane(table);
        scroll.setColumnHeaderView(table.getTableHeader());
        add(scroll);
        JPanel footer = new JPanel(new BorderLayout(0, 10));
        footer.setOpaque(false);
        detail.setEditable(false);
        detail.setFocusable(false);
        detail.setFont(new Font("SansSerif", Font.PLAIN, 14));
        detail.setLineWrap(true);
        detail.setWrapStyleWord(true);
        detail.setBorder(new EmptyBorder(10, 12, 10, 12));
        footer.add(new JScrollPane(detail));
        JPanel buttons = new JPanel(new GridLayout(2, 3, 8, 8));
        buttons.setOpaque(false);
        for (JButton b : new JButton[]{add, edit, delete, history, refresh}) {
            buttons.add(b);
        }
        footer.add(buttons, BorderLayout.SOUTH);
        add(footer, BorderLayout.SOUTH);
        add.addActionListener(e -> form(null));
        edit.addActionListener(e -> {
            if (selected() != null) {
                form(selected().thongTin());
            }
        });
        delete.addActionListener(e -> xoa());
        history.addActionListener(e -> lichSu());
        refresh.addActionListener(e -> lamMoi());
        nam.addActionListener(e -> {
            if (!doiNam) {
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

    private String tien(BigDecimal n) {
        return java.text.NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(n) + " đ";
    }

    private Nguon selected() {
        int row = table.getSelectedRow();
        return row >= 0 && row < shown.size() ? shown.get(row) : null;
    }

    private void khoa(boolean value) {
        busy = value;
        chiTiet();
    }

    public void lamMoi() {
        if (busy) {
            return;
        }
        khoa(true);
        status.setText("Đang tải ngân sách...");
        new SwingWorker<DanhSach, Void>() {
            @Override
            protected DanhSach doInBackground() throws Exception {
                return new NganSachDAO().lay(user);
            }
            @Override
            protected void done() {
                khoa(false);
                try {
                    data = get();
                    doiNam = true;
                    Object old = nam.getSelectedItem();
                    nam.removeAllItems();
                    nam.addItem("Tất cả năm");
                    TreeSet<Integer> years = new TreeSet<>(Comparator.reverseOrder());
                    for (Nguon n : data.nguon()) {
                        years.add(n.thongTin().nam());
                    }
                    for (int year : years) {
                        nam.addItem(Integer.toString(year));
                    }
                    if (old != null && (old.equals("Tất cả năm") || years.stream()
                            .anyMatch(y -> y.toString().equals(old.toString())))) {
                        nam.setSelectedItem(old);
                    }
                    doiNam = false;
                    hien();
                } catch (Exception error) {
                    doiNam = false;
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
        String year = Objects.toString(nam.getSelectedItem(), "Tất cả năm");
        String keyword = key(search.getText().trim());
        List<Nguon> rows = new ArrayList<>();
        BigDecimal[] sum = {BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO};
        for (Nguon n : data.nguon()) {
            ThongTin t = n.thongTin();
            boolean sameYear = year.equals("Tất cả năm") || year.equals(Integer.toString(t.nam()));
            boolean sameState = state.getSelectedIndex() == 0
                    || state.getSelectedIndex() == 1 && t.trangThai().equals("HOAT_DONG")
                    || state.getSelectedIndex() == 2 && t.trangThai().equals("DA_DONG");
            if (sameYear && sameState && key(t.ma() + " " + t.nguon() + " " + t.ky()).contains(keyword)) {
                rows.add(n);
                sum[0] = sum[0].add(t.cap());
                sum[1] = sum[1].add(n.daChi());
                sum[2] = sum[2].add(n.dangGiu());
                sum[3] = sum[3].add(n.khaDung());
            }
        }
        shown = List.copyOf(rows);
        model.setRowCount(0);
        for (Nguon n : shown) {
            ThongTin t = n.thongTin();
            model.addRow(new Object[]{t.ma(), t.nam(), t.nguon() + " / " + t.ky(),
                    tien(t.cap()), tien(n.khaDung()), t.trangThai().equals("HOAT_DONG") ? "Hoạt động" : "Đã đóng"});
        }
        for (int i = 0; i < sum.length; i++) {
            tong[i].setText(tien(sum[i]));
            tong[i].setToolTipText(tien(sum[i]));
        }
        status.setText(shown.size() + " nguồn • Khả dụng chỉ tính nguồn đang mở • "
                + (data.quanLy() ? "Quản lý được cập nhật" : "Nhân viên chỉ xem và tra cứu"));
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
        Nguon n = selected();
        boolean ready = !busy && data != null;
        boolean admin = ready && data.quanLy();
        add.setEnabled(admin);
        edit.setEnabled(admin && n != null);
        delete.setEnabled(admin && n != null && n.soPhieu() == 0);
        history.setEnabled(ready && n != null);
        refresh.setEnabled(!busy);
        String text = "Chọn nguồn ngân sách để xem chi tiết.";
        if (n != null) {
            ThongTin t = n.thongTin();
            text = t.ma() + " • " + t.nam() + " • " + t.nguon() + " • " + t.ky()
                    + "\nĐược cấp: " + tien(t.cap()) + " • Đã chi: " + tien(n.daChi())
                    + "\nĐang giữ cho phiếu chờ: " + tien(n.dangGiu()) + " • Khả dụng: " + tien(n.khaDung())
                    + "\nSố phiếu liên kết: " + n.soPhieu() + " • "
                    + (t.trangThai().equals("HOAT_DONG") ? "Đang hoạt động" : "Đã đóng, không lập phiếu mới")
                    + "\nGhi chú: " + Objects.toString(t.ghiChu(), "");
        }
        detail.setText(text);
        detail.setCaretPosition(0);
    }

    private void form(ThongTin old) {
        if (busy || data == null || !data.quanLy()) {
            return;
        }
        JTextField ma = new JTextField(old == null ? "" : old.ma());
        ma.setEditable(old == null);
        JSpinner year = new JSpinner(new SpinnerNumberModel(
                old == null ? Year.now().getValue() : old.nam(), 2000, 2100, 1
        ));
        year.setEditor(new JSpinner.NumberEditor(year, "0"));
        JTextField ky = new JTextField(old == null ? "" : old.ky());
        JTextField nguon = new JTextField(old == null ? "" : old.nguon());
        JTextField cap = new JTextField(old == null ? "10000000" : old.cap().toPlainString());
        JTextField note = new JTextField(old == null ? "" : old.ghiChu());
        JTextField reason = new JTextField();
        JComboBox<String> status = new JComboBox<>(new String[]{"HOAT_DONG", "DA_DONG"});
        if (old != null) {
            status.setSelectedItem(old.trangThai());
        }
        if (old != null && selected() != null && selected().soPhieu() > 0) {
            year.setEnabled(false);
            ky.setEditable(false);
            nguon.setEditable(false);
        }
        JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));
        String[] labels = {"Mã", "Năm", "Kỳ", "Tên nguồn", "Tiền cấp (không dấu hàng nghìn)",
                "Ghi chú", "Trạng thái", "Lý do cập nhật"};
        JComponent[] fields = {ma, year, ky, nguon, cap, note, status, reason};
        for (int i = 0; i < labels.length; i++) {
            form.add(new JLabel(labels[i]));
            form.add(fields[i]);
        }
        form.setPreferredSize(new Dimension(650, 320));
        while (JOptionPane.showConfirmDialog(this, form, old == null ? "Thêm ngân sách" : "Sửa ngân sách",
                JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
            try {
                year.commitEdit();
                ThongTin next = new NganSachDAO().kiemTra(new ThongTin(
                        ma.getText(), (Integer) year.getValue(), ky.getText(), nguon.getText(),
                        new BigDecimal(cap.getText().trim()), note.getText(), (String) status.getSelectedItem()
                ));
                if (reason.getText().isBlank() || reason.getText().trim().length() > 1000) {
                    throw new IllegalArgumentException("Nhập lý do từ 1–1000 ký tự.");
                }
                String why = reason.getText();
                run(() -> new NganSachDAO().luu(user, old, next, why));
                return;
            } catch (Exception error) {
                JOptionPane.showMessageDialog(this, error instanceof NumberFormatException
                        ? "Tiền cấp cần là số, không dùng dấu phân cách hàng nghìn."
                        : error instanceof IllegalArgumentException
                                ? error.getMessage() : "Năm hoặc tiền cấp không hợp lệ.");
            }
        }
    }

    private void xoa() {
        Nguon n = selected();
        if (busy || n == null || !data.quanLy()) {
            return;
        }
        String reason = JOptionPane.showInputDialog(this, "Lý do xóa nguồn " + n.thongTin().ma() + ":");
        if (reason != null) {
            run(() -> new NganSachDAO().xoa(user, n.thongTin(), reason));
        }
    }

    private interface Viec {
        void thucHien() throws Exception;
    }

    private void run(Viec viec) {
        khoa(true);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                viec.thucHien();
                return null;
            }
            @Override
            protected void done() {
                khoa(false);
                try {
                    get();
                    JOptionPane.showMessageDialog(NganSachPanel.this, "Đã cập nhật ngân sách và ghi lịch sử.");
                } catch (Exception error) {
                    bao(error);
                }
                lamMoi();
            }
        }.execute();
    }

    private void lichSu() {
        Nguon n = selected();
        if (busy || n == null) {
            return;
        }
        khoa(true);
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return new NganSachDAO().lichSu(user, n.thongTin().ma());
            }
            @Override
            protected void done() {
                khoa(false);
                try {
                    JTextArea text = new JTextArea(get(), 22, 65);
                    text.setEditable(false);
                    text.setLineWrap(true);
                    text.setWrapStyleWord(true);
                    text.setCaretPosition(0);
                    JOptionPane.showMessageDialog(NganSachPanel.this, new JScrollPane(text),
                            "Lịch sử " + n.thongTin().ma(), JOptionPane.PLAIN_MESSAGE);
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
        status.setText("Chưa thực hiện được thao tác.");
        String message = error instanceof IllegalArgumentException ? error.getMessage()
                : error instanceof java.sql.SQLIntegrityConstraintViolationException
                        ? "Mã hoặc bộ năm/kỳ/nguồn đã tồn tại, hoặc dữ liệu đang được liên kết. Vui lòng làm mới."
                        : "Kiểm tra kết nối MySQL và SQL cập nhật bản 15.";
        JOptionPane.showMessageDialog(this, message);
    }
}
