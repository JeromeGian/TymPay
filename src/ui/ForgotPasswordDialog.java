package ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dialog;
import java.awt.Font;
import java.awt.Window;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import service.PasswordResetService;

/**
 * Modal account-recovery request form. This form does not directly reset
 * credentials; it submits a request for management review.
 */
public class ForgotPasswordDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    private static final Color NAVY = new Color(11, 37, 59);
    private static final Color RED = new Color(200, 16, 30);
    private static final Color INFO_BLUE = new Color(164, 199, 228);

    private final PasswordResetService resetService =
            new PasswordResetService();

    private JTextField txtUsername;
    private JTextField txtEmail;

    public ForgotPasswordDialog(Window owner) {
        super(owner, "Forgot Password", Dialog.ModalityType.APPLICATION_MODAL);

        setUndecorated(true);
        setSize(470, 362);
        setResizable(false);

        JPanel background = new JPanel(null);
        background.setBackground(NAVY);
        setContentPane(background);

        RoundedPanel card = new RoundedPanel(16, Color.WHITE);
        card.setBounds(0, 0, 470, 362);
        background.add(card);

        JLabel icon = new JLabel("\uD83D\uDD11");
        icon.setFont(new Font("SansSerif", Font.PLAIN, 20));
        icon.setForeground(RED);
        icon.setBounds(26, 14, 30, 30);
        card.add(icon);

        JLabel title = new JLabel("Forgot Password?");
        title.setFont(new Font("SansSerif", Font.BOLD, 23));
        title.setForeground(RED);
        title.setBounds(62, 13, 300, 32);
        card.add(title);

        JButton btnClose = new JButton("\u00D7");
        btnClose.setFont(new Font("SansSerif", Font.BOLD, 22));
        btnClose.setForeground(Color.WHITE);
        btnClose.setBackground(new Color(158, 171, 181));
        btnClose.setBorderPainted(false);
        btnClose.setFocusPainted(false);
        btnClose.setBounds(420, 15, 24, 24);
        btnClose.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnClose.addActionListener(e -> dispose());
        card.add(btnClose);

        RoundedPanel info = new RoundedPanel(10, INFO_BLUE);
        info.setBounds(13, 74, 444, 48);
        card.add(info);

        JLabel infoText = new JLabel(
                "<html>Enter your account details below. Management will review<br>"
                + "your request before resetting your login credential.</html>");
        infoText.setFont(new Font("SansSerif", Font.BOLD, 14));
        infoText.setForeground(NAVY);
        infoText.setBounds(22, 4, 420, 40);
        info.add(infoText);

        JLabel lblUsername = new JLabel("Username");
        lblUsername.setFont(new Font("SansSerif", Font.BOLD, 14));
        lblUsername.setBounds(17, 142, 200, 20);
        card.add(lblUsername);

        txtUsername = createField();
        txtUsername.setBounds(14, 165, 436, 40);
        card.add(txtUsername);

        JLabel lblEmail = new JLabel("Email (optional)");
        lblEmail.setFont(new Font("SansSerif", Font.BOLD, 14));
        lblEmail.setBounds(17, 213, 200, 20);
        card.add(lblEmail);

        txtEmail = createField();
        txtEmail.setBounds(14, 237, 436, 40);
        card.add(txtEmail);

        JButton btnCancel = new JButton("Cancel");
        styleButton(btnCancel, Color.WHITE, Color.BLACK);
        btnCancel.setBounds(87, 305, 127, 39);
        btnCancel.addActionListener(e -> dispose());
        card.add(btnCancel);

        JButton btnRequest = new JButton("Request Reset");
        styleButton(btnRequest, NAVY, Color.WHITE);
        btnRequest.setBounds(232, 305, 155, 39);
        btnRequest.addActionListener(e -> submitRequest());
        card.add(btnRequest);

        getRootPane().setDefaultButton(btnRequest);
        setLocationRelativeTo(owner);
    }

    private JTextField createField() {
        JTextField field = new JTextField();
        field.setFont(new Font("SansSerif", Font.PLAIN, 15));
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.DARK_GRAY, 1, true),
                BorderFactory.createEmptyBorder(0, 10, 0, 10)));
        return field;
    }

    private void styleButton(JButton button, Color background, Color foreground) {
        button.setFont(new Font("SansSerif", Font.BOLD, 14));
        button.setBackground(background);
        button.setForeground(foreground);
        button.setBorder(BorderFactory.createLineBorder(Color.DARK_GRAY, 1, true));
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private void submitRequest() {
        String username = txtUsername.getText().trim();
        String email = txtEmail.getText().trim();

        try {
            resetService.submitRequest(username, email);

            JOptionPane.showMessageDialog(
                    this,
                    "If the username matches an active TymPay account, "
                    + "the reset request has been sent to management for review.\n\n"
                    + "Management must verify your identity before changing "
                    + "your login credential.",
                    "Request Submitted",
                    JOptionPane.INFORMATION_MESSAGE);

            dispose();

        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(
                    this, ex.getMessage(), "Check Your Details",
                    JOptionPane.WARNING_MESSAGE);
        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(
                    this,
                    "The request could not be submitted because of a system or "
                    + "database problem. Please try again later.",
                    "Request Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }
}

