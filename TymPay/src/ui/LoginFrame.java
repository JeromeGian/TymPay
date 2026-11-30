package ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

import model.SystemConstants;
import model.User;
import service.AuthService;

public class LoginFrame extends JFrame {

    private static final Color NAVY = new Color(34, 56, 79);
    private static final Color RED = new Color(200, 16, 30);

    private JTextField txtUsername;
    private JPasswordField txtPassword;
    private AuthService authService = new AuthService();

    public LoginFrame() {
        setTitle("TymPay - Login");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1000, 600);
        setLocationRelativeTo(null);
        getContentPane().setBackground(NAVY);
        getContentPane().setLayout(null);

        initComponents();
    }

    private void initComponents() {
        RoundedPanel card = new RoundedPanel(24, Color.WHITE);
        card.setBounds(272, 115, 455, 369);
        getContentPane().add(card);

        JLabel lblWelcome = new JLabel("Welcome to TymPay!", SwingConstants.CENTER);
        lblWelcome.setFont(new Font("SansSerif", Font.BOLD, 15));
        lblWelcome.setBounds(0, 10, 455, 24);
        card.add(lblWelcome);

        JLabel lblTitle = new JLabel("Login to your account", SwingConstants.CENTER);
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 24));
        lblTitle.setBounds(0, 34, 455, 34);
        card.add(lblTitle);

        JLabel lblUsername = new JLabel("Username");
        lblUsername.setFont(new Font("SansSerif", Font.BOLD, 15));
        lblUsername.setBounds(28, 78, 200, 22);
        card.add(lblUsername);

        txtUsername = new JTextField();
        txtUsername.setBounds(28, 102, 399, 46);
        txtUsername.setFont(new Font("SansSerif", Font.PLAIN, 15));
        txtUsername.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.DARK_GRAY, 1, true),
                BorderFactory.createEmptyBorder(0, 10, 0, 10)));
        card.add(txtUsername);

        JLabel lblPassword = new JLabel("Password");
        lblPassword.setFont(new Font("SansSerif", Font.BOLD, 15));
        lblPassword.setBounds(28, 158, 200, 22);
        card.add(lblPassword);

        txtPassword = new JPasswordField();
        txtPassword.setBounds(28, 182, 399, 46);
        txtPassword.setFont(new Font("SansSerif", Font.PLAIN, 15));
        txtPassword.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.DARK_GRAY, 1, true),
                BorderFactory.createEmptyBorder(0, 10, 0, 10)));
        txtPassword.addActionListener(e -> doLogin()); // enter key
        card.add(txtPassword);

        JLabel lblForgot = new JLabel("Forgot Password?", SwingConstants.RIGHT);
        lblForgot.setFont(new Font("SansSerif", Font.BOLD, 14));
        lblForgot.setForeground(RED);
        lblForgot.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        lblForgot.setBounds(227, 234, 200, 22);
        lblForgot.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                // TODO: account recovery
                JOptionPane.showMessageDialog(LoginFrame.this, "Account recovery is not available yet.");
            }
        });
        card.add(lblForgot);

        JButton btnLogin = new JButton("Login");
        btnLogin.setFont(new Font("SansSerif", Font.BOLD, 16));
        btnLogin.setForeground(Color.WHITE);
        btnLogin.setBackground(RED);
        btnLogin.setOpaque(true);
        btnLogin.setBorderPainted(false);
        btnLogin.setFocusPainted(false);
        btnLogin.setBounds(80, 305, 295, 36);
        btnLogin.addActionListener(e -> doLogin());
        card.add(btnLogin);
    }

    private void doLogin() {
        String username = txtUsername.getText().trim();
        String password = new String(txtPassword.getPassword());

        try {
            User user = authService.login(username, password);

            if (user.getUserRole().equals(SystemConstants.ROLE_EMPLOYEE)) {
                new EmployeeDashboardFrame(user).setVisible(true);
                dispose();
            } else {
                // TODO: Manager dashboard and Payroll Clerk dashboard
                JOptionPane.showMessageDialog(this,
                        user.getUserRole() + " dashboard is not done yet.");
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Login failed",
                    JOptionPane.ERROR_MESSAGE);
        }
    }
}
