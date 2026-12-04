package ui;

import java.awt.CardLayout;
import java.awt.Dimension;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

import model.Employee;
import model.SystemConstants;
import model.User;

/**
 * The only window of the system.
 * Every screen is a JPanel that is swapped here using CardLayout.
 */
public class MainFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    public static final int SCREEN_WIDTH = 1000;
    public static final int SCREEN_HEIGHT = 600;

    private static final String CARD_LOGIN = "login";
    private static final String CARD_DASHBOARD = "dashboard";
    private static final String CARD_REQUEST = "request";

    private CardLayout cardLayout = new CardLayout();
    private JPanel cards = new JPanel(cardLayout);

    private LoginPanel loginPanel;
    private JPanel dashboardPanel; // depends on who is logged in
    private EmployeeRequestPanel requestPanel;

    public MainFrame() {
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setResizable(false);

        cards.setPreferredSize(new Dimension(SCREEN_WIDTH, SCREEN_HEIGHT));
        setContentPane(cards);

        loginPanel = new LoginPanel(this);
        cards.add(loginPanel, CARD_LOGIN);

        pack();
        setLocationRelativeTo(null);
        showLogin();
    }

    /** Shows the login screen and removes active user panels. */
    public void showLogin() {
        loginPanel.clearFields();
        cardLayout.show(cards, CARD_LOGIN);
        setTitle("TymPay - Login");
        removeDashboard();
        removeRequestPanel();
    }

    /** Creates and shows the dashboard that matches the user's role. */
    public void showDashboard(User user) {
        JPanel panel;
        String title;

        if (user.getUserRole().equals(SystemConstants.ROLE_EMPLOYEE)) {
            panel = new EmployeeDashboardPanel(this, user);
            title = "TymPay - Employee Portal";
        } else if (user.getUserRole().equals(SystemConstants.ROLE_MANAGER)) {
            panel = new ManagerDashboardFrame(this);
            title = "TymPay - Manager Portal";
        } else if (user.getUserRole().equals(SystemConstants.ROLE_PAYROLL_CLERK)) { // match your SystemConstants name
            panel = new PayclerkDashboardPanel(this, user);
            title = "TymPay - Payroll Clerk Portal";
        } else {
            // TODO: Payroll Clerk dashboard
            JOptionPane.showMessageDialog(this,
                    user.getUserRole() + " dashboard is not done yet.");
            return;
        }

        removeDashboard();
        dashboardPanel = panel;
        cards.add(dashboardPanel, CARD_DASHBOARD);
        cardLayout.show(cards, CARD_DASHBOARD);
        setTitle(title);
    }

    /** Shows the Employee Request panel inside CardLayout. */
    public void showEmployeeRequest(User user, Employee employee) {
        if (requestPanel == null) {
            requestPanel = new EmployeeRequestPanel(this, user, employee);
            cards.add(requestPanel, CARD_REQUEST);
        }
        cardLayout.show(cards, CARD_REQUEST);
        setTitle("TymPay - Employee Requests");
    }

    private void removeDashboard() {
        if (dashboardPanel != null) {
            cards.remove(dashboardPanel);
            dashboardPanel = null;
        }
    }

    private void removeRequestPanel() {
        if (requestPanel != null) {
            cards.remove(requestPanel);
            requestPanel = null;
        }
    }
}