
package ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.Timer;

import dao.EmployeeDAO;
import dao.LeaveBalanceDAO;
import model.Attendance;
import model.Employee;
import model.LeaveBalance;
import model.SystemConstants;
import model.User;
import service.AttendanceService;
import service.AttendanceRules;

/**
 * Employee portal dashboard. Keeps the sidebar visible and uses CardLayout
 * to switch between Home, Timesheet, Request, and Payslips.
 */
public class EmployeeDashboardPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final int SIDEBAR_WIDTH = 190;
    private static final int PANEL_WIDTH = 1000;
    private static final int PANEL_HEIGHT = 600;

    private static final Color NAVY = new Color(11, 37, 59);
    private static final Color NAVY_LIGHT = new Color(68, 98, 127);
    private static final Color RED = new Color(200, 16, 30);
    private static final Color GREEN = new Color(51, 204, 92);
    private static final Color BG = new Color(238, 243, 246);
    private static final Color GRAY_BOX = new Color(229, 229, 229);

    private static final String CARD_HOME = "HOME";
    private static final String CARD_TIMESHEET = "TIMESHEET";
    private static final String CARD_REQUEST = "REQUEST";
    private static final String CARD_PAYSLIPS = "PAYSLIPS";

    private final MainFrame mainFrame;
    private final User user;
    private final Employee employee;

    private final AttendanceService attendanceService =
            new AttendanceService();

    private final CardLayout contentLayout = new CardLayout();

    private final JPanel contentPanel =
            new JPanel(contentLayout);

    private JPanel homePanel;
    private EmployeeTimesheetPanel timesheetPanel;
    private EmployeeRequestPanel requestPanel;
    private EmployeePayslipPanel payslipPanel;

    private JButton btnTimeInNav;
    private JButton btnTimesheetNav;
    private JButton btnRequestNav;
    private JButton btnPayslipsNav;

    private JLabel lblClock;
    private JLabel lblTimeInValue;
    private JLabel lblTimeOutValue;

    // ONE ATTENDANCE BUTTON ONLY
    private CircleButton btnAttendance;
    private Attendance todayAttendance;
    private LocalDate attendanceLoadedDate;

    private Timer clockTimer;

    public EmployeeDashboardPanel(MainFrame mainFrame, User user) {

        this.mainFrame = mainFrame;
        this.user = user;
        this.employee = loadEmployee(user);

        setBackground(BG);
        setLayout(new BorderLayout());
        setPreferredSize(new Dimension(PANEL_WIDTH, PANEL_HEIGHT));

        initSidebar();
        initContentCards();
        showSection(CARD_HOME);
    }

    private Employee loadEmployee(User currentUser) {

        if (currentUser == null ||
                currentUser.getEmployeeId() == null) {
            return null;
        }

        return new EmployeeDAO().findById(
                currentUser.getEmployeeId()
        );
    }

    // ---------------- SIDEBAR ----------------

    private void initSidebar() {

        JPanel sidebar = new JPanel(null);
        sidebar.setBackground(NAVY);

        sidebar.setPreferredSize(
                new Dimension(SIDEBAR_WIDTH, PANEL_HEIGHT)
        );
        sidebar.setMinimumSize(new Dimension(SIDEBAR_WIDTH, PANEL_HEIGHT));

        JLabel lblCompany = new JLabel("TymPay Company");
        lblCompany.setFont(new Font("SansSerif", Font.BOLD, 17));
        lblCompany.setForeground(Color.WHITE);
        lblCompany.setBounds(18, 30, 170, 24);
        sidebar.add(lblCompany);

        JLabel lblPortal = new JLabel("Employee Portal");
        lblPortal.setFont(new Font("SansSerif", Font.PLAIN, 13));
        lblPortal.setForeground(Color.WHITE);
        lblPortal.setBounds(25, 54, 150, 20);
        sidebar.add(lblPortal);

        btnTimeInNav = navButton("Time in", 140);
        btnTimeInNav.addActionListener(
                e -> showSection(CARD_HOME)
        );
        sidebar.add(btnTimeInNav);

        btnTimesheetNav = navButton("Timesheet", 184);
        btnTimesheetNav.addActionListener(
                e -> showSection(CARD_TIMESHEET)
        );
        sidebar.add(btnTimesheetNav);

        btnRequestNav = navButton("Request", 226);
        btnRequestNav.addActionListener(
                e -> showSection(CARD_REQUEST)
        );
        sidebar.add(btnRequestNav);

        btnPayslipsNav = navButton("Payslips", 268);
        btnPayslipsNav.addActionListener(
                e -> showSection(CARD_PAYSLIPS)
        );
        sidebar.add(btnPayslipsNav);

        RoundedPanel userBox = new RoundedPanel(10, NAVY_LIGHT);
        userBox.setBounds(10, 516, 170, 36);
        sidebar.add(userBox);

        JLabel lblAvatar = new JLabel(
                getEmployeeInitial(),
                SwingConstants.CENTER
        ) {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics g) {

                Graphics2D g2 = (Graphics2D) g.create();

                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                g2.setColor(RED);
                g2.fillOval(0, 0, getWidth(), getHeight());

                g2.dispose();
                super.paintComponent(g);
            }
        };

        lblAvatar.setForeground(Color.WHITE);
        lblAvatar.setBounds(6, 4, 28, 28);
        userBox.add(lblAvatar);

        JLabel lblRole = new JLabel("Employee");
        lblRole.setFont(new Font("SansSerif", Font.BOLD, 12));
        lblRole.setForeground(Color.WHITE);
        lblRole.setBounds(42, 2, 120, 16);
        userBox.add(lblRole);

        JLabel lblLogout = new JLabel("Log out");
        lblLogout.setFont(new Font("SansSerif", Font.PLAIN, 11));
        lblLogout.setForeground(Color.WHITE);
        lblLogout.setCursor(
                Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        );
        lblLogout.setBounds(42, 17, 120, 14);

        lblLogout.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                stopClock();
                mainFrame.showLogin();
            }
        });

        userBox.add(lblLogout);

        add(sidebar, BorderLayout.WEST);
    }

    private String getEmployeeInitial() {

        if (employee != null &&
                employee.getFirstName() != null &&
                !employee.getFirstName().trim().isEmpty()) {

            return employee.getFirstName()
                    .trim()
                    .substring(0, 1)
                    .toUpperCase(Locale.ENGLISH);
        }

        return "E";
    }

    private JButton navButton(String text, int y) {

        JButton button = new JButton(text);

        button.setFont(new Font("SansSerif", Font.PLAIN, 14));
        button.setForeground(Color.WHITE);
        button.setBackground(NAVY);
        button.setOpaque(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setContentAreaFilled(false);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setBounds(12, y, 166, 42);

        button.setCursor(
                Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        );

        return button;
    }

    private void updateNavigationHighlight(String selectedCard) {

        setNavSelected(btnTimeInNav, CARD_HOME.equals(selectedCard));
        setNavSelected(btnTimesheetNav, CARD_TIMESHEET.equals(selectedCard));
        setNavSelected(btnRequestNav, CARD_REQUEST.equals(selectedCard));
        setNavSelected(btnPayslipsNav, CARD_PAYSLIPS.equals(selectedCard));
    }

    private void setNavSelected(JButton button, boolean selected) {

        if (button == null) return;

        button.setBackground(selected ? NAVY_LIGHT : NAVY);
        button.setOpaque(selected);
        button.setContentAreaFilled(selected);
    }

    // ---------------- CONTENT CARDS ----------------

    private void initContentCards() {

        contentPanel.setBackground(BG);

        homePanel = createHomePanel();

        timesheetPanel = new EmployeeTimesheetPanel(
                java.util.Collections.emptyList()
        );

        requestPanel = new EmployeeRequestPanel(
                mainFrame, user, employee
        );

        payslipPanel = new EmployeePayslipPanel(employee);

        contentPanel.add(homePanel, CARD_HOME);
        contentPanel.add(timesheetPanel, CARD_TIMESHEET);
        contentPanel.add(requestPanel, CARD_REQUEST);
        contentPanel.add(payslipPanel, CARD_PAYSLIPS);

        add(contentPanel, BorderLayout.CENTER);
    }

    private void showSection(String cardName) {

        contentLayout.show(contentPanel, cardName);
        updateNavigationHighlight(cardName);

        if (CARD_HOME.equals(cardName)) {
            startClock();
            loadTodayAttendance();
        } else {
            stopClock();
        }

        if (CARD_TIMESHEET.equals(cardName)) {
            loadTimesheetRecords();
        }
    }

    // ---------------- TIMESHEET DATABASE ----------------

    private void loadTimesheetRecords() {

        if (timesheetPanel == null) return;

        if (employee == null) {
            timesheetPanel.setAttendanceRecords(
                    java.util.Collections.emptyList()
            );
            return;
        }

        try {

            List<Attendance> records =
                    attendanceService.getEmployeeAttendance(
                            employee.getEmployeeId()
                    );

            timesheetPanel.setAttendanceRecords(records);

        } catch (Exception ex) {

            ex.printStackTrace();

            JOptionPane.showMessageDialog(
                    this,
                    "Unable to load attendance records.\n"
                            + ex.getMessage(),
                    "Timesheet Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    public void setTimesheetRecords(List<Attendance> records) {

        if (timesheetPanel != null) {
            timesheetPanel.setAttendanceRecords(records);
        }
    }

    // ---------------- PAYSLIPS ----------------

    /** Backward-compatible payslip hand-off for callers without a premium-pay value. */
    public void setPayslipData(
            LocalDate cutoffStart,
            LocalDate cutoffEnd,
            int workedDays,
            String position,
            java.math.BigDecimal basicPay,
            java.math.BigDecimal overtimePay,
            java.math.BigDecimal grossPay,
            java.util.Map<String, java.math.BigDecimal> deductions,
            java.math.BigDecimal totalDeductions,
            java.math.BigDecimal netPay) {
        setPayslipData(cutoffStart, cutoffEnd, workedDays, position, basicPay,
                overtimePay, java.math.BigDecimal.ZERO, grossPay, deductions,
                totalDeductions, netPay);
    }

    public void setPayslipData(
            LocalDate cutoffStart,
            LocalDate cutoffEnd,
            int workedDays,
            String position,
            java.math.BigDecimal basicPay,
            java.math.BigDecimal overtimePay,
            java.math.BigDecimal premiumPay,
            java.math.BigDecimal grossPay,
            java.util.Map<String, java.math.BigDecimal> deductions,
            java.math.BigDecimal totalDeductions,
            java.math.BigDecimal netPay) {

        payslipPanel.setPayslipData(cutoffStart, cutoffEnd, workedDays, position,
                basicPay, overtimePay, premiumPay, grossPay, deductions,
                totalDeductions, netPay);
    }

    public void clearPayslip() {

        if (payslipPanel != null) {
            payslipPanel.clearPayslip();
        }
    }

    // ---------------- HOME PAGE ----------------

    private JPanel createHomePanel() {

        JPanel panel = new JPanel(null);
        panel.setBackground(BG);

        panel.setPreferredSize(
                new Dimension(
                        PANEL_WIDTH - SIDEBAR_WIDTH,
                        PANEL_HEIGHT
                )
        );

        initHeader(panel);
        initTimeInCard(panel);
        initSummaryCard(panel);
        initLeaveCard(panel);

        return panel;
    }

    private void initHeader(JPanel panel) {

        String firstName =
                employee != null && employee.getFirstName() != null
                        ? employee.getFirstName()
                        : "Employee";

        JLabel lblGreeting = new JLabel(
                getGreeting() + ", " + firstName + "!"
        );

        lblGreeting.setFont(
                new Font("SansSerif", Font.BOLD, 30)
        );

        lblGreeting.setBounds(22, 36, 600, 44);
        panel.add(lblGreeting);

        JLabel lblDate = new JLabel(
                LocalDate.now().format(
                        DateTimeFormatter.ofPattern(
                                "EEEE, MMMM d",
                                Locale.ENGLISH
                        )
                )
        );

        lblDate.setFont(
                new Font("SansSerif", Font.PLAIN, 15)
        );

        lblDate.setBounds(45, 82, 400, 22);
        panel.add(lblDate);
    }

    private String getGreeting() {

        int hour = LocalTime.now().getHour();

        if (hour < 12) return "Good morning";
        if (hour < 18) return "Good afternoon";

        return "Good evening";
    }

    // ---------------- SINGLE TIME IN / TIME OUT BUTTON ----------------

    private void initTimeInCard(JPanel panel) {

        RoundedPanel card = new RoundedPanel(16, Color.WHITE);
        card.setBounds(16, 155, 392, 274);
        panel.add(card);

        lblClock = new JLabel(
                "00:00:00",
                SwingConstants.CENTER
        );

        lblClock.setFont(
                new Font("SansSerif", Font.BOLD, 52)
        );

        lblClock.setBounds(0, 12, 392, 66);
        card.add(lblClock);

        JLabel lblDate = new JLabel(
                LocalDate.now().format(
                        DateTimeFormatter.ofPattern(
                                "EEEE, MMMM d",
                                Locale.ENGLISH
                        )
                ),
                SwingConstants.CENTER
        );

        lblDate.setFont(
                new Font("SansSerif", Font.PLAIN, 15)
        );

        lblDate.setBounds(0, 76, 392, 22);
        card.add(lblDate);

        // ONLY ONE BUTTON
        btnAttendance = new CircleButton("TIME IN", GREEN);
        btnAttendance.setBounds(144, 106, 104, 104);

        btnAttendance.addActionListener(
                e -> handleAttendanceAction()
        );

        card.add(btnAttendance);

        // ATTENDANCE INFORMATION
        lblTimeInValue = infoBox(card, "Time in", "-", 17);
        lblTimeOutValue = infoBox(card, "Time out", "-", 148);

        infoBox(card, "Shift", getShiftDisplayText(), 279);
    }

    private String getShiftDisplayText() {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
        return LocalTime.parse(SystemConstants.SHIFT_START).format(formatter)
                + " - " + LocalTime.parse(SystemConstants.SHIFT_END).format(formatter);
    }

    private JLabel infoBox(
            RoundedPanel card,
            String title,
            String value,
            int x) {

        RoundedPanel box = new RoundedPanel(14, GRAY_BOX);
        box.setBounds(x, 216, 96, 46);
        card.add(box);

        JLabel lblTitle = new JLabel(
                title,
                SwingConstants.CENTER
        );

        lblTitle.setFont(
                new Font("SansSerif", Font.PLAIN, 12)
        );

        lblTitle.setBounds(0, 5, 96, 16);
        box.add(lblTitle);

        JLabel lblValue = new JLabel(
                value,
                SwingConstants.CENTER
        );

        lblValue.setFont(
                new Font("SansSerif", Font.PLAIN, 13)
        );

        lblValue.setBounds(0, 22, 96, 18);
        box.add(lblValue);

        return lblValue;
    }

    // ---------------- BUTTON STATE ----------------

    private void updateAttendanceButton(Attendance today) {

        if (today != null
                && SystemConstants.STATUS_ON_LEAVE.equalsIgnoreCase(today.getAttendanceStatus())) {

            btnAttendance.setText("ON LEAVE");
            btnAttendance.setButtonColor(Color.GRAY);
            btnAttendance.setEnabled(false);

        } else if (today == null || today.getTimeIn() == null) {

            LocalTime now = LocalTime.now();
            boolean withinTimeInWindow = AttendanceRules.isTimeInAllowed(now);
            if (withinTimeInWindow) {
                btnAttendance.setText("TIME IN");
                btnAttendance.setToolTipText("Time-in is available until 6:15 PM.");
                btnAttendance.setButtonColor(GREEN);
                btnAttendance.setEnabled(true);
            } else if (now.isBefore(AttendanceRules.earliestAllowedTimeIn())) {
                btnAttendance.setText("TIME IN AT 8:45");
                btnAttendance.setToolTipText("Time-in opens at 8:45 AM.");
                btnAttendance.setButtonColor(Color.GRAY);
                btnAttendance.setEnabled(false);
            } else {
                btnAttendance.setText("TIME IN CLOSED");
                btnAttendance.setToolTipText("The time-in window closed at 6:15 PM. It reopens at 8:45 AM tomorrow.");
                btnAttendance.setButtonColor(Color.GRAY);
                btnAttendance.setEnabled(false);
            }

        } else if (today.getTimeOut() == null) {

            btnAttendance.setText("TIME OUT");
            btnAttendance.setButtonColor(RED);
            btnAttendance.setEnabled(true);

        } else {

            btnAttendance.setText("DONE");
            btnAttendance.setButtonColor(Color.GRAY);
            btnAttendance.setEnabled(false);
        }

        btnAttendance.repaint();
    }

    // ---------------- LOAD TODAY'S ATTENDANCE ----------------

    private void loadTodayAttendance() {

        if (employee == null ||
                lblTimeInValue == null ||
                lblTimeOutValue == null ||
                btnAttendance == null) {
            return;
        }

        try {

            Attendance today =
                    attendanceService.getToday(
                            employee.getEmployeeId()
                    );
            todayAttendance = today;
            attendanceLoadedDate = LocalDate.now();

            if (today == null) {

                lblTimeInValue.setText("-");
                lblTimeOutValue.setText("-");

            } else {

                lblTimeInValue.setText(
                        today.getTimeIn() == null
                                ? "-"
                                : formatTime(today.getTimeIn().toLocalTime())
                );

                lblTimeOutValue.setText(
                        today.getTimeOut() == null
                                ? "-"
                                : formatTime(today.getTimeOut().toLocalTime())
                );
            }

            updateAttendanceButton(today);

        } catch (Exception ex) {

            ex.printStackTrace();

            btnAttendance.setEnabled(false);

            JOptionPane.showMessageDialog(
                    this,
                    "Unable to retrieve today's attendance.\n"
                            + ex.getMessage(),
                    "Attendance Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    // ---------------- HANDLE SINGLE BUTTON ACTION ----------------

    private void handleAttendanceAction() {

        if (employee == null) {

            JOptionPane.showMessageDialog(
                    this,
                    "No employee record is associated with this account.",
                    "Attendance Error",
                    JOptionPane.WARNING_MESSAGE
            );

            return;
        }

        btnAttendance.setEnabled(false);

        try {

            // Always check the actual database status first.
            Attendance today =
                    attendanceService.getToday(
                            employee.getEmployeeId()
                    );

            // FIRST ACTION: TIME IN
            if (today == null || today.getTimeIn() == null) {

                String status = attendanceService.timeIn(
                        employee.getEmployeeId()
                );

                if ("TOO_EARLY".equals(status)) {
                    JOptionPane.showMessageDialog(this,
                            "Time-in is available only from 8:45 AM through 6:15 PM. "
                                    + "After the shift grace period ends, the next time-in window opens at 8:45 AM the following day.",
                            "Time-in Outside Allowed Window", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }
                if ("TOO_LATE".equals(status)) {
                    JOptionPane.showMessageDialog(this,
                            "The time-in window closed at 6:15 PM. Please wait until 8:45 AM on the next workday.",
                            "Time-in Window Closed", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }
                if (status == null) {
                    throw new Exception(
                            "Time In was not saved. You may already have an attendance record or the database may be unavailable."
                    );
                }
                if (SystemConstants.STATUS_ON_LEAVE.equalsIgnoreCase(status)) {
                    loadTodayAttendance();
                    JOptionPane.showMessageDialog(
                            this,
                            "You have approved leave recorded for today. Time-in is disabled.",
                            "Approved Leave",
                            JOptionPane.INFORMATION_MESSAGE
                    );
                    return;
                }

                loadTodayAttendance();
                loadTimesheetRecords();

                JOptionPane.showMessageDialog(
                        this,
                        "Time In recorded successfully!\n"
                                + "Attendance status: " + status
                );

            }

            // SECOND ACTION: TIME OUT
            else if (today.getTimeOut() == null) {

                int confirm = JOptionPane.showConfirmDialog(
                        this,
                        "Are you sure you want to record your Time Out?",
                        "Confirm Time Out",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.QUESTION_MESSAGE
                );

                if (confirm != JOptionPane.YES_OPTION) {
                    loadTodayAttendance();
                    return;
                }

                boolean saved = attendanceService.timeOut(
                        employee.getEmployeeId()
                );

                if (!saved) {
                    throw new Exception(
                            "Time Out was not saved. Please check your attendance record."
                    );
                }

                loadTodayAttendance();
                loadTimesheetRecords();

                JOptionPane.showMessageDialog(
                        this,
                        "Time Out recorded successfully!\n"
                                + "Your attendance record has been updated."
                );

            }

            // ALREADY COMPLETED
            else {

                JOptionPane.showMessageDialog(
                        this,
                        "You have already completed your attendance for today."
                );

                loadTodayAttendance();
            }

        } catch (Exception ex) {

            ex.printStackTrace();

            loadTodayAttendance();

            JOptionPane.showMessageDialog(
                    this,
                    "Unable to record attendance.\n"
                            + ex.getMessage(),
                    "Attendance Error",
                    JOptionPane.ERROR_MESSAGE
            );

        } finally {

            // Restore the correct button state from the database.
            loadTodayAttendance();
        }
    }

    // ---------------- SUMMARY CARD ----------------

    private void initSummaryCard(JPanel panel) {

        RoundedPanel card = new RoundedPanel(16, Color.WHITE);
        card.setBounds(440, 157, 355, 148);
        panel.add(card);

        LocalDate today = LocalDate.now();

        LocalDate monday = today.minusDays(
                today.getDayOfWeek().getValue() - 1
        );

        LocalDate sunday = monday.plusDays(6);

        DateTimeFormatter df =
                DateTimeFormatter.ofPattern(
                        "MMMM d",
                        Locale.ENGLISH
                );

        String weekLabel =
                monday.getMonth() == sunday.getMonth()
                        ? monday.format(df) + " - " + sunday.getDayOfMonth()
                        : monday.format(df) + " - " + sunday.format(df);

        JLabel lblWeek = new JLabel(weekLabel);

        lblWeek.setFont(
                new Font("SansSerif", Font.PLAIN, 14)
        );

        lblWeek.setBounds(14, 10, 320, 22);
        card.add(lblWeek);

        int[] summary = employee == null
                ? new int[]{0, 0}
                : attendanceService.getWeeklySummary(
                        employee.getEmployeeId()
                );

        addRow(card, "Days present",
                String.format(Locale.ENGLISH, "%.2f", (double) summary[0]), 42);

        addRow(card, "Late minutes",
                String.format(Locale.ENGLISH, "%.2f", (double) summary[1]), 72);

        addRow(card, "Overtime hours", "0.00", 102);
    }

    // ---------------- LEAVE CARD ----------------

    private void initLeaveCard(JPanel panel) {
        RoundedPanel card = new RoundedPanel(16, Color.WHITE);
        card.setBounds(440, 318, 355, 245);
        panel.add(card);

        JLabel lblTitle = new JLabel("Leave balances & applicable entitlements");
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblTitle.setBounds(14, 10, 325, 22);
        card.add(lblTitle);

        List<LeaveBalance> balances = employee == null
                ? java.util.Collections.emptyList()
                : new LeaveBalanceDAO().findByEmployee(
                        employee.getEmployeeId(), LocalDate.now().getYear());

        JPanel rows = new JPanel();
        rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
        rows.setOpaque(false);

        if (balances.isEmpty()) {
            JLabel empty = new JLabel("No leave balances available. Contact the Manager.");
            empty.setFont(new Font("SansSerif", Font.PLAIN, 11));
            empty.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
            rows.add(empty);
        } else {
            for (LeaveBalance balance : balances) {
                JPanel row = new JPanel(new BorderLayout(8, 0));
                row.setOpaque(false);
                row.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(232, 235, 238)),
                        BorderFactory.createEmptyBorder(5, 7, 5, 7)));

                String period = balance.getLeavePeriod();
                String label = balance.getLeaveName() == null ? "Leave" : balance.getLeaveName();
                if ("Per Event".equalsIgnoreCase(period)) {
                    label += " (per event)";
                }

                JLabel name = new JLabel(label);
                name.setFont(new Font("SansSerif", Font.PLAIN, 11));
                name.setForeground(new Color(45, 50, 55));

                String value;
                if ("Per Event".equalsIgnoreCase(period)) {
                    value = "Up to " + formatLeaveDays(balance.getTotalLeaveCredits()) + " days/event";
                } else {
                    value = formatLeaveDays(balance.getRemainingLeaveCredits()) + " / "
                            + formatLeaveDays(balance.getTotalLeaveCredits()) + " days";
                }
                JLabel amount = new JLabel(value, SwingConstants.RIGHT);
                amount.setFont(new Font("SansSerif", Font.BOLD, 11));
                amount.setForeground(new Color(32, 78, 52));

                row.add(name, BorderLayout.CENTER);
                row.add(amount, BorderLayout.EAST);
                rows.add(row);
            }
        }

        JScrollPane scroll = new JScrollPane(rows);
        scroll.setBounds(10, 38, 335, 197);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        scroll.getVerticalScrollBar().setUnitIncrement(14);
        card.add(scroll);
    }

    private String formatLeaveDays(double days) {
        if (Math.abs(days - Math.rint(days)) < 0.005) {
            return String.format(Locale.ENGLISH, "%.0f", days);
        }
        return String.format(Locale.ENGLISH, "%.2f", days);
    }

    private void addRow(
            RoundedPanel card,
            String label,
            String value,
            int y) {

        JLabel lblLeft = new JLabel(label);

        lblLeft.setFont(
                new Font("SansSerif", Font.PLAIN, 13)
        );

        lblLeft.setBounds(14, y, 200, 22);
        card.add(lblLeft);

        JLabel lblRight = new JLabel(
                value,
                SwingConstants.RIGHT
        );

        lblRight.setFont(
                new Font("SansSerif", Font.PLAIN, 13)
        );

        lblRight.setBounds(200, y, 140, 22);
        card.add(lblRight);
    }

    // ---------------- CLOCK ----------------

    private void startClock() {

        if (clockTimer == null) {

            clockTimer = new Timer(
                    1000,
                    e -> updateClock()
            );
        }

        if (!clockTimer.isRunning()) {
            clockTimer.start();
        }

        updateClock();
    }

    private void stopClock() {

        if (clockTimer != null && clockTimer.isRunning()) {
            clockTimer.stop();
        }
    }

    @Override
    public void removeNotify() {

        stopClock();
        super.removeNotify();
    }

    private void updateClock() {

        if (lblClock != null) {
            LocalDate today = LocalDate.now();
            if (attendanceLoadedDate == null || !attendanceLoadedDate.equals(today)) {
                loadTodayAttendance();
            } else {
                updateAttendanceButton(todayAttendance);
            }
            lblClock.setText(
                    LocalDateTime.now().format(
                            DateTimeFormatter.ofPattern("HH:mm:ss")
                    )
            );
        }
    }

    // ---------------- FORMAT TIME ----------------

    private String formatTime(LocalTime time) {

        return time.format(
                DateTimeFormatter.ofPattern(
                        "h:mm a",
                        Locale.ENGLISH
                )
        );
    }

    // ---------------- SINGLE CIRCLE BUTTON ----------------

    private static class CircleButton extends JButton {

        private static final long serialVersionUID = 1L;

        private Color color;

        CircleButton(String text, Color color) {

            super(text);

            this.color = color;

            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);

            setFont(
                    new Font("SansSerif", Font.BOLD, 12)
            );

            setForeground(Color.WHITE);

            setCursor(
                    Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
            );
        }

        public void setButtonColor(Color color) {
            this.color = color;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();

            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            g2.setColor(
                    isEnabled() ? color : Color.GRAY
            );

            g2.fillOval(
                    0,
                    0,
                    getWidth() - 1,
                    getHeight() - 1
            );

            g2.dispose();

            super.paintComponent(g);
        }
    }
}
