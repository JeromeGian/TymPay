package ui;

import java.awt.CardLayout;
import java.awt.Dimension;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

import model.SystemConstants;
import model.User;

/**
 * Main application window.
 *
 * Handles login and role-based dashboard navigation.
 * Individual dashboards manage their own internal pages.
 */
public class MainFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    public static final int SCREEN_WIDTH = 1000;
    public static final int SCREEN_HEIGHT = 600;

    private static final String CARD_LOGIN = "login";
    private static final String CARD_DASHBOARD = "dashboard";

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cards = new JPanel(cardLayout);

    private LoginPanel loginPanel;
    private JPanel dashboardPanel;

    public MainFrame() {

        setTitle("TymPay");
        WindowIcon.apply(this);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);

        cards.setPreferredSize(
            new Dimension(SCREEN_WIDTH, SCREEN_HEIGHT)
        );

        setContentPane(cards);

        // Initialize Login Panel
        loginPanel = new LoginPanel(this);
        cards.add(loginPanel, CARD_LOGIN);

        pack();
        setLocationRelativeTo(null);

        showLogin();
    }

    // =====================================================
    // LOGIN NAVIGATION
    // =====================================================

    public void showLogin() {

        removeDashboard();

        if (loginPanel != null) {
            loginPanel.clearFields();
        }

        cardLayout.show(cards, CARD_LOGIN);

        setTitle("TymPay - Login");

        revalidate();
        repaint();
    }

    // =====================================================
    // ROLE-BASED DASHBOARD NAVIGATION
    // =====================================================

    public void showDashboard(User user) {

        if (user == null) {
            JOptionPane.showMessageDialog(
                this,
                "Unable to load user information.",
                "Login Error",
                JOptionPane.ERROR_MESSAGE
            );
            return;
        }

        JPanel panel;
        String title;

        String role = user.getUserRole();

        if (SystemConstants.ROLE_EMPLOYEE.equals(role)) {

            panel = new EmployeeDashboardPanel(this, user);
            title = "TymPay - Employee Portal";

        } else if (SystemConstants.ROLE_MANAGER.equals(role)) {

            panel = new ManagerDashboardPanel(this, user);
            title = "TymPay - Manager Portal";

        } else if (SystemConstants.ROLE_PAYROLL_CLERK.equals(role)) {

            // Payroll Clerk opens the integrated Payroll Processing page.
            panel = new PayrollProcessingPanel(this, user);
            title = "TymPay - Payroll Clerk Portal";

        } else {

            JOptionPane.showMessageDialog(
                this,
                "Unrecognized user role: " + role,
                "Access Error",
                JOptionPane.ERROR_MESSAGE
            );

            return;
        }

        // Remove previous dashboard before displaying the new one.
        removeDashboard();

        dashboardPanel = panel;

        cards.add(dashboardPanel, CARD_DASHBOARD);

        cardLayout.show(cards, CARD_DASHBOARD);

        setTitle(title);

        revalidate();
        repaint();
    }

    // =====================================================
    // DASHBOARD MANAGEMENT
    // =====================================================

    private void removeDashboard() {

        if (dashboardPanel != null) {

            cards.remove(dashboardPanel);
            dashboardPanel = null;

            cards.revalidate();
            cards.repaint();
        }
    }
}