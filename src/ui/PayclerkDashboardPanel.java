package ui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.border.EmptyBorder;

import model.User;

public class PayclerkDashboardPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final Color NAVY = new Color(34, 56, 79);
    private static final Color NAVY_LIGHT = new Color(68, 98, 127);
    private static final Color NAVY_ACTIVE = new Color(56, 82, 108);
    private static final Color RED = new Color(200, 16, 30);
    private static final Color GREEN = new Color(51, 204, 92);
    private static final Color GREEN_DARK = new Color(26, 110, 46);
    private static final Color GREEN_PILL = new Color(122, 224, 152);
    private static final Color BG = new Color(238, 243, 246);
    private static final Color GRAY_BOX = new Color(229, 229, 229);
    private static final Color ROW_SELECTED = new Color(216, 219, 222);
    private static final Color BORDER_LIGHT = new Color(220, 226, 232);
    private static final Color TEXT_MUTED = new Color(115, 126, 138);
    private static final Color TEXT_DARK = new Color(22, 28, 36);

    private final MainFrame mainFrame;
    private final User currentUser;

    private String payPeriodLabel = "November 16 - November 26, 2026";
    private int currentStep = 3; // 1: Pay period, 2: Computation, 3: Review, 4: Finalize
    private String activeNav = "processing"; // "processing" or "payslips"

    private final List<PayrollRecord> records = new ArrayList<>();
    private int selectedIndex = 0;

    // Dynamic UI references
    private JLabel periodSubtitleLabel;
    private JPanel stepperPanel;
    private JPanel tableRowsPanel;
    private JPanel detailCardPanel;

    private JButton navProcessingBtn;
    private JButton navPayslipsBtn;

    public PayclerkDashboardPanel(MainFrame mainFrame) {
        this(mainFrame, null);
    }

    public PayclerkDashboardPanel(MainFrame mainFrame, User currentUser) {
        this.mainFrame = mainFrame;
        this.currentUser = currentUser;

        setPreferredSize(new Dimension(MainFrame.SCREEN_WIDTH, MainFrame.SCREEN_HEIGHT));
        setBackground(BG);
        setLayout(new BorderLayout());

        seedSampleRecords();
        initComponents();
        refreshAll();
    }

    private void seedSampleRecords() {
        records.clear();
        records.add(new PayrollRecord(
                "Tadina, Beatrice", "Beatrice Tadina", "Accounting Staff",
                "March 14, 2022",
                15337.00, 738.00, 30795.00,
                762.50, 383.43, 100.00, 551.19, -617.00,
                13539.89
        ));
        records.add(new PayrollRecord(
                "Torres, Krizel", "Krizel Torres", "HR Coordinator",
                "June 01, 2021",
                16500.00, 1200.00, 1800.00,
                825.00, 412.50, 100.00, 620.00, 0.00,
                17542.50
        ));
        records.add(new PayrollRecord(
                "Lambio, Jerome", "Jerome Lambio", "IT Support",
                "Jan 10, 2023",
                14800.00, 950.00, 2400.00,
                740.00, 370.00, 100.00, 510.00, -250.00,
                16180.00
        ));
        records.add(new PayrollRecord(
                "Festijo, Alissandra", "Alissandra Festijo", "Finance Analyst",
                "Aug 22, 2022",
                18200.00, 1500.00, 1200.00,
                910.00, 455.00, 100.00, 780.00, 0.00,
                18655.00
        ));
        records.add(new PayrollRecord(
                "Encarnacion, Adrienne", "Adrienne Encarnacion", "Operations Lead",
                "Feb 03, 2020",
                21000.00, 2000.00, 3500.00,
                1050.00, 525.00, 100.00, 1120.00, -400.00,
                23305.00
        ));
        records.add(new PayrollRecord(
                "Alcantara, Kent", "Kent Alcantara", "Logistics Specialist",
                "Oct 17, 2023",
                13900.00, 600.00, 1500.00,
                695.00, 347.50, 100.00, 420.00, 0.00,
                14437.50
        ));
        records.add(new PayrollRecord(
                "Ong, Jeo", "Jeo Ong", "Junior Associate",
                "May 30, 2024",
                12500.00, 500.00, 900.00,
                625.00, 312.50, 100.00, 310.00, -120.00,
                12732.50
        ));
    }

    private void initComponents() {
        add(buildSidebar(), BorderLayout.WEST);
        add(buildMainContent(), BorderLayout.CENTER);
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel(null);
        sidebar.setPreferredSize(new Dimension(205, MainFrame.SCREEN_HEIGHT));
        sidebar.setBackground(NAVY);

        JLabel brandTitle = new JLabel("TymPay Company");
        brandTitle.setFont(new Font("SansSerif", Font.BOLD, 17));
        brandTitle.setForeground(Color.WHITE);
        brandTitle.setBounds(18, 22, 175, 24);
        sidebar.add(brandTitle);

        JLabel brandSub = new JLabel("Payroll portal");
        brandSub.setFont(new Font("SansSerif", Font.PLAIN, 13));
        brandSub.setForeground(new Color(195, 208, 222));
        brandSub.setBounds(18, 46, 170, 20);
        sidebar.add(brandSub);

        navProcessingBtn = createNavButton("Payroll Processing", 92, true);
        navProcessingBtn.addActionListener(e -> {
            activeNav = "processing";
            updateNavStyles();
        });
        sidebar.add(navProcessingBtn);

        navPayslipsBtn = createNavButton("Payslips", 136, false);
        navPayslipsBtn.addActionListener(e -> {
            activeNav = "payslips";
            updateNavStyles();
            JOptionPane.showMessageDialog(
                    this,
                    "Payslips view for " + payPeriodLabel + ".",
                    "Payslips",
                    JOptionPane.INFORMATION_MESSAGE
            );
        });
        sidebar.add(navPayslipsBtn);

        // Bottom user / logout card
        RoundedPanel userBox = new RoundedPanel(12, NAVY_LIGHT);
        userBox.setBounds(12, 518, 181, 58);

        JLabel avatar = new JLabel("PC", JLabel.CENTER) {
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
        avatar.setFont(new Font("SansSerif", Font.BOLD, 13));
        avatar.setForeground(Color.WHITE);
        avatar.setBounds(10, 12, 34, 34);
        userBox.add(avatar);

        String roleText = (currentUser != null && currentUser.getUserRole() != null)
                ? currentUser.getUserRole()
                : "Payroll Clerk";
        JLabel roleLabel = new JLabel(roleText);
        roleLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        roleLabel.setForeground(Color.WHITE);
        roleLabel.setBounds(52, 11, 120, 18);
        userBox.add(roleLabel);

        JButton logoutBtn = new JButton("Log out");
        logoutBtn.setFont(new Font("SansSerif", Font.PLAIN, 11));
        logoutBtn.setForeground(new Color(220, 230, 240));
        logoutBtn.setContentAreaFilled(false);
        logoutBtn.setBorderPainted(false);
        logoutBtn.setFocusPainted(false);
        logoutBtn.setHorizontalAlignment(SwingConstantsLeftFix());
        logoutBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        logoutBtn.setBounds(48, 29, 90, 20);
        logoutBtn.addActionListener(e -> {
            if (mainFrame != null) {
                mainFrame.showLogin();
            }
        });
        userBox.add(logoutBtn);

        sidebar.add(userBox);
        return sidebar;
    }

    private int SwingConstantsLeftFix() {
        return javax.swing.SwingConstants.LEFT;
    }

    private JButton createNavButton(String text, int y, boolean active) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (getBackground() != null) {
                    g2.setColor(getBackground());
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setBounds(12, y, 181, 38);
        btn.setFont(new Font("SansSerif", Font.PLAIN, 13));
        btn.setForeground(Color.WHITE);
        btn.setBackground(active ? NAVY_ACTIVE : null);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        btn.setBorder(new EmptyBorder(0, 12, 0, 12));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private void updateNavStyles() {
        navProcessingBtn.setBackground("processing".equals(activeNav) ? NAVY_ACTIVE : null);
        navPayslipsBtn.setBackground("payslips".equals(activeNav) ? NAVY_ACTIVE : null);
        navProcessingBtn.repaint();
        navPayslipsBtn.repaint();
    }

    private JPanel buildMainContent() {
        JPanel main = new JPanel(null);
        main.setBackground(BG);

        // Header title & period subtitle
        JLabel titleLabel = new JLabel("Payroll processing");
        titleLabel.setFont(new Font("SansSerif", Font.BOLD, 25));
        titleLabel.setForeground(TEXT_DARK);
        titleLabel.setBounds(22, 14, 340, 32);
        main.add(titleLabel);

        periodSubtitleLabel = new JLabel("Pay period: " + payPeriodLabel);
        periodSubtitleLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));
        periodSubtitleLabel.setForeground(TEXT_MUTED);
        periodSubtitleLabel.setBounds(22, 46, 360, 20);
        main.add(periodSubtitleLabel);

        // Top-right action buttons
        JButton changePeriodBtn = new JButton("Change period");
        changePeriodBtn.setFont(new Font("SansSerif", Font.BOLD, 12));
        changePeriodBtn.setForeground(TEXT_DARK);
        changePeriodBtn.setBackground(Color.WHITE);
        changePeriodBtn.setFocusPainted(false);
        changePeriodBtn.setBorder(BorderFactory.createLineBorder(new Color(195, 202, 210), 1, true));
        changePeriodBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        changePeriodBtn.setBounds(538, 20, 114, 32);
        changePeriodBtn.addActionListener(e -> handleChangePeriod());
        main.add(changePeriodBtn);

        JButton finalizeBtn = new JButton("Finalize payroll") {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        finalizeBtn.setFont(new Font("SansSerif", Font.BOLD, 12));
        finalizeBtn.setForeground(Color.WHITE);
        finalizeBtn.setBackground(GREEN_DARK);
        finalizeBtn.setContentAreaFilled(false);
        finalizeBtn.setBorderPainted(false);
        finalizeBtn.setFocusPainted(false);
        finalizeBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        finalizeBtn.setBounds(660, 20, 116, 32);
        finalizeBtn.addActionListener(e -> handleFinalizePayroll());
        main.add(finalizeBtn);

        // Stepper card
        stepperPanel = new RoundedPanel(14, Color.WHITE);
        stepperPanel.setBounds(22, 74, 754, 62);
        main.add(stepperPanel);

        // Left table card
        RoundedPanel tableCard = new RoundedPanel(14, Color.WHITE);
        tableCard.setBounds(22, 148, 496, 434);
        main.add(tableCard);

        JLabel colEmp = new JLabel("Employee");
        colEmp.setFont(new Font("SansSerif", Font.PLAIN, 12));
        colEmp.setForeground(TEXT_DARK);
        colEmp.setBounds(16, 12, 150, 20);
        tableCard.add(colEmp);

        JLabel colGross = new JLabel("Gross", JLabel.RIGHT);
        colGross.setFont(new Font("SansSerif", Font.PLAIN, 12));
        colGross.setForeground(TEXT_DARK);
        colGross.setBounds(170, 12, 85, 20);
        tableCard.add(colGross);

        JLabel colDed = new JLabel("Deductions", JLabel.RIGHT);
        colDed.setFont(new Font("SansSerif", Font.PLAIN, 12));
        colDed.setForeground(TEXT_DARK);
        colDed.setBounds(265, 12, 95, 20);
        tableCard.add(colDed);

        JLabel colNet = new JLabel("Net pay", JLabel.RIGHT);
        colNet.setFont(new Font("SansSerif", Font.PLAIN, 12));
        colNet.setForeground(TEXT_DARK);
        colNet.setBounds(375, 12, 105, 20);
        tableCard.add(colNet);

        tableRowsPanel = new JPanel();
        tableRowsPanel.setLayout(new BoxLayout(tableRowsPanel, BoxLayout.Y_AXIS));
        tableRowsPanel.setBackground(Color.WHITE);

        JScrollPane scrollPane = new JScrollPane(tableRowsPanel);
        scrollPane.setBounds(0, 38, 496, 344);
        scrollPane.setBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, BORDER_LIGHT));
        scrollPane.getVerticalScrollBar().setUnitIncrement(14);
        tableCard.add(scrollPane);

        // Summary footer inside table card
        JPanel summaryFooter = new JPanel(null);
        summaryFooter.setBounds(0, 382, 496, 52);
        summaryFooter.setBackground(GRAY_BOX);
        tableCard.add(summaryFooter);

        JLabel countLabel = new JLabel("Showing " + records.size() + " of 48 employees");
        countLabel.setFont(new Font("SansSerif", Font.PLAIN, 10));
        countLabel.setForeground(TEXT_MUTED);
        countLabel.setBounds(14, 15, 145, 20);
        summaryFooter.add(countLabel);

        double sumGross = 0;
        double sumDed = 0;
        double sumNet = 0;
        for (PayrollRecord r : records) {
            sumGross += r.getGrossPay();
            sumDed += r.totalDeductions();
            sumNet += r.netPay;
        }

        addFooterMetric(summaryFooter, "Total gross", formatPeso(sumGross), 160);
        addFooterMetric(summaryFooter, "Total deductions", formatPeso(sumDed), 268);
        addFooterMetric(summaryFooter, "Total net pay", formatPeso(sumNet), 382);

        // Right employee breakdown card
        detailCardPanel = new RoundedPanel(16, Color.WHITE);
        detailCardPanel.setBounds(528, 148, 248, 434);
        main.add(detailCardPanel);

        return main;
    }

    private void addFooterMetric(JPanel parent, String title, String value, int x) {
        JLabel lblTitle = new JLabel(title, JLabel.RIGHT);
        lblTitle.setFont(new Font("SansSerif", Font.PLAIN, 9));
        lblTitle.setForeground(TEXT_MUTED);
        lblTitle.setBounds(x, 8, 98, 14);
        parent.add(lblTitle);

        JLabel lblVal = new JLabel(value, JLabel.RIGHT);
        lblVal.setFont(new Font("SansSerif", Font.BOLD, 10));
        lblVal.setForeground(TEXT_DARK);
        lblVal.setBounds(x, 22, 98, 18);
        parent.add(lblVal);
    }

    private void refreshAll() {
        periodSubtitleLabel.setText("Pay period: " + payPeriodLabel);
        rebuildStepper();
        rebuildRows();
        rebuildDetailCard();
    }

    private void rebuildStepper() {
        stepperPanel.removeAll();

        String[] titles = {"Pay period", "Computation", "Review", "Finalize"};
        String[] subs = {"Nov 16 - Nov 30", "Gross, deductions, etc.", "Check every record", "Generate payslips"};
        int[] xs = {18, 205, 392, 578};

        for (int i = 0; i < 4; i++) {
            int stepNum = i + 1;
            boolean done = stepNum < currentStep;
            boolean active = stepNum == currentStep;

            final int idx = i;
            JLabel badge = new JLabel(done ? "✓" : String.valueOf(stepNum), JLabel.CENTER) {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    if (done) {
                        g2.setColor(GREEN_DARK);
                        g2.fillOval(0, 0, getWidth(), getHeight());
                    } else if (active) {
                        g2.setColor(NAVY);
                        g2.fillOval(0, 0, getWidth(), getHeight());
                    } else {
                        g2.setColor(Color.WHITE);
                        g2.fillOval(0, 0, getWidth(), getHeight());
                        g2.setColor(NAVY);
                        g2.setStroke(new BasicStroke(1.5f));
                        g2.drawOval(1, 1, getWidth() - 2, getHeight() - 2);
                    }
                    g2.dispose();
                    super.paintComponent(g);
                }
            };
            badge.setFont(new Font("SansSerif", Font.BOLD, 12));
            badge.setForeground((done || active) ? Color.WHITE : NAVY);
            badge.setBounds(xs[i], 15, 30, 30);
            badge.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            badge.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    currentStep = idx + 1;
                    rebuildStepper();
                }
            });
            stepperPanel.add(badge);

            JLabel tLbl = new JLabel(titles[i]);
            tLbl.setFont(new Font("SansSerif", Font.BOLD, 12));
            tLbl.setForeground(TEXT_DARK);
            tLbl.setBounds(xs[i] + 38, 12, 130, 18);
            stepperPanel.add(tLbl);

            JLabel sLbl = new JLabel(subs[i]);
            sLbl.setFont(new Font("SansSerif", Font.PLAIN, 10));
            sLbl.setForeground(TEXT_MUTED);
            sLbl.setBounds(xs[i] + 38, 30, 145, 16);
            stepperPanel.add(sLbl);
        }

        stepperPanel.revalidate();
        stepperPanel.repaint();
    }

    private void rebuildRows() {
        tableRowsPanel.removeAll();

        for (int i = 0; i < records.size(); i++) {
            final int rowIndex = i;
            PayrollRecord rec = records.get(i);
            boolean selected = (i == selectedIndex);

            JPanel row = new JPanel(null);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
            row.setPreferredSize(new Dimension(475, 46));
            row.setBackground(selected ? ROW_SELECTED : Color.WHITE);
            row.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_LIGHT));
            row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            JLabel empLbl = new JLabel(rec.tableName);
            empLbl.setFont(new Font("SansSerif", Font.BOLD, 12));
            empLbl.setForeground(TEXT_DARK);
            empLbl.setBounds(16, 13, 165, 20);
            row.add(empLbl);

            JLabel grossLbl = new JLabel(formatPeso(rec.getGrossPay()), JLabel.RIGHT);
            grossLbl.setFont(new Font("SansSerif", Font.PLAIN, 11));
            grossLbl.setForeground(TEXT_DARK);
            grossLbl.setBounds(182, 13, 82, 20);
            row.add(grossLbl);

            JLabel dedLbl = new JLabel(formatPeso(rec.totalDeductions()), JLabel.RIGHT);
            dedLbl.setFont(new Font("SansSerif", Font.PLAIN, 11));
            dedLbl.setForeground(TEXT_DARK);
            dedLbl.setBounds(270, 13, 88, 20);
            row.add(dedLbl);

            JLabel netLbl = new JLabel(formatPeso(rec.netPay), JLabel.RIGHT);
            netLbl.setFont(new Font("SansSerif", Font.PLAIN, 11));
            netLbl.setForeground(TEXT_DARK);
            netLbl.setBounds(365, 13, 108, 20);
            row.add(netLbl);

            row.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    selectedIndex = rowIndex;
                    rebuildRows();
                    rebuildDetailCard();
                }
            });

            tableRowsPanel.add(row);
        }

        tableRowsPanel.revalidate();
        tableRowsPanel.repaint();
    }

    private void rebuildDetailCard() {
        detailCardPanel.removeAll();
        if (records.isEmpty()) {
            detailCardPanel.revalidate();
            detailCardPanel.repaint();
            return;
        }

        PayrollRecord rec = records.get(selectedIndex);

        JLabel roleLbl = new JLabel(rec.roleTitle);
        roleLbl.setFont(new Font("SansSerif", Font.PLAIN, 11));
        roleLbl.setForeground(TEXT_MUTED);
        roleLbl.setBounds(18, 14, 210, 16);
        detailCardPanel.add(roleLbl);

        JLabel nameLbl = new JLabel(rec.fullName);
        nameLbl.setFont(new Font("SansSerif", Font.BOLD, 16));
        nameLbl.setForeground(TEXT_DARK);
        nameLbl.setBounds(18, 32, 215, 22);
        detailCardPanel.add(nameLbl);

        int y = 64;
        y = addBreakdownLine(detailCardPanel, "Earnings", formatPeso(rec.earnings), y, true, TEXT_MUTED);
        y = addBreakdownLine(detailCardPanel, "Basic pay", formatPeso(rec.basicPay), y, false, TEXT_MUTED);
        y = addBreakdownLine(detailCardPanel, "Overtime pay", formatPeso(rec.overtimePay), y, false, TEXT_MUTED);

        JSeparatorLine(detailCardPanel, 18, y + 2, 212);
        y += 8;

        y = addBreakdownLine(detailCardPanel, "Gross pay", "", y, true, TEXT_DARK);
        y = addBreakdownLine(detailCardPanel, "Deductions", "", y, false, TEXT_MUTED);
        y = addBreakdownLine(detailCardPanel, "SSS", formatPeso(rec.sss), y, false, TEXT_MUTED);
        y = addBreakdownLine(detailCardPanel, "PhilHealth", formatPeso(rec.philHealth), y, false, TEXT_MUTED);
        y = addBreakdownLine(detailCardPanel, "Pag-IBIG", formatPeso(rec.pagIbig), y, false, TEXT_MUTED);
        y = addBreakdownLine(detailCardPanel, "Withholding tax", formatPeso(rec.withholdingTax), y, false, TEXT_MUTED);
        y = addBreakdownLine(detailCardPanel, "Late and absences", formatSignedPeso(rec.lateAndAbsences), y, false, TEXT_MUTED);

        JSeparatorLine(detailCardPanel, 18, y + 2, 212);
        y += 8;

        addBreakdownLine(detailCardPanel, "Total deductions", formatPeso(rec.totalDeductions()), y, true, TEXT_DARK);

        // Net pay pill at bottom
        RoundedPanel netPill = new RoundedPanel(12, GREEN_PILL);
        netPill.setBounds(16, 368, 216, 48);

        JLabel netTitle = new JLabel("Net pay");
        netTitle.setFont(new Font("SansSerif", Font.BOLD, 12));
        netTitle.setForeground(GREEN_DARK);
        netTitle.setBounds(14, 14, 70, 20);
        netPill.add(netTitle);

        JLabel netAmount = new JLabel(formatPeso(rec.netPay), JLabel.RIGHT);
        netAmount.setFont(new Font("SansSerif", Font.BOLD, 13));
        netAmount.setForeground(GREEN_DARK);
        netAmount.setBounds(90, 14, 112, 20);
        netPill.add(netAmount);

        detailCardPanel.add(netPill);

        detailCardPanel.revalidate();
        detailCardPanel.repaint();
    }

    private int addBreakdownLine(JPanel parent, String label, String value, int y, boolean bold, Color labelColor) {
        JLabel left = new JLabel(label);
        left.setFont(new Font("SansSerif", bold ? Font.BOLD : Font.PLAIN, 11));
        left.setForeground(bold ? TEXT_DARK : labelColor);
        left.setBounds(18, y, 120, 17);
        parent.add(left);

        if (!value.isEmpty()) {
            JLabel right = new JLabel(value, JLabel.RIGHT);
            right.setFont(new Font("SansSerif", bold ? Font.BOLD : Font.PLAIN, 11));
            right.setForeground(TEXT_DARK);
            right.setBounds(135, y, 95, 17);
            parent.add(right);
        }
        return y + 17;
    }

    private void JSeparatorLine(JPanel parent, int x, int y, int width) {
        JPanel line = new JPanel();
        line.setBackground(BORDER_LIGHT);
        line.setBounds(x, y, width, 1);
        parent.add(line);
    }

    private void handleChangePeriod() {
        String[] options = {
                "November 16 - November 26, 2026",
                "November 01 - November 15, 2026",
                "December 01 - December 15, 2026"
        };
        String chosen = (String) JOptionPane.showInputDialog(
                this,
                "Select pay period:",
                "Change Period",
                JOptionPane.PLAIN_MESSAGE,
                null,
                options,
                payPeriodLabel
        );
        if (chosen != null && !chosen.isBlank()) {
            payPeriodLabel = chosen;
            refreshAll();
        }
    }

    private void handleFinalizePayroll() {
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Finalize payroll for " + payPeriodLabel + "?",
                "Finalize Payroll",
                JOptionPane.YES_NO_OPTION
        );
        if (confirm == JOptionPane.YES_OPTION) {
            currentStep = 4;
            rebuildStepper();
            JOptionPane.showMessageDialog(
                    this,
                    "Payroll finalized and payslips prepared for " + payPeriodLabel + "."
            );
        }
    }

    private String formatPeso(double amount) {
        return String.format("₱%,.2f", amount);
    }

    private String formatSignedPeso(double amount) {
        if (amount < 0) {
            return String.format("-₱%,.2f", Math.abs(amount));
        }
        return String.format("₱%,.2f", amount);
    }

    private static class PayrollRecord {
        final String tableName;
        final String fullName;
        final String roleTitle;
        final String hireDate;
        final double earnings;
        final double basicPay;
        final double overtimePay;
        final double sss;
        final double philHealth;
        final double pagIbig;
        final double withholdingTax;
        final double lateAndAbsences;
        final double netPay;

        PayrollRecord(
                String tableName,
                String fullName,
                String roleTitle,
                String hireDate,
                double earnings,
                double basicPay,
                double overtimePay,
                double sss,
                double philHealth,
                double pagIbig,
                double withholdingTax,
                double lateAndAbsences,
                double netPay
        ) {
            this.tableName = tableName;
            this.fullName = fullName;
            this.roleTitle = roleTitle;
            this.hireDate = hireDate;
            this.earnings = earnings;
            this.basicPay = basicPay;
            this.overtimePay = overtimePay;
            this.sss = sss;
            this.philHealth = philHealth;
            this.pagIbig = pagIbig;
            this.withholdingTax = withholdingTax;
            this.lateAndAbsences = lateAndAbsences;
            this.netPay = netPay;
        }

        double getGrossPay() {
            return earnings + basicPay + overtimePay;
        }

        double totalDeductions() {
            return sss + philHealth + pagIbig + withholdingTax + lateAndAbsences;
        }
    }
}