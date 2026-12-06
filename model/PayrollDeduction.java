
package model;

public class PayrollDeduction {

    private int deductionId;
    private int payrollId;
    private String deductionName;
    private double deductionAmount;
    private String description;

    public PayrollDeduction() {
    }

    public PayrollDeduction(int payrollId, String deductionName,
                            double deductionAmount, String description) {
        this.payrollId = payrollId;
        this.deductionName = deductionName;
        this.deductionAmount = deductionAmount;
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

    public double getDeductionAmount() {
        return deductionAmount;
    }

    public void setDeductionAmount(double deductionAmount) {
        this.deductionAmount = deductionAmount;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
