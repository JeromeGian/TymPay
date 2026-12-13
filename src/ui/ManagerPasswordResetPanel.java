package ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableColumnModel;

import model.PasswordResetRequest;
import model.SystemConstants;
import model.User;
import service.PasswordResetService;

/**
 * Manager-only view for reviewing credential recovery requests.
 */
public class ManagerPasswordResetPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final Color BG = new Color(238, 243, 246);
    private static final Color NAVY = new Color(34, 56, 79);
    private static final Color RED = new Color(200, 16, 30);
    private static final Color MUTED_TEXT = new Color(95, 105, 115);
    private static final Color BORDER_COLOR = new Color(214, 222, 228);
    private static final Color TABLE_HEADER_BG = new Color(245, 248, 250);

    private static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a");

    private final User managerUser;
    private final Runnable refreshCallback;
    private final PasswordResetService resetService = new PasswordResetService();

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[] {"Username", "Role", "Contact Email", "Requested At"}, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final JTable requestsTable = new JTable(tableModel);
    private List<PasswordResetRequest> pendingRequests = new ArrayList<>();
    private JLabel lblCount;

    public ManagerPasswordResetPanel(User managerUser, Runnable refreshCallback) {
        this.managerUser = managerUser;
        this.refreshCallback = refreshCallback;

        setPreferredSize(new Dimension(810, 600));
        setBackground(BG);
        setLayout(null);

        initComponents();
        refreshRequests();
    }

    private void initComponents() {
        // Full-width header so the title never truncates ("Password Reset Req...")
        JLabel lblTitle = new JLabel("Password Reset Requests");
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 22));
        lblTitle.setForeground(NAVY);
        lblTitle.setBounds(20, 18, 770, 30);
        add(lblTitle);

        JLabel lblSubtitle = new JLabel("Review employee and staff account recovery requests");
        lblSubtitle.setFont(new Font("SansSerif", Font.PLAIN, 13));
        lblSubtitle.setForeground(MUTED_TEXT);
        lblSubtitle.setBounds(20, 50, 770, 20);
        add(lblSubtitle);

        // Status count + top-right Refresh action
        lblCount = new JLabel("Pending requests: 0");
        lblCount.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblCount.setForeground(NAVY);
        lblCount.setBounds(20, 92, 300, 28);
        add(lblCount);

        JButton btnRefresh = new JButton("Refresh");
        btnRefresh.setFont(new Font("SansSerif", Font.PLAIN, 12));
        btnRefresh.setBackground(Color.WHITE);
        btnRefresh.setForeground(NAVY);
        btnRefresh.setFocusPainted(false);
        btnRefresh.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnRefresh.setBounds(692, 88, 100, 32);
        btnRefresh.addActionListener(e -> refreshRequests());
        add(btnRefresh);

        // Clean table styling and column sizing
        styleTable();

        JScrollPane scroll = new JScrollPane(requestsTable);
        scroll.setBounds(20, 130, 772, 340);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER_COLOR));
        scroll.getViewport().setBackground(Color.WHITE);
        add(scroll);

        // Security reminder aligned left, action buttons aligned right
        JLabel note = new JLabel(
                "<html>Verify the person's identity before changing any credential.<br>"
                + "Provide the new credential through a verified private channel.</html>");
        note.setFont(new Font("SansSerif", Font.PLAIN, 11));
        note.setForeground(MUTED_TEXT);
        note.setBounds(20, 488, 450, 36);
        add(note);

        JButton btnReset = createActionButton("Reset Credential", NAVY, 482, 488, 155, 38);
        btnReset.addActionListener(e -> resetSelectedRequest());
        add(btnReset);

        JButton btnReject = createActionButton("Reject Request", RED, 647, 488, 145, 38);
        btnReject.addActionListener(e -> rejectSelectedRequest());
        add(btnReject);
    }

    private void styleTable() {
        requestsTable.setRowHeight(36);
        requestsTable.setFont(new Font("SansSerif", Font.PLAIN, 13));
        requestsTable.setForeground(new Color(35, 40, 45));
        requestsTable.setGridColor(new Color(232, 237, 241));
        requestsTable.setShowVerticalLines(false);
        requestsTable.setIntercellSpacing(new Dimension(12, 1));
        requestsTable.setSelectionBackground(new Color(224, 236, 248));
        requestsTable.setSelectionForeground(NAVY);
        requestsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        requestsTable.setFillsViewportHeight(true);
        requestsTable.setAutoCreateRowSorter(true);

        JTableHeader header = requestsTable.getTableHeader();
        header.setFont(new Font("SansSerif", Font.BOLD, 12));
        header.setBackground(TABLE_HEADER_BG);
        header.setForeground(NAVY);
        header.setPreferredSize(new Dimension(0, 36));
        header.setReorderingAllowed(false);

        TableColumnModel columns = requestsTable.getColumnModel();
        columns.getColumn(0).setPreferredWidth(155); // Username
        columns.getColumn(1).setPreferredWidth(115); // Role
        columns.getColumn(2).setPreferredWidth(290); // Contact Email
        columns.getColumn(3).setPreferredWidth(212); // Requested At
    }

    private JButton createActionButton(String text, Color bgColor, int x, int y, int width, int height) {
        JButton button = new JButton(text);
        button.setFont(new Font("SansSerif", Font.BOLD, 12));
        button.setBackground(bgColor);
        button.setForeground(Color.WHITE);
        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setOpaque(true);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setBounds(x, y, width, height);
        return button;
    }

    public void refreshRequests() {
        tableModel.setRowCount(0);
        pendingRequests.clear();

        try {
            pendingRequests = resetService.getPendingRequests();

            for (PasswordResetRequest request : pendingRequests) {
                Timestamp requestedAt = request.getRequestedAt();
                String dateText = requestedAt == null
                        ? "—"
                        : requestedAt.toLocalDateTime().format(DATE_TIME_FORMAT);

                tableModel.addRow(new Object[] {
                        request.getUsername(),
                        request.getUserRole(),
                        blankDash(request.getSubmittedEmail()),
                        dateText
                });
            }

            lblCount.setText("Pending requests: " + pendingRequests.size());

        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(
                    this,
                    "Unable to load password reset requests.\n" + ex.getMessage(),
                    "Database Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private String blankDash(String value) {
        return value == null || value.trim().isEmpty() ? "—" : value;
    }

    private PasswordResetRequest getSelectedRequest() {
        int viewRow = requestsTable.getSelectedRow();

        if (viewRow < 0) {
            JOptionPane.showMessageDialog(
                    this,
                    "Please select a request first.",
                    "No Request Selected",
                    JOptionPane.WARNING_MESSAGE);
            return null;
        }

        int modelRow = requestsTable.convertRowIndexToModel(viewRow);
        if (modelRow < 0 || modelRow >= pendingRequests.size()) {
            return null;
        }

        return pendingRequests.get(modelRow);
    }

    private void resetSelectedRequest() {
        PasswordResetRequest request = getSelectedRequest();
        if (request == null) {
            return;
        }

        boolean employee = SystemConstants.ROLE_EMPLOYEE.equals(request.getUserRole());

        String promptLabel = employee
                ? "Enter a new 4-digit Employee PIN:"
                : "Enter a new password (at least 8 characters):";

        String warningHtml = "<html><body style='width: 280px;'>"
                + "Verify this person's identity before proceeding.<br>"
                + "The new credential must be shared through a verified private channel."
                + "</body></html>";

        JPasswordField txtNew = new JPasswordField(18);
        JPasswordField txtConfirm = new JPasswordField(18);

        JPanel form = new JPanel(new GridLayout(0, 1, 4, 6));
        form.add(new JLabel(warningHtml));
        form.add(new JLabel(promptLabel));
        form.add(txtNew);
        form.add(new JLabel("Confirm new credential:"));
        form.add(txtConfirm);

        int result = JOptionPane.showConfirmDialog(
                this,
                form,
                "Reset Credential for " + request.getUsername(),
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE);

        if (result != JOptionPane.OK_OPTION) {
            clearPasswordFields(txtNew, txtConfirm);
            return;
        }

        char[] newChars = txtNew.getPassword();
        char[] confirmChars = txtConfirm.getPassword();

        try {
            if (!Arrays.equals(newChars, confirmChars)) {
                JOptionPane.showMessageDialog(
                        this,
                        "The credentials do not match.",
                        "Mismatch",
                        JOptionPane.WARNING_MESSAGE);
                return;
            }

            String credential = new String(newChars);

            boolean completed = resetService.completeReset(
                    request.getRequestId(),
                    managerUser == null ? 0 : managerUser.getUserId(),
                    request.getUserRole(),
                    credential);

            if (!completed) {
                JOptionPane.showMessageDialog(
                        this,
                        "The request could not be completed. It may have already "
                        + "been reviewed, or your account may not have Manager access.",
                        "Reset Not Completed",
                        JOptionPane.WARNING_MESSAGE);
                return;
            }

            JOptionPane.showMessageDialog(
                    this,
                    "The credential was updated successfully.\n"
                    + "Please deliver it to the account owner through a verified private channel.",
                    "Credential Reset",
                    JOptionPane.INFORMATION_MESSAGE);

            refreshRequests();
            if (refreshCallback != null) {
                refreshCallback.run();
            }

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(
                    this,
                    ex.getMessage(),
                    "Unable to Reset Credential",
                    JOptionPane.WARNING_MESSAGE);
        } finally {
            Arrays.fill(newChars, '\0');
            Arrays.fill(confirmChars, '\0');
            clearPasswordFields(txtNew, txtConfirm);
        }
    }

    private void clearPasswordFields(JPasswordField... fields) {
        for (JPasswordField field : fields) {
            if (field != null) {
                field.setText("");
            }
        }
    }

    private void rejectSelectedRequest() {
        PasswordResetRequest request = getSelectedRequest();
        if (request == null) {
            return;
        }

        int choice = JOptionPane.showConfirmDialog(
                this,
                "Reject the password reset request for " + request.getUsername() + "?",
                "Confirm Rejection",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);

        if (choice != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            boolean rejected = resetService.rejectRequest(
                    request.getRequestId(),
                    managerUser == null ? 0 : managerUser.getUserId(),
                    "Rejected by management.");

            if (!rejected) {
                JOptionPane.showMessageDialog(
                        this,
                        "The request could not be rejected. It may already have been reviewed.",
                        "Action Not Completed",
                        JOptionPane.WARNING_MESSAGE);
                return;
            }

            refreshRequests();
            if (refreshCallback != null) {
                refreshCallback.run();
            }

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Unable to reject request.\n" + ex.getMessage(),
                    "Database Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }
}