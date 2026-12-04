import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;
import javax.swing.RowFilter;

/**
 * TymPay Company - Manager Portal.
 *
 * A single-file Swing application with four views (Dashboard, Employees,
 * Attendance, Reports) that are switched from the sidebar using CardLayout.
 * All data is sample data generated in code (see SampleData at the bottom).
 *
 * Compile:  javac TymPayManagerPortal.java
 * Run:      java TymPayManagerPortal
 */
public class TymPayManagerPortal extends JFrame {

    private static final long serialVersionUID = 1L;

    // ------------------------------------------------------------------
    // Colors and fonts (taken from the design image)
    // ------------------------------------------------------------------
    static final Color NAVY = new Color(34, 56, 79);          // sidebar
    static final Color NAVY_LIGHT = new Color(68, 98, 127);   // active nav item, user box
    static final Color NAVY_DARK = new Color(8, 34, 57);      // chart bars
    static final Color RED = new Color(200, 16, 30);
    static final Color GREEN_TEXT = new Color(33, 110, 57);
    static final Color BG = new Color(238, 243, 246);         // page background
    static final Color GRAY_TEXT = new Color(125, 125, 125);
    static final Color LINE = new Color(205, 205, 205);

    static final String FONT = "SansSerif";

    // view names (also the labels of the sidebar buttons)
    static final String DASHBOARD = "Dashboard";
    static final String EMPLOYEES = "Employees";
    static final String ATTENDANCE = "Attendance";
    static final String REPORTS = "Reports";

    static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    // ------------------------------------------------------------------
    // State
    // ------------------------------------------------------------------
    private final List<Employee> employees = SampleData.employees();
    private final int[] weeklyPresent = SampleData.WEEKLY_PRESENT;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel content = new JPanel(cardLayout);
    private final List<NavItem> navItems = new ArrayList<NavItem>();

