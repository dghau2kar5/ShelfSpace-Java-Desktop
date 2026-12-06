package view;

import dao.KhamPhaDAO;
import dao.KhamPhaDAO.SapXep;
import dao.TheLoaiDAO;
import model.SachKhamPha;
import model.TheLoai;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.text.NumberFormat;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.*;

public class KhamPhaPanel extends JPanel {
	private record Ke(String ma, String ten) {
		@Override
		public String toString() {
			return ten;
		}
	}

	private record Khoang(String ten, Integer tu, Integer den) {
		@Override
		public String toString() {
			return ten;
		}
	}

	private record KetQua(List<SachKhamPha> sach, Map<String, BufferedImage> anh, boolean coQuyen) {
	}

	private final JTextField tim = new JTextField();
	private final JComboBox<Ke> ke = new JComboBox<>();
	private final JComboBox<String> loaiDoDai = new JComboBox<>(new String[] { "Số trang", "Số chap" });
	private final JComboBox<Khoang> khoang = new JComboBox<>(new Khoang[] { new Khoang("Tất cả độ dài", null, null),
			new Khoang("Dưới 100", 1, 99), new Khoang("100–200", 100, 200), new Khoang("201–300", 201, 300),
			new Khoang("301–400", 301, 400), new Khoang("401–500", 401, 500), new Khoang("Trên 500", 501, null) });
	private final JComboBox<SapXep> sapXep = new JComboBox<>(SapXep.values());
	private final JPanel cards = new LuoiSachPanel();
	private final JLabel ketQua = new JLabel("Đang tải danh mục...");
	private final javax.swing.Timer debounce;
	private SwingWorker<KetQua, Void> worker;
	private int lanTai;
	private boolean sanSang;
	private final int maNguoiDung;

	public KhamPhaPanel(String maKeBanDau) {
		this(maKeBanDau, 0);
	}

