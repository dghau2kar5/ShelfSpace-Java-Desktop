import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import view.LoginFrame;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(
                        UIManager.getCrossPlatformLookAndFeelClassName()
                );
            } catch (Exception e) {
                System.err.println(
                        "Sử dụng giao diện Swing mặc định."
                );
            }

            new LoginFrame().setVisible(true);
        });
    }
}