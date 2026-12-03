package ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.Time;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import model.Attendance;
import model.SystemConstants;
import service.AttendanceService;

/**
 * Manager portal (first screen after login).
 * Still unfinished: Employees, Attendance and Reports are not working yet.
 */
public class ManagerDashboardFrame extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final Color NAVY = new Color(34, 56, 79);
    private static final Color NAVY_LIGHT = new Color(68, 98, 127);
    private static final Color NAVY_DARK = new Color(8, 34, 57);
    private static final Color RED = new Color(200, 16, 30);
    private static final Color GREEN_TEXT = new Color(33, 110, 57);
    private static final Color BG = new Color(238, 243, 246);
    private static final Color GRAY_TEXT = new Color(125, 125, 125);
    private static final Color LINE = new Color(200, 200, 200);

    // status badge colors (background, text)
    private static final Color BLUE_BADGE = new Color(160, 196, 227);
    private static final Color BLUE_BADGE_TEXT = new Color(52, 77, 102);
    private static final Color GREEN_BADGE = new Color(152, 233, 172);
    private static final Color GREEN_BADGE_TEXT = new Color(46, 100, 62);
    private static final Color RED_BADGE = new Color(255, 137, 139);
    private static final Color RED_BADGE_TEXT = new Color(112, 40, 44);
    private static final Color YELLOW_BADGE = new Color(254, 233, 151);
    private static final Color YELLOW_BADGE_TEXT = new Color(130, 108, 30);
    private static final Color GRAY_BADGE = new Color(224, 224, 224);
    private static final Color GRAY_BADGE_TEXT = new Color(80, 80, 80);

    private static final String STATUS_OVERTIME = "Overtime";
    private static final int MAX_ROWS = 6; // rows that fit in the table

    private MainFrame mainFrame;
    private AttendanceService attendanceService = new AttendanceService();

    public ManagerDashboardFrame(MainFrame mainFrame) {
        this.mainFrame = mainFrame;

        setBackground(BG);
        setLayout(null);

        List<Attendance> today = attendanceService.getTodayAll();

        initSidebar();
        initHeader();
        initStatCards(today);
        initAttendanceCard(today);
        initWeekCard();
    }

    // ---------------- SIDEBAR --------------
    private void initSidebar() {
        JPanel sidebar = new JPanel(null);
        sidebar.setBackground(NAVY);
        sidebar.setBounds(0, 0, 190, MainFrame.SCREEN_HEIGHT);
        add(sidebar);

        sidebar.add(label("TymPay Company", Font.BOLD, 17, Color.WHITE, 14, 22, 170, 24));
        sidebar.add(label("Manager Portal", Font.PLAIN, 14, Color.WHITE, 21, 46, 150, 20));

        // current page (highlighted)
        RoundedPanel activeBox = new RoundedPanel(14, NAVY_LIGHT);
        activeBox.setBounds(4, 138, 167, 40);
        sidebar.add(activeBox);
        activeBox.add(navButton("Dashboard", new NavIcon(NavIcon.DASHBOARD), 8, 5));

        JButton btnEmployees = navButton("Employees", new NavIcon(NavIcon.EMPLOYEES), 12, 184);
        btnEmployees.addActionListener(e -> comingSoon("Employees"));
        sidebar.add(btnEmployees);

        JButton btnAttendance = navButton("Attendance", new NavIcon(NavIcon.ATTENDANCE), 12, 214);
        btnAttendance.addActionListener(e -> comingSoon("Attendance"));
        sidebar.add(btnAttendance);

        JButton btnReports = navButton("Reports", new NavIcon(NavIcon.REPORTS), 12, 244);
        btnReports.addActionListener(e -> comingSoon("Reports"));
        sidebar.add(btnReports);

        // user box at the bottom
        RoundedPanel userBox = new RoundedPanel(10, NAVY_LIGHT);
        userBox.setBounds(4, 534, 166, 42);
        sidebar.add(userBox);

        JLabel lblAvatar = new JLabel("M", SwingConstants.CENTER) {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = smooth(g);
                g2.setColor(RED);
                g2.fillOval(0, 0, getWidth(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        lblAvatar.setFont(new Font("SansSerif", Font.PLAIN, 15));
        lblAvatar.setForeground(Color.WHITE);
        lblAvatar.setBounds(7, 7, 28, 28);
        userBox.add(lblAvatar);

        userBox.add(label("Manager", Font.PLAIN, 14, Color.WHITE, 43, 5, 115, 18));

        JLabel lblLogout = label("Log out", Font.PLAIN, 11, Color.WHITE, 43, 22, 60, 14);
        lblLogout.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        lblLogout.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                // TODO: proper logout / end session
                mainFrame.showLogin();
            }
        });
        userBox.add(lblLogout);
    }

    private JButton navButton(String text, Icon icon, int x, int y) {
        JButton b = new JButton(text, icon);
        b.setFont(new Font("SansSerif", Font.PLAIN, 14));
        b.setForeground(Color.WHITE);
        b.setBorder(BorderFactory.createEmptyBorder());
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setContentAreaFilled(false);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setIconTextGap(8);
        b.setBounds(x, y, 154, 30);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    // ---------------- HEADER ----------------
    private void initHeader() {
        add(label("Dashboard", Font.BOLD, 34, Color.BLACK, 206, 18, 400, 44));

        String date = LocalDate.now().format(
                DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH));
        add(label(date, Font.PLAIN, 16, GRAY_TEXT, 208, 60, 400, 22));
    }

    // ---------------- STAT CARDS ----------------
    private void initStatCards(List<Attendance> today) {
        int total = today.size();
        int present = 0;
        int late = 0;
        int absent = 0;

        for (Attendance a : today) {
            String status = statusOf(a);
            if (a.getTimeIn() != null) {
                present++; // includes late arrivals
            }
            if (status.equals(SystemConstants.STATUS_LATE)) {
                late++;
            }
            if (status.equals(SystemConstants.STATUS_ABSENT)) {
                absent++;
            }
        }

        addStatCard("Total employees", total, "Active records", Color.BLACK, 202);
        addStatCard("Present today", present, "Including late arrivals", GREEN_TEXT, 394);
        addStatCard("Late today", late, "Based on assigned schedule", RED, 586);
        addStatCard("Absent today", absent, "No time-in recorded", RED, 778);
    }

    private void addStatCard(String title, int value, String note, Color valueColor, int x) {
        RoundedPanel card = new RoundedPanel(16, Color.WHITE);
        card.setBounds(x, 104, 180, 84);
        add(card);

        card.add(label(title, Font.PLAIN, 12, GRAY_TEXT, 8, 5, 165, 18));
        card.add(label(String.valueOf(value), Font.BOLD, 26, valueColor, 21, 24, 140, 32));
        card.add(label(note, Font.PLAIN, 11, GRAY_TEXT, 8, 60, 170, 18));
    }

    // ---------------- TODAY'S ATTENDANCE ----------------
    private void initAttendanceCard(List<Attendance> today) {
        RoundedPanel card = new RoundedPanel(16, Color.WHITE);
        card.setBounds(208, 206, 490, 274);
        add(card);

        card.add(label("Today's attendance", Font.BOLD, 15, Color.BLACK, 12, 6, 250, 22));

        JLabel lblSeeAll = label("See all", Font.BOLD, 11, RED, 412, 8, 50, 18);
        lblSeeAll.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        lblSeeAll.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                comingSoon("Attendance");
            }
        });
        card.add(lblSeeAll);

        addLine(card, 32, 490);

        card.add(label("Employee", Font.PLAIN, 11, Color.BLACK, 14, 38, 100, 24));
        card.add(label("Time In", Font.PLAIN, 11, Color.BLACK, 154, 38, 70, 24));
        card.add(label("Time Out", Font.PLAIN, 11, Color.BLACK, 233, 38, 70, 24));
        card.add(label("Status", Font.PLAIN, 11, Color.BLACK, 424, 38, 50, 24));

        addLine(card, 66, 490);

        if (today.isEmpty()) {
            JLabel lblEmpty = label("No employee records to show.", Font.PLAIN, 12,
                    GRAY_TEXT, 0, 150, 490, 20);
            lblEmpty.setHorizontalAlignment(SwingConstants.CENTER);
            card.add(lblEmpty);
            return;
        }

        int y = 67;
        int rows = Math.min(today.size(), MAX_ROWS);
        for (int i = 0; i < rows; i++) {
            addAttendanceRow(card, today.get(i), y);
            if (i < rows - 1) {
                addLine(card, y + 33, 490);
            }
            y += 34;
        }
    }

    private void addAttendanceRow(RoundedPanel card, Attendance a, int y) {
        card.add(label(a.getEmployeeName(), Font.PLAIN, 11, Color.BLACK, 14, y, 135, 33));
        card.add(label(formatTime(a.getTimeIn()), Font.PLAIN, 11, Color.BLACK, 154, y, 70, 33));
        card.add(label(formatTime(a.getTimeOut()), Font.PLAIN, 11, Color.BLACK, 233, y, 70, 33));

        StatusBadge badge = createBadge(statusOf(a));
        badge.setBounds(414, y + 6, 58, 22);
        card.add(badge);
    }

    // an employee with no attendance record is counted as absent
    private String statusOf(Attendance a) {
        if (a.getAttendanceStatus() == null) {
            return SystemConstants.STATUS_ABSENT;
        }
        return a.getAttendanceStatus();
    }

    private String formatTime(Time time) {
        if (time == null) {
            return "-";
        }
        return time.toLocalTime().format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH));
    }

    private StatusBadge createBadge(String status) {
        switch (status) {
            case SystemConstants.STATUS_PRESENT:
                return new StatusBadge(status, GREEN_BADGE, GREEN_BADGE_TEXT);
            case SystemConstants.STATUS_LATE:
                return new StatusBadge(status, YELLOW_BADGE, YELLOW_BADGE_TEXT);
            case SystemConstants.STATUS_ABSENT:
                return new StatusBadge(status, RED_BADGE, RED_BADGE_TEXT);
            case STATUS_OVERTIME: // TODO: from approved overtime requests
                return new StatusBadge(status, BLUE_BADGE, BLUE_BADGE_TEXT);
            default: // On Leave
                return new StatusBadge(status, GRAY_BADGE, GRAY_BADGE_TEXT);
        }
    }

    // ---------------- THIS WEEK'S ATTENDANCE ----------------
    private void initWeekCard() {
        RoundedPanel card = new RoundedPanel(16, Color.WHITE);
        card.setBounds(710, 206, 248, 156);
        add(card);

        card.add(label("This week's", Font.BOLD, 15, Color.BLACK, 16, 5, 140, 20));
        card.add(label("attendance", Font.BOLD, 15, Color.BLACK, 16, 24, 140, 20));
        card.add(label("Present per", Font.PLAIN, 12, GRAY_TEXT, 151, 8, 90, 16));
        card.add(label("day", Font.PLAIN, 12, GRAY_TEXT, 151, 24, 90, 16));
        addLine(card, 48, 245);

        BarChart chart = new BarChart(attendanceService.getWeeklyPresentCounts());
        chart.setBounds(0, 50, 248, 104);
        card.add(chart);
    }

    // ---------------- HELPERS ----------------
    private JLabel label(String text, int style, int size, Color color,
                         int x, int y, int width, int height) {
        JLabel l = new JLabel(text);
        l.setFont(new Font("SansSerif", style, size));
        l.setForeground(color);
        l.setBounds(x, y, width, height);
        return l;
    }

    private void addLine(JPanel panel, int y, int width) {
        JPanel line = new JPanel();
        line.setBackground(LINE);
        line.setBounds(0, y, width, 1);
        panel.add(line);
    }

    private void comingSoon(String page) { // temporary dialog for unfinished screens
        JOptionPane.showMessageDialog(this, page + " page is not done yet.");
    }

    private static Graphics2D smooth(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return g2;
    }

    // ---------------- STATUS BADGE ----------------
    private static class StatusBadge extends JLabel {
        private static final long serialVersionUID = 1L;
        private Color color;

        StatusBadge(String text, Color color, Color textColor) {
            super(text, SwingConstants.CENTER);
            this.color = color;
            setForeground(textColor);
            setFont(new Font("SansSerif", Font.PLAIN, 10));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            g2.setColor(color);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // ---------------- BAR CHART ----------------
    private static class BarChart extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final String[] DAYS = {"Mon", "Tues", "Wed", "Thurs", "Fri"};
        private static final int MAX_BAR_HEIGHT = 70;
        private int[] counts;

        BarChart(int[] counts) {
            this.counts = counts;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = smooth(g);

            int max = 1; // avoids dividing by zero
            for (int count : counts) {
                max = Math.max(max, count);
            }

            for (int i = 0; i < DAYS.length; i++) {
                int x = 7 + i * 49;
                int barHeight = counts[i] * MAX_BAR_HEIGHT / max;
                int top = 88 - barHeight;

                g2.setColor(NAVY_DARK);
                int arc = Math.min(12, barHeight);
                g2.fillRoundRect(x, top, 35, barHeight, arc, arc);

                g2.setColor(Color.BLACK);
                g2.setFont(new Font("SansSerif", Font.BOLD, 11));
                drawCentered(g2, String.valueOf(counts[i]), x + 17, top - 3);

                g2.setColor(GRAY_TEXT);
                g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
                drawCentered(g2, DAYS[i], x + 17, 99);
            }
            g2.dispose();
        }

        private void drawCentered(Graphics2D g2, String text, int centerX, int y) {
            g2.drawString(text, centerX - g2.getFontMetrics().stringWidth(text) / 2, y);
        }
    }

    // ---------------- SIDEBAR ICONS (drawn in code, no image files) ----------------
    private static class NavIcon implements Icon {
        static final int DASHBOARD = 0;
        static final int EMPLOYEES = 1;
        static final int ATTENDANCE = 2;
        static final int REPORTS = 3;

        private int type;

        NavIcon(int type) {
            this.type = type;
        }

        @Override
        public int getIconWidth() {
            return 20;
        }

        @Override
        public int getIconHeight() {
            return 20;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = smooth(g);
            g2.translate(x, y);
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            switch (type) {
                case DASHBOARD: // four tiles
                    g2.drawRoundRect(2, 2, 6, 9, 2, 2);
                    g2.drawRoundRect(12, 2, 6, 5, 2, 2);
                    g2.drawRoundRect(2, 15, 6, 3, 2, 2);
                    g2.drawRoundRect(12, 11, 6, 7, 2, 2);
                    break;
                case EMPLOYEES: // two people
                    g2.fillOval(11, 1, 7, 7);
                    g2.fillArc(9, 9, 11, 10, 0, 180);
                    g2.fillOval(3, 4, 8, 8);
                    g2.fillArc(0, 13, 14, 12, 0, 180);
                    break;
                case ATTENDANCE: // calendar with a check
                    g2.drawRoundRect(2, 3, 16, 15, 4, 4);
                    g2.fillRect(2, 5, 17, 4);
                    g2.drawLine(6, 1, 6, 4);
                    g2.drawLine(14, 1, 14, 4);
                    g2.drawLine(6, 13, 9, 15);
                    g2.drawLine(9, 15, 14, 11);
                    break;
                default: // bar chart
                    g2.drawRect(2, 11, 4, 7);
                    g2.drawRect(8, 7, 4, 11);
                    g2.drawRect(14, 2, 4, 16);
                    break;
            }
            g2.dispose();
        }
    }
}
