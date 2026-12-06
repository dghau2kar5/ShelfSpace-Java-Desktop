package view;

import dao.PhieuNhapDAO;
import dao.PhieuNhapDAO.Dong;
import dao.PhieuNhapDAO.DuLieu;
import dao.PhieuNhapDAO.LuaChon;
import java.awt.*;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

public class PhieuNhapDialog extends JDialog {
    private final int user;
    private final Runnable sauLuu;
    private final String ma = "PM14" + UUID.randomUUID().toString()
            .replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT);
    private final JComboBox<LuaChon> doiTac;
    private final JComboBox<LuaChon> nganSach;
    private final JComboBox<LuaChon> sach;
    private final JTextField timSach = new JTextField();
    private final JSpinner ngay = new JSpinner(new SpinnerDateModel());
    private final JSpinner soLuong = new JSpinner(new SpinnerNumberModel(1, 1, 10000, 1));
    private final JTextField gia = new JTextField("50000");
    private final JTextArea ghiChu = new JTextArea(3, 30);
    private final JLabel tong = new JLabel("Tổng dự kiến: 0 đ");
    private final JButton them = new JButton("Thêm sách");
    private final JButton xoa = new JButton("Bỏ dòng đã chọn");
    private final JButton luu = new JButton("Lưu phiếu chờ nhập");
    private final List<LuaChon> tatCaSach;
    private final List<Dong> dong = new ArrayList<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Mã", "Tên sách", "Số lượng", "Giá mua", "Thành tiền"}, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);
    private boolean busy;

    public PhieuNhapDialog(Component parent, int user, DuLieu data, Runnable sauLuu) {
        super(SwingUtilities.getWindowAncestor(parent), "Lập phiếu nhập sách",
                ModalityType.APPLICATION_MODAL);
        this.user = user;
        this.sauLuu = sauLuu;
        this.tatCaSach = data.sach();
        doiTac = new JComboBox<>(data.doiTac().toArray(LuaChon[]::new));
        nganSach = new JComboBox<>(data.nganSach().toArray(LuaChon[]::new));
        sach = new JComboBox<>(data.sach().toArray(LuaChon[]::new));
        setSize(1000, 700);
        setMinimumSize(new Dimension(860, 620));
        setLocationRelativeTo(parent);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent event) {
                if (!busy) {
                    dispose();
                }
            }
        });
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(new Color(248, 246, 240));
        root.setBorder(new EmptyBorder(20, 24, 20, 24));
        JPanel header = new JPanel(new GridLayout(0, 2, 12, 8));
        header.setOpaque(false);
        header.add(new JLabel("Mã phiếu: " + ma));
        header.add(new JLabel("<html>Phiếu chờ chưa cộng tồn kho.<br>Quản lý xác nhận sau khi nhận sách.</html>"));
        header.add(new JLabel("Nhà cung cấp đang hợp tác"));
        header.add(new JLabel("Nguồn ngân sách"));
        header.add(doiTac);
        header.add(nganSach);
        header.add(new JLabel("Ngày nhập (cùng năm ngân sách)"));
        header.add(new JLabel("Tìm sách theo tên hoặc mã"));
        ngay.setEditor(new JSpinner.DateEditor(ngay, "dd/MM/yyyy"));
        header.add(ngay);
        header.add(timSach);
        root.add(header, BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.setOpaque(false);
        JPanel entry = new JPanel(new BorderLayout(10, 0));
        entry.setOpaque(false);
        entry.add(sach, BorderLayout.CENTER);
        JPanel price = new JPanel(new GridLayout(2, 3, 8, 4));
        price.setOpaque(false);
        price.setPreferredSize(new Dimension(340, 60));
        price.add(new JLabel("Số lượng"));
        price.add(new JLabel("Giá mua / cuốn"));
        price.add(new JLabel(""));
        price.add(soLuong);
        price.add(gia);
        price.add(them);
        entry.add(price, BorderLayout.EAST);
        center.add(entry, BorderLayout.NORTH);
        table.setRowHeight(36);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(1).setPreferredWidth(350);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setColumnHeaderView(table.getTableHeader());
        center.add(scroll);
        JPanel actions = new JPanel(new BorderLayout(10, 0));
        actions.setOpaque(false);
        actions.add(xoa, BorderLayout.WEST);
        tong.setFont(new Font("SansSerif", Font.BOLD, 19));
        actions.add(tong, BorderLayout.EAST);
        center.add(actions, BorderLayout.SOUTH);
        root.add(center);

        JPanel footer = new JPanel(new BorderLayout(0, 8));
        footer.setOpaque(false);
        footer.add(new JLabel("Ghi chú bắt buộc — ví dụ: bổ sung sách cho kệ truyện màu"), BorderLayout.NORTH);
        ghiChu.setLineWrap(true);
        ghiChu.setWrapStyleWord(true);
        footer.add(new JScrollPane(ghiChu));
        luu.setBackground(new Color(20, 70, 55));
        luu.setForeground(Color.WHITE);
        footer.add(luu, BorderLayout.SOUTH);
        root.add(footer, BorderLayout.SOUTH);
        setContentPane(root);
        them.addActionListener(event -> themDong());
        xoa.addActionListener(event -> {
            int selected = table.getSelectedRow();
            if (selected >= 0) {
                dong.remove(selected);
                hienDong();
            }
        });
        luu.addActionListener(event -> luu());
        timSach.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent event) {
                locSach();
            }
            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent event) {
                locSach();
            }
            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent event) {
                locSach();
            }
        });
    }

    private String key(String text) {
        return java.text.Normalizer.normalize(text.toLowerCase(Locale.ROOT),
                java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace('đ', 'd');
    }

    private void locSach() {
        LuaChon selected = (LuaChon) sach.getSelectedItem();
        String keyword = key(timSach.getText().trim());
        DefaultComboBoxModel<LuaChon> choices = new DefaultComboBoxModel<>();
        for (LuaChon item : tatCaSach) {
            if (key(item.toString()).contains(keyword)) {
                choices.addElement(item);
            }
        }
        sach.setModel(choices);
        if (selected != null && key(selected.toString()).contains(keyword)) {
            sach.setSelectedItem(selected);
        }
    }

    private String tien(BigDecimal value) {
        return NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(value) + " đ";
    }

    private void themDong() {
        try {
            soLuong.commitEdit();
            LuaChon book = (LuaChon) sach.getSelectedItem();
            if (book == null) {
                throw new IllegalArgumentException("Chọn sách cần nhập.");
            }
            Dong next = new Dong(book.ma(), (Integer) soLuong.getValue(),
                    new BigDecimal(gia.getText().trim()));
            List<Dong> test = new ArrayList<>(dong);
            test.add(next);
            PhieuNhapDAO.tinhTong(test);
            dong.add(next);
            hienDong();
        } catch (Exception error) {
            JOptionPane.showMessageDialog(this,
                    error instanceof IllegalArgumentException ? error.getMessage()
                            : "Nhập số lượng và giá mua hợp lệ; giá không có dấu phân cách hàng nghìn.");
        }
    }

    private void hienDong() {
        model.setRowCount(0);
        for (Dong d : dong) {
            String name = tatCaSach.stream().filter(s -> s.ma().equals(d.ma()))
                    .map(LuaChon::ten).findFirst().orElse(d.ma());
            model.addRow(new Object[]{
                    d.ma(), name, d.soLuong(), tien(d.gia()),
                    tien(d.gia().multiply(BigDecimal.valueOf(d.soLuong())))
            });
        }
        tong.setText("Tổng dự kiến: " + tien(
                dong.isEmpty() ? BigDecimal.ZERO : PhieuNhapDAO.tinhTong(dong)
        ));
    }

    private void khoa(boolean value) {
        busy = value;
        them.setEnabled(!value);
        xoa.setEnabled(!value);
        luu.setEnabled(!value);
        doiTac.setEnabled(!value);
        nganSach.setEnabled(!value);
        ngay.setEnabled(!value);
        ghiChu.setEnabled(!value);
        luu.setText(value ? "Đang lưu..." : "Lưu phiếu chờ nhập");
    }

    private void luu() {
        if (busy) {
            return;
        }
        try {
            ngay.commitEdit();
            LuaChon supplier = (LuaChon) doiTac.getSelectedItem();
            LuaChon budget = (LuaChon) nganSach.getSelectedItem();
            if (supplier == null || budget == null) {
                throw new IllegalArgumentException("Cần nhà cung cấp hoạt động và ngân sách.");
            }
            List<Dong> rows = List.copyOf(dong);
            PhieuNhapDAO.tinhTong(rows);
            LocalDate date = ((java.util.Date) ngay.getValue()).toInstant()
                    .atZone(ZoneId.systemDefault()).toLocalDate();
            String note = ghiChu.getText();
            if (note.isBlank() || note.trim().length() > 1000) {
                throw new IllegalArgumentException("Nhập ghi chú từ 1–1000 ký tự.");
            }
            khoa(true);
            new SwingWorker<Void, Void>() {
                @Override
                protected Void doInBackground() throws Exception {
                    new PhieuNhapDAO().tao(user, ma, supplier.ma(), budget.ma(), date, rows, note);
                    return null;
                }
                @Override
                protected void done() {
                    khoa(false);
                    try {
                        get();
                        JOptionPane.showMessageDialog(PhieuNhapDialog.this,
                                "Đã lưu phiếu chờ nhập. Tồn kho chưa thay đổi.");
                        dispose();
                        sauLuu.run();
                    } catch (Exception error) {
                        Throwable cause = error;
                        while (cause.getCause() != null) {
                            cause = cause.getCause();
                        }
                        JOptionPane.showMessageDialog(PhieuNhapDialog.this,
                                cause instanceof IllegalArgumentException ? cause.getMessage()
                                        : "Chưa xác định được kết quả lưu. Làm mới danh sách để kiểm tra mã "
                                                + ma + " trước khi lập phiếu khác.");
                    }
                }
            }.execute();
        } catch (Exception error) {
            JOptionPane.showMessageDialog(this,
                    error instanceof IllegalArgumentException ? error.getMessage()
                            : "Ngày nhập không hợp lệ.");
        }
    }
}
