package ui;

import dao.EmployeeDAO;
import dao.PayrollDAO;
import dao.PayslipDAO;
import model.Employee;
import model.Payroll;
import model.Payslip;
import model.User;
import service.PayrollService;
import service.AttendanceService;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class PayrollProcessingPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final Color NAVY = new Color(34, 56, 79);
    private static final Color NAVY_LIGHT = new Color(68, 98, 127);
    private static final Color RED = new Color(200, 16, 30);
    private static final Color BG = new Color(238, 243, 246);
    private static final Color GREEN = new Color(39, 124, 66);
    private static final Color MINT = new Color(153, 235, 177);
    private static final Color TEXT = new Color(25, 25, 25);
    private static final Color MUTED = new Color(110, 110, 110);
    private static final Color LINE = new Color(218, 222, 225);
    private static final Color SELECTED_ROW = new Color(221, 221, 221);
    private static final Color FOOTER_BG = new Color(236, 238, 240);

    private static final String PESO = "\u20B1";

    private static final DateTimeFormatter INPUT_DATE =
            DateTimeFormatter.ofPattern("MM/dd/yyyy");

    private static final DateTimeFormatter LONG_DATE =
            DateTimeFormatter.ofPattern("MMMM d, yyyy");

    private static final DateTimeFormatter SHORT_DATE =
            DateTimeFormatter.ofPattern("MMM d");

    private final MainFrame mainFrame;
    private final User user;

    private final EmployeeDAO employeeDAO = new EmployeeDAO();
    private final PayrollDAO payrollDAO = new PayrollDAO();
    private final PayrollService payrollService = new PayrollService();
    private final PayslipDAO payslipDAO = new PayslipDAO();

    private final List<Payroll> payrolls = new ArrayList<>();

    private Payroll selectedPayroll;

    private LocalDate periodStart;
    private LocalDate periodEnd;

    private int currentStep = 3;

    private JLabel lblPeriod;
    private JLabel lblShowing;
    private JLabel lblTotalGross;
    private JLabel lblTotalDeductions;
    private JLabel lblTotalNet;

    private JButton btnFinalize;
    private JButton btnChangePeriod;

    private JPanel stepperCard;
    private JPanel payrollListPanel;
    private JPanel detailPanel;

    public PayrollProcessingPanel(MainFrame mainFrame, User user) {
        this.mainFrame = mainFrame;
        this.user = user;

        LocalDate today = LocalDate.now();
        periodStart = payrollService.cutoffStartFor(today);
        periodEnd = payrollService.cutoffEndFor(today);

        setBackground(BG);
        setLayout(null);

        initSidebar();
        initPayrollPage();
        loadPayrollData();
    }

    // SIDEBAR

    private void initSidebar() {
        JPanel sidebar = new JPanel(null);
        sidebar.setBackground(NAVY);
        sidebar.setBounds(0, 0, 190, 600);
        add(sidebar);

        JLabel company = new JLabel("TymPay Company");
        company.setFont(new Font("SansSerif", Font.BOLD, 17));
        company.setForeground(Color.WHITE);
        company.setBounds(18, 30, 170, 24);
        sidebar.add(company);

        JLabel portal = new JLabel("Payroll portal");
        portal.setForeground(Color.WHITE);
        portal.setBounds(25, 54, 150, 20);
        sidebar.add(portal);

        JButton processing = navButton("Payroll Processing", 140);
        processing.setBackground(NAVY_LIGHT);
        processing.setOpaque(true);
        processing.setContentAreaFilled(true);
        sidebar.add(processing);

        JButton payslips = navButton("Payslips", 184);
        payslips.addActionListener(e -> showPayslips());
        sidebar.add(payslips);

        RoundedPanel userBox = new RoundedPanel(10, NAVY_LIGHT);
        userBox.setBounds(10, 516, 170, 36);
        sidebar.add(userBox);

        JLabel avatar = new JLabel("PC", SwingConstants.CENTER);
        avatar.setFont(new Font("SansSerif", Font.BOLD, 10));
        avatar.setForeground(Color.WHITE);
        avatar.setOpaque(true);
        avatar.setBackground(RED);
        avatar.setBounds(6, 4, 28, 28);
        userBox.add(avatar);

        JLabel clerk = new JLabel("Payroll Clerk");
        clerk.setFont(new Font("SansSerif", Font.BOLD, 12));
        clerk.setForeground(Color.WHITE);
        clerk.setBounds(42, 2, 120, 16);
        userBox.add(clerk);

        JLabel logout = new JLabel("Log out");
        logout.setFont(new Font("SansSerif", Font.PLAIN, 11));
        logout.setForeground(Color.WHITE);
        logout.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        logout.setBounds(42, 17, 120, 14);

        logout.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                mainFrame.showLogin();
            }
        });

        userBox.add(logout);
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
        button.setBounds(12, y, 166, 32);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return button;
    }

    // PAGE LAYOUT

    private void initPayrollPage() {
        JLabel title = new JLabel("Payroll processing");
        title.setFont(new Font("SansSerif", Font.BOLD, 34));
        title.setBounds(212, 24, 480, 42);
        add(title);

        lblPeriod = new JLabel();
        lblPeriod.setFont(new Font("SansSerif", Font.PLAIN, 14));
        lblPeriod.setForeground(MUTED);
        lblPeriod.setBounds(214, 68, 500, 22);
        add(lblPeriod);

        btnChangePeriod = new JButton("Change period");
        btnChangePeriod.setBounds(722, 34, 118, 30);
        btnChangePeriod.addActionListener(e -> changePeriod());
        add(btnChangePeriod);

        btnFinalize = new JButton("Finalize payroll");
        btnFinalize.setForeground(Color.WHITE);
        btnFinalize.setBackground(GREEN);
        btnFinalize.setOpaque(true);
        btnFinalize.setBorderPainted(false);
        btnFinalize.setBounds(850, 34, 135, 30);
        btnFinalize.addActionListener(e -> finalizePayroll());
        add(btnFinalize);

        updatePeriodLabel();

        initStepperCard();
        initPayrollTableCard();
        initDetailCard();
    }

    private void updatePeriodLabel() {
        lblPeriod.setText("Pay period: "
                + periodStart.format(SHORT_DATE)
                + " – "
                + periodEnd.format(LONG_DATE));
    }

    // STEPPER

    private void initStepperCard() {
        stepperCard = new RoundedPanel(18, Color.WHITE);
        stepperCard.setBounds(210, 104, 775, 52);
        add(stepperCard);
        rebuildStepper();
    }

    private void rebuildStepper() {
        stepperCard.removeAll();

        String[] titles = {
            "Pay period", "Computation", "Review", "Finalize"
        };

        String[] subtitles = {
            periodStart.format(SHORT_DATE) + " – " + periodEnd.format(SHORT_DATE),
            "Gross, deductions, etc.",
            "Check every record",
            "Generate payslips"
        };

        int width = 775 / 4;

        for (int i = 0; i < 4; i++) {
            int number = i + 1;
            int x = i * width;

            int state = number < currentStep ? 0
                    : number == currentStep ? 1 : 2;

            JLabel badge = new JLabel(
                    state == 0 ? "\u2713" : String.valueOf(number),
                    SwingConstants.CENTER);

            badge.setFont(new Font("SansSerif", Font.BOLD, 12));
            badge.setForeground(Color.WHITE);
            badge.setOpaque(true);
            badge.setBackground(
                    state == 0 ? GREEN : state == 1 ? NAVY : Color.GRAY);
            badge.setBounds(x + 14, 13, 26, 26);
            stepperCard.add(badge);

            JLabel stepTitle = new JLabel(titles[i]);
            stepTitle.setFont(new Font("SansSerif", Font.BOLD, 12));
            stepTitle.setBounds(x + 48, 8, 140, 18);
            stepperCard.add(stepTitle);

            JLabel subtitle = new JLabel(subtitles[i]);
            subtitle.setFont(new Font("SansSerif", Font.PLAIN, 10));
            subtitle.setForeground(MUTED);
            subtitle.setBounds(x + 48, 26, 140, 16);
            stepperCard.add(subtitle);
        }

        stepperCard.revalidate();
        stepperCard.repaint();
    }

    // PAYROLL TABLE

    private void initPayrollTableCard() {
        RoundedPanel card = new RoundedPanel(18, Color.WHITE);
        card.setBounds(210, 168, 490, 408);
        add(card);

        addLabel(card, "Employee", Font.BOLD, 11, TEXT,
                16, 10, 170, 18, SwingConstants.LEFT);

        addLabel(card, "Gross", Font.BOLD, 11, TEXT,
                190, 10, 90, 18, SwingConstants.RIGHT);

        addLabel(card, "Deductions", Font.BOLD, 11, TEXT,
                285, 10, 90, 18, SwingConstants.RIGHT);

        addLabel(card, "Net pay", Font.BOLD, 11, TEXT,
                380, 10, 94, 18, SwingConstants.RIGHT);

        JPanel divider = new JPanel();
        divider.setBackground(LINE);
        divider.setBounds(0, 37, 490, 1);
        card.add(divider);

        payrollListPanel = new JPanel();
        payrollListPanel.setBackground(Color.WHITE);
        payrollListPanel.setLayout(
                new BoxLayout(payrollListPanel, BoxLayout.Y_AXIS));

        JScrollPane scroll = new JScrollPane(payrollListPanel);
        scroll.setBounds(0, 38, 490, 328);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(Color.WHITE);
        scroll.setHorizontalScrollBarPolicy(
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        card.add(scroll);

        RoundedPanel footer = new RoundedPanel(10, FOOTER_BG);
        footer.setBounds(10, 372, 470, 30);
        card.add(footer);

        lblShowing = addLabel(footer, "", Font.PLAIN, 10, MUTED,
                10, 7, 165, 16, SwingConstants.LEFT);

        lblTotalGross = addTotalColumn(footer, "Total gross", 180, 90);
        lblTotalDeductions = addTotalColumn(
                footer, "Total deductions", 275, 90);
        lblTotalNet = addTotalColumn(footer, "Total net pay", 370, 92);
    }

    private JLabel addTotalColumn(
            JPanel footer, String caption, int x, int width) {

        addLabel(footer, caption, Font.PLAIN, 9, MUTED,
                x, 2, width, 11, SwingConstants.RIGHT);

        return addLabel(footer, "", Font.BOLD, 10, TEXT,
                x, 13, width, 14, SwingConstants.RIGHT);
    }

    private void refreshPayrollList() {
        payrollListPanel.removeAll();

        BigDecimal gross = BigDecimal.ZERO;
        BigDecimal deductions = BigDecimal.ZERO;
        BigDecimal net = BigDecimal.ZERO;

        for (Payroll payroll : payrolls) {
            payrollListPanel.add(createPayrollRow(payroll));

            gross = gross.add(amount(payroll.getGrossPay()));
            deductions = deductions.add(amount(payroll.getTotalDeductions()));
            net = net.add(amount(payroll.getNetPay()));
        }

        lblShowing.setText("Showing " + payrolls.size()
                + " of " + payrolls.size() + " employees");

        lblTotalGross.setText(formatMoney(gross));
        lblTotalDeductions.setText(formatMoney(deductions));
        lblTotalNet.setText(formatMoney(net));

        payrollListPanel.revalidate();
        payrollListPanel.repaint();
    }

    private JPanel createPayrollRow(final Payroll payroll) {
        JPanel row = new JPanel(null);

        row.setBackground(payroll == selectedPayroll
                ? SELECTED_ROW : Color.WHITE);

        row.setPreferredSize(new Dimension(470, 34));
        row.setMinimumSize(new Dimension(470, 34));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        addLabel(row, payroll.getEmployeeName(), Font.BOLD, 11, TEXT,
                16, 8, 170, 18, SwingConstants.LEFT);

        addLabel(row, formatMoney(payroll.getGrossPay()), Font.PLAIN, 11, TEXT,
                190, 8, 90, 18, SwingConstants.RIGHT);

        addLabel(row, formatMoney(payroll.getTotalDeductions()),
                Font.PLAIN, 11, TEXT,
                285, 8, 90, 18, SwingConstants.RIGHT);

        addLabel(row, formatMoney(payroll.getNetPay()), Font.PLAIN, 11, TEXT,
                380, 8, 78, 18, SwingConstants.RIGHT);

        JPanel divider = new JPanel();
        divider.setBackground(LINE);
        divider.setBounds(0, 33, 490, 1);
        row.add(divider);

        row.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                selectedPayroll = payroll;
                refreshPayrollList();
                refreshDetail();
            }
        });

        return row;
    }

    // DETAIL CARD

    private void initDetailCard() {
        RoundedPanel card = new RoundedPanel(18, Color.WHITE);
        card.setBounds(712, 168, 273, 408);
        add(card);

        detailPanel = new JPanel(null);
        detailPanel.setOpaque(false);
        detailPanel.setBounds(0, 0, 273, 408);
        card.add(detailPanel);
    }

    private void refreshDetail() {
        detailPanel.removeAll();

        if (selectedPayroll == null) {
            addLabel(detailPanel,
                    "No payroll record selected.",
                    Font.PLAIN, 12, MUTED,
                    18, 180, 240, 20, SwingConstants.CENTER);
        } else {
            Payroll p = selectedPayroll;

            addLabel(detailPanel, p.getPosition(),
                    Font.PLAIN, 11, MUTED,
                    18, 16, 240, 16, SwingConstants.LEFT);

            addLabel(detailPanel, p.getEmployeeName(),
                    Font.BOLD, 15, TEXT,
                    18, 32, 240, 22, SwingConstants.LEFT);

            int y = 62;

            y = addSectionLabel("Earnings", y);
            y = addAmountRow("Basic pay", p.getBasicPay(), y, true, false);
            y = addAmountRow("Overtime pay", p.getOvertimePay(), y, true, false);
            y = addAmountRow("Holiday / rest-day premium", p.getPremiumPay(), y, true, false);
            y = addDivider(y);
            y = addAmountRow("Gross pay", p.getGrossPay(), y, false, true);

            y += 4;
            y = addSectionLabel("Deductions", y);
            y = addAmountRow("SSS", p.getSssContribution(), y, true, false);
            y = addAmountRow("PhilHealth", p.getPhilhealthContribution(), y, true, false);
            y = addAmountRow("Pag-IBIG", p.getPagibigContribution(), y, true, false);
            y = addAmountRow("Withholding tax (estimate)", p.getWithholdingTax(), y, true, false);
            y = addAmountRow("Attendance deductions", p.getLateAbsenceDeduction(), y, true, false);
            y = addDivider(y);

            addAmountRow("Total deductions",
                    p.getTotalDeductions(), y, false, true);

            RoundedPanel netBox = new RoundedPanel(12, MINT);
            netBox.setBounds(12, 340, 249, 48);
            detailPanel.add(netBox);

            addLabel(netBox, "Net pay", Font.BOLD, 13, TEXT,
                    14, 14, 80, 20, SwingConstants.LEFT);

            addLabel(netBox, formatMoney(p.getNetPay()),
                    Font.BOLD, 14, TEXT,
                    90, 14, 145, 20, SwingConstants.RIGHT);
        }

        detailPanel.revalidate();
        detailPanel.repaint();
    }

    private int addSectionLabel(String text, int y) {
        addLabel(detailPanel, text, Font.PLAIN, 11, MUTED,
                18, y, 240, 18, SwingConstants.LEFT);
        return y + 20;
    }

    private int addAmountRow(
            String label, BigDecimal value, int y,
            boolean indented, boolean bold) {

        int style = bold ? Font.BOLD : Font.PLAIN;
        int x = indented ? 28 : 18;

        addLabel(detailPanel, label, style, 11, TEXT,
                x, y, 130, 18, SwingConstants.LEFT);

        addLabel(detailPanel, formatMoney(value), style, 11, TEXT,
                150, y, 105, 18, SwingConstants.RIGHT);

        return y + 20;
    }

    private int addDivider(int y) {
        JPanel line = new JPanel();
        line.setBackground(TEXT);
        line.setBounds(18, y + 2, 237, 1);
        detailPanel.add(line);
        return y + 6;
    }

    // LOAD PAYROLL FROM MYSQL

    private void loadPayrollData() {
        // Reconcile completed attendance days before payroll reads attendance totals.
        new AttendanceService().runScheduledMaintenance();
        payrolls.clear();
        selectedPayroll = null;

        try {
            List<Payroll> saved = payrollService.getPayrollByPeriod(periodStart, periodEnd);
            Set<Integer> employeeIdsAlreadyLoaded = new HashSet<>();

            // Keep every saved record, including records for employees who may
            // have become inactive after this payroll period.
            if (saved != null) {
                for (Payroll payroll : saved) {
                    payrolls.add(payroll);
                    employeeIdsAlreadyLoaded.add(payroll.getEmployeeId());
                }
            }

            // Complete partially-saved payroll periods by generating only the
            // missing active employees. Existing saved Draft/Released rows are
            // never recalculated automatically.
            List<Employee> employees = employeeDAO.getEmployeesForPayroll(periodStart, periodEnd);
            for (Employee emp : employees) {
                if (employeeIdsAlreadyLoaded.contains(emp.getEmployeeId())) {
                    continue;
                }

                Payroll payroll = payrollService.generateDraft(
                        emp.getEmployeeId(), periodStart, periodEnd, getProcessedBy());

                // A contractual employee whose contract does not overlap this
                // cutoff is intentionally excluded from this payroll period.
                if (payroll != null) {
                    payroll.setEmployeeName(emp.getFullName());
                    payroll.setPosition(emp.getPosition());
                    payrolls.add(payroll);
                    employeeIdsAlreadyLoaded.add(emp.getEmployeeId());
                }
            }

            if (!payrolls.isEmpty()) {
                selectedPayroll = payrolls.get(0);
            }

            currentStep = 3;
            boolean hasUnreleasedPayroll = payrolls.stream()
                    .anyMatch(p -> !Payroll.STATUS_RELEASED.equals(p.getPayrollStatus()));
            boolean periodCompleted = periodEnd.isBefore(LocalDate.now());
            boolean inReleaseWindow = payrollService.isFinalizationWindow(periodStart, LocalDate.now());
            btnFinalize.setEnabled(hasUnreleasedPayroll && periodCompleted && inReleaseWindow);
            btnFinalize.setToolTipText(!periodCompleted
                    ? "Payroll can only be finalized after the selected period ends."
                    : !inReleaseWindow ? payrollService.finalizationWindowLabel(periodStart) : null);
            btnChangePeriod.setEnabled(true);

            refreshAll();

            if (payrolls.isEmpty()) {
                JOptionPane.showMessageDialog(this,
                        "No eligible active employees were found for this payroll period.",
                        "No Eligible Employees",
                        JOptionPane.INFORMATION_MESSAGE);
            }

        } catch (Exception ex) {
            showDatabaseError("Unable to load payroll data.", ex);
        }
    }

    private int getProcessedBy() {
        return user == null ? 0 : user.getUserId();
    }

    private void refreshAll() {
        updatePeriodLabel();
        rebuildStepper();
        refreshPayrollList();
        refreshDetail();
    }

    // CHANGE PERIOD

    private void changePeriod() {
        List<LocalDate[]> periods = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        LocalDate currentMonth = LocalDate.now().withDayOfMonth(1);
        for (int monthOffset = 0; monthOffset <= 11; monthOffset++) {
            LocalDate month = currentMonth.minusMonths(monthOffset);
            LocalDate firstStart = month.withDayOfMonth(1);
            LocalDate firstEnd = month.withDayOfMonth(15);
            LocalDate secondStart = month.withDayOfMonth(16);
            LocalDate secondEnd = month.withDayOfMonth(month.lengthOfMonth());
            periods.add(new LocalDate[]{secondStart, secondEnd});
            labels.add(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")) + " — 16th–" + month.lengthOfMonth());
            periods.add(new LocalDate[]{firstStart, firstEnd});
            labels.add(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")) + " — 1st–15th");
        }
        String[] choices = labels.toArray(new String[0]);
        String currentLabel = periodStart.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
                + (periodStart.getDayOfMonth() == 1 ? " — 1st–15th" : " — 16th–" + periodEnd.getDayOfMonth());
        String selected = (String) JOptionPane.showInputDialog(this,
                "Select a fixed semi-monthly payroll coverage period:",
                "Change Payroll Period", JOptionPane.QUESTION_MESSAGE,
                null, choices, labels.contains(currentLabel) ? currentLabel : choices[0]);
        if (selected == null) return;
        int index = labels.indexOf(selected);
        if (index < 0) return;
        periodStart = periods.get(index)[0];
        periodEnd = periods.get(index)[1];
        loadPayrollData();
    }

    // FINALIZE PAYROLL

    private void finalizePayroll() {
        if (payrolls.isEmpty()) {
            showValidationError("There are no payroll records to finalize.");
            return;
        }
        if (!periodEnd.isBefore(LocalDate.now())) {
            showValidationError("This payroll period has not fully ended. Finalization is available after "
                    + periodEnd.format(LONG_DATE) + ".");
            return;
        }
        if (!payrollService.isFinalizationWindow(periodStart, LocalDate.now())) {
            showValidationError(payrollService.finalizationWindowLabel(periodStart));
            return;
        }
        if (getProcessedBy() <= 0) {
            showValidationError("Your Payroll Clerk account could not be verified. Please log in again.");
            return;
        }

        int choice = JOptionPane.showConfirmDialog(
                this,
                "Finalize payroll for "
                + periodStart.format(DateTimeFormatter.ofPattern("MMMM d"))
                + " – " + periodEnd.format(LONG_DATE)
                + "?\n\nAll payroll rows and payslip records will be released together. "
                + "If any row fails, the entire batch will be rolled back.",
                "Confirm Payroll Finalization",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);

        if (choice != JOptionPane.YES_OPTION) {
            return;
        }

        btnFinalize.setEnabled(false);
        btnChangePeriod.setEnabled(false);

        try {
            int releasedCount = payrollService.finalizePayrollBatch(payrolls, getProcessedBy());

            currentStep = 4;
            refreshAll();

            JOptionPane.showMessageDialog(
                    this,
                    "Payroll batch finalization completed successfully.\n\n"
                    + "Newly released payrolls: " + releasedCount + "\n"
                    + "Payroll records in batch: " + payrolls.size() + "\n"
                    + "Payslip records verified: " + payrolls.size(),
                    "Payroll Finalized",
                    JOptionPane.INFORMATION_MESSAGE);

            loadPayrollData();

        } catch (Exception ex) {
            showDatabaseError(
                    "Payroll finalization failed. No changes from this batch were committed. "
                    + "Review the error and refresh before trying again.",
                    ex);
            loadPayrollData();
        }
    }

    // PAYSLIPS

    private void showPayslips() {
        try {
            List<Payslip> list = payslipDAO.getPayslips();

            String[] columns = {
                "Payslip ID",
                "Payroll ID",
                "Payslip Number",
                "Generated At",
                "File Path"
            };

            javax.swing.table.DefaultTableModel model =
                    new javax.swing.table.DefaultTableModel(columns, 0) {
                private static final long serialVersionUID = 1L;

                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

            for (Payslip p : list) {
                model.addRow(new Object[] {
                    p.getPayslipId(),
                    p.getPayrollId(),
                    p.getPayslipNumber(),
                    p.getGeneratedAt(),
                    p.getFilePath()
                });
            }

            JTable table = new JTable(model);
            table.setRowHeight(24);

            JScrollPane scroll = new JScrollPane(table);
            scroll.setPreferredSize(new Dimension(750, 350));

            JOptionPane.showMessageDialog(
                    this,
                    scroll,
                    "Generated Payslips",
                    JOptionPane.PLAIN_MESSAGE);

        } catch (Exception ex) {
            showDatabaseError("Unable to load payslips.", ex);
        }
    }

    // HELPERS

    private JLabel addLabel(
            JPanel parent,
            String text,
            int style,
            int size,
            Color color,
            int x,
            int y,
            int width,
            int height,
            int alignment) {

        JLabel label = new JLabel(text, alignment);
        label.setFont(new Font("SansSerif", style, size));
        label.setForeground(color);
        label.setBounds(x, y, width, height);
        parent.add(label);
        return label;
    }

    private BigDecimal amount(BigDecimal value) {
        return value == null
                ? BigDecimal.ZERO
                : value.setScale(2, RoundingMode.HALF_UP);
    }

    private String formatMoney(BigDecimal value) {
        DecimalFormat df = new DecimalFormat("#,##0.00");
        return PESO + df.format(amount(value));
    }

    private void showValidationError(String message) {
        JOptionPane.showMessageDialog(
                this,
                message,
                "Check your entry",
                JOptionPane.WARNING_MESSAGE);
    }

    private void showDatabaseError(String message, Exception ex) {
        ex.printStackTrace();

        JOptionPane.showMessageDialog(
                this,
                message + "\n\n" + ex.getMessage(),
                "Payroll Database Error",
                JOptionPane.ERROR_MESSAGE);
    }

    // ROUNDED PANEL

    private static class RoundedPanel extends JPanel {

        private static final long serialVersionUID = 1L;

        private final int radius;
        private final Color backgroundColor;

        RoundedPanel(int radius, Color backgroundColor) {
            this.radius = radius;
            this.backgroundColor = backgroundColor;
            setLayout(null);
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();

            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);

            g2.setColor(backgroundColor);
            g2.fillRoundRect(
                    0, 0,
                    getWidth(),
                    getHeight(),
                    radius,
                    radius);

            g2.dispose();
            super.paintComponent(g);
        }
    }
}