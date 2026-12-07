
package model;

import java.math.BigDecimal;
import java.time.LocalDate;

public class Payroll {

    private int payrollId;
    private int employeeId;
    private LocalDate cutoffStart;
    private LocalDate cutoffEnd;

    private BigDecimal basicSalary;
    private BigDecimal overtimePay;
    private BigDecimal grossSalary;
    private BigDecimal totalDeductions;
    private BigDecimal netSalary;

    private String payrollStatus;
    private int processedBy;

    public Payroll() {
        this.basicSalary = BigDecimal.ZERO;
        this.overtimePay = BigDecimal.ZERO;
        this.grossSalary = BigDecimal.ZERO;
        this.totalDeductions = BigDecimal.ZERO;
        this.netSalary = BigDecimal.ZERO;
        this.payrollStatus = "Draft";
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

    public BigDecimal getBasicSalary() {
        return basicSalary;
    }

    public void setBasicSalary(BigDecimal basicSalary) {
        this.basicSalary = basicSalary;
    }

    public BigDecimal getOvertimePay() {
        return overtimePay;
    }

    public void setOvertimePay(BigDecimal overtimePay) {
        this.overtimePay = overtimePay;
    }

    public BigDecimal getGrossSalary() {
        return grossSalary;
    }

    public void setGrossSalary(BigDecimal grossSalary) {
        this.grossSalary = grossSalary;
    }

    public BigDecimal getTotalDeductions() {
        return totalDeductions;
    }

    public void setTotalDeductions(BigDecimal totalDeductions) {
        this.totalDeductions = totalDeductions;
    }

    public BigDecimal getNetSalary() {
        return netSalary;
    }

    public void setNetSalary(BigDecimal netSalary) {
        this.netSalary = netSalary;
    }

    public String getPayrollStatus() {
        return payrollStatus;
    }

    public void setPayrollStatus(String payrollStatus) {
        this.payrollStatus = payrollStatus;
    }

    public int getProcessedBy() {
        return processedBy;
    }

    public void setProcessedBy(int processedBy) {
        this.processedBy = processedBy;
    }
}
