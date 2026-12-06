package view;

import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import javax.swing.text.JTextComponent;

public class CuonChiTietSach extends JScrollPane {
    private boolean tuongTac;
    private boolean theoDoi;
    private final AWTEventListener thaoTac = event -> {
        if (event.getSource() instanceof Component component
                && SwingUtilities.isDescendingFrom(component, this)
                && (event.getID() == MouseEvent.MOUSE_PRESSED
                || event.getID() == MouseEvent.MOUSE_WHEEL
                || event.getID() == KeyEvent.KEY_PRESSED)) {
            tuongTac = true;
        }
    };

    public CuonChiTietSach(JComponent content) {
        super();
        JViewport viewport = new JViewport() {
            @Override
            public void setViewPosition(Point point) {
                super.setViewPosition(tuongTac ? point : new Point(point.x, 0));
            }

            @Override
            public void scrollRectToVisible(Rectangle rectangle) {
                Component focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
                if (tuongTac && focused instanceof JTextComponent text && text.isEditable()
                        && SwingUtilities.isDescendingFrom(focused, getView())) {
                    super.scrollRectToVisible(rectangle);
                }
            }
        };
        setViewport(viewport);
        setViewportView(content);
        setBorder(null);
        getVerticalScrollBar().setUnitIncrement(26);
        setHorizontalScrollBarPolicy(HORIZONTAL_SCROLLBAR_NEVER);
    }

    @Override
    protected void processMouseWheelEvent(MouseWheelEvent event) {
        tuongTac = true;
        super.processMouseWheelEvent(event);
    }

    @Override
    public void addNotify() {
        super.addNotify();
        if (!theoDoi) {
            Toolkit.getDefaultToolkit().addAWTEventListener(thaoTac,
                    AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_WHEEL_EVENT_MASK | AWTEvent.KEY_EVENT_MASK);
            theoDoi = true;
        }
    }

    @Override
    public void removeNotify() {
        if (theoDoi) {
            Toolkit.getDefaultToolkit().removeAWTEventListener(thaoTac);
            theoDoi = false;
        }
        super.removeNotify();
    }

    public void veDau() {
        tuongTac = false;
        getViewport().setViewPosition(new Point(0, 0));
        getVerticalScrollBar().setValue(0);
    }
}
