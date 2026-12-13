package model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Represents one employee's payroll record for one pay period.
 * Gross pay, total deductions, and net pay are computed dynamically from the
 * underlying BigDecimal amounts so they stay in sync.
 */
public class Payroll {

    // Keep these values identical to the payroll_status ENUM in SCHEMA.sql.
    public static final String STATUS_DRAFT = "Draft";
    public static final String STATUS_PROCESSED = "Processed";
    public static final String STATUS_RELEASED = "Released";

    /**
     * Backward-compatible alias for older UI code. New code should use
     * STATUS_RELEASED because the database stores the value "Released".
     */
    @Deprecated
    public static final String STATUS_FINALIZED = STATUS_RELEASED;

    public static boolean isKnownStatus(String status) {
        return STATUS_DRAFT.equals(status)
                || STATUS_PROCESSED.equals(status)
                || STATUS_RELEASED.equals(status);
    }

    private int payrollId;
    private int employeeId;

    // Display information
    private String employeeName;
    private String position;

    // Pay period covered by this record
    private LocalDate payPeriodStart;
    private LocalDate payPeriodEnd;

    // Earnings
    private BigDecimal basicPay;
    private BigDecimal overtimePay;
    private BigDecimal premiumPay;

    // Deductions
    private BigDecimal sssContribution;
    private BigDecimal philhealthContribution;
    private BigDecimal pagibigContribution;
    private BigDecimal withholdingTax;
    private BigDecimal lateAbsenceDeduction;

    // Processing / audit information
    private String payrollStatus;
    private LocalDateTime dateProcessed;
    private int processedBy;

    // Contribution names
    public static final String DEDUCTION_SSS = "SSS";
    public static final String DEDUCTION_PHILHEALTH = "PhilHealth";
    public static final String DEDUCTION_PAGIBIG = "Pag-IBIG";
    public static final String DEDUCTION_WITHHOLDING_TAX = "Withholding Tax";
    public static final String DEDUCTION_LATE_ABSENCE = "Attendance Deductions";

    private final java.util.List<PayrollDeduction> deductions = new java.util.ArrayList<>();

    public java.util.List<PayrollDeduction> getDeductions() {
        return deductions;
    }

    public void setDeductions(java.util.List<PayrollDeduction> items) {
        this.deductions.clear();
        if (items != null) {
            this.deductions.addAll(items);
        }
    }

    /** Builds itemized deduction entries from the structured deduction fields. */
    public java.util.List<PayrollDeduction> toDeductionRows() {
        java.util.List<PayrollDeduction> rows = new java.util.ArrayList<>();
        addIfPositive(rows, DEDUCTION_SSS, sssContribution, "SSS contribution");
        addIfPositive(rows, DEDUCTION_PHILHEALTH, philhealthContribution, "PhilHealth contribution");
        addIfPositive(rows, DEDUCTION_PAGIBIG, pagibigContribution, "Pag-IBIG contribution");
        addIfPositive(rows, DEDUCTION_WITHHOLDING_TAX, withholdingTax, "Withholding tax");
        addIfPositive(rows, DEDUCTION_LATE_ABSENCE, lateAbsenceDeduction, "Late and absence deduction");
        return rows;
    }

    private void addIfPositive(java.util.List<PayrollDeduction> rows, String name,
            BigDecimal amount, String desc) {
        BigDecimal scaled = scaleMoney(amount);
        if (scaled.compareTo(BigDecimal.ZERO) > 0) {
            PayrollDeduction row = new PayrollDeduction(name, scaled, desc);
            row.setPayrollId(this.payrollId);
            rows.add(row);
        }
    }
    
    public Payroll() {
        this.basicPay = scaleMoney(BigDecimal.ZERO);
        this.overtimePay = scaleMoney(BigDecimal.ZERO);
        this.premiumPay = scaleMoney(BigDecimal.ZERO);
        this.sssContribution = scaleMoney(BigDecimal.ZERO);
        this.philhealthContribution = scaleMoney(BigDecimal.ZERO);
        this.pagibigContribution = scaleMoney(BigDecimal.ZERO);
        this.withholdingTax = scaleMoney(BigDecimal.ZERO);
        this.lateAbsenceDeduction = scaleMoney(BigDecimal.ZERO);
        this.payrollStatus = STATUS_DRAFT;
    }

