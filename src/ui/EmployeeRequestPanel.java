package ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.BorderLayout;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import dao.HolidayCalendarDAO;
import dao.LeaveBalanceDAO;
import model.Employee;
import model.LeaveBalance;
import model.EmployeeRequest;
import model.LeaveRequest;
import model.LeaveType;
import model.RequestHistoryItem;
import model.User;
import service.EmployeeRequestService;

/**
 * Employee request content panel. The EmployeeDashboardPanel owns the shared sidebar
 * and switches to this panel through its internal CardLayout.
 *
 * Leave requests are persisted in leave_requests. Overtime and time corrections
 * are persisted in employee_requests.
 */
public class EmployeeRequestPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final Color BG = new Color(238, 243, 246);
    private static final Color GREEN = new Color(39, 124, 66);
    private static final Color TEXT = new Color(25, 25, 25);
    private static final Color LINE = new Color(218, 222, 225);

    private static final DateTimeFormatter INPUT_DATE_FORMAT =
            DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DISPLAY_DATE_FORMAT =
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter INPUT_TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);

    private final Employee employee;
    private final EmployeeRequestService requestService = new EmployeeRequestService();
    private final Map<String, LeaveType> leaveTypesByName = new LinkedHashMap<>();
    private List<LeaveType> availableLeaveTypes = List.of();

    private JComboBox<String> cmbRequestType;
    private JComboBox<String> cmbLeaveType;
    private JPanel detailsPanel;
    private JTextArea txtReason;

    private JTextField txtStartDate;
    private JTextField txtEndDate;
    private JTextField txtRequestDate;
    private JTextField txtOvertimeHours;
    private JTextField txtCorrectedTimeIn;
    private JTextField txtCorrectedTimeOut;
    private JTextField txtQualifyingEventReference;

    private JPanel requestsListPanel;

    /** Signature retained to match the EmployeeDashboardPanel integration. */
    public EmployeeRequestPanel(MainFrame mainFrame, User user, Employee employee) {
        this.employee = employee;

        setBackground(BG);
        setLayout(null);

        initRequestPage();
        loadLeaveTypes();
        rebuildDynamicFields();
        refreshRequestsList();
    }

    private void initRequestPage() {
        JLabel lblTitle = new JLabel("Requests");
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 32));
        lblTitle.setForeground(Color.BLACK);
        lblTitle.setBounds(22, 20, 400, 42);
        add(lblTitle);

        JLabel lblSubtitle = new JLabel("Ask for leave, overtime, or time correction");
        lblSubtitle.setFont(new Font("SansSerif", Font.PLAIN, 14));
        lblSubtitle.setForeground(new Color(90, 90, 90));
        lblSubtitle.setBounds(24, 62, 500, 22);
        add(lblSubtitle);

        initNewRequestCard();
        initMyRequestsCard();
    }

    private void initNewRequestCard() {
        RoundedPanel card = new RoundedPanel(18, Color.WHITE);
        card.setBounds(20, 100, 385, 475);
        add(card);

        JLabel lblCardTitle = new JLabel("New Request");
        lblCardTitle.setFont(new Font("SansSerif", Font.BOLD, 14));
        lblCardTitle.setBounds(16, 12, 250, 22);
        card.add(lblCardTitle);

        JLabel lblRequestType = new JLabel("Request type");
        lblRequestType.setFont(new Font("SansSerif", Font.BOLD, 11));
        lblRequestType.setBounds(14, 42, 350, 17);
        card.add(lblRequestType);

        cmbRequestType = new JComboBox<>(new String[] {
                "Leave", "Overtime", "Time Correction"
        });
        cmbRequestType.setFont(new Font("SansSerif", Font.PLAIN, 12));
        cmbRequestType.setBounds(14, 61, 355, 28);
        card.add(cmbRequestType);

        detailsPanel = new JPanel(null);
        detailsPanel.setOpaque(false);
        detailsPanel.setBounds(14, 98, 355, 310);
        card.add(detailsPanel);

        JButton btnSubmit = new JButton("Send to manager");
        btnSubmit.setFont(new Font("SansSerif", Font.BOLD, 11));
        btnSubmit.setForeground(Color.WHITE);
        btnSubmit.setBackground(GREEN);
        btnSubmit.setOpaque(true);
        btnSubmit.setBorderPainted(false);
        btnSubmit.setFocusPainted(false);
        btnSubmit.setBounds(14, 425, 145, 32);
        btnSubmit.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnSubmit.addActionListener(e -> submitRequest());
        card.add(btnSubmit);

        cmbRequestType.addActionListener(e -> rebuildDynamicFields());
    }

    private void initMyRequestsCard() {
        RoundedPanel card = new RoundedPanel(18, Color.WHITE);
        card.setBounds(420, 100, 370, 475);
        add(card);

        JLabel lblTitle = new JLabel("My Requests");
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 14));
        lblTitle.setBounds(18, 12, 250, 22);
        card.add(lblTitle);

        JPanel divider = new JPanel();
        divider.setBackground(LINE);
        divider.setBounds(0, 45, 370, 1);
        card.add(divider);

        requestsListPanel = new JPanel();
        requestsListPanel.setBackground(Color.WHITE);
        requestsListPanel.setLayout(new BoxLayout(requestsListPanel, BoxLayout.Y_AXIS));

        JScrollPane scrollPane = new JScrollPane(requestsListPanel);
        scrollPane.setBounds(0, 47, 370, 425);
        scrollPane.setBorder(null);
        scrollPane.getViewport().setBackground(Color.WHITE);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        card.add(scrollPane);
    }

    private void loadLeaveTypes() {
        try {
            List<LeaveType> types = requestService.getLeaveTypes();
            String employeeSex = employee == null ? null : employee.getSex();
            availableLeaveTypes = types.stream().filter(type -> {
                String requiredSex = type.getEligibleSex();
                return requiredSex == null || "Any".equalsIgnoreCase(requiredSex)
                        || (employeeSex != null && requiredSex.equalsIgnoreCase(employeeSex));
            }).toList();
            refreshLeaveTypeOptions(LocalDate.now().getYear());
        } catch (SQLException ex) {
            showDatabaseError("Unable to load leave categories", ex);
        }
    }

    /** Refreshes the visible Annual balances for the year selected in the leave start date. */
    private void refreshLeaveTypeOptions(int leaveYear) {
        Integer selectedTypeId = null;
        if (cmbLeaveType != null) {
            LeaveType selected = leaveTypesByName.get(cmbLeaveType.getSelectedItem());
            if (selected != null) selectedTypeId = selected.getLeaveTypeId();
        }
        List<LeaveBalance> balances = employee == null ? List.of()
                : new LeaveBalanceDAO().findByEmployee(employee.getEmployeeId(), leaveYear);
        Map<Integer, LeaveBalance> byTypeId = new java.util.HashMap<>();
            for (LeaveBalance balance : balances) byTypeId.put(balance.getLeaveTypeId(), balance);
            leaveTypesByName.clear();
            for (LeaveType type : availableLeaveTypes) {
                LeaveBalance balance = byTypeId.get(type.getLeaveTypeId());
                String display = type.getLeaveName();
                if ("Annual".equalsIgnoreCase(type.getLeavePeriod())) {
                    if (balance != null && balance.isBalanceAvailable()) {
                        display += " - " + formatDays(balance.getRemainingLeaveCredits()) + "/"
                                + formatDays(balance.getTotalLeaveCredits()) + " days available";
                    } else {
                        display += " - no credited balance for " + leaveYear;
                    }
                } else if ("CALENDAR_MONTHS".equalsIgnoreCase(type.getDayCountRule())) {
                    display += " - up to 2 calendar months per event";
                } else if (type.getTotalDays() > 0) {
                    display += " - up to " + formatDays(type.getTotalDays()) + " days per event";
                } else {
                    display += " - Manager verification / entitlement review";
                }
                leaveTypesByName.put(display, type);
            }
        if (cmbLeaveType != null) {
            cmbLeaveType.removeAllItems();
            for (String display : leaveTypesByName.keySet()) cmbLeaveType.addItem(display);
            if (selectedTypeId != null) {
                for (int i = 0; i < cmbLeaveType.getItemCount(); i++) {
                    LeaveType candidate = leaveTypesByName.get(cmbLeaveType.getItemAt(i));
                    if (candidate != null && candidate.getLeaveTypeId() == selectedTypeId) {
                        cmbLeaveType.setSelectedIndex(i);
                        break;
                    }
                }
            }
        }
    }

    private String formatDays(double days) {
        return days == Math.rint(days) ? Long.toString(Math.round(days)) : String.format(Locale.ENGLISH, "%.1f", days);
    }

    private void rebuildDynamicFields() {
        if (detailsPanel == null) {
            return;
        }

        detailsPanel.removeAll();
        cmbLeaveType = null;
        txtStartDate = null;
        txtEndDate = null;
        txtRequestDate = null;
        txtOvertimeHours = null;
        txtCorrectedTimeIn = null;
        txtCorrectedTimeOut = null;
        txtQualifyingEventReference = null;
        txtReason = null;

        String selectedType = (String) cmbRequestType.getSelectedItem();
        int y = 0;

        if ("Leave".equals(selectedType)) {
            cmbLeaveType = new JComboBox<>(leaveTypesByName.keySet().toArray(new String[0]));
            if (leaveTypesByName.isEmpty()) {
                cmbLeaveType.addItem("No leave categories found");
                cmbLeaveType.setEnabled(false);
            }
            y = addComboField(detailsPanel, "Leave category", cmbLeaveType, y);

            txtStartDate = new JTextField();
            txtStartDate.setToolTipText("MM/dd/yyyy");
            y = addDateField(detailsPanel, "Start date", txtStartDate, y);
            txtStartDate.getDocument().addDocumentListener(new DocumentListener() {
                private void refreshForSelectedYear() {
                    try {
                        if (!txtStartDate.getText().isBlank()) {
                            LocalDate selectedStart = LocalDate.parse(txtStartDate.getText().trim(), INPUT_DATE_FORMAT);
                            refreshLeaveTypeOptions(selectedStart.getYear());
                        }
                    } catch (DateTimeParseException ignored) {
                        // Wait until the manually entered date is complete and valid.
                    }
                }
                @Override public void insertUpdate(DocumentEvent e) { refreshForSelectedYear(); }
                @Override public void removeUpdate(DocumentEvent e) { refreshForSelectedYear(); }
                @Override public void changedUpdate(DocumentEvent e) { refreshForSelectedYear(); }
            });

            txtEndDate = new JTextField();
            txtEndDate.setToolTipText("MM/dd/yyyy");
            y = addDateField(detailsPanel, "End date", txtEndDate, y);

            txtQualifyingEventReference = new JTextField();
            txtQualifyingEventReference.setToolTipText("Required for verified Per Event leave categories");
            y = addTextField(detailsPanel, "Qualifying event reference (when applicable)", txtQualifyingEventReference, y);
        } else if ("Overtime".equals(selectedType)) {
            txtRequestDate = new JTextField();
            txtRequestDate.setToolTipText("MM/dd/yyyy");
            y = addDateField(detailsPanel, "Overtime date", txtRequestDate, y);

            txtOvertimeHours = new JTextField();
            txtOvertimeHours.setToolTipText("Example: 1.5");
            y = addTextField(detailsPanel, "Requested overtime hours", txtOvertimeHours, y);
        } else {
            txtRequestDate = new JTextField();
            txtRequestDate.setToolTipText("MM/dd/yyyy");
            y = addDateField(detailsPanel, "Attendance date", txtRequestDate, y);

            txtCorrectedTimeIn = new JTextField();
            txtCorrectedTimeIn.setToolTipText("HH:mm, 24-hour format; may be blank");
            y = addTextField(detailsPanel, "Corrected time in (HH:MM)", txtCorrectedTimeIn, y);

            txtCorrectedTimeOut = new JTextField();
            txtCorrectedTimeOut.setToolTipText("HH:mm, 24-hour format; may be blank");
            y = addTextField(detailsPanel, "Corrected time out (HH:MM)", txtCorrectedTimeOut, y);
        }

        JLabel lblReason = new JLabel("Reason");
        lblReason.setFont(new Font("SansSerif", Font.BOLD, 11));
        lblReason.setBounds(0, y, 355, 15);
        detailsPanel.add(lblReason);

        txtReason = new JTextArea();
        txtReason.setFont(new Font("SansSerif", Font.PLAIN, 12));
        txtReason.setLineWrap(true);
        txtReason.setWrapStyleWord(true);
        txtReason.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(150, 150, 150)),
                new EmptyBorder(5, 6, 5, 6)));
        JScrollPane reasonScroll = new JScrollPane(txtReason);
        reasonScroll.setBounds(0, y + 17, 355, 54);
        reasonScroll.setBorder(null);
        detailsPanel.add(reasonScroll);

        detailsPanel.revalidate();
        detailsPanel.repaint();
    }

    private int addTextField(JPanel panel, String labelText, JTextField field, int y) {
        JLabel label = new JLabel(labelText);
        label.setFont(new Font("SansSerif", Font.BOLD, 11));
        label.setBounds(0, y, 355, 15);
        panel.add(label);

        field.setFont(new Font("SansSerif", Font.PLAIN, 12));
        field.setBounds(0, y + 17, 355, 27);
        panel.add(field);
        return y + 48;
    }

    private int addDateField(JPanel panel, String labelText, JTextField field, int y) {
        JLabel label = new JLabel(labelText + " (MM/DD/YYYY)");
        label.setFont(new Font("SansSerif", Font.BOLD, 11));
        label.setBounds(0, y, 355, 15);
        panel.add(label);
        field.setFont(new Font("SansSerif", Font.PLAIN, 12));
        field.setBounds(0, y + 17, 270, 27);
        panel.add(field);
        JButton choose = new JButton("Choose");
        choose.setFont(new Font("SansSerif", Font.PLAIN, 11));
        choose.setBounds(276, y + 17, 79, 27);
        choose.addActionListener(e -> {
            LocalDate initial = LocalDate.now();
            try { if (!field.getText().isBlank()) initial = LocalDate.parse(field.getText().trim(), INPUT_DATE_FORMAT); }
            catch (DateTimeParseException ignored) { }
            LocalDate selected = DatePickerDialog.chooseDate(this, initial);
            if (selected != null) field.setText(selected.format(INPUT_DATE_FORMAT));
        });
        panel.add(choose);
        return y + 48;
    }

    private int addComboField(JPanel panel, String labelText, JComboBox<String> combo, int y) {
        JLabel label = new JLabel(labelText);
        label.setFont(new Font("SansSerif", Font.BOLD, 11));
        label.setBounds(0, y, 355, 15);
        panel.add(label);

        combo.setFont(new Font("SansSerif", Font.PLAIN, 12));
        combo.setBounds(0, y + 17, 355, 27);
        panel.add(combo);
        return y + 48;
    }

    private void submitRequest() {
        if (employee == null || employee.getEmployeeId() <= 0) {
            showValidationError("Your employee profile could not be loaded. Please log in again or contact the administrator.");
            return;
        }

        String selectedType = (String) cmbRequestType.getSelectedItem();
        String reason = txtReason == null ? "" : txtReason.getText().trim();
        if (reason.isEmpty()) {
            showValidationError("Please provide a reason for your request.");
            return;
        }

        try {
            if ("Leave".equals(selectedType)) {
                submitLeave(reason);
            } else if ("Overtime".equals(selectedType)) {
                submitOvertime(reason);
            } else {
                submitTimeCorrection(reason);
            }
        } catch (DateTimeParseException ex) {
            showValidationError("Check your date or time format. Use MM/DD/YYYY for dates and HH:MM (24-hour) for times.");
        } catch (NumberFormatException ex) {
            showValidationError("Enter overtime hours as a number, for example 1.5.");
        } catch (IllegalArgumentException ex) {
            showValidationError(ex.getMessage());
        } catch (SQLException ex) {
            showDatabaseError("Unable to submit your request", ex);
        }
    }

    private void submitLeave(String reason) throws SQLException {
        String selectedLeaveName = (String) cmbLeaveType.getSelectedItem();
        LeaveType selectedLeaveType = leaveTypesByName.get(selectedLeaveName);
        if (selectedLeaveType == null) {
            showValidationError("No valid leave category is available. Check the leave_types table.");
            return;
        }

        LocalDate startDate = LocalDate.parse(txtStartDate.getText().trim(), INPUT_DATE_FORMAT);
        LocalDate endDate = LocalDate.parse(txtEndDate.getText().trim(), INPUT_DATE_FORMAT);
        if (endDate.isBefore(startDate)) {
            showValidationError("The leave end date cannot be earlier than the start date.");
            return;
        }
        long requestedDays = calculateLeaveDays(startDate, endDate, selectedLeaveType);
        if (requestedDays <= 0) {
            showValidationError("The selected date range contains no counted leave days.");
            return;
        }

        LeaveRequest request = new LeaveRequest();
        request.setEmployeeId(employee.getEmployeeId());
        request.setLeaveTypeId(selectedLeaveType.getLeaveTypeId());
        request.setStartDate(startDate);
        request.setEndDate(endDate);
        request.setTotalDays(BigDecimal.valueOf(requestedDays));
        request.setReason(reason);
        request.setQualifyingEventReference(txtQualifyingEventReference == null ? null
                : txtQualifyingEventReference.getText().trim());

        if (requestService.submitLeaveRequest(request)) {
            completeSubmission("Your leave request was saved successfully. It is now Pending review.");
        } else {
            showValidationError("The leave request was not saved. Please check the entered information.");
        }
    }

    private void submitOvertime(String reason) throws SQLException {
        LocalDate requestDate = LocalDate.parse(txtRequestDate.getText().trim(), INPUT_DATE_FORMAT);
        BigDecimal hours = new BigDecimal(txtOvertimeHours.getText().trim());

        if (hours.signum() <= 0 || hours.compareTo(new BigDecimal("24.00")) > 0) {
            showValidationError("Overtime hours must be greater than 0 and no more than 24.");
            return;
        }

        EmployeeRequest request = new EmployeeRequest();
        request.setEmployeeId(employee.getEmployeeId());
        request.setRequestType(EmployeeRequest.TYPE_OVERTIME);
        request.setRequestDate(requestDate);
        request.setOvertimeHours(hours.doubleValue());
        request.setReason(reason);

        if (requestService.submitOvertimeOrCorrection(request)) {
            completeSubmission("Your overtime request was saved successfully. It is now Pending review.");
        } else {
            showValidationError("The overtime request was not saved.");
        }
    }

    private void submitTimeCorrection(String reason) throws SQLException {
        LocalDate attendanceDate = LocalDate.parse(txtRequestDate.getText().trim(), INPUT_DATE_FORMAT);
        String timeInText = txtCorrectedTimeIn.getText().trim();
        String timeOutText = txtCorrectedTimeOut.getText().trim();

        if (timeInText.isEmpty() && timeOutText.isEmpty()) {
            showValidationError("Enter at least one corrected time-in or time-out value.");
            return;
        }

        EmployeeRequest request = new EmployeeRequest();
        request.setEmployeeId(employee.getEmployeeId());
        request.setRequestType(EmployeeRequest.TYPE_TIME_CORRECTION);
        request.setRequestDate(attendanceDate);
        request.setOvertimeHours(0.0);
        request.setReason(reason);

        if (!timeInText.isEmpty()) {
            request.setCorrectedTimeIn(LocalTime.parse(timeInText, INPUT_TIME_FORMAT));
        }
        if (!timeOutText.isEmpty()) {
            request.setCorrectedTimeOut(LocalTime.parse(timeOutText, INPUT_TIME_FORMAT));
        }
        if (request.getCorrectedTimeIn() != null && request.getCorrectedTimeOut() != null
                && request.getCorrectedTimeOut().isBefore(request.getCorrectedTimeIn())) {
            showValidationError("Corrected time-out cannot be earlier than corrected time-in.");
            return;
        }

        if (requestService.submitOvertimeOrCorrection(request)) {
            completeSubmission("Your time correction request was saved successfully. It is now Pending review.");
        } else {
            showValidationError("The time correction request was not saved.");
        }
    }

    /** Uses the same configured day-count rule and holiday calendar as the DAO. */
    private long calculateLeaveDays(LocalDate start, LocalDate end, LeaveType leaveType) throws SQLException {
        String rule = leaveType.getDayCountRule();
        if ("CALENDAR_DAYS".equalsIgnoreCase(rule) || "CALENDAR_MONTHS".equalsIgnoreCase(rule)) {
            return ChronoUnit.DAYS.between(start, end) + 1;
        }
        return new HolidayCalendarDAO().countScheduledWeekdays(start, end);
    }

    private void completeSubmission(String message) throws SQLException {
        clearForm();
        refreshRequestsList();
        JOptionPane.showMessageDialog(this, message, "Request submitted", JOptionPane.INFORMATION_MESSAGE);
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
        if (txtQualifyingEventReference != null) txtQualifyingEventReference.setText("");
        if (txtReason != null) txtReason.setText("");
    }

    public void refreshRequestsList() {
        requestsListPanel.removeAll();
        try {
            List<RequestHistoryItem> history = requestService.getMyRequestHistory(
                    employee == null ? 0 : employee.getEmployeeId());

            if (history.isEmpty()) {
                addEmptyState("No requests submitted yet.");
            } else {
                for (RequestHistoryItem item : history) {
                    requestsListPanel.add(createRequestRow(item));
                }
            }
        } catch (SQLException | IllegalArgumentException ex) {
            addEmptyState("Unable to load requests. Check the database connection.");
            ex.printStackTrace();
        }

        requestsListPanel.revalidate();
        requestsListPanel.repaint();
    }

    private void addEmptyState(String message) {
        JLabel lblEmpty = new JLabel(message, SwingConstants.CENTER);
        lblEmpty.setFont(new Font("SansSerif", Font.PLAIN, 12));
        lblEmpty.setForeground(new Color(110, 110, 110));
        lblEmpty.setAlignmentX(CENTER_ALIGNMENT);
        requestsListPanel.add(Box.createVerticalStrut(130));
        requestsListPanel.add(lblEmpty);
    }

    private JPanel createRequestRow(RequestHistoryItem item) {
        JPanel row = new JPanel(null);
        row.setBackground(Color.WHITE);
        row.setPreferredSize(new java.awt.Dimension(345, 82));
        row.setMinimumSize(new java.awt.Dimension(345, 82));
        row.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 82));

        JLabel lblRequestName = new JLabel(item.getTitle());
        lblRequestName.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblRequestName.setBounds(16, 10, 220, 20);
        row.add(lblRequestName);

        JLabel lblSummary = new JLabel(item.getSummary());
        lblSummary.setFont(new Font("SansSerif", Font.PLAIN, 10));
        lblSummary.setForeground(TEXT);
        lblSummary.setBounds(16, 34, 225, 18);
        row.add(lblSummary);

        JLabel lblStatus = new JLabel(formatStatus(item.getRequestStatus()), SwingConstants.CENTER);
        lblStatus.setFont(new Font("SansSerif", Font.PLAIN, 10));
        lblStatus.setOpaque(true);
        lblStatus.setBorder(new EmptyBorder(5, 7, 5, 7));
        lblStatus.setBounds(246, 22, 88, 26);
        lblStatus.setBackground(getStatusColor(item.getRequestStatus()));
        row.add(lblStatus);

        JPanel rowDivider = new JPanel();
        rowDivider.setBackground(LINE);
        rowDivider.setBounds(0, 81, 365, 1);
        row.add(rowDivider);
        return row;
    }

    private String formatStatus(String status) {
        return status == null || status.trim().isEmpty() ? "Pending" : status;
    }

    private Color getStatusColor(String status) {
        if (LeaveRequest.STATUS_APPROVED.equalsIgnoreCase(status)
                || EmployeeRequest.STATUS_APPROVED.equalsIgnoreCase(status)) {
            return new Color(153, 235, 177);
        }
        if (LeaveRequest.STATUS_REJECTED.equalsIgnoreCase(status)
                || EmployeeRequest.STATUS_REJECTED.equalsIgnoreCase(status)) {
            return new Color(255, 183, 186);
        }
        return new Color(255, 229, 139);
    }

    private void showValidationError(String message) {
        JOptionPane.showMessageDialog(this, message, "Check your entry", JOptionPane.WARNING_MESSAGE);
    }

    private void showDatabaseError(String action, SQLException ex) {
        JOptionPane.showMessageDialog(this,
                action + ".\n\nDatabase message: " + ex.getMessage(),
                "Database error", JOptionPane.ERROR_MESSAGE);
    }
}
