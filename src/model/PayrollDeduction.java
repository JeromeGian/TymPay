package model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.util.Objects;

/** Represents one itemized deduction row in the payroll_deductions table. */
public class PayrollDeduction {

    private int deductionId;
    private int payrollId;
    private String deductionName;
    private BigDecimal deductionAmount;
    private String description;
    private Timestamp createdAt;

    public PayrollDeduction() {
        this.deductionAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public PayrollDeduction(String deductionName, BigDecimal deductionAmount, String description) {
        this.deductionName = deductionName;
        setDeductionAmount(deductionAmount);
        this.description = description;
    }

    public int getDeductionId() {
        return deductionId;
    }

    public void setDeductionId(int deductionId) {
        this.deductionId = deductionId;
    }

    public int getPayrollId() {
        return payrollId;
    }

    public void setPayrollId(int payrollId) {
        this.payrollId = payrollId;
    }

    public String getDeductionName() {
        return deductionName;
    }

    public void setDeductionName(String deductionName) {
        this.deductionName = deductionName;
    }

    public BigDecimal getDeductionAmount() {
        return deductionAmount;
    }

    public void setDeductionAmount(BigDecimal deductionAmount) {
        BigDecimal safe = Objects.requireNonNullElse(deductionAmount, BigDecimal.ZERO);
        this.deductionAmount = safe.setScale(2, RoundingMode.HALF_UP);
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }
}