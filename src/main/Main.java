package main;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import db.DatabaseInitializer;
import ui.MainFrame;

public class Main {
    public static void main(String[] args) {
        try {
            DatabaseInitializer.initialize();
        } catch (Exception ex) {
            ex.printStackTrace();
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null,
                    "TymPay could not initialize its database.\n\n"
                    + ex.getMessage() + "\n\nCheck MySQL is running and the configured database account can create databases/tables.",
                    "Database Initialization Failed", JOptionPane.ERROR_MESSAGE));
            return;
        } // test
        service.AttendanceAutomationScheduler.start();
        SwingUtilities.invokeLater(() -> new MainFrame().setVisible(true));
    }
}
