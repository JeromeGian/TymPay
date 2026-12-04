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
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;

import dao.EmployeeDAO;
import model.Attendance;
import model.Employee;
import model.SystemConstants;
import service.AttendanceService;

/**
 * Manager portal (first screen after login).
 *
 * The left sidebar stays on screen while the area on the right switches between
 * four views using an inner CardLayout:
 *   Dashboard  - stat cards, today's attendance (first rows) and weekly bar chart
 *   Employees  - table of active employees
 *   Attendance - full table of today's attendance with a status filter
 *   Reports    - weekly chart, summary numbers and today's status breakdown
 *
 * Data comes from AttendanceService. If the database returns no employees
 * (or FORCE_SAMPLE_DATA is true) the screen fills itself with the sample data
 * from the design, so it can be run and tested without MySQL.
 */
public class ManagerDashboardFrame extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Set to true to always show the sample data, even when the database has records. */
    private static final boolean FORCE_SAMPLE_DATA = false;

    // ---------------- COLORS ----------------
    private static final Color NAVY = new Color(34, 56, 79);
    private static final Color NAVY_LIGHT = new Color(68, 98, 127);
    private static final Color NAVY_DARK = new Color(8, 34, 57);
    private static final Color RED = new Color(200, 16, 30);
    private static final Color GREEN_TEXT = new Color(33, 110, 57);
    private static final Color BG = new Color(238, 243, 246);
    private static final Color GRAY_TEXT = new Color(125, 125, 125);
    private static final Color LINE = new Color(200, 200, 200);
    private static final Color LINE_LIGHT = new Color(228, 228, 228);
    private static final Color ROW_SELECTED = new Color(232, 238, 244);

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

    // ---------------- LAYOUT ----------------
    private static final int SIDEBAR_WIDTH = 190;
    private static final int VIEW_WIDTH = MainFrame.SCREEN_WIDTH - SIDEBAR_WIDTH;   // 810
    private static final int VIEW_HEIGHT = MainFrame.SCREEN_HEIGHT;                 // 600

    private static final String STATUS_OVERTIME = "Overtime";
    private static final int MAX_ROWS = 6; // rows that fit in the dashboard table

    // names of the views (also the labels of the sidebar buttons)
    private static final String VIEW_DASHBOARD = "Dashboard";
    private static final String VIEW_EMPLOYEES = "Employees";
    private static final String VIEW_ATTENDANCE = "Attendance";
    private static final String VIEW_REPORTS = "Reports";

    private static final String FILTER_ALL = "All";

    // ---------------- STATE ----------------
    private final MainFrame mainFrame;
    private final AttendanceService attendanceService = new AttendanceService();

    private final CardLayout viewLayout = new CardLayout();
    private final JPanel viewHost = new JPanel(viewLayout);
    private final Map<String, NavButton> navButtons = new LinkedHashMap<String, NavButton>();
    private String currentView = VIEW_DASHBOARD;

    private List<Attendance> todayRecords;  // one entry per active employee
    private int[] stats;                    // {total, present, late, absent}
    private int[] weeklyCounts;             // present per day, Monday to Friday
    private boolean usingSampleData;

    // the attendance view needs these again when the filter changes
    private DefaultTableModel attendanceModel;
    private JLabel lblAttendanceCount;

    public ManagerDashboardFrame(MainFrame mainFrame) {
        this.mainFrame = mainFrame;

        setBackground(BG);
        setLayout(null);

        loadData();
        initSidebar();
        initViews();
        showView(VIEW_DASHBOARD);
    }

    // =====================================================================
    // DATA
    // =====================================================================

    /** Loads today's records from the database, or the sample data if there are none. */
    private void loadData() {
        List<Attendance> records = FORCE_SAMPLE_DATA
                ? new ArrayList<Attendance>()
                : attendanceService.getTodayAll();

        if (records.isEmpty()) {
            usingSampleData = true;
            todayRecords = buildSampleRecords();
            stats = new int[] {48, 45, 4, 3};            // numbers shown in the design
            weeklyCounts = new int[] {45, 44, 46, 43, 41};
            return;
        }

        usingSampleData = false;
        todayRecords = records;
        weeklyCounts = attendanceService.getWeeklyPresentCounts();

        int present = 0;
        int late = 0;
        int absent = 0;
        for (Attendance a : records) {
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
        stats = new int[] {records.size(), present, late, absent};
    }

    /** Sample data: the first six rows are the ones shown in the design. */
    private List<Attendance> buildSampleRecords() {
        List<Attendance> list = new ArrayList<Attendance>();
        list.add(sample(1001, "Alissandra Festijo", "08:00:00", "18:00:00", STATUS_OVERTIME));
        list.add(sample(1002, "Krizel Torres", "07:50:00", null, SystemConstants.STATUS_PRESENT));
        list.add(sample(1003, "Adrienne Encarnacion", "07:55:00", "17:00:00", SystemConstants.STATUS_PRESENT));
        list.add(sample(1004, "Jerome Lambio", null, null, SystemConstants.STATUS_ABSENT));
        list.add(sample(1005, "Kent Alcantara", null, "17:00:00", SystemConstants.STATUS_PRESENT));
        list.add(sample(1006, "Beatrice Tadina", "08:10:00", "17:10:00", SystemConstants.STATUS_LATE));
        // extra rows so the Employees and Attendance views have something to scroll
        list.add(sample(1007, "Mark Villanueva", "07:58:00", "17:02:00", SystemConstants.STATUS_PRESENT));
        list.add(sample(1008, "Janelle Ramos", "08:05:00", "17:00:00", SystemConstants.STATUS_PRESENT));
        list.add(sample(1009, "Paolo Dizon", "08:20:00", "17:00:00", SystemConstants.STATUS_LATE));
        list.add(sample(1010, "Camille Reyes", null, null, SystemConstants.STATUS_ON_LEAVE));
        list.add(sample(1011, "Rico Santos", "07:45:00", "19:30:00", STATUS_OVERTIME));
        list.add(sample(1012, "Hannah Cruz", "08:00:00", "17:00:00", SystemConstants.STATUS_PRESENT));
        return list;
    }

    private static Attendance sample(int id, String name, String in, String out, String status) {
        Attendance a = new Attendance();
        a.setEmployeeId(id);
        a.setEmployeeName(name);
        a.setTimeIn(in == null ? null : Time.valueOf(in));
        a.setTimeOut(out == null ? null : Time.valueOf(out));
        a.setAttendanceStatus(status);
        return a;
    }

    // an employee with no attendance record is counted as absent
    private static String statusOf(Attendance a) {
        if (a.getAttendanceStatus() == null) {
            return SystemConstants.STATUS_ABSENT;
        }
        return a.getAttendanceStatus();
    }

    private static String formatTime(Time time) {
        if (time == null) {
            return "-";
        }
        return time.toLocalTime().format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH));
    }

    private static String todayText() {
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

        // navigation buttons (their positions are set in layoutNav)
        addNavButton(sidebar, VIEW_DASHBOARD, NavIcon.DASHBOARD);
        addNavButton(sidebar, VIEW_EMPLOYEES, NavIcon.EMPLOYEES);
        addNavButton(sidebar, VIEW_ATTENDANCE, NavIcon.ATTENDANCE);
        addNavButton(sidebar, VIEW_REPORTS, NavIcon.REPORTS);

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

    private void addNavButton(JPanel sidebar, final String viewName, int iconType) {
        NavButton button = new NavButton(viewName, new NavIcon(iconType));
        button.addActionListener(e -> showView(viewName));
        navButtons.put(viewName, button);
        sidebar.add(button);
    }

    /**
     * Places the nav buttons one under another. The current page gets the
     * bigger highlighted box, exactly like the design.
     */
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

    /** Switches the right-hand side to another view and highlights its button. */
    private void showView(String viewName) {
        currentView = viewName;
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

        viewHost.add(buildDashboardView(), VIEW_DASHBOARD);
        viewHost.add(buildEmployeesView(), VIEW_EMPLOYEES);
        viewHost.add(buildAttendanceView(), VIEW_ATTENDANCE);
        viewHost.add(buildReportsView(), VIEW_REPORTS);
    }

    /** An empty transparent page. All coordinates inside a view start at its own top-left corner. */
    private JPanel newView() {
        JPanel view = new JPanel(null);
        view.setOpaque(false);
        return view;
    }

    private void addHeader(JPanel view, String title, String subtitle) {
        view.add(label(title, Font.BOLD, 34, Color.BLACK, 16, 18, 400, 44));
        view.add(label(subtitle, Font.PLAIN, 16, GRAY_TEXT, 18, 60, 500, 22));
    }

    // ---------------- DASHBOARD VIEW ----------------
    private JPanel buildDashboardView() {
        JPanel view = newView();
        addHeader(view, "Dashboard", todayText());

        addStatCard(view, "Total employees", stats[0], "Active records", Color.BLACK, 12);
        addStatCard(view, "Present today", stats[1], "Including late arrivals", GREEN_TEXT, 204);
        addStatCard(view, "Late today", stats[2], "Based on assigned schedule", RED, 396);
        addStatCard(view, "Absent today", stats[3], "No time-in recorded", RED, 588);

        addAttendanceCard(view);
        addWeekCard(view);
        return view;
    }

    private void addStatCard(JPanel view, String title, int value, String note, Color valueColor, int x) {
        RoundedPanel card = new RoundedPanel(16, Color.WHITE);
        card.setBounds(x, 104, 180, 84);
        view.add(card);

        card.add(label(title, Font.PLAIN, 12, GRAY_TEXT, 8, 5, 165, 18));
        card.add(label(String.valueOf(value), Font.BOLD, 26, valueColor, 21, 24, 140, 32));
        card.add(label(note, Font.PLAIN, 11, GRAY_TEXT, 8, 60, 170, 18));
    }

    // today's attendance (first rows only, "See all" opens the Attendance view)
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
        int rows = Math.min(todayRecords.size(), MAX_ROWS);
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

    // this week's attendance (bar chart)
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

    // ---------------- EMPLOYEES VIEW ----------------
    private JPanel buildEmployeesView() {
        JPanel view = newView();
        addHeader(view, "Employees", "Active employee records");

        DefaultTableModel model = newTableModel("ID", "Name", "Employment", "Status");
        EmployeeDAO employeeDAO = new EmployeeDAO();

        for (Attendance a : todayRecords) {
            String employment = usingSampleData
                    ? (a.getEmployeeId() % 4 == 0 ? SystemConstants.EMPLOYMENT_CONTRACTUAL
                                                  : SystemConstants.EMPLOYMENT_REGULAR)
                    : "-";
            if (!usingSampleData) {
                // TODO: replace with EmployeeDAO.getAllEmployees() once it exists (one query instead of many)
                Employee e = employeeDAO.findById(a.getEmployeeId());
                if (e != null && e.getEmploymentStatus() != null) {
                    employment = e.getEmploymentStatus();
                }
            }
            model.addRow(new Object[] {a.getEmployeeId(), a.getEmployeeName(),
                    employment, SystemConstants.ACCOUNT_ACTIVE});
        }

        addTableCard(view, 16, 104, 770, 440, createTable(model, 3, 90, 330, 190, 160));

        view.add(label(todayRecords.size() + " employee" + (todayRecords.size() == 1 ? "" : "s") + " listed",
                Font.PLAIN, 12, GRAY_TEXT, 20, 552, 300, 18));
        return view;
    }

    // ---------------- ATTENDANCE VIEW ----------------
    private JPanel buildAttendanceView() {
        JPanel view = newView();
        addHeader(view, "Attendance", todayText());

        // status filter (top right)
        view.add(label("Status", Font.PLAIN, 12, GRAY_TEXT, 570, 66, 50, 22));
        final JComboBox<String> cmbFilter = new JComboBox<String>(new String[] {
                FILTER_ALL,
                SystemConstants.STATUS_PRESENT,
                SystemConstants.STATUS_LATE,
                SystemConstants.STATUS_ABSENT,
                STATUS_OVERTIME,
                SystemConstants.STATUS_ON_LEAVE});
        cmbFilter.setFont(new Font("SansSerif", Font.PLAIN, 12));
        cmbFilter.setBounds(620, 64, 150, 26);
        view.add(cmbFilter);

        attendanceModel = newTableModel("Employee", "Time In", "Time Out", "Status");
        addTableCard(view, 16, 104, 770, 440, createTable(attendanceModel, 3, 300, 150, 150, 170));

        lblAttendanceCount = label("", Font.PLAIN, 12, GRAY_TEXT, 20, 552, 400, 18);
        view.add(lblAttendanceCount);

        cmbFilter.addActionListener(e -> fillAttendanceTable((String) cmbFilter.getSelectedItem()));
        fillAttendanceTable(FILTER_ALL);
        return view;
    }

    /** Rebuilds the attendance table rows for the chosen status. */
    private void fillAttendanceTable(String filter) {
        attendanceModel.setRowCount(0);
        int shown = 0;
        for (Attendance a : todayRecords) {
            String status = statusOf(a);
            if (filter == null || filter.equals(FILTER_ALL) || filter.equals(status)) {
                attendanceModel.addRow(new Object[] {a.getEmployeeName(),
                        formatTime(a.getTimeIn()), formatTime(a.getTimeOut()), status});
                shown++;
            }
        }
        lblAttendanceCount.setText("Showing " + shown + " of " + todayRecords.size() + " records");
    }

    // ---------------- REPORTS VIEW ----------------
    private JPanel buildReportsView() {
        JPanel view = newView();
        addHeader(view, "Reports", "Attendance summary for this week");

        double rate = stats[0] == 0 ? 0 : stats[1] * 100.0 / stats[0];
        int weekTotal = 0;
        for (int count : weeklyCounts) {
            weekTotal += count;
        }
        double average = weeklyCounts.length == 0 ? 0 : (double) weekTotal / weeklyCounts.length;

        addReportCard(view, "Attendance rate today", String.format(Locale.ENGLISH, "%.1f%%", rate),
                "Present out of active employees", GREEN_TEXT, 16);
        addReportCard(view, "Average present per day", String.format(Locale.ENGLISH, "%.1f", average),
                "Monday to Friday", Color.BLACK, 276);
        addReportCard(view, "Late arrivals today", String.valueOf(stats[2]),
                "Based on assigned schedule", RED, 536);

        // weekly chart
        RoundedPanel chartCard = new RoundedPanel(16, Color.WHITE);
        chartCard.setBounds(16, 206, 520, 300);
        view.add(chartCard);
        chartCard.add(label("Present per day this week", Font.BOLD, 15, Color.BLACK, 16, 10, 300, 22));
        addLine(chartCard, 42, 520);
        BarChart chart = new BarChart(weeklyCounts);
        chart.setBounds(0, 48, 520, 244);
        chartCard.add(chart);

        // today's breakdown
        RoundedPanel breakdown = new RoundedPanel(16, Color.WHITE);
        breakdown.setBounds(548, 206, 238, 300);
        view.add(breakdown);
        breakdown.add(label("Today's breakdown", Font.BOLD, 15, Color.BLACK, 16, 10, 200, 22));
        addLine(breakdown, 42, 238);

        addBreakdownRow(breakdown, SystemConstants.STATUS_PRESENT, "On time", stats[1] - stats[2], 62);
        addBreakdownRow(breakdown, SystemConstants.STATUS_LATE, "Late", stats[2], 112);
        addBreakdownRow(breakdown, SystemConstants.STATUS_ABSENT, "Absent", stats[3], 162);
        addLine(breakdown, 212, 238);
        breakdown.add(label("Total employees", Font.PLAIN, 12, GRAY_TEXT, 16, 224, 120, 22));
        breakdown.add(rightLabel(String.valueOf(stats[0]), Font.BOLD, 14, Color.BLACK, 150, 224, 72, 22));
        return view;
    }

    private void addReportCard(JPanel view, String title, String value, String note, Color valueColor, int x) {
        RoundedPanel card = new RoundedPanel(16, Color.WHITE);
        card.setBounds(x, 104, 250, 84);
        view.add(card);

        card.add(label(title, Font.PLAIN, 12, GRAY_TEXT, 12, 5, 230, 18));
        card.add(label(value, Font.BOLD, 26, valueColor, 14, 24, 220, 32));
        card.add(label(note, Font.PLAIN, 11, GRAY_TEXT, 12, 60, 230, 18));
    }

    private void addBreakdownRow(RoundedPanel card, String badgeStatus, String text, int value, int y) {
        StatusBadge badge = createBadge(badgeStatus);
        badge.setText(text);
        badge.setBounds(16, y, 78, 24);
        card.add(badge);
        card.add(rightLabel(String.valueOf(value), Font.BOLD, 18, Color.BLACK, 120, y - 2, 102, 28));
    }

    // =====================================================================
    // TABLE HELPERS (Employees and Attendance views)
    // =====================================================================

    /** A table model whose cells cannot be edited. */
    private DefaultTableModel newTableModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    /** Creates a flat, white table. The status column is drawn as a colored badge. */
    private JTable createTable(DefaultTableModel model, int statusColumn, int... widths) {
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
        table.getColumnModel().getColumn(statusColumn).setCellRenderer(new StatusRenderer());

        for (int i = 0; i < widths.length && i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }

        // header: white with a line underneath, like the design
        table.getTableHeader().setDefaultRenderer(new HeaderRenderer());
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setPreferredSize(new Dimension(0, 34));
        return table;
    }

    /** Puts a table inside a white rounded card. */
    private void addTableCard(JPanel view, int x, int y, int width, int height, JTable table) {
        RoundedPanel card = new RoundedPanel(16, Color.WHITE);
        card.setBounds(x, y, width, height);
        view.add(card);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Color.WHITE);
        scroll.setBounds(8, 8, width - 16, height - 16);
        card.add(scroll);
    }

    /** Table header: white, bold, with a line underneath (the border is set on every call
     *  because DefaultTableCellRenderer resets it). */
    private static class HeaderRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, false, false, row, column);
            setBackground(Color.WHITE);
            setForeground(Color.BLACK);
            setFont(new Font("SansSerif", Font.BOLD, 12));
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, LINE),
                    BorderFactory.createEmptyBorder(0, 10, 0, 10)));
            return this;
        }
    }

    /** Normal table cell: left padding and a thin line under each row. */
    private static class CellRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, false, row, column);
            setBackground(isSelected ? ROW_SELECTED : Color.WHITE);
            setForeground(Color.BLACK);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, LINE_LIGHT),
                    BorderFactory.createEmptyBorder(0, 10, 0, 10)));
            return this;
        }
    }

    /** Draws the status text as a rounded colored badge. */
    private static class StatusRenderer implements TableCellRenderer {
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

    // =====================================================================
    // SMALL HELPERS
    // =====================================================================

    private static JLabel label(String text, int style, int size, Color color,
                                int x, int y, int width, int height) {
        JLabel l = new JLabel(text);
        l.setFont(new Font("SansSerif", style, size));
        l.setForeground(color);
        l.setBounds(x, y, width, height);
        return l;
    }

    private static JLabel rightLabel(String text, int style, int size, Color color,
                                     int x, int y, int width, int height) {
        JLabel l = label(text, style, size, color, x, y, width, height);
        l.setHorizontalAlignment(SwingConstants.RIGHT);
        return l;
    }

    private static void addLine(JPanel panel, int y, int width) {
        JPanel line = new JPanel();
        line.setBackground(LINE);
        line.setBounds(0, y, width, 1);
        panel.add(line);
    }

    private static Graphics2D smooth(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return g2;
    }

    private static StatusBadge createBadge(String status) {
        switch (status) {
            case SystemConstants.STATUS_PRESENT:
            case SystemConstants.ACCOUNT_ACTIVE:
                return new StatusBadge(status, GREEN_BADGE, GREEN_BADGE_TEXT);
            case SystemConstants.STATUS_LATE:
                return new StatusBadge(status, YELLOW_BADGE, YELLOW_BADGE_TEXT);
            case SystemConstants.STATUS_ABSENT:
                return new StatusBadge(status, RED_BADGE, RED_BADGE_TEXT);
            case STATUS_OVERTIME: // TODO: from approved overtime requests
                return new StatusBadge(status, BLUE_BADGE, BLUE_BADGE_TEXT);
            default: // On Leave, Inactive, anything else
                return new StatusBadge(status, GRAY_BADGE, GRAY_BADGE_TEXT);
        }
    }

    // =====================================================================
    // CUSTOM COMPONENTS
    // =====================================================================

    // ---------------- SIDEBAR BUTTON ----------------
    /** Sidebar button that paints a rounded highlight when it is the current page. */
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
            // the highlighted box is wider, so the content is pushed in to keep text aligned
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

    // ---------------- STATUS BADGE ----------------
    private static class StatusBadge extends JLabel {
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

    // ---------------- BAR CHART ----------------
    /** Present-per-day chart (Mon to Fri). Scales to whatever size it is given. */
    private static class BarChart extends JPanel {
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
            int baseline = h - 16;      // where the bars start
            int maxBarHeight = h - 34;  // tallest bar
            int barWidth = Math.min((int) (w * 0.141), 90);
            int pad = (int) (w * 0.028);
            int days = Math.min(DAYS.length, counts.length);
            int step = days > 1 ? (w - 2 * pad - barWidth) / (days - 1) : 0;

            int max = 1; // avoids dividing by zero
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

    // ---------------- SIDEBAR ICONS (drawn in code, no image files) ----------------
    private static class NavIcon implements Icon {
        static final int DASHBOARD = 0;
        static final int EMPLOYEES = 1;
        static final int ATTENDANCE = 2;
        static final int REPORTS = 3;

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
