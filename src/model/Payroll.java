
package model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Represents one employee's payroll record for one pay period.
 * Gross pay, total deductions, and net pay are computed from the
 * stored amounts so they can never get out of sync with each other.
 */
public class Payroll {

    // Use these constants instead of repeatedly typing status strings.
    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_FINALIZED = "FINALIZED";

    private int payrollId;
    private int employeeId;

    // Display information (shown in the payroll processing table)
    private String employeeName;
    private String position;

    // Pay period covered by this record
    private LocalDate payPeriodStart;
    private LocalDate payPeriodEnd;

    // Earnings
    private double basicPay;
    private double overtimePay;

    // Deductions
    private double sssContribution;
    private double philhealthContribution;
    private double pagibigContribution;
    private double withholdingTax;
    private double lateAbsenceDeduction;

    // Processing information
    private String payrollStatus;
    private LocalDateTime dateProcessed;

    public Payroll() {
        this.payrollStatus = STATUS_DRAFT;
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

    public double getBasicPay() {
        return basicPay;
    }

    public void setBasicPay(double basicPay) {
        this.basicPay = basicPay;
    }

    public double getOvertimePay() {
        return overtimePay;
    }

    public void setOvertimePay(double overtimePay) {
        this.overtimePay = overtimePay;
    }

    public double getSssContribution() {
        return sssContribution;
    }

    public void setSssContribution(double sssContribution) {
        this.sssContribution = sssContribution;
    }

    public double getPhilhealthContribution() {
        return philhealthContribution;
    }

    public void setPhilhealthContribution(double philhealthContribution) {
        this.philhealthContribution = philhealthContribution;
    }

    public double getPagibigContribution() {
        return pagibigContribution;
    }

    public void setPagibigContribution(double pagibigContribution) {
        this.pagibigContribution = pagibigContribution;
    }

    public double getWithholdingTax() {
        return withholdingTax;
    }

    public void setWithholdingTax(double withholdingTax) {
        this.withholdingTax = withholdingTax;
    }

    public double getLateAbsenceDeduction() {
        return lateAbsenceDeduction;
    }

    public void setLateAbsenceDeduction(double lateAbsenceDeduction) {
        this.lateAbsenceDeduction = lateAbsenceDeduction;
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

    /** Basic pay plus overtime pay. */
    public double getGrossPay() {
        return basicPay + overtimePay;
    }

    /** SSS + PhilHealth + Pag-IBIG + withholding tax + late/absence deduction. */
    public double getTotalDeductions() {
        return sssContribution + philhealthContribution + pagibigContribution
                + withholdingTax + lateAbsenceDeduction;
    }

    /** Gross pay minus total deductions. */
    public double getNetPay() {
        return getGrossPay() - getTotalDeductions();
    }
}