	public KhamPhaPanel(String maKeBanDau, int maNguoiDung) {
		this.maNguoiDung = maNguoiDung;
		setLayout(new BorderLayout(0, 14));
		setBackground(new Color(248, 246, 240));
		setBorder(new EmptyBorder(8, 28, 24, 28));
		JPanel controls = new JPanel();
		controls.setOpaque(false);
		controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));
		JLabel title = new JLabel("Khám phá sách");
		title.setFont(new Font("SansSerif", Font.BOLD, 26));
		title.setAlignmentX(Component.LEFT_ALIGNMENT);
		controls.add(title);
		controls.add(Box.createVerticalStrut(14));
		JPanel search = new JPanel(new BorderLayout(10, 0));
		search.setOpaque(false);
		tim.setFont(new Font("SansSerif", Font.PLAIN, 15));
		tim.setToolTipText("Tìm theo tên sách; có thể nhập một phần tên.");
		JButton find = new JButton("Tìm kiếm");
		search.add(tim);
		search.add(find, BorderLayout.EAST);
		search.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
		search.setAlignmentX(Component.LEFT_ALIGNMENT);
		controls.add(search);
		controls.add(Box.createVerticalStrut(12));
		JPanel filters = new JPanel(new GridLayout(1, 4, 8, 0));
		filters.setOpaque(false);
		filters.add(ke);
		filters.add(loaiDoDai);
		filters.add(khoang);
		filters.add(sapXep);
		filters.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
		filters.setAlignmentX(Component.LEFT_ALIGNMENT);
		controls.add(filters);
		controls.add(Box.createVerticalStrut(10));
		ketQua.setAlignmentX(Component.LEFT_ALIGNMENT);
		controls.add(ketQua);
		add(controls, BorderLayout.NORTH);
		cards.setOpaque(false);
		JScrollPane scroll = new JScrollPane(cards);
		scroll.setBorder(null);
		scroll.getVerticalScrollBar().setUnitIncrement(24);
		scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		add(scroll);
		scroll.getViewport().addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				cards.revalidate();
				cards.repaint();
			}
		});
		debounce = new javax.swing.Timer(300, e -> tai());
		debounce.setRepeats(false);
		tim.getDocument().addDocumentListener(new DocumentListener() {
			public void insertUpdate(DocumentEvent e) {
				doi();
			}

			public void removeUpdate(DocumentEvent e) {
				doi();
			}

			public void changedUpdate(DocumentEvent e) {
				doi();
			}
		});
		find.addActionListener(e -> tai());
		tim.addActionListener(e -> tai());
		for (JComboBox<?> combo : new JComboBox<?>[] { ke, loaiDoDai, khoang, sapXep })
			combo.addActionListener(e -> doi());
		new SwingWorker<List<TheLoai>, Void>() {
			@Override
			protected List<TheLoai> doInBackground() throws Exception {
				return new TheLoaiDAO().layTatCa();
			}

			@Override
			protected void done() {
				try {
					ke.addItem(new Ke(null, "Tất cả kệ sách"));
					for (TheLoai k : get())
						if ("HOAT_DONG".equals(k.trangThai())) {
							Ke item = new Ke(k.maTheLoai(), k.tenTheLoai());
							ke.addItem(item);
							if (k.maTheLoai().equals(maKeBanDau))
								ke.setSelectedItem(item);
						}
					sanSang = true;
					tai();
				} catch (Exception e) {
					ketQua.setText("Không tải được kệ sách. Hãy mở lại trang sau khi kiểm tra CSDL.");
				}
			}
		}.execute();
	}

	public void lamMoi() {
		tai();
	}

	private void doi() {
		if (sanSang)
			debounce.restart();
	}

	private void tai() {
		if (!sanSang)
			return;
		debounce.stop();
		int lan = ++lanTai;
		if (worker != null)
			worker.cancel(true);
		String tuKhoa = tim.getText();
		Ke k = (Ke) ke.getSelectedItem();
		Khoang range = (Khoang) khoang.getSelectedItem();
		boolean chap = loaiDoDai.getSelectedIndex() == 1;
		SapXep sort = (SapXep) sapXep.getSelectedItem();
		ketQua.setText("Đang tìm sách...");
		worker = new SwingWorker<>() {
			@Override
			protected KetQua doInBackground() throws Exception {
				List<SachKhamPha> list = new KhamPhaDAO().tim(tuKhoa, k == null ? null : k.ma(), chap, range.tu(),
						range.den(), sort);
				Map<String, BufferedImage> images = new HashMap<>();
				for (SachKhamPha s : list) {
					if (isCancelled())
						return null;
					images.put(s.maTaiLieu(), BiaSachPanel.docAnh(s.anhBia()));
				}
				return new KetQua(list, images, new dao.GioSachDAO().coQuyen(maNguoiDung));
			}

			@Override
			protected void done() {
				if (isCancelled() || lan != lanTai)
					return;
				try {
					KetQua result = get();
					cards.removeAll();
					for (SachKhamPha s : result.sach())
						cards.add(taoThe(s, result.anh().get(s.maTaiLieu()), result.coQuyen()));
					ketQua.setText(result.sach().size() + " sách phù hợp"
							+ (result.sach().isEmpty() ? " — thử đổi bộ lọc." : ""));
					cards.revalidate();
					cards.repaint();
				} catch (Exception e) {
					ketQua.setText("Không tải được sách. Kiểm tra MySQL/XAMPP và bấm Tìm kiếm lại.");
				}
			}
		};
		worker.execute();
	}

	private JPanel taoThe(SachKhamPha sach, BufferedImage image, boolean coQuyen) {
		JPanel card = new JPanel(new BorderLayout(0, 10));
		card.setBackground(Color.WHITE);
		card.setBorder(new EmptyBorder(12, 12, 14, 12));
		card.setMinimumSize(new Dimension(0, 0));
		BiaSachPanel cover = new BiaSachPanel(sach, image);
		cover.setPreferredSize(new Dimension(180, 220));
		card.add(cover, BorderLayout.NORTH);
		JPanel info = new JPanel(new GridLayout(0, 1, 0, 3));
		info.setOpaque(false);
		JTextArea title = new JTextArea(sach.tenTaiLieu());
		title.setEditable(false);
		title.setLineWrap(true);
		title.setWrapStyleWord(true);
		title.setFont(new Font("SansSerif", Font.BOLD, 14));
		title.setToolTipText(sach.tenTaiLieu());
		info.add(title);
		JTextArea author = new JTextArea(sach.tacGia());
		author.setEditable(false);
		author.setLineWrap(true);
		author.setWrapStyleWord(true);
		author.setFont(new Font("SansSerif", Font.PLAIN, 13));
		info.add(author);
		JLabel price = new JLabel(
				NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(sach.donGia()) + " đ");
		price.setForeground(new Color(20, 75, 54));
		price.setFont(new Font("SansSerif", Font.BOLD, 17));
		info.add(price);
		info.add(new SaoDanhGiaPanel(sach.saoTrungBinh().doubleValue(), sach.soDanhGia() + " đánh giá"));
		info.add(new JLabel(sach.luotXem() + " lượt xem • còn " + sach.soLuongCon()));
		card.add(info);
		JButton detail = new JButton("Xem sách  →");
		detail.setBackground(new Color(26, 79, 61));
		detail.setForeground(Color.WHITE);
		detail.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		detail.addActionListener(
				e -> new ChiTietSachDialog(SwingUtilities.getWindowAncestor(this), sach, image, maNguoiDung, () -> {
					if (isShowing())
						tai();
				}).setVisible(true));
		JPanel actions = new JPanel(new BorderLayout(0, 6));
		actions.setOpaque(false);
		actions.add(new MuaNhanhPanel(maNguoiDung, sach.maTaiLieu(), sach.soLuongCon(), coQuyen, () -> {
			if (isShowing())
				tai();
		}));
		actions.add(detail, BorderLayout.SOUTH);
		card.add(actions, BorderLayout.SOUTH);
		return card;
	}

	@Override
	public void removeNotify() {
		debounce.stop();
		if (worker != null)
			worker.cancel(true);
		super.removeNotify();
	}
}
