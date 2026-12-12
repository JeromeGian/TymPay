package ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Window;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;

import service.EmployeeService;

/**
 * Small pop-up used by the manager to set a new PIN for an employee.
 * Open it from the edit-employee / employee-list screen:
 * new ChangePinDialog(SwingUtilities.getWindowAncestor(this), employeeId, fullName).setVisible(true);
 */
public class ChangePinDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    private static final Color NAVY = new Color(34, 56, 79);
    private static final Color BG = new Color(238, 243, 246);
    private static final Color GREEN = new Color(39, 124, 66);
    private static final Color MUTED = new Color(110, 110, 110);

    private final EmployeeService employeeService = new EmployeeService();
    private final int employeeId;

    private JPasswordField txtNewPin;
    private JPasswordField txtConfirmPin;

    public ChangePinDialog(Window owner, int employeeId, String employeeName) {
        super(owner, "Change PIN", Dialog.ModalityType.APPLICATION_MODAL);
        this.employeeId = employeeId;

        JPanel content = new JPanel(null);
        content.setBackground(BG);
        content.setPreferredSize(new Dimension(344, 260));
        setContentPane(content);

        RoundedPanel card = new RoundedPanel(18, Color.WHITE);
        card.setBounds(12, 12, 320, 236);
        content.add(card);

        JLabel lblTitle = new JLabel("Change PIN");
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 14));
        lblTitle.setBounds(16, 12, 288, 22);
        card.add(lblTitle);

        JLabel lblEmployee = new JLabel(employeeName);
        lblEmployee.setFont(new Font("SansSerif", Font.PLAIN, 12));
        lblEmployee.setForeground(MUTED);
        lblEmployee.setBounds(16, 33, 288, 18);
        card.add(lblEmployee);

        txtNewPin = new JPasswordField();
        addPinField(card, "New PIN", txtNewPin, 62);

        txtConfirmPin = new JPasswordField();
        addPinField(card, "Confirm new PIN", txtConfirmPin, 114);

        JLabel lblHint = new JLabel(EmployeeService.PIN_MIN_LENGTH + " to "
                + EmployeeService.PIN_MAX_LENGTH + " digits");
        lblHint.setFont(new Font("SansSerif", Font.PLAIN, 10));
        lblHint.setForeground(MUTED);
        lblHint.setBounds(16, 164, 288, 14);
        card.add(lblHint);

        JButton btnCancel = new JButton("Cancel");
        btnCancel.setFont(new Font("SansSerif", Font.BOLD, 11));
        btnCancel.setForeground(Color.WHITE);
        btnCancel.setBackground(NAVY);
        btnCancel.setOpaque(true);
        btnCancel.setBorderPainted(false);
        btnCancel.setFocusPainted(false);
        btnCancel.setBounds(16, 190, 100, 32);
        btnCancel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnCancel.addActionListener(e -> dispose());
        card.add(btnCancel);

        JButton btnSave = new JButton("Save PIN");
        btnSave.setFont(new Font("SansSerif", Font.BOLD, 11));
        btnSave.setForeground(Color.WHITE);
        btnSave.setBackground(GREEN);
        btnSave.setOpaque(true);
        btnSave.setBorderPainted(false);
        btnSave.setFocusPainted(false);
        btnSave.setBounds(192, 190, 112, 32);
        btnSave.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnSave.addActionListener(e -> savePin());
        card.add(btnSave);

        getRootPane().setDefaultButton(btnSave);
        setResizable(false);
        pack();
        setLocationRelativeTo(owner);
    }

    private void addPinField(RoundedPanel card, String labelText, JPasswordField field, int y) {
        JLabel label = new JLabel(labelText);
        label.setFont(new Font("SansSerif", Font.BOLD, 11));
        label.setBounds(16, y, 288, 15);
        card.add(label);

        field.setFont(new Font("SansSerif", Font.PLAIN, 12));
        field.setBounds(16, y + 17, 288, 27);
        card.add(field);
    }

    private void savePin() {
        String error = employeeService.resetPin(employeeId,
                new String(txtNewPin.getPassword()),
                new String(txtConfirmPin.getPassword()));

        if (error != null) {
            JOptionPane.showMessageDialog(this, error, "Check your entry", JOptionPane.WARNING_MESSAGE);
            return;
        }

        JOptionPane.showMessageDialog(this, "The PIN has been updated.",
                "PIN updated", JOptionPane.INFORMATION_MESSAGE);
        dispose();
    }
}
