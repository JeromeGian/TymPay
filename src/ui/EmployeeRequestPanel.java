
package ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;

import dao.EmployeeRequestDAO;
import model.Employee;
import model.EmployeeRequest;
import model.User;

public class EmployeeRequestPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final Color BG = new Color(238, 243, 246);
    private static final Color GREEN = new Color(39, 124, 66);
    private static final Color TEXT = new Color(25, 25, 25);
    private static final Color LINE = new Color(218, 222, 225);

    private static final DateTimeFormatter DATE_FORMAT =
        DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.ENGLISH);

    private static final DateTimeFormatter DISPLAY_DATE_FORMAT =
        DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);

    private static final DateTimeFormatter TIME_FORMAT =
        DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);

    private final Employee employee;
    private final EmployeeRequestDAO requestDAO = new EmployeeRequestDAO();

    private JComboBox<String> cmbRequestType;
    private JComboBox<String> cmbLeaveType;

    private JPanel detailsPanel;
    private JPanel requestsListPanel;

    private JTextArea txtReason;

    private JTextField txtStartDate;
    private JTextField txtEndDate;
    private JTextField txtRequestDate;
    private JTextField txtOvertimeHours;
    private JTextField txtCorrectedTimeIn;
    private JTextField txtCorrectedTimeOut;

    private JButton btnSubmit;

    public EmployeeRequestPanel(MainFrame mainFrame, User user, Employee employee) {

        this.employee = employee;

        setBackground(BG);
        setLayout(null);
        setPreferredSize(new java.awt.Dimension(810, 600));

        initRequestPage();
        loadLeaveTypes();
        refreshRequestsList();
    }

    private void initRequestPage() {

        JLabel lblTitle = new JLabel("Requests");
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 34));
        lblTitle.setForeground(Color.BLACK);
        lblTitle.setBounds(22, 24, 400, 42);
        add(lblTitle);

        JLabel lblSubtitle =
            new JLabel("Ask for leave, overtime, or time correction");

        lblSubtitle.setFont(new Font("SansSerif", Font.PLAIN, 14));
        lblSubtitle.setBounds(24, 68, 500, 22);
        add(lblSubtitle);

        initNewRequestCard();
        initMyRequestsCard();
    }

    private void initNewRequestCard() {

        RoundedPanel card = new RoundedPanel(18, Color.WHITE);
        card.setBounds(20, 108, 405, 468);
        add(card);

        JLabel lblCardTitle = new JLabel("New Requests");
        lblCardTitle.setFont(new Font("SansSerif", Font.BOLD, 14));
        lblCardTitle.setBounds(16, 12, 250, 22);
        card.add(lblCardTitle);

        JLabel lblRequestType = new JLabel("Request type");
        lblRequestType.setFont(new Font("SansSerif", Font.BOLD, 11));
        lblRequestType.setBounds(14, 42, 375, 17);
        card.add(lblRequestType);

        cmbRequestType = new JComboBox<>(new String[] {
            "Leave", "Overtime", "Time Correction"
        });

        cmbRequestType.setFont(new Font("SansSerif", Font.PLAIN, 12));
        cmbRequestType.setBounds(14, 61, 377, 28);
        card.add(cmbRequestType);

        detailsPanel = new JPanel(null);
        detailsPanel.setOpaque(false);
        detailsPanel.setBounds(14, 98, 377, 305);
        card.add(detailsPanel);

        btnSubmit = new JButton("Send to manager");
        btnSubmit.setFont(new Font("SansSerif", Font.BOLD, 11));
        btnSubmit.setForeground(Color.WHITE);
        btnSubmit.setBackground(GREEN);
        btnSubmit.setOpaque(true);
        btnSubmit.setBorderPainted(false);
        btnSubmit.setFocusPainted(false);
        btnSubmit.setBounds(14, 418, 177, 32);
        btnSubmit.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnSubmit.addActionListener(e -> submitRequest());
        card.add(btnSubmit);

        cmbRequestType.addActionListener(e -> rebuildDynamicFields());

        rebuildDynamicFields();
    }

    private void initMyRequestsCard() {

        RoundedPanel card = new RoundedPanel(18, Color.WHITE);
        card.setBounds(440, 108, 355, 468);
        add(card);

        JLabel lblTitle = new JLabel("My Requests");
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 14));
        lblTitle.setBounds(18, 12, 250, 22);
        card.add(lblTitle);

        JPanel divider = new JPanel();
        divider.setBackground(LINE);
        divider.setBounds(0, 45, 355, 1);
        card.add(divider);

        requestsListPanel = new JPanel();
        requestsListPanel.setBackground(Color.WHITE);
        requestsListPanel.setLayout(new BoxLayout(
            requestsListPanel, BoxLayout.Y_AXIS
        ));

        JScrollPane scrollPane = new JScrollPane(requestsListPanel);
        scrollPane.setBounds(0, 47, 355, 421);
        scrollPane.setBorder(null);
        scrollPane.getViewport().setBackground(Color.WHITE);
        scrollPane.setHorizontalScrollBarPolicy(
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER
        );

        card.add(scrollPane);
    }

    private void loadLeaveTypes() {

        try {

            List<String> leaveTypes = requestDAO.getLeaveTypes();

            if (cmbLeaveType != null) {
                cmbLeaveType.removeAllItems();

                for (String leaveType : leaveTypes) {
                    cmbLeaveType.addItem(leaveType);
                }
            }

        } catch (Exception e) {

            e.printStackTrace();

            JOptionPane.showMessageDialog(
                this,
                "Unable to load leave categories from the database.\n"
                    + e.getMessage(),
                "Database Error",
                JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void rebuildDynamicFields() {

        detailsPanel.removeAll();

        cmbLeaveType = null;
        txtStartDate = null;
        txtEndDate = null;
        txtRequestDate = null;
        txtOvertimeHours = null;
        txtCorrectedTimeIn = null;
        txtCorrectedTimeOut = null;
        txtReason = null;

        String selectedType = (String) cmbRequestType.getSelectedItem();

        int y = 0;

        if ("Leave".equals(selectedType)) {

            cmbLeaveType = new JComboBox<>();

            y = addComboField(
                detailsPanel, "Leave category", cmbLeaveType, y
            );

            txtStartDate = new JTextField();
            txtStartDate.setToolTipText("MM/dd/yyyy");

            y = addTextField(
                detailsPanel, "Start date (MM/DD/YYYY)", txtStartDate, y
            );

            txtEndDate = new JTextField();
            txtEndDate.setToolTipText("MM/dd/yyyy");

            y = addTextField(
                detailsPanel, "End date (MM/DD/YYYY)", txtEndDate, y
            );

            loadLeaveTypes();

        } else if ("Overtime".equals(selectedType)) {

            txtRequestDate = new JTextField();
            txtRequestDate.setToolTipText("MM/dd/yyyy");

            y = addTextField(
                detailsPanel, "Overtime date (MM/DD/YYYY)",
                txtRequestDate, y
            );

            txtOvertimeHours = new JTextField();
            txtOvertimeHours.setToolTipText("Example: 1.5");

            y = addTextField(
                detailsPanel, "Requested overtime hours",
                txtOvertimeHours, y
            );

        } else {

            txtRequestDate = new JTextField();
            txtRequestDate.setToolTipText("MM/dd/yyyy");

            y = addTextField(
                detailsPanel, "Attendance date (MM/DD/YYYY)",
                txtRequestDate, y
            );

            txtCorrectedTimeIn = new JTextField();
            txtCorrectedTimeIn.setToolTipText(
                "HH:mm, 24-hour time; may be left blank"
            );

            y = addTextField(
                detailsPanel, "Corrected time in (HH:MM)",
                txtCorrectedTimeIn, y
            );

            txtCorrectedTimeOut = new JTextField();
            txtCorrectedTimeOut.setToolTipText(
                "HH:mm, 24-hour time; may be left blank"
            );

            y = addTextField(
                detailsPanel, "Corrected time out (HH:MM)",
                txtCorrectedTimeOut, y
            );
        }

        JLabel lblReason = new JLabel("Reason");
        lblReason.setFont(new Font("SansSerif", Font.BOLD, 11));
        lblReason.setBounds(0, y, 377, 15);
        detailsPanel.add(lblReason);

        txtReason = new JTextArea();
        txtReason.setFont(new Font("SansSerif", Font.PLAIN, 12));
        txtReason.setLineWrap(true);
        txtReason.setWrapStyleWord(true);

        txtReason.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(150, 150, 150)),
            new EmptyBorder(5, 6, 5, 6)
        ));

        JScrollPane reasonScroll = new JScrollPane(txtReason);
        reasonScroll.setBorder(null);
        reasonScroll.setBounds(0, y + 17, 377, 54);

        detailsPanel.add(reasonScroll);

        detailsPanel.revalidate();
        detailsPanel.repaint();
    }

    private int addTextField(
        JPanel panel, String labelText, JTextField field, int y
    ) {

        JLabel label = new JLabel(labelText);
        label.setFont(new Font("SansSerif", Font.BOLD, 11));
        label.setBounds(0, y, 377, 15);
        panel.add(label);

        field.setFont(new Font("SansSerif", Font.PLAIN, 12));
        field.setBounds(0, y + 17, 377, 27);
        panel.add(field);

        return y + 48;
    }

    private int addComboField(
        JPanel panel, String labelText, JComboBox<String> combo, int y
    ) {

        JLabel label = new JLabel(labelText);
        label.setFont(new Font("SansSerif", Font.BOLD, 11));
        label.setBounds(0, y, 377, 15);
        panel.add(label);

        combo.setFont(new Font("SansSerif", Font.PLAIN, 12));
        combo.setBounds(0, y + 17, 377, 27);
        panel.add(combo);

        return y + 48;
    }

    private void submitRequest() {

        if (employee == null) {
            showValidationError("Employee information could not be loaded.");
            return;
        }

        String selectedType = (String) cmbRequestType.getSelectedItem();
        String reason = txtReason.getText().trim();

        if (reason.isEmpty()) {
            showValidationError("Please provide a reason for your request.");
            return;
        }

        EmployeeRequest request = new EmployeeRequest();

        request.setEmployeeId(employee.getEmployeeId());
        request.setReason(reason);
        request.setRequestStatus(EmployeeRequest.STATUS_PENDING);
        request.setDateSubmitted(LocalDateTime.now());

        try {

            if ("Leave".equals(selectedType)) {

                if (cmbLeaveType == null
                        || cmbLeaveType.getSelectedItem() == null) {
                    showValidationError(
                        "There are no leave categories available. "
                            + "Please check the leave_types table."
                    );
                    return;
                }

                LocalDate startDate = LocalDate.parse(
                    txtStartDate.getText().trim(), DATE_FORMAT
                );

                LocalDate endDate = LocalDate.parse(
                    txtEndDate.getText().trim(), DATE_FORMAT
                );

                if (endDate.isBefore(startDate)) {
                    showValidationError(
                        "The leave end date cannot be earlier than the start date."
                    );
                    return;
                }

                request.setRequestType(EmployeeRequest.TYPE_LEAVE);
                request.setLeaveType(
                    (String) cmbLeaveType.getSelectedItem()
                );
                request.setStartDate(startDate);
                request.setEndDate(endDate);

            } else if ("Overtime".equals(selectedType)) {

                LocalDate overtimeDate = LocalDate.parse(
                    txtRequestDate.getText().trim(), DATE_FORMAT
                );

                double hours = Double.parseDouble(
                    txtOvertimeHours.getText().trim()
                );

                if (hours <= 0 || hours > 24) {
                    showValidationError(
                        "Overtime hours must be greater than 0 and no more than 24."
                    );
                    return;
                }

                request.setRequestType(EmployeeRequest.TYPE_OVERTIME);
                request.setRequestDate(overtimeDate);
                request.setOvertimeHours(hours);

            } else {

                LocalDate attendanceDate = LocalDate.parse(
                    txtRequestDate.getText().trim(), DATE_FORMAT
                );

                String timeInText = txtCorrectedTimeIn.getText().trim();
                String timeOutText = txtCorrectedTimeOut.getText().trim();

                if (timeInText.isEmpty() && timeOutText.isEmpty()) {
                    showValidationError(
                        "Enter at least one corrected time-in or time-out value."
                    );
                    return;
                }

                request.setRequestType(
                    EmployeeRequest.TYPE_TIME_CORRECTION
                );

                request.setRequestDate(attendanceDate);

                if (!timeInText.isEmpty()) {
                    request.setCorrectedTimeIn(
                        LocalTime.parse(timeInText, TIME_FORMAT)
                    );
                }

                if (!timeOutText.isEmpty()) {
                    request.setCorrectedTimeOut(
                        LocalTime.parse(timeOutText, TIME_FORMAT)
                    );
                }
            }

            btnSubmit.setEnabled(false);

            boolean saved = requestDAO.saveRequest(request);

            if (!saved) {
                JOptionPane.showMessageDialog(
                    this,
                    "The request was not saved. Please try again.",
                    "Save Failed",
                    JOptionPane.WARNING_MESSAGE
                );
                return;
            }

            refreshRequestsList();
            clearForm();

            JOptionPane.showMessageDialog(
                this,
                "Your request has been successfully saved to the database.\n"
                    + "Status: PENDING",
                "Request Submitted",
                JOptionPane.INFORMATION_MESSAGE
            );

        } catch (DateTimeParseException ex) {

            showValidationError(
                "Please check the date (MM/DD/YYYY) or time "
                    + "(HH:MM, 24-hour format).\n"
                    + "Example date: 12/23/2026. Example time: 08:00."
            );

        } catch (NumberFormatException ex) {

            showValidationError(
                "Enter overtime hours as a number, for example 1.5."
            );

        } catch (Exception ex) {

            ex.printStackTrace();

            JOptionPane.showMessageDialog(
                this,
                "Unable to save your request to MySQL.\n\n"
                    + ex.getMessage(),
                "Database Error",
                JOptionPane.ERROR_MESSAGE
            );

        } finally {
            btnSubmit.setEnabled(true);
        }
    }

    private void clearForm() {

        cmbRequestType.setSelectedItem("Leave");

        if (cmbLeaveType != null && cmbLeaveType.getItemCount() > 0) {
            cmbLeaveType.setSelectedIndex(0);
        }

        if (txtStartDate != null) txtStartDate.setText("");
        if (txtEndDate != null) txtEndDate.setText("");
        if (txtRequestDate != null) txtRequestDate.setText("");
        if (txtOvertimeHours != null) txtOvertimeHours.setText("");
        if (txtCorrectedTimeIn != null) txtCorrectedTimeIn.setText("");
        if (txtCorrectedTimeOut != null) txtCorrectedTimeOut.setText("");
        if (txtReason != null) txtReason.setText("");
    }

    private void refreshRequestsList() {

        requestsListPanel.removeAll();

        try {

            List<EmployeeRequest> requests =
                requestDAO.getRequestsByEmployeeId(
                    employee.getEmployeeId()
                );

            if (requests.isEmpty()) {

                JLabel lblEmpty = new JLabel(
                    "No requests submitted yet.",
                    SwingConstants.CENTER
                );

                lblEmpty.setFont(
                    new Font("SansSerif", Font.PLAIN, 13)
                );

                lblEmpty.setForeground(new Color(110, 110, 110));
                lblEmpty.setAlignmentX(CENTER_ALIGNMENT);

                requestsListPanel.add(Box.createVerticalStrut(140));
                requestsListPanel.add(lblEmpty);

            } else {

                for (EmployeeRequest request : requests) {
                    requestsListPanel.add(createRequestRow(request));
                }
            }

        } catch (Exception e) {

            e.printStackTrace();

            JLabel lblError = new JLabel(
                "Unable to load requests.",
                SwingConstants.CENTER
            );

            lblError.setForeground(Color.RED);
            lblError.setAlignmentX(CENTER_ALIGNMENT);

            requestsListPanel.add(Box.createVerticalStrut(120));
            requestsListPanel.add(lblError);
        }

        requestsListPanel.revalidate();
        requestsListPanel.repaint();
    }

    private JPanel createRequestRow(EmployeeRequest request) {

        JPanel row = new JPanel(null);
        row.setBackground(Color.WHITE);

        row.setPreferredSize(new java.awt.Dimension(335, 76));
        row.setMinimumSize(new java.awt.Dimension(335, 76));
        row.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 76));

        JLabel lblRequestName = new JLabel(getRequestTitle(request));
        lblRequestName.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblRequestName.setBounds(18, 12, 210, 20);
        row.add(lblRequestName);

        JLabel lblSummary = new JLabel(getRequestSummary(request));
        lblSummary.setFont(new Font("SansSerif", Font.PLAIN, 11));
        lblSummary.setForeground(TEXT);
        lblSummary.setBounds(18, 35, 220, 18);
        row.add(lblSummary);

        JLabel lblStatus = new JLabel(
            formatStatus(request.getRequestStatus()),
            SwingConstants.CENTER
        );

        lblStatus.setFont(new Font("SansSerif", Font.PLAIN, 10));
        lblStatus.setOpaque(true);
        lblStatus.setBorder(new EmptyBorder(6, 9, 6, 9));
        lblStatus.setBounds(245, 20, 88, 27);
        lblStatus.setBackground(getStatusColor(request.getRequestStatus()));
        row.add(lblStatus);

        JPanel rowDivider = new JPanel();
        rowDivider.setBackground(LINE);
        rowDivider.setBounds(0, 75, 355, 1);
        row.add(rowDivider);

        return row;
    }

    private String getRequestTitle(EmployeeRequest request) {

        if (EmployeeRequest.TYPE_LEAVE.equals(request.getRequestType())) {
            return request.getLeaveType() + " Leave";
        }

        if (EmployeeRequest.TYPE_OVERTIME.equals(request.getRequestType())) {
            return "Overtime";
        }

        return "Time Correction";
    }

    private String getRequestSummary(EmployeeRequest request) {

        if (EmployeeRequest.TYPE_LEAVE.equals(request.getRequestType())) {

            if (request.getStartDate() != null
                    && request.getEndDate() != null) {

                return request.getStartDate().format(DISPLAY_DATE_FORMAT)
                    + " - "
                    + request.getEndDate().format(DISPLAY_DATE_FORMAT);
            }

            return "Leave dates unavailable";
        }

        if (EmployeeRequest.TYPE_OVERTIME.equals(request.getRequestType())) {

            if (request.getRequestDate() != null) {
                return request.getRequestDate().format(DISPLAY_DATE_FORMAT)
                    + "  -  "
                    + String.format(
                        Locale.ENGLISH,
                        "%.2f hrs",
                        request.getOvertimeHours()
                    );
            }

            return "Overtime date unavailable";
        }

        if (request.getRequestDate() != null) {
            return request.getRequestDate().format(DISPLAY_DATE_FORMAT);
        }

        return "Attendance date unavailable";
    }

    private String formatStatus(String status) {

        if (status == null || status.isEmpty()) {
            return "Pending";
        }

        String lower = status.toLowerCase(Locale.ENGLISH);

        return Character.toUpperCase(lower.charAt(0))
            + lower.substring(1);
    }

    private Color getStatusColor(String status) {

        if (EmployeeRequest.STATUS_APPROVED.equalsIgnoreCase(status)) {
            return new Color(153, 235, 177);
        }

        if (EmployeeRequest.STATUS_REJECTED.equalsIgnoreCase(status)) {
            return new Color(255, 133, 139);
        }

        return new Color(255, 229, 139);
    }

    private void showValidationError(String message) {

        JOptionPane.showMessageDialog(
            this,
            message,
            "Check your entry",
            JOptionPane.WARNING_MESSAGE
        );
    }
}