    private static BigDecimal scaleMoney(BigDecimal value) {
        BigDecimal safe = Objects.requireNonNullElse(value, BigDecimal.ZERO);
        return safe.setScale(2, RoundingMode.HALF_UP);
    }

    public int getPayrollId() {
        return payrollId;
    }

    public void setPayrollId(int payrollId) {
        this.payrollId = payrollId;
    }

    public int getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(int employeeId) {
        this.employeeId = employeeId;
    }

    public String getEmployeeName() {
        return employeeName;
    }

    public void setEmployeeName(String employeeName) {
        this.employeeName = employeeName;
    }

    public String getPosition() {
        return position;
    }

    public void setPosition(String position) {
        this.position = position;
    }

    public LocalDate getPayPeriodStart() {
        return payPeriodStart;
    }

    public void setPayPeriodStart(LocalDate payPeriodStart) {
        this.payPeriodStart = payPeriodStart;
    }

    public LocalDate getPayPeriodEnd() {
        return payPeriodEnd;
    }

    public void setPayPeriodEnd(LocalDate payPeriodEnd) {
        this.payPeriodEnd = payPeriodEnd;
    }

    public BigDecimal getBasicPay() {
        return basicPay;
    }

    public void setBasicPay(BigDecimal basicPay) {
        this.basicPay = scaleMoney(basicPay);
    }

    public BigDecimal getOvertimePay() {
        return overtimePay;
    }

    public void setOvertimePay(BigDecimal overtimePay) {
        this.overtimePay = scaleMoney(overtimePay);
    }

    public BigDecimal getPremiumPay() {
        return premiumPay;
    }

    public void setPremiumPay(BigDecimal premiumPay) {
        this.premiumPay = scaleMoney(premiumPay);
    }

    public BigDecimal getSssContribution() {
        return sssContribution;
    }

    public void setSssContribution(BigDecimal sssContribution) {
        this.sssContribution = scaleMoney(sssContribution);
    }

    public BigDecimal getPhilhealthContribution() {
        return philhealthContribution;
    }

    public void setPhilhealthContribution(BigDecimal philhealthContribution) {
        this.philhealthContribution = scaleMoney(philhealthContribution);
    }

    public BigDecimal getPagibigContribution() {
        return pagibigContribution;
    }

    public void setPagibigContribution(BigDecimal pagibigContribution) {
        this.pagibigContribution = scaleMoney(pagibigContribution);
    }

    public BigDecimal getWithholdingTax() {
        return withholdingTax;
    }

    public void setWithholdingTax(BigDecimal withholdingTax) {
        this.withholdingTax = scaleMoney(withholdingTax);
    }

    public BigDecimal getLateAbsenceDeduction() {
        return lateAbsenceDeduction;
    }

    public void setLateAbsenceDeduction(BigDecimal lateAbsenceDeduction) {
        this.lateAbsenceDeduction = scaleMoney(lateAbsenceDeduction);
    }

    public String getPayrollStatus() {
        return payrollStatus;
    }

    public void setPayrollStatus(String payrollStatus) {
        this.payrollStatus = payrollStatus;
    }

    public LocalDateTime getDateProcessed() {
        return dateProcessed;
    }

    public void setDateProcessed(LocalDateTime dateProcessed) {
        this.dateProcessed = dateProcessed;
    }

    public int getProcessedBy() {
        return processedBy;
    }

    public void setProcessedBy(int processedBy) {
        this.processedBy = processedBy;
    }

    /** Basic pay plus overtime and additional holiday/rest-day premiums. */
    public BigDecimal getGrossPay() {
        return scaleMoney(scaleMoney(basicPay)
                .add(scaleMoney(overtimePay))
                .add(scaleMoney(premiumPay)));
    }

    /** SSS + PhilHealth + Pag-IBIG + withholding tax + late/absence deduction. */
    public BigDecimal getTotalDeductions() {
        BigDecimal sum = scaleMoney(sssContribution)
                .add(scaleMoney(philhealthContribution))
                .add(scaleMoney(pagibigContribution))
                .add(scaleMoney(withholdingTax))
                .add(scaleMoney(lateAbsenceDeduction));
        return scaleMoney(sum);
    }

    /** Gross pay minus total deductions. */
    public BigDecimal getNetPay() {
        return scaleMoney(getGrossPay().subtract(getTotalDeductions()));
    }
}
