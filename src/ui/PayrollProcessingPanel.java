package ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;

import model.Payroll;
import model.User;

/** Payroll processing panel: review every employee's computed pay, then finalize the period. */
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
    private static final String DASH = " \u2013 ";

    private static final DateTimeFormatter INPUT_DATE_FORMAT =
            DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter LONG_DATE_FORMAT =
            DateTimeFormatter.ofPattern("MMMM d", Locale.ENGLISH);
    private static final DateTimeFormatter LONG_DATE_YEAR_FORMAT =
            DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT_DATE_FORMAT =
            DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);

    private static final int TOTAL_STEPS = 4;

    private final MainFrame mainFrame;
    private final User user;

    // These records are kept in memory for this screen only.
    // Replace this list with PayrollDAO calls when the MySQL table is ready.
    private final List<Payroll> payrolls = new ArrayList<Payroll>();
    private Payroll selectedPayroll;

    private LocalDate periodStart = LocalDate.of(2026, 11, 16);
    private LocalDate periodEnd = LocalDate.of(2026, 11, 30);

    // 1 = Pay period, 2 = Computation, 3 = Review, 4 = Finalize. 5 means every step is done.
    private int currentStep = 3;

    private JLabel lblPeriod;
    private JButton btnFinalize;
    private JButton btnChangePeriod;
    private JPanel stepperCard;
    private JPanel payrollListPanel;
    private JPanel detailPanel;
    private JLabel lblShowing;
    private JLabel lblTotalGross;
    private JLabel lblTotalDeductions;
    private JLabel lblTotalNet;

    public PayrollProcessingPanel(MainFrame mainFrame, User user) {
        this.mainFrame = mainFrame;
        this.user = user;

        setBackground(BG);
        setLayout(null);

        loadSamplePayrolls();

        initSidebar();
        initPayrollPage();

        selectedPayroll = payrolls.isEmpty() ? null : payrolls.get(0);
        refreshPayrollList();
        refreshDetail();
    }

    // ------------------------------------------------------------------
    // Sample data (placeholder until PayrollDAO exists)
    // ------------------------------------------------------------------

    private void loadSamplePayrolls() {
        payrolls.add(samplePayroll(1, "Tadina, Beatrice", "Accounting Staff",
                "14200.00", "1137.00", "762.50", "383.43", "100.00", "551.19", "617.00"));
        payrolls.add(samplePayroll(2, "Torres, Krizel", "Sales Associate",
                "13500.00", "0.00", "675.00", "337.50", "100.00", "410.00", "0.00"));
        payrolls.add(samplePayroll(3, "Lambio, Jerome", "IT Support",
                "16800.00", "1260.00", "840.00", "420.00", "100.00", "690.25", "0.00"));
        payrolls.add(samplePayroll(4, "Festijo, Alissandra", "HR Staff",
                "15000.00", "0.00", "750.00", "375.00", "100.00", "520.80", "250.00"));
        payrolls.add(samplePayroll(5, "Encarnacion, Adrienne", "Accounting Staff",
                "14200.00", "800.00", "710.00", "355.00", "100.00", "480.10", "0.00"));
        payrolls.add(samplePayroll(6, "Alcantara, Kent", "Warehouse Staff",
                "12400.00", "2100.00", "620.00", "310.00", "100.00", "360.40", "400.00"));
        payrolls.add(samplePayroll(7, "Ong, Jeo", "Sales Associate",
                "12900.00", "0.00", "645.00", "322.50", "100.00", "330.00", "0.00"));
    }

    private Payroll samplePayroll(int id, String name, String position, String basic, String overtime,
            String sss, String philhealth, String pagibig, String tax, String late) {
        Payroll p = new Payroll();
        p.setPayrollId(id);
        p.setEmployeeId(id);
        p.setEmployeeName(name);
        p.setPosition(position);
        p.setPayPeriodStart(periodStart);
        p.setPayPeriodEnd(periodEnd);
        p.setBasicPay(new BigDecimal(basic));
        p.setOvertimePay(new BigDecimal(overtime));
        p.setSssContribution(new BigDecimal(sss));
        p.setPhilhealthContribution(new BigDecimal(philhealth));
        p.setPagibigContribution(new BigDecimal(pagibig));
        p.setWithholdingTax(new BigDecimal(tax));
        p.setLateAbsenceDeduction(new BigDecimal(late));
        return p;
    }

    // ------------------------------------------------------------------
    // Sidebar
    // ------------------------------------------------------------------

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

        JLabel lblPortal = new JLabel("Payroll portal");
        lblPortal.setFont(new Font("SansSerif", Font.PLAIN, 13));
        lblPortal.setForeground(Color.WHITE);
        lblPortal.setBounds(25, 54, 150, 20);
        sidebar.add(lblPortal);

        JButton btnProcessing = navButton("Payroll Processing", 140);
        btnProcessing.setBackground(NAVY_LIGHT);
        btnProcessing.setOpaque(true);
        btnProcessing.setContentAreaFilled(true);
        sidebar.add(btnProcessing);

        JButton btnPayslips = navButton("Payslips", 184);
        btnPayslips.addActionListener(e -> showNotReady("Payslips"));
        sidebar.add(btnPayslips);

        RoundedPanel userBox = new RoundedPanel(10, NAVY_LIGHT);
        userBox.setBounds(10, 516, 170, 36);
        sidebar.add(userBox);

        JLabel lblAvatar = new JLabel("PC", SwingConstants.CENTER) {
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
        lblAvatar.setFont(new Font("SansSerif", Font.BOLD, 10));
        lblAvatar.setForeground(Color.WHITE);
        lblAvatar.setBounds(6, 4, 28, 28);
        userBox.add(lblAvatar);

        JLabel lblClerk = new JLabel("Payroll Clerk");
        lblClerk.setFont(new Font("SansSerif", Font.BOLD, 12));
        lblClerk.setForeground(Color.WHITE);
        lblClerk.setBounds(42, 2, 120, 16);
        userBox.add(lblClerk);

        JLabel lblLogout = new JLabel("Log out");
        lblLogout.setFont(new Font("SansSerif", Font.PLAIN, 11));
        lblLogout.setForeground(Color.WHITE);
        lblLogout.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        lblLogout.setBounds(42, 17, 120, 14);
        lblLogout.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                mainFrame.showLogin();
            }
        });
        userBox.add(lblLogout);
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

    // ------------------------------------------------------------------
    // Page layout
    // ------------------------------------------------------------------

    private void initPayrollPage() {
        JLabel lblTitle = new JLabel("Payroll processing");
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 34));
        lblTitle.setForeground(Color.BLACK);
        lblTitle.setBounds(212, 24, 480, 42);
        add(lblTitle);

        lblPeriod = new JLabel();
        lblPeriod.setFont(new Font("SansSerif", Font.PLAIN, 14));
        lblPeriod.setForeground(MUTED);
        lblPeriod.setBounds(214, 68, 500, 22);
        add(lblPeriod);

        btnChangePeriod = new JButton("Change period");
        btnChangePeriod.setFont(new Font("SansSerif", Font.BOLD, 11));
        btnChangePeriod.setForeground(TEXT);
        btnChangePeriod.setBackground(Color.WHITE);
        btnChangePeriod.setOpaque(true);
        btnChangePeriod.setBorder(BorderFactory.createLineBorder(TEXT));
        btnChangePeriod.setFocusPainted(false);
        btnChangePeriod.setBounds(722, 34, 118, 30);
        btnChangePeriod.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnChangePeriod.addActionListener(e -> changePeriod());
        add(btnChangePeriod);

        btnFinalize = new JButton("Finalize payroll");
        btnFinalize.setFont(new Font("SansSerif", Font.BOLD, 11));
        btnFinalize.setForeground(Color.WHITE);
        btnFinalize.setBackground(GREEN);
        btnFinalize.setOpaque(true);
        btnFinalize.setBorderPainted(false);
        btnFinalize.setFocusPainted(false);
        btnFinalize.setBounds(850, 34, 135, 30);
        btnFinalize.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnFinalize.addActionListener(e -> finalizePayroll());
        add(btnFinalize);

        updatePeriodLabel();
        initStepperCard();
        initPayrollTableCard();
        initDetailCard();
    }

    private void updatePeriodLabel() {
        lblPeriod.setText("Pay period: " + periodStart.format(LONG_DATE_FORMAT) + DASH
                + periodEnd.format(LONG_DATE_YEAR_FORMAT));
    }

    // ------------------------------------------------------------------
    // Step indicator
    // ------------------------------------------------------------------

    private void initStepperCard() {
        stepperCard = new RoundedPanel(18, Color.WHITE);
        stepperCard.setBounds(210, 104, 775, 52);
        add(stepperCard);
        rebuildStepper();
    }

    private void rebuildStepper() {
        stepperCard.removeAll();

        String[] titles = { "Pay period", "Computation", "Review", "Finalize" };
        String[] subtitles = {
                periodStart.format(SHORT_DATE_FORMAT) + DASH + periodEnd.format(SHORT_DATE_FORMAT),
                "Gross, deductions, etc.",
                "Check every record",
                "Generate payslips"
        };

        int stepWidth = 775 / TOTAL_STEPS;
        for (int i = 0; i < TOTAL_STEPS; i++) {
            int stepNumber = i + 1;
            int x = i * stepWidth;

            int state = StepBadge.TODO;
            if (stepNumber < currentStep) {
                state = StepBadge.DONE;
            } else if (stepNumber == currentStep) {
                state = StepBadge.CURRENT;
            }

            StepBadge badge = new StepBadge(stepNumber, state);
            badge.setBounds(x + 14, 13, 26, 26);
            stepperCard.add(badge);

            JLabel lblStepTitle = new JLabel(titles[i]);
            lblStepTitle.setFont(new Font("SansSerif", Font.BOLD, 12));
            lblStepTitle.setForeground(TEXT);
            lblStepTitle.setBounds(x + 48, 8, 140, 18);
            stepperCard.add(lblStepTitle);

            JLabel lblStepSubtitle = new JLabel(subtitles[i]);
            lblStepSubtitle.setFont(new Font("SansSerif", Font.PLAIN, 10));
            lblStepSubtitle.setForeground(MUTED);
            lblStepSubtitle.setBounds(x + 48, 26, 140, 16);
            stepperCard.add(lblStepSubtitle);
        }

        stepperCard.revalidate();
        stepperCard.repaint();
    }

    /** Round badge for the step indicator: green check, navy current number, or outlined number. */
    private static class StepBadge extends JLabel {
        private static final long serialVersionUID = 1L;

        static final int DONE = 0;
        static final int CURRENT = 1;
        static final int TODO = 2;

        private final int state;

        StepBadge(int number, int state) {
            super(state == DONE ? "" : String.valueOf(number), SwingConstants.CENTER);
            this.state = state;
            setFont(new Font("SansSerif", Font.BOLD, 12));
            setForeground(state == TODO ? NAVY : Color.WHITE);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            if (state == DONE) {
                g2.setColor(GREEN);
                g2.fillOval(0, 0, w - 1, h - 1);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine((int) (w * 0.28), (int) (h * 0.52), (int) (w * 0.43), (int) (h * 0.68));
                g2.drawLine((int) (w * 0.43), (int) (h * 0.68), (int) (w * 0.72), (int) (h * 0.34));
            } else if (state == CURRENT) {
                g2.setColor(NAVY);
                g2.fillOval(0, 0, w - 1, h - 1);
            } else {
                g2.setColor(NAVY);
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawOval(1, 1, w - 3, h - 3);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // ------------------------------------------------------------------
    // Employee payroll table
    // ------------------------------------------------------------------

    private void initPayrollTableCard() {
        RoundedPanel card = new RoundedPanel(18, Color.WHITE);
        card.setBounds(210, 168, 490, 408);
        add(card);

        addLabel(card, "Employee", Font.BOLD, 11, TEXT, 16, 10, 170, 18, SwingConstants.LEFT);
        addLabel(card, "Gross", Font.BOLD, 11, TEXT, 190, 10, 90, 18, SwingConstants.RIGHT);
        addLabel(card, "Deductions", Font.BOLD, 11, TEXT, 285, 10, 90, 18, SwingConstants.RIGHT);
        addLabel(card, "Net pay", Font.BOLD, 11, TEXT, 380, 10, 94, 18, SwingConstants.RIGHT);

        JPanel divider = new JPanel();
        divider.setBackground(LINE);
        divider.setBounds(0, 37, 490, 1);
        card.add(divider);

        payrollListPanel = new JPanel();
        payrollListPanel.setBackground(Color.WHITE);
        payrollListPanel.setLayout(new BoxLayout(payrollListPanel, BoxLayout.Y_AXIS));

        JScrollPane scrollPane = new JScrollPane(payrollListPanel);
        scrollPane.setBounds(0, 38, 490, 328);
        scrollPane.setBorder(null);
        scrollPane.getViewport().setBackground(Color.WHITE);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        card.add(scrollPane);

        RoundedPanel footer = new RoundedPanel(10, FOOTER_BG);
        footer.setBounds(10, 372, 470, 30);
        card.add(footer);

        lblShowing = addLabel(footer, "", Font.PLAIN, 10, MUTED, 10, 7, 165, 16, SwingConstants.LEFT);
        lblTotalGross = addTotalColumn(footer, "Total gross", 180, 90);
        lblTotalDeductions = addTotalColumn(footer, "Total deductions", 275, 90);
        lblTotalNet = addTotalColumn(footer, "Total net pay", 370, 92);
    }

    private JLabel addTotalColumn(JPanel footer, String caption, int x, int width) {
        addLabel(footer, caption, Font.PLAIN, 9, MUTED, x, 2, width, 11, SwingConstants.RIGHT);
        return addLabel(footer, "", Font.BOLD, 10, TEXT, x, 13, width, 14, SwingConstants.RIGHT);
    }

    private void refreshPayrollList() {
        payrollListPanel.removeAll();

        BigDecimal totalGross = BigDecimal.ZERO;
        BigDecimal totalDeductions = BigDecimal.ZERO;
        BigDecimal totalNet = BigDecimal.ZERO;

        for (Payroll payroll : payrolls) {
            payrollListPanel.add(createPayrollRow(payroll));
            totalGross = totalGross.add(safeAmount(payroll.getGrossPay()));
            totalDeductions = totalDeductions.add(safeAmount(payroll.getTotalDeductions()));
            totalNet = totalNet.add(safeAmount(payroll.getNetPay()));
        }

        // In the final version this can read "Showing 7 of 48 employees" once the list is paged from MySQL.
        lblShowing.setText("Showing " + payrolls.size() + " of " + payrolls.size() + " employees");
        lblTotalGross.setText(formatMoney(totalGross));
        lblTotalDeductions.setText(formatMoney(totalDeductions));
        lblTotalNet.setText(formatMoney(totalNet));

        payrollListPanel.revalidate();
        payrollListPanel.repaint();
    }

    private JPanel createPayrollRow(final Payroll payroll) {
        JPanel row = new JPanel(null);
        boolean selected = payroll == selectedPayroll;
        row.setBackground(selected ? SELECTED_ROW : Color.WHITE);
        row.setPreferredSize(new Dimension(470, 34));
        row.setMinimumSize(new Dimension(470, 34));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        addLabel(row, payroll.getEmployeeName(), Font.BOLD, 11, TEXT, 16, 8, 170, 18, SwingConstants.LEFT);
        addLabel(row, formatMoney(payroll.getGrossPay()), Font.PLAIN, 11, TEXT, 190, 8, 90, 18, SwingConstants.RIGHT);
        addLabel(row, formatMoney(payroll.getTotalDeductions()), Font.PLAIN, 11, TEXT, 285, 8, 90, 18,
                SwingConstants.RIGHT);
        addLabel(row, formatMoney(payroll.getNetPay()), Font.PLAIN, 11, TEXT, 380, 8, 78, 18, SwingConstants.RIGHT);

        JPanel rowDivider = new JPanel();
        rowDivider.setBackground(LINE);
        rowDivider.setBounds(0, 33, 490, 1);
        row.add(rowDivider);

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

    // ------------------------------------------------------------------
    // Selected employee breakdown
    // ------------------------------------------------------------------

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
            addLabel(detailPanel, "Select an employee to see the breakdown.", Font.PLAIN, 12, MUTED,
                    18, 180, 240, 20, SwingConstants.CENTER);
        } else {
            Payroll p = selectedPayroll;

            addLabel(detailPanel, p.getPosition(), Font.PLAIN, 11, MUTED, 18, 16, 240, 16, SwingConstants.LEFT);
            addLabel(detailPanel, p.getEmployeeName(), Font.BOLD, 15, TEXT, 18, 32, 240, 22, SwingConstants.LEFT);

            int y = 62;
            y = addSectionLabel("Earnings", y);
            y = addAmountRow("Basic pay", p.getBasicPay(), y, true, false);
            y = addAmountRow("Overtime pay", p.getOvertimePay(), y, true, false);
            y = addDivider(y);
            y = addAmountRow("Gross pay", p.getGrossPay(), y, false, true);

            y += 4;
            y = addSectionLabel("Deductions", y);
            y = addAmountRow("SSS", p.getSssContribution(), y, true, false);
            y = addAmountRow("PhilHealth", p.getPhilhealthContribution(), y, true, false);
            y = addAmountRow("Pag-IBIG", p.getPagibigContribution(), y, true, false);
            y = addAmountRow("Withholding tax", p.getWithholdingTax(), y, true, false);
            y = addAmountRow("Late and absences", p.getLateAbsenceDeduction(), y, true, false);
            y = addDivider(y);
            addAmountRow("Total deductions", p.getTotalDeductions(), y, false, true);

            RoundedPanel netPayBox = new RoundedPanel(12, MINT);
            netPayBox.setBounds(12, 340, 249, 48);
            detailPanel.add(netPayBox);
            addLabel(netPayBox, "Net pay", Font.BOLD, 13, TEXT, 14, 14, 80, 20, SwingConstants.LEFT);
            addLabel(netPayBox, formatMoney(p.getNetPay()), Font.BOLD, 14, TEXT, 90, 14, 145, 20,
                    SwingConstants.RIGHT);
        }

        detailPanel.revalidate();
        detailPanel.repaint();
    }

    private int addSectionLabel(String text, int y) {
        addLabel(detailPanel, text, Font.PLAIN, 11, MUTED, 18, y, 240, 18, SwingConstants.LEFT);
        return y + 20;
    }

    private int addAmountRow(String labelText, BigDecimal amount, int y, boolean indented, boolean bold) {
        int style = bold ? Font.BOLD : Font.PLAIN;
        int labelX = indented ? 28 : 18;
        addLabel(detailPanel, labelText, style, 11, TEXT, labelX, y, 130, 18, SwingConstants.LEFT);
        addLabel(detailPanel, formatMoney(amount), style, 11, TEXT, 150, y, 105, 18, SwingConstants.RIGHT);
        return y + 20;
    }

    private int addDivider(int y) {
        JPanel line = new JPanel();
        line.setBackground(TEXT);
        line.setBounds(18, y + 2, 237, 1);
        detailPanel.add(line);
        return y + 6;
    }

    // ------------------------------------------------------------------
    // Actions
    // ------------------------------------------------------------------

    private void changePeriod() {
        String startText = JOptionPane.showInputDialog(this, "New period start date (MM/DD/YYYY):",
                "Change pay period", JOptionPane.PLAIN_MESSAGE);
        if (startText == null) {
            return;
        }
        String endText = JOptionPane.showInputDialog(this, "New period end date (MM/DD/YYYY):",
                "Change pay period", JOptionPane.PLAIN_MESSAGE);
        if (endText == null) {
            return;
        }

        try {
            LocalDate newStart = LocalDate.parse(startText.trim(), INPUT_DATE_FORMAT);
            LocalDate newEnd = LocalDate.parse(endText.trim(), INPUT_DATE_FORMAT);

            if (newEnd.isBefore(newStart)) {
                showValidationError("The period end date cannot be earlier than the start date.");
                return;
            }

            periodStart = newStart;
            periodEnd = newEnd;
            for (Payroll payroll : payrolls) {
                payroll.setPayPeriodStart(newStart);
                payroll.setPayPeriodEnd(newEnd);
            }

            // Amounts are not recomputed yet. That will come from the payroll service and DAO.
            updatePeriodLabel();
            rebuildStepper();
        } catch (DateTimeParseException ex) {
            showValidationError("Please check the date (MM/DD/YYYY).\nExample: 12/15/2026.");
        }
    }

    private void finalizePayroll() {
        int choice = JOptionPane.showConfirmDialog(this,
                "Finalize payroll for " + periodStart.format(LONG_DATE_FORMAT) + DASH
                        + periodEnd.format(LONG_DATE_YEAR_FORMAT) + "?\nThis cannot be undone from this screen.",
                "Finalize payroll", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        for (Payroll payroll : payrolls) {
            payroll.setPayrollStatus(Payroll.STATUS_FINALIZED);
            payroll.setDateProcessed(now);
            if (user != null) {
                payroll.setProcessedBy(user.getUserId());
            }
        }

        currentStep = TOTAL_STEPS + 1;
        rebuildStepper();
        btnFinalize.setEnabled(false);
        btnChangePeriod.setEnabled(false);

        JOptionPane.showMessageDialog(this,
                "Payroll marked as FINALIZED for this session.\n"
                + "It has not yet been saved to MySQL and payslips have not been generated.",
                "Payroll finalized", JOptionPane.INFORMATION_MESSAGE);
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private JLabel addLabel(JPanel parent, String text, int style, int size, Color color,
            int x, int y, int width, int height, int alignment) {
        JLabel label = new JLabel(text, alignment);
        label.setFont(new Font("SansSerif", style, size));
        label.setForeground(color);
        label.setBounds(x, y, width, height);
        parent.add(label);
        return label;
    }

    private BigDecimal safeAmount(BigDecimal value) {
        return Objects.requireNonNullElse(value, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    private String formatMoney(BigDecimal amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ENGLISH);
        DecimalFormat df = new DecimalFormat("#,##0.00", symbols);
        return PESO + df.format(safeAmount(amount));
    }

    private void showValidationError(String message) {
        JOptionPane.showMessageDialog(this, message, "Check your entry", JOptionPane.WARNING_MESSAGE);
    }

    private void showNotReady(String page) {
        JOptionPane.showMessageDialog(this, page + " page is not implemented yet.");
    }
}
