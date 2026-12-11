
package model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class Payroll {

    // Payroll status constants
    public static final String STATUS_DRAFT = "Draft";
    public static final String STATUS_PROCESSED = "Processed";
    public static final String STATUS_FINALIZED = "Released";

    private int payrollId;
    private int employeeId;

    private String employeeName;
    private String position;

    private LocalDate cutoffStart;
    private LocalDate cutoffEnd;

    private BigDecimal basicSalary = BigDecimal.ZERO;
    private BigDecimal overtimePay = BigDecimal.ZERO;
    private BigDecimal grossSalary = BigDecimal.ZERO;
    private BigDecimal totalDeductions = BigDecimal.ZERO;
    private BigDecimal netSalary = BigDecimal.ZERO;

    private BigDecimal sssContribution = BigDecimal.ZERO;
    private BigDecimal philhealthContribution = BigDecimal.ZERO;
    private BigDecimal pagibigContribution = BigDecimal.ZERO;
    private BigDecimal withholdingTax = BigDecimal.ZERO;
    private BigDecimal lateAbsenceDeduction = BigDecimal.ZERO;

    private String payrollStatus = STATUS_DRAFT;

    private int processedBy;
    private LocalDateTime dateProcessed;

    public Payroll() {
    }

    private BigDecimal safeAmount(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }

    // =====================================================
    // PAYROLL ID
    // =====================================================

    public int getPayrollId() {
        return payrollId;
    }

    public void setPayrollId(int payrollId) {
        this.payrollId = payrollId;
    }

    // =====================================================
    // EMPLOYEE INFORMATION
    // =====================================================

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

    // =====================================================
    // PAY PERIOD / CUTOFF
    // =====================================================

    public LocalDate getCutoffStart() {
        return cutoffStart;
    }

    public void setCutoffStart(LocalDate cutoffStart) {
        this.cutoffStart = cutoffStart;
    }

    public LocalDate getCutoffEnd() {
        return cutoffEnd;
    }

    public void setCutoffEnd(LocalDate cutoffEnd) {
        this.cutoffEnd = cutoffEnd;
    }

    public LocalDate getPayPeriodStart() {
        return cutoffStart;
    }

    public void setPayPeriodStart(LocalDate payPeriodStart) {
        this.cutoffStart = payPeriodStart;
    }

    public LocalDate getPayPeriodEnd() {
        return cutoffEnd;
    }

    public void setPayPeriodEnd(LocalDate payPeriodEnd) {
        this.cutoffEnd = payPeriodEnd;
    }

    // =====================================================
    // BASIC SALARY / BASIC PAY
    // =====================================================

    public BigDecimal getBasicSalary() {
        return basicSalary;
    }

    public void setBasicSalary(BigDecimal basicSalary) {
        this.basicSalary = safeAmount(basicSalary);
    }

    public BigDecimal getBasicPay() {
        return basicSalary;
    }

    public void setBasicPay(BigDecimal basicPay) {
        this.basicSalary = safeAmount(basicPay);
    }

    // =====================================================
    // OVERTIME
    // =====================================================

    public BigDecimal getOvertimePay() {
        return overtimePay;
    }

    public void setOvertimePay(BigDecimal overtimePay) {
        this.overtimePay = safeAmount(overtimePay);
    }

    // =====================================================
    // GROSS SALARY / GROSS PAY
    // =====================================================

    public BigDecimal getGrossSalary() {
        return grossSalary;
    }

    public void setGrossSalary(BigDecimal grossSalary) {
        this.grossSalary = safeAmount(grossSalary);
    }

    public BigDecimal getGrossPay() {
        return grossSalary;
    }

    public void setGrossPay(BigDecimal grossPay) {
        this.grossSalary = safeAmount(grossPay);
    }

    // =====================================================
    // TOTAL DEDUCTIONS
    // =====================================================

    public BigDecimal getTotalDeductions() {
        return totalDeductions;
    }

    public void setTotalDeductions(BigDecimal totalDeductions) {
        this.totalDeductions = safeAmount(totalDeductions);
    }

    // =====================================================
    // NET SALARY / NET PAY
    // =====================================================

    public BigDecimal getNetSalary() {
        return netSalary;
    }

    public void setNetSalary(BigDecimal netSalary) {
        this.netSalary = safeAmount(netSalary);
    }

    public BigDecimal getNetPay() {
        return netSalary;
    }

    public void setNetPay(BigDecimal netPay) {
        this.netSalary = safeAmount(netPay);
    }

    // =====================================================
    // GOVERNMENT CONTRIBUTIONS AND DEDUCTIONS
    // =====================================================

    public BigDecimal getSssContribution() {
        return sssContribution;
    }

    public void setSssContribution(BigDecimal sssContribution) {
        this.sssContribution = safeAmount(sssContribution);
    }

    public BigDecimal getPhilhealthContribution() {
        return philhealthContribution;
    }

    public void setPhilhealthContribution(BigDecimal philhealthContribution) {
        this.philhealthContribution = safeAmount(philhealthContribution);
    }

    public BigDecimal getPagibigContribution() {
        return pagibigContribution;
    }

    public void setPagibigContribution(BigDecimal pagibigContribution) {
        this.pagibigContribution = safeAmount(pagibigContribution);
    }

    public BigDecimal getWithholdingTax() {
        return withholdingTax;
    }

    public void setWithholdingTax(BigDecimal withholdingTax) {
        this.withholdingTax = safeAmount(withholdingTax);
    }

    public BigDecimal getLateAbsenceDeduction() {
        return lateAbsenceDeduction;
    }

    public void setLateAbsenceDeduction(BigDecimal lateAbsenceDeduction) {
        this.lateAbsenceDeduction = safeAmount(lateAbsenceDeduction);
    }

    // =====================================================
    // PAYROLL STATUS
    // =====================================================

    public String getPayrollStatus() {
        return payrollStatus;
    }

    public void setPayrollStatus(String payrollStatus) {
        this.payrollStatus = payrollStatus;
    }

    // =====================================================
    // PROCESSING INFORMATION
    // =====================================================

    public int getProcessedBy() {
        return processedBy;
    }

    public void setProcessedBy(int processedBy) {
        this.processedBy = processedBy;
    }

    public LocalDateTime getDateProcessed() {
        return dateProcessed;
    }

    public void setDateProcessed(LocalDateTime dateProcessed) {
        this.dateProcessed = dateProcessed;
    }
}
