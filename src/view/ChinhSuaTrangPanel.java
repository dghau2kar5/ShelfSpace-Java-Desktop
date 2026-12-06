package view;

import dao.TrangDocThuDAO;
import dao.TrangDocThuDAO.Trang;
import java.awt.*;
import java.util.*;
import java.util.List;
import javax.swing.*;

public class ChinhSuaTrangPanel extends JPanel {
    private final List<Trang> pages = new ArrayList<>();
    private final DefaultListModel<String> model = new DefaultListModel<>();
    private final JList<String> list = new JList<>(model);
    private final JTextField image = new JTextField();
    private final JTextArea text = new JTextArea(12, 30);
    private final JComboBox<String> mode = new JComboBox<>(new String[]{"Ảnh + nội dung", "Ảnh", "Nội dung"});
    private final JLabel status = new JLabel("Đang tải trang đọc thử...");
    private final JButton add = new JButton("Thêm trang");
    private final JButton remove = new JButton("Xóa trang");
    private final JButton choose = new JButton("Chọn ảnh trang");
    private final JButton preview = new JButton("Xem thử");
    private int current = -1;
    private int version;
    private boolean ready;
    private boolean changing;

    public ChinhSuaTrangPanel(String book, String fallback) {
        super(new BorderLayout(12, 10));
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane navigation = new JScrollPane(list);
        navigation.setPreferredSize(new Dimension(115, 0));
        add(navigation, BorderLayout.WEST);
        JPanel body = new JPanel(new BorderLayout(0, 10));
        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.add(mode, BorderLayout.NORTH);
        JPanel path = new JPanel(new BorderLayout(8, 0));
        path.add(image);
        path.add(choose, BorderLayout.EAST);
        header.add(path);
        body.add(header, BorderLayout.NORTH);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setFont(new Font("SansSerif", Font.PLAIN, 15));
        body.add(new JScrollPane(text));
        body.add(new JLabel("Ảnh tự căn trong khung; nội dung dài tự tiếp tục ở trang kế tiếp."),
                BorderLayout.SOUTH);
        add(body);
        JPanel footer = new JPanel(new BorderLayout(0, 8));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.add(add);
        actions.add(remove);
        actions.add(preview);
        footer.add(actions, BorderLayout.NORTH);
        footer.add(status);
        add(footer, BorderLayout.SOUTH);
        list.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !changing) {
                store();
                current = list.getSelectedIndex();
                showPage();
            }
        });
        mode.addActionListener(e -> enabled());
        choose.addActionListener(e -> TaiLieuPanel.chonAnh(this, image));
        add.addActionListener(e -> {
            store();
            pages.add(new Trang("", ""));
            rebuild(pages.size() - 1);
            text.requestFocusInWindow();
        });
        remove.addActionListener(e -> {
            if (current >= 0) {
                pages.remove(current);
                rebuild(Math.min(current, pages.size() - 1));
            }
        });
        preview.addActionListener(e -> {
            try {
                List<Trang> rows = layTrang();
                DocThuPanel reader = new DocThuPanel("");
                reader.datTrang(rows);
                reader.setPreferredSize(new Dimension(760, 560));
                JOptionPane.showMessageDialog(this, reader, "Xem thử bố cục trang", JOptionPane.PLAIN_MESSAGE);
            } catch (IllegalArgumentException error) {
                JOptionPane.showMessageDialog(this, error.getMessage());
            }
        });
        enabled();
        if (book == null) {
            pages.addAll(TrangDocThuDAO.tuVanBan(fallback));
            ready = true;
            rebuild(pages.isEmpty() ? -1 : 0);
        } else {
            new SwingWorker<TrangDocThuDAO.Bang, Void>() {
                @Override
                protected TrangDocThuDAO.Bang doInBackground() throws Exception {
                    return new TrangDocThuDAO().lay(book);
                }
                @Override
                protected void done() {
                    try {
                        var data = get();
                        version = data.phienBan();
                        pages.addAll(data.trang());
                        ready = true;
                        rebuild(pages.isEmpty() ? -1 : 0);
                    } catch (Exception error) {
                        status.setText("Chưa tải được trang. Kiểm tra SQL sửa lỗi 16.1 rồi mở lại biểu mẫu.");
                    }
                    enabled();
                }
            }.execute();
        }
    }

    private void store() {
        if (!changing && current >= 0 && current < pages.size()) {
            pages.set(current, new Trang(mode.getSelectedIndex() == 2 ? "" : image.getText(),
                    mode.getSelectedIndex() == 1 ? "" : text.getText()));
        }
    }

    private void showPage() {
        changing = true;
        Trang t = current < 0 ? new Trang("", "") : pages.get(current);
        image.setText(Objects.toString(t.anh(), ""));
        text.setText(Objects.toString(t.chu(), ""));
        text.setCaretPosition(0);
        mode.setSelectedIndex(image.getText().isBlank() ? 2 : text.getText().isBlank() ? 1 : 0);
        changing = false;
        enabled();
    }

    private void rebuild(int selected) {
        changing = true;
        model.clear();
        for (int i = 0; i < pages.size(); i++) {
            model.addElement("Trang " + (i + 1));
        }
        current = selected;
        list.setSelectedIndex(selected);
        changing = false;
        showPage();
        status.setText(pages.size() + " trang • Lưu sách để lưu các thay đổi này.");
    }

    private void enabled() {
        boolean active = ready && current >= 0;
        add.setEnabled(ready);
        remove.setEnabled(active);
        preview.setEnabled(ready);
        mode.setEnabled(active);
        image.setEnabled(active && mode.getSelectedIndex() != 2);
        choose.setEnabled(active && mode.getSelectedIndex() != 2);
        text.setEnabled(active && mode.getSelectedIndex() != 1);
    }

    public List<Trang> layTrang() {
        if (!ready) {
            throw new IllegalArgumentException("Trang đọc thử chưa tải xong hoặc tải lỗi. Mở lại biểu mẫu sau khi kiểm tra kết nối.");
        }
        store();
        return TrangDocThuDAO.kiemTra(pages);
    }

    public int phienBan() {
        return version;
    }
}
