package view;
import dao.KhamPhaDAO;
import database.DatabaseConnection;
import model.SachKhamPha;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.sql.*;
import java.text.NumberFormat;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
public class ChiTietSachDialog extends JDialog  {
    public ChiTietSachDialog(Window owner,SachKhamPha s,BufferedImage image,Runnable khiDong) {
        this(owner,s,image,0,khiDong);
    }
    public ChiTietSachDialog(Window owner,SachKhamPha s,BufferedImage image,int maNguoiDung,Runnable khiDong) {
        super(owner,s.tenTaiLieu(),ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        GraphicsConfiguration gc=owner==null?GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration():owner.getGraphicsConfiguration();
        Rectangle r=gc.getBounds();
        Insets in=Toolkit.getDefaultToolkit().getScreenInsets(gc);
        setBounds(r.x+in.left,r.y+in.top,r.width-in.left-in.right,r.height-in.top-in.bottom);
        JPanel root=new JPanel(new BorderLayout());
        root.setBackground(new Color(244,245,239));
        JPanel header=new JPanel(new BorderLayout(14,0));
        header.setBackground(new Color(23,65,51));
        header.setBorder(new EmptyBorder(12,22,12,22));
        JButton back=new JButton("← Trở về khám phá");
        back.addActionListener(e->dispose());
        header.add(back,BorderLayout.WEST);
        JLabel brand=new JLabel("GÓC ĐỌC • "+s.tenTheLoai());
        brand.setForeground(Color.WHITE);
        brand.setFont(new Font("SansSerif",Font.BOLD,17));
        header.add(brand);
        root.add(header,BorderLayout.NORTH);
        JPanel content=new JPanel(new GridBagLayout());
        content.setOpaque(false);
        content.setBorder(new EmptyBorder(24,28,28,28));
        JPanel left=new JPanel(new GridBagLayout());
        left.setBackground(Color.WHITE);
        left.setBorder(new EmptyBorder(24,24,24,24));
        int y=0;
        BiaSachPanel bia=new BiaSachPanel(s,image);
        bia.setPreferredSize(new Dimension(280,300));
        put(left,bia,y++);
        put(left,vanBan(s.tenTaiLieu(),24,true),y++);
        put(left,vanBan("Tác giả: "+s.tacGia()+"\nKệ sách: "+s.tenTheLoai()+"\nNhà xuất bản: "+s.nhaXuatBan()+" • "+s.namXuatBan(),14,false),y++);
        JLabel price=new JLabel(NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(s.donGia())+" đ");
        price.setFont(new Font("SansSerif",Font.BOLD,28));
        price.setForeground(new Color(26,97,67));
        put(left,price,y++);
        JPanel summary=new JPanel(new BorderLayout());
        summary.setOpaque(false);
        summary.add(new SaoDanhGiaPanel(s.saoTrungBinh().doubleValue(),s.soDanhGia()+" đánh giá"));
        put(left,summary,y++);
        JLabel views=new JLabel("Lượt xem: "+s.luotXem());
        put(left,views,y++);
        put(left,vanBan("Còn "+s.soLuongCon()+" cuốn • Đã bán: "+s.soLuongDaBan()+"\n"+s.soTrang()+" trang • "+s.soChap()+" chap",14,false),y++);
        put(left,new ChonMuaSachPanel(maNguoiDung,s.maTaiLieu(),s.soLuongCon()),y++);
        put(left,vanBan("GIỚI THIỆU CUỐN SÁCH",17,true),y++);
        put(left,vanBan(s.moTa(),15,false),y++);
        JPanel right=new JPanel(new BorderLayout(0,16));
        right.setOpaque(false);
        right.add(vanBan("MỞ MỘT TRANG • KHÁM PHÁ MỘT THẾ GIỚI",19,true),BorderLayout.NORTH);
        DocThuPanel reader=new DocThuPanel(s.noiDungXemTruoc());
        right.add(reader);
        JPanel top=new JPanel(null) {
            public Dimension getPreferredSize() {
                int w=Math.max(600,getWidth());
                int lw=(int)(w*.37)-22;
                left.setSize(lw,1000);
                right.setSize(w-lw-22,1000);
                left.doLayout();
                return new Dimension(w,Math.max(left.getPreferredSize().height,730));
            }
            public void doLayout() {
                int w=getWidth(),lw=Math.max(1,(int)(w*.37)-22);
                left.setBounds(0,0,lw,getHeight());
                right.setBounds(lw+22,0,Math.max(1,w-lw-22),getHeight());
            }
        }
        ;
        top.setOpaque(false);
        top.add(left);
        top.add(right);
        GridBagConstraints c=new GridBagConstraints();
        c.gridy=0;
        c.gridx=0;
        c.gridwidth=2;
        c.weightx=1;
        c.fill=GridBagConstraints.HORIZONTAL;
        c.insets=new Insets(0,0,22,0);
        content.add(top,c);
        BinhLuanPanel reviews=new BinhLuanPanel(s.maTaiLieu(),maNguoiDung,b-> {
            summary.removeAll();
            summary.add(new SaoDanhGiaPanel(b.sao(),b.soDanhGia()+" đánh giá"));
            summary.revalidate();
            summary.repaint();
        });
        c.gridx=0;
        c.gridy=1;
        c.gridwidth=2;
        c.weightx=1;
        c.insets=new Insets(0,0,0,0);
        content.add(reviews,c);
        CuonChiTietSach scroll=new CuonChiTietSach(new KhungCuon(content));
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(26);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        root.add(scroll);
        setContentPane(root);
        setFocusTraversalPolicy(new LayoutFocusTraversalPolicy() {
            @Override public Component getInitialComponent(Window window) {
                return back;
            }
            @Override public Component getDefaultComponent(Container container) {
                return back;
            }
        });
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowOpened(java.awt.event.WindowEvent e) {
                back.requestFocusInWindow();
                SwingUtilities.invokeLater(()-> {
                    validate();
                    scroll.getViewport().setViewPosition(new Point(0,0));
                    scroll.getVerticalScrollBar().setValue(0);
                });
            }
        });
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosed(java.awt.event.WindowEvent e) {
                khiDong.run();
            }
        });
        new SwingWorker<dao.TrangDocThuDAO.Bang, Void>()  {
            protected dao.TrangDocThuDAO.Bang doInBackground() throws Exception  {
                return new dao.TrangDocThuDAO().lay(s.maTaiLieu());
            }
            protected void done()  {
                if (!isDisplayable()) return;
                try  {
                    reader.datTrang(get().trang());
                }
                catch (Exception ex)  {
                    views.setToolTipText("Chưa tải được trang đọc thử; kiểm tra SQL sửa lỗi 16.1.");
                }
            }
        }.execute();
        new SwingWorker<Void, Void>()  {
            protected Void doInBackground() throws Exception  {
                new KhamPhaDAO().tangLuotXem(s.maTaiLieu());
                return null;
            }
            protected void done()  {
                if (!isDisplayable()) return;
                try  {
                    get();
                    views.setText("Lượt xem: " + (s.luotXem() + 1));
                }
                catch (Exception ex)  {
                    views.setToolTipText("Chưa cập nhật được lượt xem.");
                }
            }
        }.execute();
    }
    private static void put(JPanel panel,Component item,int row) {
        GridBagConstraints c=new GridBagConstraints();
        c.gridx=0;
        c.gridy=row;
        c.weightx=1;
        c.fill=GridBagConstraints.HORIZONTAL;
        c.anchor=GridBagConstraints.NORTHWEST;
        c.insets=new Insets(0,0,12,0);
        panel.add(item,c);
    }
    private static JTextArea vanBan(String text,int size,boolean bold) {
        JTextArea a=new JTextArea(Objects.toString(text,"")) {
            public Dimension getPreferredSize() {
                int w=getWidth()>0?getWidth():300;
                javax.swing.text.View v=getUI().getRootView(this);
                v.setSize(Math.max(1,w),Float.MAX_VALUE);
                return new Dimension(w,(int)Math.ceil(v.getPreferredSpan(javax.swing.text.View.Y_AXIS))+8);
            }
        }
        ;
        a.setEditable(false);
        a.setFocusable(false);
        ((javax.swing.text.DefaultCaret)a.getCaret()).setUpdatePolicy(javax.swing.text.DefaultCaret.NEVER_UPDATE);
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        a.setOpaque(false);
        a.setFont(new Font("SansSerif",bold?Font.BOLD:Font.PLAIN,size));
        a.setForeground(new Color(40,57,47));
        a.setMinimumSize(new Dimension(0,30));
        return a;
    }
    private static class KhungCuon extends JPanel implements Scrollable {
        KhungCuon(JPanel content) {
            super(new BorderLayout());
            setOpaque(false);
            add(content,BorderLayout.NORTH);
        }
        public Dimension getPreferredScrollableViewportSize() {
            return new Dimension(1200,800);
        }
        public int getScrollableUnitIncrement(Rectangle r,int o,int d) {
            return 26;
        }
        public int getScrollableBlockIncrement(Rectangle r,int o,int d) {
            return r.height-50;
        }
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}
