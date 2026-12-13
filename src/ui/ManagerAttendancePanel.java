package ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;

import model.Attendance;
import model.EmployeeRequest;
import model.PendingAdjustmentItem;
import model.SystemConstants;
import model.User;
import service.AttendanceService;
import service.EmployeeRequestService;

/**
 * Manager Attendance content panel.
 *
 * Uses a responsive layout and an internal CardLayout:
 *   - Overview: Full-width split view (Today's attendance on the left,
 *               live pending Adjustments approval cards on the right)
 *   - FullList: Complete filterable attendance table (toggled via "View attendance")
 */
public class ManagerAttendancePanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String CARD_OVERVIEW = "Overview";
    private static final String CARD_FULL_LIST = "FullList";
    private static final String FILTER_ALL = "All";

    private static final Color CARD_ITEM_BG = new Color(242, 245, 248);
    private static final Color CARD_ITEM_BORDER = new Color(220, 226, 232);

    private final AttendanceService attendanceService = new AttendanceService();
    private final EmployeeRequestService requestService = new EmployeeRequestService();
    private final User currentUser;
    private final Runnable onDataChanged;

    private List<Attendance> records = new ArrayList<>();
    private List<PendingAdjustmentItem> pendingItems = new ArrayList<>();

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cardHost = new JPanel(cardLayout);

    // Overview card components
    private JLabel lblTodayCount;
    private JPanel todayRowsContainer;
    private JLabel lblAdjustmentsHeader;
    private ScrollableListPanel adjustmentsContainer;

    // Full attendance list components
    private JComboBox<String> cmbFilter;
    private DefaultTableModel attendanceModel;
    private JLabel lblAttendanceCount;

    public ManagerAttendancePanel(List<Attendance> initialRecords,
                                  User currentUser,
                                  Runnable onDataChanged) {
        this.currentUser = currentUser;
        this.onDataChanged = onDataChanged;
        if (initialRecords != null) {
            this.records = initialRecords;
        }

        setPreferredSize(new Dimension(
                ManagerDashboardPanel.VIEW_WIDTH,
                ManagerDashboardPanel.VIEW_HEIGHT));
        setBackground(ManagerDashboardPanel.BG);
        setLayout(new BorderLayout());

        cardHost.setOpaque(false);
        add(cardHost, BorderLayout.CENTER);

        cardHost.add(buildOverviewCard(), CARD_OVERVIEW);
        cardHost.add(buildFullListCard(), CARD_FULL_LIST);

        refreshAll();
        cardLayout.show(cardHost, CARD_OVERVIEW);
    }

    public void setAttendanceData(List<Attendance> updatedRecords) {
        this.records = (updatedRecords != null) ? updatedRecords : new ArrayList<>();
        refreshAll();
    }

    public void refreshAll() {
        loadPendingAdjustments();
        rebuildTodayRows();
        rebuildAdjustmentCards();

        String selected = (cmbFilter != null && cmbFilter.getSelectedItem() != null)
                ? cmbFilter.getSelectedItem().toString()
                : FILTER_ALL;
        fillAttendanceTable(selected);
    }

    private void loadPendingAdjustments() {
        try {
            pendingItems = requestService.getPendingAdjustments();
        } catch (SQLException ex) {
            ex.printStackTrace();
            pendingItems = new ArrayList<>();
        }
    }

    // =====================================================================
    // CARD 1: RESPONSIVE OVERVIEW (TODAY'S ATTENDANCE + ADJUSTMENTS)
    // =====================================================================

    private JPanel buildOverviewCard() {
        JPanel view = new JPanel(new BorderLayout(0, 16));
        view.setOpaque(false);
        view.setBorder(BorderFactory.createEmptyBorder(18, 20, 20, 20));

        // Top Header Bar
        JPanel headerBar = new JPanel(new BorderLayout(16, 0));
        headerBar.setOpaque(false);

        JPanel titleBox = new JPanel();
        titleBox.setOpaque(false);
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));

        JLabel lblTitle = new JLabel("Attendance");
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 32));
        lblTitle.setForeground(Color.BLACK);
        titleBox.add(lblTitle);

        titleBox.add(Box.createVerticalStrut(4));

        JLabel lblSub = new JLabel("Monitor daily attendance and review employee requests");
        lblSub.setFont(new Font("SansSerif", Font.PLAIN, 15));
        lblSub.setForeground(ManagerDashboardPanel.GRAY_TEXT);
        titleBox.add(lblSub);

        headerBar.add(titleBox, BorderLayout.CENTER);

        JPanel topRightBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 6));
        topRightBox.setOpaque(false);

        ManagerDashboardPanel.RoundedButton btnFinalizeAbsences =
                new ManagerDashboardPanel.RoundedButton(
                        "Finalize absences", ManagerDashboardPanel.NAVY_DARK, Color.WHITE, 16);
        btnFinalizeAbsences.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnFinalizeAbsences.setMargin(new Insets(0, 10, 0, 10));
        btnFinalizeAbsences.setPreferredSize(new Dimension(145, 36));
        btnFinalizeAbsences.addActionListener(e -> handleFinalizeAbsences());
        topRightBox.add(btnFinalizeAbsences);

        ManagerDashboardPanel.RoundedButton btnViewAttendance =
                new ManagerDashboardPanel.RoundedButton(
                        "View attendance", Color.WHITE, Color.BLACK, 16);
        btnViewAttendance.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnViewAttendance.setMargin(new Insets(0, 12, 0, 12));
        btnViewAttendance.setPreferredSize(new Dimension(145, 36));
        btnViewAttendance.addActionListener(e -> cardLayout.show(cardHost, CARD_FULL_LIST));
        topRightBox.add(btnViewAttendance);

        headerBar.add(topRightBox, BorderLayout.EAST);
        view.add(headerBar, BorderLayout.NORTH);

        // Main Split Container (60% Left Today's Attendance, 40% Right Adjustments)
        JPanel splitHost = new JPanel(new GridBagLayout());
        splitHost.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1.0;

        gbc.gridx = 0;
        gbc.weightx = 0.60;
        gbc.insets = new Insets(0, 0, 0, 16);
        splitHost.add(buildTodayAttendanceCard(), gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.40;
        gbc.insets = new Insets(0, 0, 0, 0);
        splitHost.add(buildAdjustmentsCard(), gbc);

        view.add(splitHost, BorderLayout.CENTER);
        return view;
    }

    private JPanel buildTodayAttendanceCard() {
        RoundedPanel todayCard = new RoundedPanel(16, Color.WHITE);
        todayCard.setLayout(new BorderLayout());

        // Top section: Title + Column Header Row
        JPanel topSection = new JPanel();
        topSection.setOpaque(false);
        topSection.setLayout(new BoxLayout(topSection, BoxLayout.Y_AXIS));

        JPanel titleRow = new JPanel(new BorderLayout());
        titleRow.setOpaque(false);
        titleRow.setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));

        JLabel lblCardTitle = new JLabel("Today's attendance");
        lblCardTitle.setFont(new Font("SansSerif", Font.BOLD, 17));
        lblCardTitle.setForeground(Color.BLACK);
        titleRow.add(lblCardTitle, BorderLayout.WEST);

        lblTodayCount = new JLabel("");
        lblTodayCount.setFont(new Font("SansSerif", Font.PLAIN, 12));
        lblTodayCount.setForeground(ManagerDashboardPanel.GRAY_TEXT);
        titleRow.add(lblTodayCount, BorderLayout.EAST);

        topSection.add(titleRow);
        topSection.add(createHorizontalDivider(ManagerDashboardPanel.LINE));

        JPanel colHeaders = createAttendanceGridRow(
                "Employee", "Time In", "Time Out", "Status", true, null);
        topSection.add(colHeaders);
        topSection.add(createHorizontalDivider(ManagerDashboardPanel.LINE));

        todayCard.add(topSection, BorderLayout.NORTH);

        // Scrollable employee rows
        todayRowsContainer = new ScrollableListPanel();
        todayRowsContainer.setBackground(Color.WHITE);

        JScrollPane todayScroll = new JScrollPane(todayRowsContainer);
        todayScroll.setBorder(BorderFactory.createEmptyBorder());
        todayScroll.getViewport().setBackground(Color.WHITE);
        todayScroll.getVerticalScrollBar().setUnitIncrement(16);
        todayCard.add(todayScroll, BorderLayout.CENTER);

        return todayCard;
    }

    private JPanel buildAdjustmentsCard() {
        RoundedPanel rightCard = new RoundedPanel(16, Color.WHITE);
        rightCard.setLayout(new BorderLayout(0, 10));
        rightCard.setBorder(BorderFactory.createEmptyBorder(14, 16, 16, 16));

        JPanel headerPanel = new JPanel();
        headerPanel.setOpaque(false);
        headerPanel.setLayout(new BoxLayout(headerPanel, BoxLayout.Y_AXIS));

        lblAdjustmentsHeader = new JLabel("Adjustments (0)");
        lblAdjustmentsHeader.setFont(new Font("SansSerif", Font.BOLD, 20));
        lblAdjustmentsHeader.setForeground(Color.BLACK);
        lblAdjustmentsHeader.setAlignmentX(Component.LEFT_ALIGNMENT);
        headerPanel.add(lblAdjustmentsHeader);

        headerPanel.add(Box.createVerticalStrut(2));

        JLabel lblHint = new JLabel("Click any card to view full reason & details");
        lblHint.setFont(new Font("SansSerif", Font.PLAIN, 11));
        lblHint.setForeground(ManagerDashboardPanel.GRAY_TEXT);
        lblHint.setAlignmentX(Component.LEFT_ALIGNMENT);
        headerPanel.add(lblHint);

        rightCard.add(headerPanel, BorderLayout.NORTH);

        adjustmentsContainer = new ScrollableListPanel();
        adjustmentsContainer.setBackground(Color.WHITE);

        JScrollPane adjScroll = new JScrollPane(adjustmentsContainer);
        adjScroll.setBorder(BorderFactory.createEmptyBorder());
        adjScroll.getViewport().setBackground(Color.WHITE);
        adjScroll.getVerticalScrollBar().setUnitIncrement(16);
        rightCard.add(adjScroll, BorderLayout.CENTER);

        return rightCard;
    }

    private JPanel createAttendanceGridRow(String emp, String timeIn, String timeOut,
                                           String statusText, boolean isHeader,
                                           ManagerDashboardPanel.StatusBadge badge) {
        JPanel row = new JPanel(new GridBagLayout());
        row.setBackground(Color.WHITE);
        row.setBorder(BorderFactory.createEmptyBorder(isHeader ? 9 : 11, 18, isHeader ? 9 : 11, 18));

        Font font = new Font("SansSerif", isHeader ? Font.BOLD : Font.PLAIN, 12);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        // Col 0: Employee (38%)
        gbc.gridx = 0;
        gbc.weightx = 0.38;
        gbc.insets = new Insets(0, 0, 0, 8);
        JLabel lblEmp = new JLabel(emp);
        lblEmp.setFont(font);
        lblEmp.setForeground(Color.BLACK);
        row.add(lblEmp, gbc);

        // Col 1: Time In (20%)
        gbc.gridx = 1;
        gbc.weightx = 0.20;
        JLabel lblIn = new JLabel(timeIn);
        lblIn.setFont(font);
        lblIn.setForeground(Color.BLACK);
        row.add(lblIn, gbc);

        // Col 2: Time Out (20%)
        gbc.gridx = 2;
        gbc.weightx = 0.20;
        JLabel lblOut = new JLabel(timeOut);
        lblOut.setFont(font);
        lblOut.setForeground(Color.BLACK);
        row.add(lblOut, gbc);

        // Col 3: Status (22%)
        gbc.gridx = 3;
        gbc.weightx = 0.22;
        gbc.insets = new Insets(0, 0, 0, 0);
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.EAST;

        if (isHeader) {
            JLabel lblStatus = new JLabel(statusText);
            lblStatus.setFont(font);
            lblStatus.setForeground(Color.BLACK);
            lblStatus.setPreferredSize(new Dimension(78, 20));
            lblStatus.setHorizontalAlignment(SwingConstants.CENTER);
            row.add(lblStatus, gbc);
        } else if (badge != null) {
            badge.setPreferredSize(new Dimension(78, 24));
            badge.setMinimumSize(new Dimension(78, 24));
            row.add(badge, gbc);
        }

        return row;
    }

    private void rebuildTodayRows() {
        if (todayRowsContainer == null) {
            return;
        }
        todayRowsContainer.removeAll();
        if (lblTodayCount != null) {
            lblTodayCount.setText(records.size() + (records.size() == 1 ? " employee" : " employees"));
        }

        if (records.isEmpty()) {
            JLabel lblEmpty = new JLabel("No attendance records for today.", SwingConstants.CENTER);
            lblEmpty.setFont(new Font("SansSerif", Font.PLAIN, 13));
            lblEmpty.setForeground(ManagerDashboardPanel.GRAY_TEXT);
            lblEmpty.setBorder(BorderFactory.createEmptyBorder(70, 16, 70, 16));
            lblEmpty.setAlignmentX(Component.CENTER_ALIGNMENT);
            todayRowsContainer.add(lblEmpty);
        } else {
            for (int i = 0; i < records.size(); i++) {
                Attendance a = records.get(i);
                ManagerDashboardPanel.StatusBadge badge =
                        ManagerDashboardPanel.createBadge(ManagerDashboardPanel.statusOf(a));

                JPanel row = createAttendanceGridRow(
                        a.getEmployeeName(),
                        ManagerDashboardPanel.formatTime(a.getTimeIn()),
                        ManagerDashboardPanel.formatTime(a.getTimeOut()),
                        null,
                        false,
                        badge);
                row.setAlignmentX(Component.LEFT_ALIGNMENT);
                todayRowsContainer.add(row);

                if (i < records.size() - 1) {
                    todayRowsContainer.add(createHorizontalDivider(ManagerDashboardPanel.LINE_LIGHT));
                }
            }
        }

        todayRowsContainer.revalidate();
        todayRowsContainer.repaint();
    }

    private void rebuildAdjustmentCards() {
        if (adjustmentsContainer == null) {
            return;
        }
        lblAdjustmentsHeader.setText("Adjustments (" + pendingItems.size() + ")");
        adjustmentsContainer.removeAll();

        if (pendingItems.isEmpty()) {
            JLabel lblEmpty = new JLabel("No pending requests.", SwingConstants.CENTER);
            lblEmpty.setFont(new Font("SansSerif", Font.PLAIN, 13));
            lblEmpty.setForeground(ManagerDashboardPanel.GRAY_TEXT);
            lblEmpty.setBorder(BorderFactory.createEmptyBorder(70, 12, 70, 12));
            lblEmpty.setAlignmentX(Component.CENTER_ALIGNMENT);
            adjustmentsContainer.add(lblEmpty);
        } else {
            for (int i = 0; i < pendingItems.size(); i++) {
                PendingAdjustmentItem item = pendingItems.get(i);
                JPanel card = createAdjustmentCard(item);
                card.setAlignmentX(Component.LEFT_ALIGNMENT);
                adjustmentsContainer.add(card);

                if (i < pendingItems.size() - 1) {
                    adjustmentsContainer.add(Box.createVerticalStrut(10));
                }
            }
        }

        adjustmentsContainer.revalidate();
        adjustmentsContainer.repaint();
    }

    private JPanel createAdjustmentCard(PendingAdjustmentItem item) {
        RoundedPanel itemCard = new RoundedPanel(12, CARD_ITEM_BG);
        itemCard.setLayout(new BorderLayout(0, 8));
        itemCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(CARD_ITEM_BORDER, 1, true),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        itemCard.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        itemCard.setToolTipText("Click to inspect request reason & details");

        // Top block: Employee name + Request type badge, summary line, reason preview
        JPanel infoBlock = new JPanel();
        infoBlock.setOpaque(false);
        infoBlock.setLayout(new BoxLayout(infoBlock, BoxLayout.Y_AXIS));

        JPanel topLine = new JPanel(new BorderLayout(8, 0));
        topLine.setOpaque(false);
        topLine.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblName = new JLabel(item.getEmployeeName());
        lblName.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblName.setForeground(Color.BLACK);
        topLine.add(lblName, BorderLayout.CENTER);

        ManagerDashboardPanel.StatusBadge typeTag = createRequestTypeBadge(item.getRequestType());
        typeTag.setPreferredSize(new Dimension(88, 20));
        topLine.add(typeTag, BorderLayout.EAST);

        infoBlock.add(topLine);
        infoBlock.add(Box.createVerticalStrut(4));

        JLabel lblSummary = new JLabel(item.getSummaryLine());
        lblSummary.setFont(new Font("SansSerif", Font.PLAIN, 11));
        lblSummary.setForeground(new Color(65, 72, 80));
        lblSummary.setAlignmentX(Component.LEFT_ALIGNMENT);
        infoBlock.add(lblSummary);

        if (item.getReason() != null && !item.getReason().isBlank()) {
            infoBlock.add(Box.createVerticalStrut(3));
            JLabel lblReason = new JLabel("Reason: " + item.getReason().trim());
            lblReason.setFont(new Font("SansSerif", Font.ITALIC, 11));
            lblReason.setForeground(ManagerDashboardPanel.GRAY_TEXT);
            lblReason.setAlignmentX(Component.LEFT_ALIGNMENT);
            infoBlock.add(lblReason);
        }

        itemCard.add(infoBlock, BorderLayout.CENTER);

        // Bottom block: Full-width 50/50 Approve & Reject buttons with zero text clipping
        JPanel buttonRow = new JPanel(new GridLayout(1, 2, 8, 0));
        buttonRow.setOpaque(false);

        ManagerDashboardPanel.RoundedButton btnApprove =
                new ManagerDashboardPanel.RoundedButton(
                        "Approve", ManagerDashboardPanel.NAVY_DARK, Color.WHITE, 12);
        btnApprove.setFont(new Font("SansSerif", Font.BOLD, 11));
        btnApprove.setMargin(new Insets(0, 6, 0, 6));
        btnApprove.setPreferredSize(new Dimension(0, 28));
        btnApprove.addActionListener(e -> handleDecision(item, true));
        buttonRow.add(btnApprove);

        ManagerDashboardPanel.RoundedButton btnReject =
                new ManagerDashboardPanel.RoundedButton(
                        "Reject", Color.WHITE, Color.BLACK, 12);
        btnReject.setBorderColor(ManagerDashboardPanel.LINE);
        btnReject.setFont(new Font("SansSerif", Font.BOLD, 11));
        btnReject.setMargin(new Insets(0, 6, 0, 6));
        btnReject.setPreferredSize(new Dimension(0, 28));
        btnReject.addActionListener(e -> handleDecision(item, false));
        buttonRow.add(btnReject);

        itemCard.add(buttonRow, BorderLayout.SOUTH);

        itemCard.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                showRequestDetailsDialog(item);
            }
        });

        return itemCard;
    }

    private ManagerDashboardPanel.StatusBadge createRequestTypeBadge(String requestType) {
        if (EmployeeRequest.TYPE_OVERTIME.equals(requestType)) {
            return new ManagerDashboardPanel.StatusBadge(
                    "Overtime",
                    ManagerDashboardPanel.BLUE_BADGE,
                    ManagerDashboardPanel.BLUE_BADGE_TEXT);
        }
        if (EmployeeRequest.TYPE_TIME_CORRECTION.equals(requestType)) {
            return new ManagerDashboardPanel.StatusBadge(
                    "Correction",
                    ManagerDashboardPanel.YELLOW_BADGE,
                    ManagerDashboardPanel.YELLOW_BADGE_TEXT);
        }
        return new ManagerDashboardPanel.StatusBadge(
                "Leave",
                ManagerDashboardPanel.GREEN_BADGE,
                ManagerDashboardPanel.GREEN_BADGE_TEXT);
    }

    private JPanel createHorizontalDivider(Color color) {
        JPanel line = new JPanel();
        line.setBackground(color);
        line.setPreferredSize(new Dimension(0, 1));
        line.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        line.setAlignmentX(Component.LEFT_ALIGNMENT);
        return line;
    }

    private void showRequestDetailsDialog(PendingAdjustmentItem item) {
        String reason = (item.getReason() != null && !item.getReason().isBlank())
                ? item.getReason()
                : "No reason provided.";
        String message = "Employee: " + item.getEmployeeName() + "\n"
                + item.getDetailText() + "\n\n"
                + "Reason:\n" + reason;

        Object[] options = {"Approve", "Reject", "Close"};
        int choice = JOptionPane.showOptionDialog(
                this,
                message,
                "Request Details",
                JOptionPane.YES_NO_CANCEL_OPTION,
                JOptionPane.INFORMATION_MESSAGE,
                null,
                options,
                options[2]
        );

        if (choice == 0) {
            handleDecision(item, true);
        } else if (choice == 1) {
            handleDecision(item, false);
        }
    }

    private void handleDecision(PendingAdjustmentItem item, boolean approve) {
        String actionWord = approve ? "Approve" : "Reject";
        String remarks = JOptionPane.showInputDialog(
                this,
                actionWord + " " + item.getRequestType() + " request for " + item.getEmployeeName()
                        + "?\nOptional manager remarks:",
                actionWord + " Request",
                JOptionPane.QUESTION_MESSAGE
        );

        if (remarks == null) {
            return;
        }

        try {
            Integer reviewerUserId = currentUser != null ? currentUser.getUserId() : null;
            boolean ok = approve
                    ? requestService.approveAdjustment(item, reviewerUserId, remarks)
                    : requestService.rejectAdjustment(item, reviewerUserId, remarks);

            if (ok) {
                if (onDataChanged != null) {
                    onDataChanged.run();
                } else {
                    records = attendanceService.getTodayAll();
                    refreshAll();
                }
                JOptionPane.showMessageDialog(this,
                        item.getRequestType() + " request " + (approve ? "approved." : "rejected."),
                        "Request " + (approve ? "Approved" : "Rejected"),
                        JOptionPane.INFORMATION_MESSAGE);
            } else {
                String msg = "Unable to process this request. It may have already been reviewed or is no longer pending. Refresh the request list and try again.";
                JOptionPane.showMessageDialog(this, msg, "Action Failed", JOptionPane.WARNING_MESSAGE);
            }
        } catch (IllegalStateException ex) {
            JOptionPane.showMessageDialog(this,
                    ex.getMessage(),
                    "Approval blocked", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this,
                    "A database error prevented the request from being processed:\n" + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this,
                    "Unexpected error while updating the request: " + ex.getMessage(),
                    "Request Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleFinalizeAbsences() {
        if (currentUser == null || currentUser.getUserId() <= 0) {
            JOptionPane.showMessageDialog(this,
                    "Your Manager session could not be verified. Please log in again.",
                    "Authorization Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        LocalDate suggested = LocalDate.now().minusDays(1);
        while (suggested.getDayOfWeek() == java.time.DayOfWeek.SATURDAY
                || suggested.getDayOfWeek() == java.time.DayOfWeek.SUNDAY) {
            suggested = suggested.minusDays(1);
        }

        String input = JOptionPane.showInputDialog(this,
                "Enter a completed workday using YYYY-MM-DD.\n"
                + "Only use a date when employees were scheduled to work.\n"
                + "Public holidays are not yet configured in TymPay.",
                suggested.toString());
        if (input == null) {
            return;
        }

        final LocalDate targetDate;
        try {
            targetDate = LocalDate.parse(input.trim());
        } catch (DateTimeParseException ex) {
            JOptionPane.showMessageDialog(this,
                    "Please enter a valid date in YYYY-MM-DD format.",
                    "Invalid Date", JOptionPane.WARNING_MESSAGE);
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(this,
                "Finalize attendance for " + targetDate + "?\n\n"
                + "Employees with no attendance record will be marked Absent.\n"
                + "Existing attendance and approved leave records will be preserved.",
                "Confirm Absence Finalization", JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            int created = attendanceService.finalizeAbsencesForDate(
                    targetDate, currentUser.getUserId());
            if (onDataChanged != null) {
                onDataChanged.run();
            } else {
                records = attendanceService.getTodayAll();
                refreshAll();
            }
            JOptionPane.showMessageDialog(this,
                    created + " employee(s) marked Absent for " + targetDate + ".",
                    "Attendance Finalized", JOptionPane.INFORMATION_MESSAGE);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "Finalization Blocked", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this,
                    "Unable to finalize attendance: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // =====================================================================
    // CARD 2: FULL FILTERABLE ATTENDANCE LIST
    // =====================================================================

    private JPanel buildFullListCard() {
        JPanel view = new JPanel(new BorderLayout(0, 14));
        view.setOpaque(false);
        view.setBorder(BorderFactory.createEmptyBorder(18, 20, 20, 20));

        // Top Bar: Title + Back Button + Status Filter
        JPanel topBar = new JPanel(new BorderLayout(12, 8));
        topBar.setOpaque(false);

        JPanel titleBox = new JPanel();
        titleBox.setOpaque(false);
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));

        JLabel lblTitle = new JLabel("Attendance");
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 32));
        lblTitle.setForeground(Color.BLACK);
        titleBox.add(lblTitle);

        titleBox.add(Box.createVerticalStrut(4));

        JLabel lblDate = new JLabel(ManagerDashboardPanel.todayText());
        lblDate.setFont(new Font("SansSerif", Font.PLAIN, 15));
        lblDate.setForeground(ManagerDashboardPanel.GRAY_TEXT);
        titleBox.add(lblDate);

        topBar.add(titleBox, BorderLayout.WEST);

        JPanel controlsBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        controlsBox.setOpaque(false);

        JLabel lblFilter = new JLabel("Status:");
        lblFilter.setFont(new Font("SansSerif", Font.PLAIN, 12));
        lblFilter.setForeground(ManagerDashboardPanel.GRAY_TEXT);
        controlsBox.add(lblFilter);

        cmbFilter = new JComboBox<>(new String[] {
                FILTER_ALL,
                SystemConstants.STATUS_PRESENT,
                SystemConstants.STATUS_LATE,
                SystemConstants.STATUS_ABSENT,
                "Not Recorded",
                ManagerDashboardPanel.STATUS_OVERTIME,
                SystemConstants.STATUS_ON_LEAVE
        });
        cmbFilter.setFont(new Font("SansSerif", Font.PLAIN, 12));
        cmbFilter.setPreferredSize(new Dimension(145, 30));
        cmbFilter.addActionListener(e -> fillAttendanceTable((String) cmbFilter.getSelectedItem()));
        controlsBox.add(cmbFilter);

        ManagerDashboardPanel.RoundedButton btnBack =
                new ManagerDashboardPanel.RoundedButton(
                        "Back", ManagerDashboardPanel.NAVY_DARK, Color.WHITE, 14);
        btnBack.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnBack.setMargin(new Insets(0, 12, 0, 12));
        btnBack.setPreferredSize(new Dimension(90, 32));
        btnBack.addActionListener(e -> cardLayout.show(cardHost, CARD_OVERVIEW));
        controlsBox.add(btnBack);

        topBar.add(controlsBox, BorderLayout.EAST);
        view.add(topBar, BorderLayout.NORTH);

        // Center Table Card
        RoundedPanel tableCard = new RoundedPanel(16, Color.WHITE);
        tableCard.setLayout(new BorderLayout());
        tableCard.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        attendanceModel = ManagerDashboardPanel.newTableModel("Employee", "Time In", "Time Out", "Status");
        JScrollPane scroll = new JScrollPane(
                ManagerDashboardPanel.createTable(attendanceModel, 3, 300, 150, 150, 170));
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Color.WHITE);
        tableCard.add(scroll, BorderLayout.CENTER);

        view.add(tableCard, BorderLayout.CENTER);

        lblAttendanceCount = new JLabel("");
        lblAttendanceCount.setFont(new Font("SansSerif", Font.PLAIN, 12));
        lblAttendanceCount.setForeground(ManagerDashboardPanel.GRAY_TEXT);
        view.add(lblAttendanceCount, BorderLayout.SOUTH);

        return view;
    }

    private void fillAttendanceTable(String filter) {
        if (attendanceModel == null) {
            return;
        }
        attendanceModel.setRowCount(0);
        int shown = 0;
        for (Attendance a : records) {
            String status = ManagerDashboardPanel.statusOf(a);
            if (filter == null || FILTER_ALL.equals(filter) || filter.equals(status)) {
                attendanceModel.addRow(new Object[] {
                        a.getEmployeeName(),
                        ManagerDashboardPanel.formatTime(a.getTimeIn()),
                        ManagerDashboardPanel.formatTime(a.getTimeOut()),
                        status
                });
                shown++;
            }
        }
        lblAttendanceCount.setText("Showing " + shown + " of " + records.size() + " records");
    }

    // =====================================================================
    // VIEWPORT-TRACKING VERTICAL LIST PANEL
    // =====================================================================

    private static class ScrollableListPanel extends JPanel implements Scrollable {
        private static final long serialVersionUID = 1L;

        ScrollableListPanel() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 64;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}