package ui;

import java.awt.Color;
import java.awt.Cursor;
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

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.Timer;

import dao.EmployeeDAO;
import dao.LeaveBalanceDAO;
import model.Attendance;
import model.Employee;
import model.LeaveBalance;
import model.User;
import service.AttendanceService;

/**
 * Employee portal (first screen after login).
 * Request screen is connected via CardLayout; Timesheet and Payslips are not working yet.
 */
public class EmployeeDashboardFrame extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final Color NAVY = new Color(34, 56, 79);
    private static final Color NAVY_LIGHT = new Color(68, 98, 127);
    private static final Color RED = new Color(200, 16, 30);
    private static final Color GREEN = new Color(51, 204, 92);
    private static final Color BG = new Color(238, 243, 246);
    private static final Color GRAY_BOX = new Color(229, 229, 229);

    private User user;
    private Employee employee;
    private AttendanceService attendanceService = new AttendanceService();

    private JLabel lblClock;
    private JLabel lblTimeInValue;
    private JLabel lblTimeOutValue;
    private CircleButton btnTimeIn;
    private Timer clockTimer;
    private MainFrame mainFrame;

    public EmployeeDashboardFrame(MainFrame mainFrame, User user) {
        this.mainFrame = mainFrame;
        this.user = user;
        this.employee = new EmployeeDAO().findById(user.getEmployeeId());

        setBackground(BG);
        setLayout(null);

        initSidebar();
        initHeader();
        initTimeInCard();
        initSummaryCard();
        initLeaveCard();

        loadTodayAttendance();
        startClock();
    }

    // ---------------- SIDEBAR --------------
    private void initSidebar() {
        JPanel sidebar = new JPanel(null);
        sidebar.setBackground(NAVY);
        sidebar.setBounds(0, 0, 190, 600);
        add(sidebar);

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

        JButton btnTimeInNav = navButton("Time in", 140);
        btnTimeInNav.setBackground(NAVY_LIGHT);
        btnTimeInNav.setOpaque(true);
        btnTimeInNav.setContentAreaFilled(true);
        sidebar.add(btnTimeInNav);

        JButton btnTimesheet = navButton("Timesheet", 184);
        btnTimesheet.addActionListener(e -> comingSoon("Timesheet"));
        sidebar.add(btnTimesheet);

        JButton btnRequest = navButton("Request", 226);
        btnRequest.addActionListener(e -> mainFrame.showEmployeeRequest(user, employee));
        sidebar.add(btnRequest);

        JButton btnPayslips = navButton("Payslips", 268);
        btnPayslips.addActionListener(e -> comingSoon("Payslips"));
        sidebar.add(btnPayslips);

        // user box at the bottom
        RoundedPanel userBox = new RoundedPanel(10, NAVY_LIGHT);
        userBox.setBounds(10, 516, 170, 36);
        sidebar.add(userBox);

        JLabel lblAvatar = new JLabel("E", SwingConstants.CENTER) {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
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
        lblLogout.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        lblLogout.setBounds(42, 17, 120, 14);
        lblLogout.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                // TODO: proper logout / end session
                mainFrame.showLogin();
            }
        });
        userBox.add(lblLogout);
    }

    private JButton navButton(String text, int y) {
        JButton b = new JButton(text);
        b.setFont(new Font("SansSerif", Font.PLAIN, 14));
        b.setForeground(Color.WHITE);
        b.setBackground(NAVY);
        b.setOpaque(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setContentAreaFilled(false);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setBounds(12, y, 166, 32);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    // ---------------- HEADER ----------------
    private void initHeader() {
        JLabel lblGreeting = new JLabel(getGreeting() + ", " + employee.getFirstName() + "!");
        lblGreeting.setFont(new Font("SansSerif", Font.BOLD, 30));
        lblGreeting.setBounds(212, 36, 600, 44);
        add(lblGreeting);

        JLabel lblDate = new JLabel(LocalDate.now().format(
                DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH)));
        lblDate.setFont(new Font("SansSerif", Font.PLAIN, 15));
        lblDate.setBounds(215, 82, 400, 22);
        add(lblDate);
    }

    private String getGreeting() {
        int hour = LocalTime.now().getHour();
        if (hour < 12) return "Good morning";
        if (hour < 18) return "Good afternoon";
        return "Good evening";
    }

    // ---------------- TIME IN CARD ----------------
    private void initTimeInCard() {
        RoundedPanel card = new RoundedPanel(16, Color.WHITE);
        card.setBounds(206, 155, 392, 274);
        add(card);

        lblClock = new JLabel("00:00:00", SwingConstants.CENTER);
        lblClock.setFont(new Font("SansSerif", Font.BOLD, 52));
        lblClock.setBounds(0, 12, 392, 66);
        card.add(lblClock);

        JLabel lblDate = new JLabel(LocalDate.now().format(
                DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH)), SwingConstants.CENTER);
        lblDate.setFont(new Font("SansSerif", Font.PLAIN, 15));
        lblDate.setBounds(0, 76, 392, 22);
        card.add(lblDate);

        btnTimeIn = new CircleButton("Time in", GREEN);
        btnTimeIn.setBounds(144, 106, 104, 104);
        btnTimeIn.addActionListener(e -> handleTimeIn());
        card.add(btnTimeIn);

        lblTimeInValue = infoBox(card, "Time in", "-", 17);
        lblTimeOutValue = infoBox(card, "Time out", "-", 148);
        infoBox(card, "Shift", "8:00 - 5:00", 279); // TODO: get shift from database
    }

    private JLabel infoBox(RoundedPanel card, String title, String value, int x) {
        RoundedPanel box = new RoundedPanel(14, GRAY_BOX);
        box.setBounds(x, 216, 96, 46);
        card.add(box);

        JLabel lblTitle = new JLabel(title, SwingConstants.CENTER);
        lblTitle.setFont(new Font("SansSerif", Font.PLAIN, 12));
        lblTitle.setBounds(0, 5, 96, 16);
        box.add(lblTitle);

        JLabel lblValue = new JLabel(value, SwingConstants.CENTER);
        lblValue.setFont(new Font("SansSerif", Font.PLAIN, 13));
        lblValue.setBounds(0, 22, 96, 18);
        box.add(lblValue);
        return lblValue;
    }

    // ---------------- WEEKLY SUMMARY CARD ----------------
    private void initSummaryCard() {
        RoundedPanel card = new RoundedPanel(16, Color.WHITE);
        card.setBounds(630, 157, 355, 148);
        add(card);

        LocalDate today = LocalDate.now();
        LocalDate monday = today.minusDays(today.getDayOfWeek().getValue() - 1);
        LocalDate sunday = monday.plusDays(6);
        DateTimeFormatter df = DateTimeFormatter.ofPattern("MMMM d", Locale.ENGLISH);

        JLabel lblWeek = new JLabel(monday.format(df) + " - " + sunday.getDayOfMonth());
        lblWeek.setFont(new Font("SansSerif", Font.PLAIN, 14));
        lblWeek.setBounds(14, 10, 300, 22);
        card.add(lblWeek);

        int[] summary = attendanceService.getWeeklySummary(employee.getEmployeeId());

        addRow(card, "Days present", String.format("%.2f", (double) summary[0]), 42);
        addRow(card, "Late minutes", String.format("%.2f", (double) summary[1]), 72);
        addRow(card, "Overtime hours", "0.00", 102); // TODO: from approved overtime requests
    }

    // ---------------- LEAVE BALANCE CARD ----------------
    private void initLeaveCard() {
        RoundedPanel card = new RoundedPanel(16, Color.WHITE);
        card.setBounds(630, 318, 355, 185);
        add(card);

        JLabel lblTitle = new JLabel("Leave balance");
        lblTitle.setFont(new Font("SansSerif", Font.PLAIN, 14));
        lblTitle.setBounds(14, 10, 300, 22);
        card.add(lblTitle);

        List<LeaveBalance> balances = new LeaveBalanceDAO()
                .findByEmployee(employee.getEmployeeId(), LocalDate.now().getYear());

        String[] names = {"Vacation", "Sick", "Emergency", "Maternity"};
        int y = 42;
        for (String name : names) {
            String value = "";
            for (LeaveBalance lb : balances) {
                if (lb.getLeaveName().startsWith(name)) {
                    value = (int) lb.getRemainingLeaveCredits() + " days";
                }
            }
            addRow(card, name, value, y);
            y += 32;
        }
    }

    private void addRow(RoundedPanel card, String label, String value, int y) {
        JLabel lblLeft = new JLabel(label);
        lblLeft.setFont(new Font("SansSerif", Font.PLAIN, 13));
        lblLeft.setBounds(14, y, 200, 22);
        card.add(lblLeft);

        JLabel lblRight = new JLabel(value, SwingConstants.RIGHT);
        lblRight.setFont(new Font("SansSerif", Font.PLAIN, 13));
        lblRight.setBounds(200, y, 140, 22);
        card.add(lblRight);
    }

    // ---------------- ACTIONS ----------------
    private void startClock() {
        if (clockTimer == null) {
            clockTimer = new Timer(1000, e -> updateClock());
        }
        clockTimer.start();
        updateClock();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        startClock();
    }

    // stop the clock when this card is hidden/removed
    @Override
    public void removeNotify() {
        if (clockTimer != null) {
            clockTimer.stop();
        }
        super.removeNotify();
    }

    private void updateClock() {
        lblClock.setText(LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));
    }

    private void loadTodayAttendance() {
        Attendance today = attendanceService.getToday(employee.getEmployeeId());
        if (today != null) {
            lblTimeInValue.setText(formatTime(today.getTimeIn().toLocalTime()));
            if (today.getTimeOut() != null) {
                lblTimeOutValue.setText(formatTime(today.getTimeOut().toLocalTime()));
            }
            btnTimeIn.setEnabled(false);
        }
    }

    private void handleTimeIn() {
        String status = attendanceService.timeIn(employee.getEmployeeId());
        if (status == null) {
            JOptionPane.showMessageDialog(this, "You already timed in today.");
            return;
        }
        loadTodayAttendance();
        JOptionPane.showMessageDialog(this, "Time in recorded. Status: " + status);
        // TODO: change button to "Time out" after timing in
    }

    private String formatTime(LocalTime t) {
        return t.format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH));
    }

    private void comingSoon(String page) { // temporary dialog for unfinished screens
        JOptionPane.showMessageDialog(this, page + " page is not done yet.");
    }

    // ---------------- ROUND BUTTON ----------------
    private static class CircleButton extends JButton {
        private static final long serialVersionUID = 1L;
        private Color color;

        CircleButton(String text, Color color) {
            super(text);
            this.color = color;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setFont(new Font("SansSerif", Font.PLAIN, 14));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(isEnabled() ? color : Color.LIGHT_GRAY);
            g2.fillOval(0, 0, getWidth(), getHeight());
            g2.dispose();
            super.paintComponent(g);
        }
    }
}