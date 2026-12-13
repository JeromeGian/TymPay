package ui;

import java.awt.Color;
import java.awt.Font;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import model.Employee;
import service.EmployeePayslipService;
import dao.EmployeePayslipDAO.PayslipRecord;

public class EmployeePayslipPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final Color BG = new Color(238, 243, 246);
    private static final Color TEXT = new Color(25, 25, 25);
    private static final Color MUTED = new Color(125, 125, 125);
    private static final Color DIVIDER = new Color(205, 205, 205);

    private static final DateTimeFormatter PERIOD_DATE_FORMAT =
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH);

    private static final DecimalFormat MONEY_FORMAT =
            new DecimalFormat("₱#,##0.00;−₱#,##0.00");

    private final Employee employee;

    private final EmployeePayslipService payslipService =
            new EmployeePayslipService();

    private JLabel lblPayPeriodValue;
    private JLabel lblWorkedDaysValue;
    private JLabel lblEmployeeNameValue;
    private JLabel lblPositionValue;
    private JLabel lblEmploymentTypeValue;

    private JLabel lblBasicPayValue;
    private JLabel lblOvertimeValue;
    private JLabel lblPremiumPayValue;
    private JLabel lblGrossPayValue;
    private JLabel lblTotalDeductionsValue;
    private JLabel lblNetPayValue;
    private JLabel lblDataMessage;

    private final Map<String, JLabel> deductionValueLabels =
            new LinkedHashMap<String, JLabel>();

    public EmployeePayslipPanel(Employee employee) {

        this.employee = employee;

        setBackground(BG);
        setLayout(null);
        setPreferredSize(new java.awt.Dimension(810, 600));

        initPayslipCard();
        initializeEmployeeInformation();
        clearPayslip();

        loadPayslipFromDatabase();
    }

    private void initPayslipCard() {

        RoundedPanel card = new RoundedPanel(18, Color.WHITE);
        card.setBounds(30, 16, 750, 566);
        add(card);

        JLabel lblTitle = new JLabel("Payslip", SwingConstants.CENTER);
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 18));
        lblTitle.setForeground(Color.BLACK);
        lblTitle.setBounds(0, 12, 750, 26);
        card.add(lblTitle);

        addMetaLabel(card, "Pay Period:", 24, 55, 100);
        lblPayPeriodValue = addMetaValue(card, "—", 116, 55, 235);

        addMetaLabel(card, "Worked Days:", 24, 75, 100);
        lblWorkedDaysValue = addMetaValue(card, "—", 116, 75, 235);

        addMetaLabel(card, "Employee Name:", 390, 55, 110);
        lblEmployeeNameValue = addMetaValue(card, "—", 505, 55, 220);

        addMetaLabel(card, "Position:", 390, 75, 110);
        lblPositionValue = addMetaValue(card, "—", 505, 75, 220);

        addMetaLabel(card, "Type of employee:", 390, 95, 110);
        lblEmploymentTypeValue =
                addMetaValue(card, "—", 505, 95, 220);

        lblDataMessage = new JLabel(
            "Payslip details will appear here once a payroll record has been released."
        );

        lblDataMessage.setFont(
            new Font("SansSerif", Font.ITALIC, 10)
        );
        lblDataMessage.setForeground(MUTED);
        lblDataMessage.setBounds(24, 113, 700, 16);
        card.add(lblDataMessage);

        addSectionHeading(card, "Earnings", 137);
        addDivider(card, 164);

        lblBasicPayValue = addAmountRow(card, "Basic Pay", 176, false);
        lblOvertimeValue = addAmountRow(card, "Overtime", 198, false);
        lblPremiumPayValue = addAmountRow(card, "Holiday / Rest-day Premium", 220, false);
        lblGrossPayValue = addAmountRow(card, "Gross Pay", 244, true);

        addSectionHeading(card, "Deductions", 272);
        addDivider(card, 294);

        addDeductionRow(card, "Late / Undertime", 302);
        addDeductionRow(card, "SSS", 322);
        addDeductionRow(card, "PhilHealth", 342);
        addDeductionRow(card, "Pag-IBIG", 362);
        addDeductionRow(card, "Withholding Tax (estimate)", 382);
        addDeductionRow(card, "Other Deductions", 402);

        lblTotalDeductionsValue =
                addAmountRow(card, "Total deductions", 425, true);

        addDivider(card, 450);

        lblNetPayValue = addAmountRow(card, "Net Pay", 458, true);
        lblNetPayValue.setFont(
            new Font("SansSerif", Font.BOLD, 12)
        );

        addSignatureArea(card, "Employer Signature", 72, 510, 270);
        addSignatureArea(card, "Employee Signature", 408, 510, 270);
    }

    private void initializeEmployeeInformation() {

        if (employee == null) {
            lblEmployeeNameValue.setText("—");
            lblEmploymentTypeValue.setText("—");
            return;
        }

        String firstName = safe(employee.getFirstName());
        String lastName = safe(employee.getLastName());

        String displayName;

        if ("—".equals(firstName) && "—".equals(lastName)) {
            displayName = "—";
        } else if ("—".equals(lastName)) {
            displayName = firstName;
        } else if ("—".equals(firstName)) {
            displayName = lastName;
        } else {
            displayName = lastName + ", " + firstName;
        }

        lblEmployeeNameValue.setText(displayName);

        String employmentStatus =
                safe(employee.getEmploymentStatus());

        if ("Regular".equalsIgnoreCase(employmentStatus)) {
            lblEmploymentTypeValue.setText("Regular Employee");
        } else if ("Contractual".equalsIgnoreCase(employmentStatus)) {
            lblEmploymentTypeValue.setText("Contractual Employee");
        } else {
            lblEmploymentTypeValue.setText(employmentStatus);
        }

        lblPositionValue.setText(safe(employee.getPosition()));
    }

    // DATABASE INTEGRATION

    private void loadPayslipFromDatabase() {

        if (employee == null || employee.getEmployeeId() <= 0) {
            lblDataMessage.setText(
                "Employee information is unavailable."
            );
            lblDataMessage.setVisible(true);
            return;
        }

        try {

            PayslipRecord record =
                payslipService.getLatestReleasedPayslip(
                    employee.getEmployeeId()
                );

            if (record == null) {
                clearPayslip();
                return;
            }

            Map<String, BigDecimal> deductions =
                    record.deductions;

            setPayslipData(
                record.payPeriodStart == null
                    ? null : record.payPeriodStart.toLocalDate(),

                record.payPeriodEnd == null
                    ? null : record.payPeriodEnd.toLocalDate(),

                record.workedDays,

                record.position,

                record.basicPay,
                record.overtimePay,
                record.premiumPay,
                record.grossPay,

                deductions,

                record.totalDeductions,
                record.netPay
            );

        } catch (Exception ex) {

            ex.printStackTrace();

            clearPayslip();

            lblDataMessage.setText(
                "Unable to load payslip. Please try again later."
            );

            lblDataMessage.setVisible(true);
        }
    }

    // DISPLAY PAYSLIP DATA

    /** Backward-compatible hand-off for callers that do not provide premium earnings. */
    public void setPayslipData(
            LocalDate cutoffStart,
            LocalDate cutoffEnd,
            int workedDays,
            String position,
            BigDecimal basicPay,
            BigDecimal overtimePay,
            BigDecimal grossPay,
            Map<String, BigDecimal> deductions,
            BigDecimal totalDeductions,
            BigDecimal netPay) {
        setPayslipData(cutoffStart, cutoffEnd, workedDays, position, basicPay,
                overtimePay, BigDecimal.ZERO, grossPay, deductions, totalDeductions, netPay);
    }

    public void setPayslipData(
            LocalDate cutoffStart,
            LocalDate cutoffEnd,
            int workedDays,
            String position,
            BigDecimal basicPay,
            BigDecimal overtimePay,
            BigDecimal premiumPay,
            BigDecimal grossPay,
            Map<String, BigDecimal> deductions,
            BigDecimal totalDeductions,
            BigDecimal netPay) {

        lblPayPeriodValue.setText(
            formatPayPeriod(cutoffStart, cutoffEnd)
        );

        lblWorkedDaysValue.setText(
            workedDays < 0 ? "—" : String.valueOf(workedDays)
        );

        lblPositionValue.setText(
            safe(position)
        );

        lblBasicPayValue.setText(formatMoney(basicPay));
        lblOvertimeValue.setText(formatMoney(overtimePay));
        lblPremiumPayValue.setText(formatMoney(premiumPay));
        lblGrossPayValue.setText(formatMoney(grossPay));

        lblTotalDeductionsValue.setText(
            formatMoney(totalDeductions)
        );

        lblNetPayValue.setText(formatMoney(netPay));

        for (JLabel valueLabel : deductionValueLabels.values()) {
            valueLabel.setText("—");
        }

        BigDecimal otherDeductions = BigDecimal.ZERO;

        if (deductions != null) {

            for (Map.Entry<String, BigDecimal> entry :
                    deductions.entrySet()) {

                String key = normalize(entry.getKey());

                JLabel target = findDeductionLabel(key);

                if (target != null) {

                    target.setText(formatMoney(entry.getValue()));

                } else if (entry.getValue() != null) {

                    otherDeductions =
                        otherDeductions.add(entry.getValue());
                }
            }
        }

        JLabel otherLabel =
            deductionValueLabels.get(normalize("Other Deductions"));

        if (otherLabel != null &&
                otherDeductions.compareTo(BigDecimal.ZERO) > 0) {

            otherLabel.setText(formatMoney(otherDeductions));
        }

        lblDataMessage.setVisible(false);

        revalidate();
        repaint();
    }

    public void clearPayslip() {

        lblPayPeriodValue.setText("—");
        lblWorkedDaysValue.setText("—");
        lblPositionValue.setText("—");

        lblBasicPayValue.setText("—");
        lblOvertimeValue.setText("—");
        lblPremiumPayValue.setText("—");
        lblGrossPayValue.setText("—");

        lblTotalDeductionsValue.setText("—");
        lblNetPayValue.setText("—");

        for (JLabel valueLabel : deductionValueLabels.values()) {
            valueLabel.setText("—");
        }

        lblDataMessage.setText(
            "Payslip details will appear here once a payroll record has been released."
        );

        lblDataMessage.setVisible(true);

        initializeEmployeeInformation();

        revalidate();
        repaint();
    }

    private JLabel findDeductionLabel(String normalizedKey) {

        if (normalizedKey.contains("late") ||
                normalizedKey.contains("undertime")) {

            return deductionValueLabels.get(
                normalize("Late / Undertime")
            );
        }

        if (normalizedKey.contains("sss")) {
            return deductionValueLabels.get(normalize("SSS"));
        }

        if (normalizedKey.contains("philhealth")) {
            return deductionValueLabels.get(normalize("PhilHealth"));
        }

        if (normalizedKey.contains("pagibig")) {
            return deductionValueLabels.get(normalize("Pag-IBIG"));
        }

        if (normalizedKey.contains("withholding") ||
                normalizedKey.contains("tax")) {

            return deductionValueLabels.get(
                normalize("Withholding Tax (estimate)")
            );
        }

        return null;
    }

    // UI HELPERS

    private void addMetaLabel(
            JPanel parent, String text,
            int x, int y, int width) {

        JLabel label = new JLabel(text);
        label.setFont(new Font("SansSerif", Font.PLAIN, 10));
        label.setForeground(TEXT);
        label.setBounds(x, y, width, 16);
        parent.add(label);
    }

    private JLabel addMetaValue(
            JPanel parent, String text,
            int x, int y, int width) {

        JLabel label = new JLabel(text);
        label.setFont(new Font("SansSerif", Font.PLAIN, 10));
        label.setForeground(TEXT);
        label.setBounds(x, y, width, 16);
        parent.add(label);

        return label;
    }

    private void addSectionHeading(
            JPanel parent, String text, int y) {

        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(new Font("SansSerif", Font.BOLD, 15));
        label.setForeground(TEXT);
        label.setBounds(0, y, 750, 22);
        parent.add(label);
    }

    private void addDivider(JPanel parent, int y) {

        JPanel line = new JPanel();
        line.setBackground(DIVIDER);
        line.setBounds(20, y, 710, 1);
        parent.add(line);
    }

    private JLabel addAmountRow(
            JPanel parent, String labelText,
            int y, boolean bold) {

        Font font = new Font(
            "SansSerif",
            bold ? Font.BOLD : Font.PLAIN,
            11
        );

        JLabel label = new JLabel(labelText);
        label.setFont(font);
        label.setForeground(TEXT);
        label.setBounds(30, y, 300, 19);
        parent.add(label);

        JLabel value = new JLabel("—", SwingConstants.RIGHT);
        value.setFont(font);
        value.setForeground(TEXT);
        value.setBounds(570, y, 145, 19);
        parent.add(value);

        return value;
    }

    private void addDeductionRow(
            JPanel parent, String deductionName, int y) {

        JLabel label = new JLabel(deductionName);
        label.setFont(new Font("SansSerif", Font.PLAIN, 10));
        label.setForeground(TEXT);
        label.setBounds(30, y, 350, 18);
        parent.add(label);

        JLabel value = new JLabel("—", SwingConstants.RIGHT);
        value.setFont(new Font("SansSerif", Font.PLAIN, 10));
        value.setForeground(TEXT);
        value.setBounds(570, y, 145, 18);
        parent.add(value);

        deductionValueLabels.put(
            normalize(deductionName), value
        );
    }

    private void addSignatureArea(
            JPanel parent, String text,
            int x, int y, int width) {

        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(new Font("SansSerif", Font.PLAIN, 10));
        label.setForeground(TEXT);
        label.setBounds(x, y, width, 18);
        parent.add(label);

        JPanel line = new JPanel();
        line.setBackground(DIVIDER);
        line.setBounds(x, y + 39, width, 1);
        parent.add(line);
    }

    private String formatPayPeriod(
            LocalDate start, LocalDate end) {

        if (start == null || end == null) {
            return "—";
        }

        return start.format(PERIOD_DATE_FORMAT)
                + " - "
                + end.format(PERIOD_DATE_FORMAT);
    }

    private String formatMoney(BigDecimal amount) {

        if (amount == null) {
            return "—";
        }

        synchronized (MONEY_FORMAT) {
            return MONEY_FORMAT.format(amount);
        }
    }

    private String safe(String value) {

        return value == null || value.trim().isEmpty()
                ? "—" : value.trim();
    }

    private String normalize(String value) {

        return value == null
                ? ""
                : value.toLowerCase(Locale.ENGLISH)
                       .replaceAll("[^a-z0-9]", "");
    }
}