    // ------------------------------------------------------------------
    // Window
    // ------------------------------------------------------------------
    public TymPayManagerPortal() {
        super("TymPay - Manager Portal");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1080, 620));
        setSize(1100, 680);
        setLocationRelativeTo(null);

        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(buildSidebar(), BorderLayout.WEST);

        content.setBackground(BG);
        content.add(buildDashboardView(), DASHBOARD);
        content.add(buildEmployeesView(), EMPLOYEES);
        content.add(buildAttendanceView(), ATTENDANCE);
        content.add(buildReportsView(), REPORTS);
        getContentPane().add(content, BorderLayout.CENTER);

        showView(DASHBOARD);
    }

    /** Switches the visible view and highlights the matching sidebar button. */
    void showView(String name) {
        cardLayout.show(content, name);
        for (NavItem item : navItems) {
            item.setActive(item.text.equals(name));
        }
    }

    // ==================================================================
    // SIDEBAR
    // ==================================================================
    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(NAVY);
        sidebar.setPreferredSize(new Dimension(210, 0));

        // ---- brand (top) ----
        JPanel brand = new JPanel();
        brand.setOpaque(false);
        brand.setLayout(new BoxLayout(brand, BoxLayout.Y_AXIS));
        brand.setBorder(BorderFactory.createEmptyBorder(24, 20, 0, 10));
        brand.add(label("TymPay Company", Font.BOLD, 17, Color.WHITE));
        brand.add(javax.swing.Box.createVerticalStrut(4));
        JLabel portal = label("Manager Portal", Font.PLAIN, 14, Color.WHITE);
        portal.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 0));
        brand.add(portal);
        sidebar.add(brand, BorderLayout.NORTH);

        // ---- navigation (middle) ----
        JPanel nav = new JPanel();
        nav.setOpaque(false);
        nav.setLayout(new BoxLayout(nav, BoxLayout.Y_AXIS));
        nav.setBorder(BorderFactory.createEmptyBorder(60, 8, 0, 8));
        String[] names = {DASHBOARD, EMPLOYEES, ATTENDANCE, REPORTS};
        for (int i = 0; i < names.length; i++) {
            final NavItem item = new NavItem(names[i], i);
            item.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    showView(item.text);
                }
            });
            navItems.add(item);
            nav.add(item);
            nav.add(javax.swing.Box.createVerticalStrut(i == 0 ? 10 : 2));
        }
        sidebar.add(nav, BorderLayout.CENTER);

        // ---- user box (bottom) ----
        Card userBox = new Card(12, NAVY_LIGHT);
        userBox.setLayout(null);
        userBox.setPreferredSize(new Dimension(0, 52));

        JLabel avatar = new JLabel("M", SwingConstants.CENTER) {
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
        avatar.setFont(new Font(FONT, Font.PLAIN, 15));
        avatar.setForeground(Color.WHITE);
        avatar.setBounds(10, 11, 30, 30);
        userBox.add(avatar);

        JLabel role = label("Manager", Font.PLAIN, 14, Color.WHITE);
        role.setBounds(50, 8, 120, 18);
        userBox.add(role);

        JLabel logout = label("Log out", Font.PLAIN, 11, Color.WHITE);
        logout.setBounds(50, 27, 80, 14);
        logout.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        logout.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int choice = JOptionPane.showConfirmDialog(TymPayManagerPortal.this,
                        "Do you want to log out?", "Log out", JOptionPane.YES_NO_OPTION);
                if (choice == JOptionPane.YES_OPTION) {
                    dispose();
                    System.exit(0);
                }
            }
        });
        userBox.add(logout);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        bottom.setBorder(BorderFactory.createEmptyBorder(0, 8, 14, 8));
        bottom.add(userBox, BorderLayout.CENTER);
        sidebar.add(bottom, BorderLayout.SOUTH);

        return sidebar;
    }

    /** One clickable sidebar entry: drawn icon + text, rounded highlight when active. */
    private static class NavItem extends JComponent {
        private static final long serialVersionUID = 1L;
        final String text;
        private final int iconType;
        private boolean active;

        NavItem(String text, int iconType) {
            this.text = text;
            this.iconType = iconType;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(190, 40));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        void setActive(boolean active) {
            this.active = active;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            if (active) {
                g2.setColor(NAVY_LIGHT);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
            }
            g2.translate(12, (getHeight() - 20) / 2);
            drawIcon(g2, iconType);
            g2.translate(-12, -(getHeight() - 20) / 2);

            g2.setColor(Color.WHITE);
            g2.setFont(new Font(FONT, Font.PLAIN, 15));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(text, 44, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }

        /** Simple white line icons so no image files are needed. */
        private static void drawIcon(Graphics2D g2, int type) {
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (type) {
                case 0: // dashboard tiles
                    g2.drawRoundRect(2, 2, 6, 9, 2, 2);
                    g2.drawRoundRect(12, 2, 6, 5, 2, 2);
                    g2.drawRoundRect(2, 15, 6, 3, 2, 2);
                    g2.drawRoundRect(12, 11, 6, 7, 2, 2);
                    break;
                case 1: // two people
                    g2.fillOval(11, 1, 7, 7);
                    g2.fillArc(9, 9, 11, 10, 0, 180);
                    g2.fillOval(3, 4, 8, 8);
                    g2.fillArc(0, 13, 14, 12, 0, 180);
                    break;
                case 2: // calendar with check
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
        }
    }

    // ==================================================================
    // VIEW SHELL (title + subtitle on top, body below)
    // ==================================================================
    private JPanel viewShell(String title, String subtitle, JComponent body) {
        JPanel view = new JPanel(new BorderLayout(0, 18));
        view.setBackground(BG);
        view.setBorder(BorderFactory.createEmptyBorder(16, 22, 22, 22));

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.add(label(title, Font.BOLD, 34, Color.BLACK));
        header.add(label(subtitle, Font.PLAIN, 16, GRAY_TEXT));

        view.add(header, BorderLayout.NORTH);
        view.add(body, BorderLayout.CENTER);
        return view;
    }

    private static String todayText() {
        return LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH));
    }

    // ==================================================================
    // 1. DASHBOARD
    // ==================================================================
    private JPanel buildDashboardView() {
        Stats s = new Stats(employees);

        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();

        // ---- row 0: four stat cards ----
        JPanel cards4 = new JPanel(new GridLayout(1, 4, 16, 0));
        cards4.setOpaque(false);
        cards4.add(statCard("Total employees", String.valueOf(s.total), "Active records", Color.BLACK));
        cards4.add(statCard("Present today", String.valueOf(s.present), "Including late arrivals", GREEN_TEXT));
        cards4.add(statCard("Late today", String.valueOf(s.late), "Based on assigned schedule", RED));
        cards4.add(statCard("Absent today", String.valueOf(s.absent), "No time-in recorded", RED));
        c.gridx = 0; c.gridy = 0; c.gridwidth = 2;
        c.weightx = 1; c.weighty = 0; c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(0, 0, 18, 0);
        body.add(cards4, c);

        // ---- row 1 left: today's attendance (first 6 employees) ----
        Card tableCard = new Card(16, Color.WHITE);
        tableCard.setLayout(new BorderLayout());
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(10, 14, 8, 16));
        top.add(label("Today's attendance", Font.BOLD, 16, Color.BLACK), BorderLayout.WEST);
        JLabel seeAll = label("See all", Font.BOLD, 12, RED);
        seeAll.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        seeAll.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                showView(ATTENDANCE);
            }
        });
        top.add(seeAll, BorderLayout.EAST);
        tableCard.add(top, BorderLayout.NORTH);

        DefaultTableModel model = readOnlyModel("Employee", "Time In", "Time Out", "Status");
        for (int i = 0; i < 6 && i < employees.size(); i++) {
            Employee e = employees.get(i);
            model.addRow(new Object[] {e.name, fmt(e.timeIn), fmt(e.timeOut), e.status});
        }
        JTable table = styledTable(model, 3);
        table.getColumnModel().getColumn(0).setPreferredWidth(200);
        tableCard.add(tableScroll(table), BorderLayout.CENTER);

        c.gridx = 0; c.gridy = 1; c.gridwidth = 1;
        c.weightx = 0.68; c.weighty = 1; c.fill = GridBagConstraints.BOTH;
        c.insets = new Insets(0, 0, 0, 16);
        body.add(tableCard, c);

        // ---- row 1 right: this week's attendance chart ----
        c.gridx = 1; c.weightx = 0.32; c.weighty = 1;
        c.fill = GridBagConstraints.HORIZONTAL; c.anchor = GridBagConstraints.NORTH;
        c.insets = new Insets(0, 0, 0, 0);
        body.add(weekCard(), c);

        return viewShell(DASHBOARD, todayText(), body);
    }

    private JPanel statCard(String title, String value, String note, Color valueColor) {
        Card card = new Card(16, Color.WHITE);
        card.setLayout(new BorderLayout());
        card.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 10));
        card.setPreferredSize(new Dimension(180, 96));

        card.add(label(title, Font.PLAIN, 13, GRAY_TEXT), BorderLayout.NORTH);
        JLabel v = label(value, Font.BOLD, 32, valueColor);
        v.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 0));
        card.add(v, BorderLayout.CENTER);
        card.add(label(note, Font.PLAIN, 11, GRAY_TEXT), BorderLayout.SOUTH);
        return card;
    }

    private JPanel weekCard() {
        Card card = new Card(16, Color.WHITE);
        card.setLayout(new BorderLayout());

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(10, 14, 8, 14));
        JPanel title = new JPanel(new GridLayout(2, 1));
        title.setOpaque(false);
        title.add(label("This week's", Font.BOLD, 16, Color.BLACK));
        title.add(label("attendance", Font.BOLD, 16, Color.BLACK));
        top.add(title, BorderLayout.WEST);
        JPanel sub = new JPanel(new GridLayout(2, 1));
        sub.setOpaque(false);
        sub.add(label("Present per", Font.PLAIN, 12, GRAY_TEXT));
        sub.add(label("day", Font.PLAIN, 12, GRAY_TEXT));
        top.add(sub, BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);

        BarChart chart = new BarChart(new String[] {"Mon", "Tues", "Wed", "Thurs", "Fri"}, weeklyPresent);
        chart.setBorder(BorderFactory.createEmptyBorder(0, 10, 10, 10));
        card.add(chart, BorderLayout.CENTER);
        return card;
    }

    // ==================================================================
    // 2. EMPLOYEES  (searchable list)
    // ==================================================================
    private JPanel buildEmployeesView() {
        Card card = new Card(16, Color.WHITE);
        card.setLayout(new BorderLayout());

        DefaultTableModel model = readOnlyModel("ID", "Name", "Position", "Department", "Status");
        for (Employee e : employees) {
            model.addRow(new Object[] {String.format("EMP-%03d", e.id), e.name, e.position, e.department, "Active"});
        }
        JTable table = styledTable(model, 4);
        table.getColumnModel().getColumn(0).setPreferredWidth(80);
        table.getColumnModel().getColumn(1).setPreferredWidth(200);
        final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<DefaultTableModel>(model);
        table.setRowSorter(sorter);

        // search bar
        final JTextField search = new JTextField();
        search.setFont(new Font(FONT, Font.PLAIN, 14));
        search.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LINE, 1, true),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));
        search.setPreferredSize(new Dimension(280, 34));
        final JLabel count = label("Showing " + employees.size() + " of " + employees.size() + " employees",
                Font.PLAIN, 12, GRAY_TEXT);
        count.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 14));

        search.getDocument().addDocumentListener(new DocumentListener() {
            private void apply() {
                String text = search.getText().trim();
                sorter.setRowFilter(text.isEmpty() ? null : RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(text), 1, 2, 3));
                count.setText("Showing " + table_rows(sorter) + " of " + employees.size() + " employees");
            }
            public void insertUpdate(DocumentEvent e) { apply(); }
            public void removeUpdate(DocumentEvent e) { apply(); }
            public void changedUpdate(DocumentEvent e) { apply(); }
        });

        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 16));
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        left.add(label("Search", Font.BOLD, 13, Color.BLACK));
        left.add(search);
        bar.add(left, BorderLayout.WEST);
        bar.add(count, BorderLayout.EAST);

        card.add(bar, BorderLayout.NORTH);
        card.add(tableScroll(table), BorderLayout.CENTER);
        return viewShell(EMPLOYEES, new Stats(employees).total + " active records", card);
    }

    private static int table_rows(TableRowSorter<DefaultTableModel> sorter) {
        return sorter.getViewRowCount();
    }

    // ==================================================================
    // 3. ATTENDANCE  (full list with a status filter)
    // ==================================================================
    private JPanel buildAttendanceView() {
        Card card = new Card(16, Color.WHITE);
        card.setLayout(new BorderLayout());

        DefaultTableModel model = readOnlyModel("Employee", "Department", "Time In", "Time Out", "Hours", "Status");
        for (Employee e : employees) {
            model.addRow(new Object[] {e.name, e.department, fmt(e.timeIn), fmt(e.timeOut), hours(e), e.status});
        }
        JTable table = styledTable(model, 5);
        table.getColumnModel().getColumn(0).setPreferredWidth(200);
        final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<DefaultTableModel>(model);
        table.setRowSorter(sorter);

        final JComboBox<String> filter = new JComboBox<String>(
                new String[] {"All", "Present", "Overtime", "Late", "Absent"});
        filter.setFont(new Font(FONT, Font.PLAIN, 13));
        filter.addActionListener(e -> {
            String pick = (String) filter.getSelectedItem();
            sorter.setRowFilter("All".equals(pick) ? null : RowFilter.regexFilter("^" + pick + "$", 5));
        });

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 16));
        bar.add(label("Status", Font.BOLD, 13, Color.BLACK));
        bar.add(filter);

        card.add(bar, BorderLayout.NORTH);
        card.add(tableScroll(table), BorderLayout.CENTER);
        return viewShell(ATTENDANCE, todayText(), card);
    }

    // ==================================================================
    // 4. REPORTS  (rates + distribution + weekly chart)
    // ==================================================================
    private JPanel buildReportsView() {
        Stats s = new Stats(employees);

        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();

        JPanel cards4 = new JPanel(new GridLayout(1, 4, 16, 0));
        cards4.setOpaque(false);
        cards4.add(statCard("Attendance rate", pct(s.present, s.total), "Present incl. late", GREEN_TEXT));
        cards4.add(statCard("Late rate", pct(s.late, s.total), "Of all employees", RED));
        cards4.add(statCard("Absence rate", pct(s.absent, s.total), "No time-in recorded", RED));
        cards4.add(statCard("Average hours", String.format("%.2f", s.avgHours), "Per working day", Color.BLACK));
        c.gridx = 0; c.gridy = 0; c.gridwidth = 2;
        c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(0, 0, 18, 0);
        body.add(cards4, c);

        // left: status distribution
        Card dist = new Card(16, Color.WHITE);
        dist.setLayout(new BorderLayout());
        JLabel t = label("Status distribution (today)", Font.BOLD, 16, Color.BLACK);
        t.setBorder(BorderFactory.createEmptyBorder(10, 14, 6, 14));
        dist.add(t, BorderLayout.NORTH);
        dist.add(new DistributionPanel(s.counts, s.total), BorderLayout.CENTER);

        c.gridx = 0; c.gridy = 1; c.gridwidth = 1;
        c.weightx = 0.6; c.weighty = 1; c.fill = GridBagConstraints.BOTH;
        c.insets = new Insets(0, 0, 0, 16);
        body.add(dist, c);

        // right: weekly chart (same component as the dashboard)
        c.gridx = 1; c.weightx = 0.4; c.insets = new Insets(0, 0, 0, 0);
        body.add(weekCard(), c);

        return viewShell(REPORTS, "Summary for " + todayText(), body);
    }

    private static String pct(int part, int total) {
        return String.format("%.2f%%", total == 0 ? 0.0 : part * 100.0 / total);
    }

    // ==================================================================
    // TABLE HELPERS
    // ==================================================================
    private static DefaultTableModel readOnlyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    /** Applies the flat white look of the design; statusColumn gets the colored badges. */
    private static JTable styledTable(DefaultTableModel model, int statusColumn) {
        JTable table = new JTable(model);
        table.setRowHeight(42);
        table.setShowGrid(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(LINE);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setRowSelectionAllowed(false);
        table.setFocusable(false);
        table.setFillsViewportHeight(true);
        table.setBackground(Color.WHITE);
        table.setFont(new Font(FONT, Font.PLAIN, 13));

        DefaultTableCellRenderer text = new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                                                           boolean foc, int r, int c) {
                super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 0)); // left padding
                return this;
            }
        };
        for (int i = 0; i < model.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setCellRenderer(i == statusColumn ? new BadgeRenderer() : text);
            if (i == statusColumn) { // wide enough for the badge
                table.getColumnModel().getColumn(i).setMinWidth(110);
                table.getColumnModel().getColumn(i).setPreferredWidth(120);
            }
        }

        JTableHeader header = table.getTableHeader();
        header.setReorderingAllowed(false);
        header.setPreferredSize(new Dimension(0, 36));
        final TableCellRenderer headerText = new TableCellRenderer() {
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                JLabel l = new JLabel(String.valueOf(v));
                l.setFont(new Font(FONT, Font.PLAIN, 12));
                l.setOpaque(true);
                l.setBackground(Color.WHITE);
                l.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(1, 0, 1, 0, LINE),
                        BorderFactory.createEmptyBorder(0, 14, 0, 0)));
                if (c == statusColumnOf(t)) {
                    l.setHorizontalAlignment(SwingConstants.CENTER);
                }
                return l;
            }
        };
        header.setDefaultRenderer(headerText);
        table.putClientProperty("statusColumn", statusColumn);
        return table;
    }

    private static int statusColumnOf(JTable t) {
        Object v = t.getClientProperty("statusColumn");
        return v == null ? -1 : (Integer) v;
    }

    private static JScrollPane tableScroll(JTable table) {
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
        sp.setOpaque(false);
        sp.getViewport().setBackground(Color.WHITE);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        return sp;
    }

    /** Draws the colored rounded status label inside a table cell. */
    private static class BadgeRenderer extends JPanel implements TableCellRenderer {
        private static final long serialVersionUID = 1L;
        private String status = "";

        BadgeRenderer() {
            setBackground(Color.WHITE);
        }

        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
            status = String.valueOf(v);
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = smooth(g);
            int w = 78, h = 26;
            int x = (getWidth() - w) / 2, y = (getHeight() - h) / 2;
            g2.setColor(badgeBackground(status));
            g2.fillRoundRect(x, y, w, h, h, h);
            g2.setColor(badgeText(status));
            g2.setFont(new Font(FONT, Font.PLAIN, 12));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(status, x + (w - fm.stringWidth(status)) / 2, y + (h - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    static Color badgeBackground(String status) {
        switch (status) {
            case "Overtime": return new Color(160, 196, 227);
            case "Present":
            case "Active":   return new Color(152, 233, 172);
            case "Absent":   return new Color(255, 137, 139);
            case "Late":     return new Color(254, 233, 151);
            default:         return new Color(224, 224, 224);
        }
    }

    static Color badgeText(String status) {
        switch (status) {
            case "Overtime": return new Color(40, 70, 100);
            case "Present":
            case "Active":   return new Color(30, 90, 50);
            case "Absent":   return new Color(112, 30, 34);
            case "Late":     return new Color(120, 98, 20);
            default:         return new Color(80, 80, 80);
        }
    }

    // ==================================================================
    // CHART COMPONENTS
    // ==================================================================

    /** Vertical bar chart that stretches with its panel. Bars start at zero. */
    private static class BarChart extends JPanel {
        private static final long serialVersionUID = 1L;
        private final String[] labels;
        private final int[] values;

        BarChart(String[] labels, int[] values) {
            this.labels = labels;
            this.values = values;
            setOpaque(false);
            setPreferredSize(new Dimension(240, 170));
            setMinimumSize(new Dimension(200, 170)); // keeps the chart from collapsing in small windows
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = smooth(g);
            java.awt.Insets in = getInsets();
            int w = getWidth() - in.left - in.right;
            int h = getHeight() - in.top - in.bottom;
            int n = values.length;
            int max = 1;
            for (int v : values) max = Math.max(max, v);

            int labelH = 18, valueH = 18;
            int chartH = Math.max(10, h - labelH - valueH);
            int gap = Math.max(8, w / (n * 5));
            int barW = (w - gap * (n + 1)) / n;

            for (int i = 0; i < n; i++) {
                int bh = values[i] * chartH / max;
                int x = in.left + gap + i * (barW + gap);
                int y = in.top + valueH + chartH - bh;

                g2.setColor(NAVY_DARK);
                g2.fillRoundRect(x, y, barW, bh, 14, 14);

                g2.setColor(Color.BLACK);
                g2.setFont(new Font(FONT, Font.PLAIN, 13));
                centerText(g2, String.valueOf(values[i]), x + barW / 2, y - 5);

                g2.setColor(GRAY_TEXT);
                g2.setFont(new Font(FONT, Font.PLAIN, 11));
                centerText(g2, labels[i], x + barW / 2, in.top + valueH + chartH + 14);
            }
            g2.dispose();
        }
    }

    /** Horizontal bars showing how many employees are in each status. */
    private static class DistributionPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private final Map<String, Integer> counts;
        private final int total;

        DistributionPanel(Map<String, Integer> counts, int total) {
            this.counts = counts;
            this.total = total;
            setOpaque(false);
            setPreferredSize(new Dimension(300, 200));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = smooth(g);
            int rowH = Math.min(52, Math.max(34, (getHeight() - 20) / counts.size()));
            int labelW = 90, valueW = 120, pad = 18;
            int barX = pad + labelW;
            int barW = Math.max(40, getWidth() - barX - valueW - pad);
            int y = 10;

            for (Map.Entry<String, Integer> e : counts.entrySet()) {
                int count = e.getValue();
                g2.setFont(new Font(FONT, Font.PLAIN, 13));
                g2.setColor(Color.BLACK);
                g2.drawString(e.getKey(), pad, y + rowH / 2 + 5);

                g2.setColor(new Color(235, 238, 241));
                g2.fillRoundRect(barX, y + rowH / 2 - 9, barW, 18, 18, 18);
                int filled = total == 0 ? 0 : Math.max(count == 0 ? 0 : 18, count * barW / total);
                g2.setColor(badgeBackground(e.getKey()));
                g2.fillRoundRect(barX, y + rowH / 2 - 9, filled, 18, 18, 18);

                g2.setColor(Color.BLACK);
                g2.drawString(count + "  (" + pct(count, total) + ")", barX + barW + 12, y + rowH / 2 + 5);
                y += rowH;
            }
            g2.dispose();
        }
    }

    // ==================================================================
    // SMALL UI HELPERS
    // ==================================================================
    /** White (or colored) panel with rounded corners. */
    static class Card extends JPanel {
        private static final long serialVersionUID = 1L;
        private final int arc;

        Card(int arc, Color background) {
            this.arc = arc;
            setBackground(background);
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            g2.setColor(getBackground());
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static JLabel label(String text, int style, int size, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(new Font(FONT, style, size));
        l.setForeground(color);
        return l;
    }

    static Graphics2D smooth(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g2;
    }

    static void centerText(Graphics2D g2, String text, int centerX, int baselineY) {
        g2.drawString(text, centerX - g2.getFontMetrics().stringWidth(text) / 2, baselineY);
    }

    static String fmt(LocalTime t) {
        return t == null ? "-" : t.format(TIME_FMT);
    }

    /** Worked hours with 2 decimals, or "-" when there is no full record. */
    static String hours(Employee e) {
        if (e.timeIn == null || e.timeOut == null) {
            return "-";
        }
        return String.format("%.2f", Duration.between(e.timeIn, e.timeOut).toMinutes() / 60.0);
    }

    // ==================================================================
    // DATA
    // ==================================================================
    static class Employee {
        final int id;
        final String name, position, department, status;
        final LocalTime timeIn, timeOut;

        Employee(int id, String name, String position, String department,
                 LocalTime timeIn, LocalTime timeOut, String status) {
            this.id = id;
            this.name = name;
            this.position = position;
            this.department = department;
            this.timeIn = timeIn;
            this.timeOut = timeOut;
            this.status = status;
        }
    }

    /** Numbers shown on the stat cards, calculated from the employee list. */
    static class Stats {
        final int total, present, late, absent;
        final double avgHours;
        final Map<String, Integer> counts = new LinkedHashMap<String, Integer>();

        Stats(List<Employee> list) {
            counts.put("Present", 0);
            counts.put("Overtime", 0);
            counts.put("Late", 0);
            counts.put("Absent", 0);
            double hoursSum = 0;
            int hoursCount = 0;
            for (Employee e : list) {
                counts.put(e.status, counts.get(e.status) + 1);
                if (e.timeIn != null && e.timeOut != null) {
                    hoursSum += Duration.between(e.timeIn, e.timeOut).toMinutes() / 60.0;
                    hoursCount++;
                }
            }
            total = list.size();
            late = counts.get("Late");
            absent = counts.get("Absent");
            present = total - absent; // late arrivals and overtime still count as present
            avgHours = hoursCount == 0 ? 0 : hoursSum / hoursCount;
        }
    }

    /** Sample data: the 6 people from the design first, then generated ones (48 total). */
    static class SampleData {
        static final int[] WEEKLY_PRESENT = {45, 44, 46, 43, 41};

        static List<Employee> employees() {
            List<Employee> list = new ArrayList<Employee>();
            LocalTime t800 = LocalTime.of(8, 0);
            list.add(new Employee(1, "Alissandra Festijo", "Senior Accountant", "Finance", t800, LocalTime.of(18, 0), "Overtime"));
            list.add(new Employee(2, "Krizel Torres", "HR Officer", "Human Resources", LocalTime.of(7, 50), null, "Present"));
            list.add(new Employee(3, "Adrienne Encarnacion", "Payroll Clerk", "Finance", LocalTime.of(7, 55), LocalTime.of(17, 0), "Present"));
            list.add(new Employee(4, "Jerome Lambio", "Sales Associate", "Sales", null, null, "Absent"));
            list.add(new Employee(5, "Kent Alcantara", "IT Support", "IT", null, LocalTime.of(17, 0), "Present"));
            list.add(new Employee(6, "Beatrice Tadina", "Marketing Lead", "Marketing", LocalTime.of(8, 10), LocalTime.of(17, 10), "Late"));

            String[] first = {"Maria", "Juan", "Angelo", "Patricia", "Carlo", "Bianca", "Miguel", "Rhea", "Paolo", "Camille",
                              "Diego", "Joanna", "Mark", "Trisha", "Gabriel", "Nicole", "Rafael", "Hazel", "Lance", "Ivy", "Enzo"};
            String[] last = {"Santos", "Reyes", "Cruz", "Bautista", "Ocampo", "Garcia", "Mendoza", "Torres", "Villanueva", "Ramos",
                             "Aquino", "Castillo", "Flores", "Navarro", "Salazar", "Domingo"};
            String[] positions = {"Accountant", "Sales Associate", "Developer", "HR Assistant", "Marketing Associate",
                                  "Operations Staff", "Customer Support", "Warehouse Staff"};
            String[] depts = {"Finance", "Sales", "IT", "Human Resources", "Marketing", "Operations", "Support", "Logistics"};

            for (int k = 0; k < 42; k++) {
                String name = first[k % first.length] + " " + last[(k * 5 + 3) % last.length];
                String pos = positions[k % positions.length];
                String dept = depts[k % depts.length];
                int id = 7 + k;
                if (k == 11 || k == 33) {                       // 2 more absent
                    list.add(new Employee(id, name, pos, dept, null, null, "Absent"));
                } else if (k == 5 || k == 17 || k == 29) {      // 3 more late
                    list.add(new Employee(id, name, pos, dept, LocalTime.of(8, 15 + k % 20), LocalTime.of(17, 5), "Late"));
                } else if (k == 2 || k == 20 || k == 36) {      // 3 more overtime
                    list.add(new Employee(id, name, pos, dept, t800, LocalTime.of(18, 30), "Overtime"));
                } else {
                    list.add(new Employee(id, name, pos, dept, LocalTime.of(7, 40 + k % 20), LocalTime.of(17, 0), "Present"));
                }
            }
            return list;
        }
    }

    // ==================================================================
    // ENTRY POINT
    // ==================================================================
    public static void main(String[] args) {
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                new TymPayManagerPortal().setVisible(true);
            }
        });
    }
}
