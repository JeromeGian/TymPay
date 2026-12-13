package ui;

import java.awt.BasicStroke;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.Time;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;

import model.Attendance;
import model.SystemConstants;
import model.User;
import service.AttendanceService;

/**
 * Manager portal shell. Owns the left sidebar and switches the 810x600 content
 * area between Dashboard, Employees, Attendance, and Reports via CardLayout.
 */
public class ManagerDashboardPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    // ---------------- SHARED COLORS ----------------
    static final Color NAVY = new Color(34, 56, 79);
    static final Color NAVY_LIGHT = new Color(68, 98, 127);
    static final Color NAVY_DARK = new Color(8, 34, 57);
    static final Color RED = new Color(200, 16, 30);
    static final Color GREEN_TEXT = new Color(33, 110, 57);
    static final Color GREEN_BTN = new Color(39, 118, 63);
    static final Color BG = new Color(238, 243, 246);
    static final Color GRAY_TEXT = new Color(125, 125, 125);
    static final Color LINE = new Color(200, 200, 200);
    static final Color LINE_LIGHT = new Color(228, 228, 228);
    static final Color ROW_SELECTED = new Color(232, 238, 244);

    static final Color BLUE_BADGE = new Color(160, 196, 227);
    static final Color BLUE_BADGE_TEXT = new Color(52, 77, 102);
    static final Color GREEN_BADGE = new Color(152, 233, 172);
    static final Color GREEN_BADGE_TEXT = new Color(46, 100, 62);
    static final Color RED_BADGE = new Color(255, 137, 139);
    static final Color RED_BADGE_TEXT = new Color(112, 40, 44);
    static final Color YELLOW_BADGE = new Color(254, 233, 151);
    static final Color YELLOW_BADGE_TEXT = new Color(130, 108, 30);
    static final Color GRAY_BADGE = new Color(224, 224, 224);
    static final Color GRAY_BADGE_TEXT = new Color(80, 80, 80);

    // ---------------- LAYOUT & VIEW KEYS ----------------
    static final int SIDEBAR_WIDTH = 190;
    static final int VIEW_WIDTH = MainFrame.SCREEN_WIDTH - SIDEBAR_WIDTH;   // 810
    static final int VIEW_HEIGHT = MainFrame.SCREEN_HEIGHT;                 // 600

    static final String STATUS_OVERTIME = "Overtime";
    private static final int MAX_DASHBOARD_ROWS = 6;

    static final String VIEW_DASHBOARD = "Dashboard";
    static final String VIEW_EMPLOYEES = "Employees";
    static final String VIEW_ATTENDANCE = "Attendance";
    static final String VIEW_REPORTS = "Reports";
    static final String VIEW_PASSWORD_RESETS = "Password Resets";

    // ---------------- STATE ----------------
    private final MainFrame mainFrame;
    private final User currentUser;
    private final AttendanceService attendanceService = new AttendanceService();

    private final CardLayout viewLayout = new CardLayout();
    private final JPanel viewHost = new JPanel(viewLayout);
    private final Map<String, NavButton> navButtons = new LinkedHashMap<>();
    private String currentView = VIEW_DASHBOARD;

    private List<Attendance> todayRecords = new ArrayList<>();
    private int[] stats = new int[] {0, 0, 0, 0};            // {total, present, late, absent}
    private int[] weeklyCounts = new int[] {0, 0, 0, 0, 0};  // present per day, Mon to Fri

    // Sub-panels
    private JPanel dashboardOverviewView;
    private ManagerEmployeesPanel employeesPanel;
    private ManagerAttendancePanel attendancePanel;
    private ManagerReportsPanel reportsPanel;
    private ManagerPasswordResetPanel passwordResetPanel;

    public ManagerDashboardPanel(MainFrame mainFrame) {
        this(mainFrame, null);
    }

    public ManagerDashboardPanel(MainFrame mainFrame, User currentUser) {
        this.mainFrame = mainFrame;
        this.currentUser = currentUser;

        setPreferredSize(new Dimension(MainFrame.SCREEN_WIDTH, MainFrame.SCREEN_HEIGHT));
        setBackground(BG);
        setLayout(null);

        loadData();
        initSidebar();
        initViews();
        showView(VIEW_DASHBOARD);
    }

    public User getCurrentUser() {
        return currentUser;
    }

    // =====================================================================
    // DATA (LIVE DATABASE ONLY)
    // =====================================================================

    private void loadData() {
        List<Attendance> records = attendanceService.getTodayAll();
        todayRecords = (records != null) ? records : new ArrayList<>();

        int[] weekly = attendanceService.getWeeklyPresentCounts();
        weeklyCounts = (weekly != null && weekly.length == 5)
                ? weekly
                : new int[] {0, 0, 0, 0, 0};

        int present = 0;
        int late = 0;
        int absent = 0;
        for (Attendance a : todayRecords) {
            String status = statusOf(a);
            if (a.getTimeIn() != null
                    || SystemConstants.STATUS_PRESENT.equals(status)
                    || SystemConstants.STATUS_LATE.equals(status)) {
                present++;
            }
            if (SystemConstants.STATUS_LATE.equals(status)) {
                late++;
            }
            if (SystemConstants.STATUS_ABSENT.equals(status)) {
                absent++;
            }
        }
        stats = new int[] {todayRecords.size(), present, late, absent};
    }

    public void refreshAllData() {
        loadData();
        rebuildDashboardOverview();
        if (attendancePanel != null) {
            attendancePanel.setAttendanceData(todayRecords);
        }
        if (reportsPanel != null) {
            reportsPanel.setReportData(stats, weeklyCounts);
        }
    }

    static String statusOf(Attendance a) {
        if (a.getAttendanceStatus() == null) {
            return "Not Recorded";
        }
        return a.getAttendanceStatus();
    }

    static String formatTime(Time time) {
        if (time == null) {
            return "-";
        }
        return time.toLocalTime().format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH));
    }

    static String todayText() {
        return LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH));
    }

    // =====================================================================
    // SIDEBAR
    // =====================================================================

    private void initSidebar() {
        JPanel sidebar = new JPanel(null);
        sidebar.setBackground(NAVY);
        sidebar.setBounds(0, 0, SIDEBAR_WIDTH, MainFrame.SCREEN_HEIGHT);
        add(sidebar);

        sidebar.add(label("TymPay Company", Font.BOLD, 17, Color.WHITE, 14, 22, 170, 24));
        sidebar.add(label("Manager Portal", Font.PLAIN, 14, Color.WHITE, 21, 46, 150, 20));

        addNavButton(sidebar, VIEW_DASHBOARD, NavIcon.DASHBOARD);
        addNavButton(sidebar, VIEW_EMPLOYEES, NavIcon.EMPLOYEES);
        addNavButton(sidebar, VIEW_ATTENDANCE, NavIcon.ATTENDANCE);
        addNavButton(sidebar, VIEW_REPORTS, NavIcon.REPORTS);
        addNavButton(sidebar, VIEW_PASSWORD_RESETS, NavIcon.PASSWORD_RESETS);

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
                if (mainFrame != null) {
                    mainFrame.showLogin();
                }
            }
        });
        userBox.add(lblLogout);
    }

    private void addNavButton(JPanel sidebar, final String viewName, int iconType) {
        NavButton button = new NavButton(viewName, new NavIcon(iconType));
        button.addActionListener(e -> showView(viewName));
        navButtons.put(viewName, button);
        sidebar.add(button);
    }

    private void layoutNav() {
        int y = 138;
        for (Map.Entry<String, NavButton> entry : navButtons.entrySet()) {
            NavButton button = entry.getValue();
            boolean active = entry.getKey().equals(currentView);
            button.setActive(active);
            if (active) {
                button.setBounds(4, y, 167, 40);
                y += 46;
            } else {
                button.setBounds(12, y, 154, 30);
                y += 30;
            }
        }
    }

    public void showView(String viewName) {
        currentView = viewName;

        if (VIEW_DASHBOARD.equals(viewName)) {
            refreshAllData();
        } else if (VIEW_EMPLOYEES.equals(viewName) && employeesPanel != null) {
            employeesPanel.showListAndRefresh();
        } else if (VIEW_ATTENDANCE.equals(viewName) && attendancePanel != null) {
            loadData();
            attendancePanel.setAttendanceData(todayRecords);
        } else if (VIEW_REPORTS.equals(viewName) && reportsPanel != null) {
            loadData();
            reportsPanel.setReportData(stats, weeklyCounts);
        } else if (VIEW_PASSWORD_RESETS.equals(viewName) && passwordResetPanel != null) {
            passwordResetPanel.refreshRequests();
        }

        viewLayout.show(viewHost, viewName);
        layoutNav();
    }

    // =====================================================================
    // VIEWS
    // =====================================================================

    private void initViews() {
        viewHost.setOpaque(false);
        viewHost.setBounds(SIDEBAR_WIDTH, 0, VIEW_WIDTH, VIEW_HEIGHT);
        add(viewHost);

        dashboardOverviewView = new JPanel(null);
        dashboardOverviewView.setOpaque(false);
        rebuildDashboardOverview();

        employeesPanel = new ManagerEmployeesPanel(currentUser, this::refreshAllData);
        attendancePanel = new ManagerAttendancePanel(todayRecords, currentUser, this::refreshAllData);
        reportsPanel = new ManagerReportsPanel(stats, weeklyCounts);
        passwordResetPanel = new ManagerPasswordResetPanel(currentUser, this::refreshAllData);

        viewHost.add(dashboardOverviewView, VIEW_DASHBOARD);
        viewHost.add(employeesPanel, VIEW_EMPLOYEES);
        viewHost.add(attendancePanel, VIEW_ATTENDANCE);
        viewHost.add(reportsPanel, VIEW_REPORTS);
        viewHost.add(passwordResetPanel, VIEW_PASSWORD_RESETS);
    }

    private void rebuildDashboardOverview() {
        dashboardOverviewView.removeAll();
        addHeader(dashboardOverviewView, "Dashboard", todayText());

        addStatCard(dashboardOverviewView, "Total employees", stats[0], "Active records", Color.BLACK, 12);
        addStatCard(dashboardOverviewView, "Present today", stats[1], "Including late arrivals", GREEN_TEXT, 204);
        addStatCard(dashboardOverviewView, "Late today", stats[2], "Based on assigned schedule", RED, 396);
        addStatCard(dashboardOverviewView, "Absent today", stats[3], "No time-in recorded", RED, 588);

        addAttendanceCard(dashboardOverviewView);
        addWeekCard(dashboardOverviewView);

        dashboardOverviewView.revalidate();
        dashboardOverviewView.repaint();
    }

    private void addStatCard(JPanel view, String title, int value, String note, Color valueColor, int x) {
        RoundedPanel card = new RoundedPanel(16, Color.WHITE);
        card.setBounds(x, 104, 180, 84);
        view.add(card);

        card.add(label(title, Font.PLAIN, 12, GRAY_TEXT, 8, 5, 165, 18));
        card.add(label(String.valueOf(value), Font.BOLD, 26, valueColor, 21, 24, 140, 32));
        card.add(label(note, Font.PLAIN, 11, GRAY_TEXT, 8, 60, 170, 18));
    }

    private void addAttendanceCard(JPanel view) {
        RoundedPanel card = new RoundedPanel(16, Color.WHITE);
        card.setBounds(18, 206, 490, 274);
        view.add(card);

        card.add(label("Today's attendance", Font.BOLD, 15, Color.BLACK, 12, 6, 250, 22));

        JLabel lblSeeAll = label("See all", Font.BOLD, 11, RED, 412, 8, 50, 18);
        lblSeeAll.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        lblSeeAll.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                showView(VIEW_ATTENDANCE);
            }
        });
        card.add(lblSeeAll);

        addLine(card, 32, 490);

        card.add(label("Employee", Font.PLAIN, 11, Color.BLACK, 14, 38, 100, 24));
        card.add(label("Time In", Font.PLAIN, 11, Color.BLACK, 154, 38, 70, 24));
        card.add(label("Time Out", Font.PLAIN, 11, Color.BLACK, 233, 38, 70, 24));
        card.add(label("Status", Font.PLAIN, 11, Color.BLACK, 424, 38, 50, 24));

        addLine(card, 66, 490);

        if (todayRecords.isEmpty()) {
            JLabel lblEmpty = label("No employee records to show.", Font.PLAIN, 12,
                    GRAY_TEXT, 0, 150, 490, 20);
            lblEmpty.setHorizontalAlignment(SwingConstants.CENTER);
            card.add(lblEmpty);
            return;
        }

        int y = 67;
        int rows = Math.min(todayRecords.size(), MAX_DASHBOARD_ROWS);
        for (int i = 0; i < rows; i++) {
            addAttendanceRow(card, todayRecords.get(i), y);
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

    private void addWeekCard(JPanel view) {
        RoundedPanel card = new RoundedPanel(16, Color.WHITE);
        card.setBounds(520, 206, 248, 156);
        view.add(card);

        card.add(label("This week's", Font.BOLD, 15, Color.BLACK, 16, 5, 140, 20));
        card.add(label("attendance", Font.BOLD, 15, Color.BLACK, 16, 24, 140, 20));
        card.add(label("Present per", Font.PLAIN, 12, GRAY_TEXT, 151, 8, 90, 16));
        card.add(label("day", Font.PLAIN, 12, GRAY_TEXT, 151, 24, 90, 16));
        addLine(card, 48, 245);

        BarChart chart = new BarChart(weeklyCounts);
        chart.setBounds(0, 50, 248, 104);
        card.add(chart);
    }

    // =====================================================================
    // SHARED PACKAGE-PRIVATE HELPERS FOR MANAGER SUB-PANELS
    // =====================================================================

    static void addHeader(JPanel view, String title, String subtitle) {
        view.add(label(title, Font.BOLD, 34, Color.BLACK, 16, 18, 400, 44));
        view.add(label(subtitle, Font.PLAIN, 16, GRAY_TEXT, 18, 60, 500, 22));
    }

    static DefaultTableModel newTableModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    static JTable createPlainTable(DefaultTableModel model, int... widths) {
        JTable table = new JTable(model);
        table.setRowHeight(32);
        table.setFont(new Font("SansSerif", Font.PLAIN, 12));
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setBackground(Color.WHITE);
        table.setSelectionBackground(ROW_SELECTED);
        table.setSelectionForeground(Color.BLACK);
        table.setFocusable(false);

        table.setDefaultRenderer(Object.class, new CellRenderer());

        for (int i = 0; i < widths.length && i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }

        table.getTableHeader().setDefaultRenderer(new HeaderRenderer());
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setPreferredSize(new Dimension(0, 34));
        return table;
    }

    static JTable createTable(DefaultTableModel model, int statusColumn, int... widths) {
        JTable table = createPlainTable(model, widths);
        table.getColumnModel().getColumn(statusColumn).setCellRenderer(new StatusRenderer());
        return table;
    }

    static void addTableCard(JPanel view, int x, int y, int width, int height, JTable table) {
        RoundedPanel card = new RoundedPanel(16, Color.WHITE);
        card.setBounds(x, y, width, height);
        view.add(card);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Color.WHITE);
        scroll.setBounds(8, 8, width - 16, height - 16);
        card.add(scroll);
    }

    static JLabel label(String text, int style, int size, Color color,
                        int x, int y, int width, int height) {
        JLabel l = new JLabel(text);
        l.setFont(new Font("SansSerif", style, size));
        l.setForeground(color);
        l.setBounds(x, y, width, height);
        return l;
    }

    static JLabel rightLabel(String text, int style, int size, Color color,
                             int x, int y, int width, int height) {
        JLabel l = label(text, style, size, color, x, y, width, height);
        l.setHorizontalAlignment(SwingConstants.RIGHT);
        return l;
    }

    static void addLine(JPanel panel, int y, int width) {
        JPanel line = new JPanel();
        line.setBackground(LINE);
        line.setBounds(0, y, width, 1);
        panel.add(line);
    }

    static Graphics2D smooth(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return g2;
    }

    static StatusBadge createBadge(String status) {
        switch (status) {
            case SystemConstants.STATUS_PRESENT:
            case SystemConstants.ACCOUNT_ACTIVE:
                return new StatusBadge(status, GREEN_BADGE, GREEN_BADGE_TEXT);
            case SystemConstants.STATUS_LATE:
                return new StatusBadge(status, YELLOW_BADGE, YELLOW_BADGE_TEXT);
            case SystemConstants.STATUS_ABSENT:
                return new StatusBadge(status, RED_BADGE, RED_BADGE_TEXT);
            case STATUS_OVERTIME:
                return new StatusBadge(status, BLUE_BADGE, BLUE_BADGE_TEXT);
            default:
                return new StatusBadge(status, GRAY_BADGE, GRAY_BADGE_TEXT);
        }
    }

    // =====================================================================
    // SHARED CUSTOM COMPONENTS
    // =====================================================================

    static class HeaderRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, false, false, row, column);
            setBackground(Color.WHITE);
            setForeground(Color.BLACK);
            setFont(new Font("SansSerif", Font.BOLD, 12));
            setHorizontalAlignment(column >= 2 && table.getColumnCount() == 4 && "Date hired".equals(value)
                    ? SwingConstants.RIGHT : SwingConstants.LEFT);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, LINE),
                    BorderFactory.createEmptyBorder(0, 8, 0, 8)));
            return this;
        }
    }

    static class CellRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, false, row, column);
            setBackground(isSelected ? ROW_SELECTED : Color.WHITE);
            setForeground(Color.BLACK);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, LINE_LIGHT),
                    BorderFactory.createEmptyBorder(0, 8, 0, 8)));
            return this;
        }
    }

    static class StatusRenderer implements TableCellRenderer {
        private final JPanel holder = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            holder.removeAll();
            holder.setBackground(isSelected ? ROW_SELECTED : Color.WHITE);
            holder.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, LINE_LIGHT));

            StatusBadge badge = createBadge(String.valueOf(value));
            badge.setPreferredSize(new Dimension(72, 22));
            holder.add(badge);
            return holder;
        }
    }

    static class RoundedButton extends JButton {
        private static final long serialVersionUID = 1L;
        private final Color fillColor;
        private final int arc;
        private Color borderColor;

        RoundedButton(String text, Color fillColor, Color textColor, int arc) {
            super(text);
            this.fillColor = fillColor;
            this.arc = arc;
            setForeground(textColor);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        void setBorderColor(Color borderColor) {
            this.borderColor = borderColor;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            g2.setColor(isEnabled() ? fillColor : new Color(245, 245, 245));
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
            if (borderColor != null) {
                g2.setColor(borderColor);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    static class StatusBadge extends JLabel {
        private static final long serialVersionUID = 1L;
        private final Color color;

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

    static class BarChart extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final String[] DAYS = {"Mon", "Tues", "Wed", "Thurs", "Fri"};
        private final int[] counts;

        BarChart(int[] counts) {
            this.counts = counts;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = smooth(g);

            int w = getWidth();
            int h = getHeight();
            int baseline = h - 16;
            int maxBarHeight = h - 34;
            int barWidth = Math.min((int) (w * 0.141), 90);
            int pad = (int) (w * 0.028);
            int days = Math.min(DAYS.length, counts.length);
            int step = days > 1 ? (w - 2 * pad - barWidth) / (days - 1) : 0;

            int max = 1;
            for (int count : counts) {
                max = Math.max(max, count);
            }

            for (int i = 0; i < days; i++) {
                int x = pad + i * step;
                int barHeight = counts[i] * maxBarHeight / max;
                int top = baseline - barHeight;

                g2.setColor(NAVY_DARK);
                int arc = Math.min(12, barHeight);
                g2.fillRoundRect(x, top, barWidth, barHeight, arc, arc);

                g2.setColor(Color.BLACK);
                g2.setFont(new Font("SansSerif", Font.BOLD, 11));
                drawCentered(g2, String.valueOf(counts[i]), x + barWidth / 2, top - 3);

                g2.setColor(GRAY_TEXT);
                g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
                drawCentered(g2, DAYS[i], x + barWidth / 2, h - 5);
            }
            g2.dispose();
        }

        private void drawCentered(Graphics2D g2, String text, int centerX, int y) {
            g2.drawString(text, centerX - g2.getFontMetrics().stringWidth(text) / 2, y);
        }
    }

    private static class NavButton extends JButton {
        private static final long serialVersionUID = 1L;
        private boolean active;

        NavButton(String text, Icon icon) {
            super(text, icon);
            setFont(new Font("SansSerif", Font.PLAIN, 14));
            setForeground(Color.WHITE);
            setBorder(BorderFactory.createEmptyBorder());
            setBorderPainted(false);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setHorizontalAlignment(SwingConstants.LEFT);
            setIconTextGap(8);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        void setActive(boolean active) {
            this.active = active;
            setBorder(active ? BorderFactory.createEmptyBorder(0, 8, 0, 0)
                             : BorderFactory.createEmptyBorder());
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (active) {
                Graphics2D g2 = smooth(g);
                g2.setColor(NAVY_LIGHT);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    private static class NavIcon implements Icon {
        static final int DASHBOARD = 0;
        static final int EMPLOYEES = 1;
        static final int ATTENDANCE = 2;
        static final int REPORTS = 3;
        static final int PASSWORD_RESETS = 4;

        private final int type;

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
                case DASHBOARD:
                    g2.drawRoundRect(2, 2, 6, 9, 2, 2);
                    g2.drawRoundRect(12, 2, 6, 5, 2, 2);
                    g2.drawRoundRect(2, 15, 6, 3, 2, 2);
                    g2.drawRoundRect(12, 11, 6, 7, 2, 2);
                    break;
                case EMPLOYEES:
                    g2.fillOval(11, 1, 7, 7);
                    g2.fillArc(9, 9, 11, 10, 0, 180);
                    g2.fillOval(3, 4, 8, 8);
                    g2.fillArc(0, 13, 14, 12, 0, 180);
                    break;
                case ATTENDANCE:
                    g2.drawRoundRect(2, 3, 16, 15, 4, 4);
                    g2.fillRect(2, 5, 17, 4);
                    g2.drawLine(6, 1, 6, 4);
                    g2.drawLine(14, 1, 14, 4);
                    g2.drawLine(6, 13, 9, 15);
                    g2.drawLine(9, 15, 14, 11);
                    break;
                case PASSWORD_RESETS:
                    g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.drawOval(2, 11, 7, 7);            
                    g2.drawLine(8, 12, 16, 4);          
                    g2.drawLine(13, 7, 16, 10);           
                    g2.drawLine(15, 5, 18, 8);            
                    break;
                default:
                    g2.drawRect(2, 11, 4, 7);
                    g2.drawRect(8, 7, 4, 11);
                    g2.drawRect(14, 2, 4, 16);
                    break;
            }
            g2.dispose();
        }
    }
}