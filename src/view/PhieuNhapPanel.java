package view;

import dao.PhieuNhapDAO;
import dao.PhieuNhapDAO.DuLieu;
import dao.PhieuNhapDAO.Phieu;
import java.awt.*;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

public class PhieuNhapPanel extends JPanel {
    private final int user;
    private DuLieu data;
    private List<Phieu> shown = List.of();
    private boolean busy;
    private final JTextField search = new JTextField();
    private final JComboBox<String> filter = new JComboBox<>(
            new String[]{"Tất cả", "Chờ nhập", "Đã nhập", "Đã hủy"}
    );
    private final JLabel summary = new JLabel("Đang tải...");
    private final JButton tao = new JButton("Lập phiếu mới");
    private final JButton detail = new JButton("Xem sách trong phiếu");
    private final JButton nhap = new JButton("Xác nhận đã nhập kho");
    private final JButton huy = new JButton("Hủy phiếu chờ nhập");
    private final JButton history = new JButton("Lịch sử xử lý");
    private final JButton refresh = new JButton("Làm mới");
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Mã phiếu", "Ngày", "Nhà cung cấp", "Người lập", "Tổng tiền", "Trạng thái"}, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);

    public PhieuNhapPanel(int user) {
        super(new BorderLayout(0, 16));
        this.user = user;
        setBackground(new Color(248, 246, 240));
        setBorder(new EmptyBorder(16, 24, 20, 24));
        JPanel header = new JPanel(new BorderLayout(12, 12));
        header.setOpaque(false);
        JLabel title = new JLabel("Nhập sách • Bổ sung những kệ sách mới");
        title.setFont(new Font("SansSerif", Font.BOLD, 23));
        title.setForeground(new Color(20, 48, 46));
        header.add(title, BorderLayout.NORTH);
        JPanel find = new JPanel(new BorderLayout(10, 0));
        find.setOpaque(false);
        find.add(filter, BorderLayout.WEST);
        find.add(search);
        search.setToolTipText("Tìm mã phiếu, nhà cung cấp, người lập hoặc tên nguồn ngân sách");
        header.add(find);
        header.add(summary, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
        table.setRowHeight(40);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setShowVerticalLines(false);
        table.setSelectionBackground(new Color(220, 237, 223));
        int[] widths = {140, 100, 230, 160, 140, 140};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            table.getColumnModel().getColumn(i).setMinWidth(40);
        }
        JScrollPane scroll = new JScrollPane(table);
        scroll.setColumnHeaderView(table.getTableHeader());
        add(scroll);
        JPanel footer = new JPanel(new BorderLayout(0, 12));
        footer.setOpaque(false);
        JLabel hint = new JLabel("Chờ nhập: giữ ngân sách • Đã nhập: cộng tồn kho • Đã hủy: giải phóng ngân sách");
        footer.add(hint, BorderLayout.NORTH);
        JPanel actions = new JPanel(new GridLayout(2, 3, 10, 10));
        actions.setOpaque(false);
        for (JButton button : new JButton[]{tao, detail, nhap, huy, history, refresh}) {
            actions.add(button);
        }
        footer.add(actions);
        add(footer, BorderLayout.SOUTH);
        tao.addActionListener(event -> new PhieuNhapDialog(this, user, data, this::lamMoi).setVisible(true));
        detail.addActionListener(event -> xem(false));
        history.addActionListener(event -> xem(true));
        nhap.addActionListener(event -> xuLy(true));
        huy.addActionListener(event -> xuLy(false));
        refresh.addActionListener(event -> lamMoi());
        filter.addActionListener(event -> hien());
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent event) {
                hien();
            }
            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent event) {
                hien();
            }
            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent event) {
                hien();
            }
        });
        table.getSelectionModel().addListSelectionListener(event -> nut());
        lamMoi();
    }

    private String key(String text) {
        return java.text.Normalizer.normalize(text.toLowerCase(Locale.ROOT),
                java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace('đ', 'd');
    }

    private String tien(BigDecimal value) {
        return NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(value) + " đ";
    }

    private String trangThai(String state) {
        return switch (state) {
            case "CHO_NHAP" -> "Chờ nhập";
            case "DA_NHAP" -> "Đã nhập kho";
            case "DA_LUU" -> "Đã lưu (phiếu cũ)";
            case "DA_HUY" -> "Đã hủy";
            default -> state;
        };
    }

    private Phieu selected() {
        int row = table.getSelectedRow();
        return row >= 0 && row < shown.size() ? shown.get(row) : null;
    }

    private void nut() {
        Phieu selected = selected();
        boolean ready = !busy && data != null;
        boolean waiting = ready && selected != null && "CHO_NHAP".equals(selected.trangThai());
        tao.setEnabled(ready && !data.doiTac().isEmpty() && !data.nganSach().isEmpty());
        detail.setEnabled(ready && selected != null);
        history.setEnabled(ready && selected != null);
        nhap.setEnabled(waiting && data.quanLy());
        huy.setEnabled(waiting && (data.quanLy() || selected.maNguoiLap() == user));
        refresh.setEnabled(!busy);
    }

    public void lamMoi() {
        if (busy) {
            return;
        }
        busy = true;
        nut();
        summary.setText("Đang tải phiếu nhập...");
        new SwingWorker<DuLieu, Void>() {
            @Override
            protected DuLieu doInBackground() throws Exception {
                return new PhieuNhapDAO().lay(user);
            }
            @Override
            protected void done() {
                busy = false;
                try {
                    data = get();
                    hien();
                } catch (Exception error) {
                    bao(error);
                }
                nut();
            }
        }.execute();
    }

    private void hien() {
        if (data == null) {
            return;
        }
        List<Phieu> list = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        String keyword = key(search.getText().trim());
        for (Phieu p : data.phieu()) {
            boolean match = switch (filter.getSelectedIndex()) {
                case 1 -> "CHO_NHAP".equals(p.trangThai());
                case 2 -> Set.of("DA_NHAP", "DA_LUU").contains(p.trangThai());
                case 3 -> "DA_HUY".equals(p.trangThai());
                default -> true;
            };
            if (match && key(p.ma() + " " + p.nhaCungCap() + " " + p.nguoiLap()
                    + " " + p.nganSach()).contains(keyword)) {
                list.add(p);
                total = total.add(p.tong());
            }
        }
        // Thay danh sach truoc khi JTable phat su kien thay doi lua chon.
        shown = List.copyOf(list);
        model.setRowCount(0);
        for (Phieu p : shown) {
            model.addRow(new Object[]{
                    p.ma(), p.ngay(), p.nhaCungCap(), p.nguoiLap(), tien(p.tong()), trangThai(p.trangThai())
            });
        }
        summary.setText(shown.size() + " phiếu • Tổng các phiếu đang hiển thị: " + tien(total));
        if (!shown.isEmpty()) {
            table.setRowSelectionInterval(0, 0);
        }
        nut();
        SwingUtilities.invokeLater(() -> {
            if (table.getRowCount() > 0) {
                table.scrollRectToVisible(table.getCellRect(0, 0, true));
            }
        });
    }

    private void xem(boolean lichSu) {
        Phieu p = selected();
        if (busy || p == null) {
            return;
        }
        busy = true;
        nut();
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                PhieuNhapDAO dao = new PhieuNhapDAO();
                if (lichSu) {
                    return dao.lichSu(user, p.ma());
                }
                StringBuilder text = new StringBuilder();
                text.append(p.ma()).append(" • ").append(p.ngay()).append("\n")
                        .append(p.nhaCungCap()).append("\n")
                        .append("Ngân sách: ").append(p.nganSach()).append("\n")
                        .append("Ghi chú: ").append(Objects.toString(p.ghiChu(), "")).append("\n\n");
                for (var d : dao.chiTiet(user, p.ma())) {
                    text.append(d.ten()).append(" [").append(d.ma()).append("]\n")
                            .append(d.soLuong()).append(" cuốn × ").append(tien(d.gia()))
                            .append(" = ").append(tien(d.thanhTien())).append("\n\n");
                }
                text.append("TỔNG: ").append(tien(p.tong()));
                return text.toString();
            }
            @Override
            protected void done() {
                busy = false;
                nut();
                try {
                    JTextArea text = new JTextArea(get(), 22, 65);
                    text.setEditable(false);
                    text.setLineWrap(true);
                    text.setWrapStyleWord(true);
                    text.setFont(new Font("SansSerif", Font.PLAIN, 15));
                    text.setCaretPosition(0);
                    JOptionPane.showMessageDialog(PhieuNhapPanel.this, new JScrollPane(text),
                            (lichSu ? "Lịch sử " : "Chi tiết ") + p.ma(), JOptionPane.PLAIN_MESSAGE);
                } catch (Exception error) {
                    bao(error);
                }
            }
        }.execute();
    }

    private void xuLy(boolean nhapKho) {
        Phieu p = selected();
        if (busy || p == null) {
            return;
        }
        String reason = JOptionPane.showInputDialog(this, nhapKho
                ? "Xác nhận đã nhận đủ sách theo phiếu " + p.ma() + ".\nNhập ghi chú kiểm nhận:"
                : "Lý do hủy phiếu " + p.ma() + ":");
        if (reason == null) {
            return;
        }
        busy = true;
        nut();
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                new PhieuNhapDAO().xuLy(user, p.ma(), nhapKho, reason);
                return null;
            }
            @Override
            protected void done() {
                busy = false;
                try {
                    get();
                    JOptionPane.showMessageDialog(PhieuNhapPanel.this, nhapKho
                            ? "Đã nhập kho và ghi nhận chi ngân sách."
                            : "Đã hủy phiếu và giải phóng ngân sách giữ chỗ.");
                } catch (Exception error) {
                    bao(error);
                }
                lamMoi();
            }
        }.execute();
    }

    private void bao(Throwable error) {
        while (error.getCause() != null) {
            error = error.getCause();
        }
        summary.setText("Chưa tải hoặc xử lý được dữ liệu.");
        JOptionPane.showMessageDialog(this, error instanceof IllegalArgumentException
                ? error.getMessage() : "Kiểm tra kết nối MySQL và SQL nâng cấp bản 14.");
    }
}
