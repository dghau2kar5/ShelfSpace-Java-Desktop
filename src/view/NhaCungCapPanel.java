package view;

import dao.NhaCungCapDAO;
import dao.NhaCungCapDAO.NhaCungCap;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

public class NhaCungCapPanel extends JPanel {

    private final int user;
    private boolean busy;
    private boolean quanLy;
    private List<NhaCungCap> all = List.of();
    private List<NhaCungCap> shown = List.of();
    private final JTextField search = new JTextField();
    private final JComboBox<String> filter = new JComboBox<>(
            new String[]{"Tất cả", "Hoạt động", "Ngừng hợp tác"}
    );
    private final JLabel status = new JLabel("Đang tải...");
    private final JTextArea detail = new JTextArea(5, 30);
    private final JButton add = new JButton("Thêm nhà cung cấp");
    private final JButton edit = new JButton("Sửa thông tin");
    private final JButton delete = new JButton("Xóa / Ngừng hợp tác");
    private final JButton history = new JButton("Lịch sử");
    private final JButton refresh = new JButton("Làm mới");
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Mã", "Nhà cung cấp", "Điện thoại", "Người liên hệ", "Phiếu nhập", "Trạng thái"},
            0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);

    public NhaCungCapPanel(int user) {
        super(new BorderLayout(0, 16));
        this.user = user;
        setBackground(new Color(248, 246, 240));
        setBorder(new EmptyBorder(12, 24, 20, 24));

        JPanel header = new JPanel(new BorderLayout(10, 12));
        header.setOpaque(false);
        JLabel title = new JLabel("Đối tác cung cấp sách");
        title.setFont(new Font("SansSerif", Font.BOLD, 25));
        title.setForeground(new Color(20, 48, 46));
        header.add(title, BorderLayout.NORTH);

        JPanel line = new JPanel(new BorderLayout(10, 0));
        line.setOpaque(false);
        line.add(filter, BorderLayout.WEST);
        line.add(search, BorderLayout.CENTER);
        search.setToolTipText("Tìm mã, tên, email hoặc người liên hệ");
        header.add(line, BorderLayout.CENTER);
        header.add(status, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);

        table.setRowHeight(38);
        table.setFont(new Font("SansSerif", Font.PLAIN, 13));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setShowVerticalLines(false);
        table.setSelectionBackground(new Color(220, 237, 223));
        table.setSelectionForeground(new Color(20, 48, 46));
        int[] widths = {90, 240, 120, 160, 75, 125};

        for (int index = 0; index < widths.length; index++) {
            table.getColumnModel().getColumn(index).setPreferredWidth(widths[index]);
            table.getColumnModel().getColumn(index).setMinWidth(35);
        }

        JScrollPane scroll = new JScrollPane(table);
        scroll.setColumnHeaderView(table.getTableHeader());
        add(scroll, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(0, 10));
        bottom.setOpaque(false);
        detail.setEditable(false);
        detail.setFocusable(false);
        detail.setLineWrap(true);
        detail.setWrapStyleWord(true);
        detail.setFont(new Font("SansSerif", Font.PLAIN, 14));
        detail.setBorder(new EmptyBorder(12, 14, 12, 14));
        bottom.add(new JScrollPane(detail), BorderLayout.CENTER);

        JPanel buttons = new JPanel(new GridLayout(0, 3, 8, 8));
        buttons.setOpaque(false);

        for (JButton button : new JButton[]{add, edit, delete, history, refresh}) {
            buttons.add(button);
        }

        bottom.add(buttons, BorderLayout.SOUTH);
        add(bottom, BorderLayout.SOUTH);
        add.addActionListener(event -> form(null));
        edit.addActionListener(event -> form(selected()));
        delete.addActionListener(event -> xoa());
        history.addActionListener(event -> lichSu());
        refresh.addActionListener(event -> lamMoi());
        filter.addActionListener(event -> hien());
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                hien();
            }
            @Override
            public void removeUpdate(DocumentEvent event) {
                hien();
            }
            @Override
            public void changedUpdate(DocumentEvent event) {
                hien();
            }
        });
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                chiTiet();
            }
        });
        khoa(true);
        lamMoiLanDau();
    }

    private String key(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd')
                .toLowerCase(Locale.ROOT);
    }

    private void lamMoiLanDau() {
        busy = false;
        lamMoi();
    }

    public void lamMoi() {
        if (busy) {
            return;
        }

        khoa(true);
        status.setText("Đang tải nhà cung cấp...");
        new SwingWorker<NhaCungCapDAO.DanhSach, Void>() {
            @Override
            protected NhaCungCapDAO.DanhSach doInBackground() throws Exception {
                return new NhaCungCapDAO().lay(user);
            }

            @Override
            protected void done() {
                try {
                    var data = get();
                    quanLy = data.quanLy();
                    all = data.nhaCungCap();
                    hien();
                } catch (Exception error) {
                    bao(error);
                } finally {
                    khoa(false);
                }
            }
        }.execute();
    }

    private void hien() {
        model.setRowCount(0);
        List<NhaCungCap> rows = new ArrayList<>();
        String keyword = key(search.getText().trim());

        for (NhaCungCap item : all) {
            boolean hopTrangThai = filter.getSelectedIndex() == 0
                    || filter.getSelectedIndex() == 1 && item.trangThai().equals("HOAT_DONG")
                    || filter.getSelectedIndex() == 2 && item.trangThai().equals("NGUNG_HOP_TAC");
            String text = item.ma() + " " + item.ten() + " " + item.email() + " " + item.lienHe();

            if (hopTrangThai && key(text).contains(keyword)) {
                rows.add(item);
            }
        }

        shown = List.copyOf(rows);

        for (NhaCungCap item : shown) {
            model.addRow(new Object[]{
                    item.ma(), item.ten(), item.dienThoai(), item.lienHe(), item.soPhieu(),
                    item.trangThai().equals("HOAT_DONG") ? "Hoạt động" : "Ngừng hợp tác"
            });
        }

        status.setText(shown.size() + " nhà cung cấp • "
                + (quanLy ? "Quản lý: thêm, sửa, xóa" : "Nhân viên: xem và tra cứu"));

        if (!shown.isEmpty()) {
            table.setRowSelectionInterval(0, 0);
        } else {
            chiTiet();
        }

        SwingUtilities.invokeLater(() -> {
            if (table.getRowCount() > 0) {
                table.scrollRectToVisible(table.getCellRect(0, 0, true));
            }
        });
    }

    private NhaCungCap selected() {
        int row = table.getSelectedRow();
        return row >= 0 && row < shown.size() ? shown.get(row) : null;
    }

    private void chiTiet() {
        NhaCungCap item = selected();
        String text = "Chọn nhà cung cấp để xem thông tin.";

        if (item != null) {
            text = item.ma() + " — " + item.ten()
                    + "\nĐịa chỉ: " + item.diaChi()
                    + "\nEmail: " + item.email() + " • Điện thoại: " + item.dienThoai()
                    + "\nNgười liên hệ: " + item.lienHe() + " • Phiếu nhập: " + item.soPhieu()
                    + "\nGhi chú: " + Objects.toString(item.ghiChu(), "");
        }

        detail.setText(text);
        detail.setCaretPosition(0);
        khoa(busy);
    }

    private void khoa(boolean value) {
        busy = value;
        boolean coChon = selected() != null;
        add.setEnabled(!value && quanLy);
        edit.setEnabled(!value && quanLy && coChon);
        delete.setEnabled(!value && quanLy && coChon);
        history.setEnabled(!value && coChon);
        refresh.setEnabled(!value);
        table.setEnabled(!value);
        filter.setEnabled(!value);
        search.setEnabled(!value);
    }

    private void form(NhaCungCap old) {
        if (busy || !quanLy) {
            return;
        }

        JTextField ma = new JTextField(old == null ? "" : old.ma());
        JTextField ten = new JTextField(old == null ? "" : old.ten());
        JTextField diaChi = new JTextField(old == null ? "" : old.diaChi());
        JTextField phone = new JTextField(old == null ? "" : old.dienThoai());
        JTextField email = new JTextField(old == null ? "" : old.email());
        JTextField lienHe = new JTextField(old == null ? "" : old.lienHe());
        JTextField ghiChu = new JTextField(old == null ? "" : Objects.toString(old.ghiChu(), ""));
        JTextField note = new JTextField();
        JComboBox<String> trangThai = new JComboBox<>(new String[]{"HOAT_DONG", "NGUNG_HOP_TAC"});
        ma.setEditable(old == null);

        if (old != null) {
            trangThai.setSelectedItem(old.trangThai());
        }

        JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));
        String[] labels = {"Mã", "Tên", "Địa chỉ", "Điện thoại", "Email", "Người liên hệ", "Ghi chú", "Trạng thái", "Lý do"};
        JComponent[] fields = {ma, ten, diaChi, phone, email, lienHe, ghiChu, trangThai, note};

        for (int index = 0; index < labels.length; index++) {
            form.add(new JLabel(labels[index]));
            form.add(fields[index]);
        }

        form.setPreferredSize(new Dimension(620, 360));

        while (JOptionPane.showConfirmDialog(
                this, form, old == null ? "Thêm nhà cung cấp" : "Sửa nhà cung cấp",
                JOptionPane.OK_CANCEL_OPTION
        ) == JOptionPane.OK_OPTION) {
            try {
                NhaCungCap next = NhaCungCapDAO.kiemTra(new NhaCungCap(
                        ma.getText(), ten.getText(), diaChi.getText(), phone.getText(),
                        email.getText(), lienHe.getText(), ghiChu.getText(),
                        (String) trangThai.getSelectedItem(), old == null ? 0 : old.soPhieu()
                ));
                String reason = note.getText();

                if (reason.isBlank() || reason.trim().length() > 1000) {
                    throw new IllegalArgumentException("Nhập lý do từ 1–1000 ký tự.");
                }

                run(() -> {
                    new NhaCungCapDAO().luu(user, old, next, reason);
                    return "Đã lưu nhà cung cấp.";
                });
                return;
            } catch (IllegalArgumentException error) {
                JOptionPane.showMessageDialog(this, error.getMessage());
            }
        }
    }

    private void xoa() {
        NhaCungCap item = selected();

        if (busy || !quanLy || item == null) {
            return;
        }

        String reason = JOptionPane.showInputDialog(
                this, "Lý do xóa / ngừng hợp tác:\nNhà cung cấp có phiếu nhập sẽ được giữ lại."
        );

        if (reason != null) {
            run(() -> new NhaCungCapDAO().xoa(user, item, reason));
        }
    }

    private interface Viec {
        String thucHien() throws Exception;
    }

    private void run(Viec viec) {
        khoa(true);
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return viec.thucHien();
            }

            @Override
            protected void done() {
                khoa(false);

                try {
                    JOptionPane.showMessageDialog(NhaCungCapPanel.this, get());
                } catch (Exception error) {
                    bao(error);
                }

                lamMoi();
            }
        }.execute();
    }

    private void lichSu() {
        NhaCungCap item = selected();

        if (busy || item == null) {
            return;
        }

        khoa(true);
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return new NhaCungCapDAO().lichSu(user, item.ma());
            }

            @Override
            protected void done() {
                khoa(false);

                try {
                    JTextArea text = new JTextArea(get(), 20, 65);
                    text.setEditable(false);
                    text.setLineWrap(true);
                    text.setWrapStyleWord(true);
                    text.setCaretPosition(0);
                    JOptionPane.showMessageDialog(
                            NhaCungCapPanel.this, new JScrollPane(text),
                            "Lịch sử nhà cung cấp", JOptionPane.INFORMATION_MESSAGE
                    );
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

        status.setText("Chưa thực hiện được.");
        String message = error instanceof IllegalArgumentException
                ? error.getMessage()
                : "Kiểm tra kết nối MySQL và SQL cập nhật bản 13.";
        JOptionPane.showMessageDialog(this, message);
    }
}
