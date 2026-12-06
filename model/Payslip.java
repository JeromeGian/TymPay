
package model;

import java.time.LocalDateTime;

public class Payslip {

    private int payslipId;
    private int payrollId;
    private String payslipNumber;
    private LocalDateTime generatedAt;
    private String filePath;

    public Payslip() {
    }

    public Payslip(int payrollId, String payslipNumber, String filePath) {
        this.payrollId = payrollId;
        this.payslipNumber = payslipNumber;
        this.filePath = filePath;
    }

    public int getPayslipId() {
        return payslipId;
    }

    public void setPayslipId(int payslipId) {
        this.payslipId = payslipId;
    }

    public int getPayrollId() {
        return payrollId;
    }

    public void setPayrollId(int payrollId) {
        this.payrollId = payrollId;
    }

    public String getPayslipNumber() {
        return payslipNumber;
    }

    public void setPayslipNumber(String payslipNumber) {
        this.payslipNumber = payslipNumber;
    }

    public LocalDateTime getGeneratedAt() {
        return generatedAt;
    }

    public void setGeneratedAt(LocalDateTime generatedAt) {
        this.generatedAt = generatedAt;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }
}
