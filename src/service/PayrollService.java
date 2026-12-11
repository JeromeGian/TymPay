
package service;

import dao.PayrollDAO;
import model.Payroll;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

public class PayrollService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal TWO = new BigDecimal("2");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private static final BigDecimal PHILHEALTH_RATE =
            new BigDecimal("0.025");

    private static final BigDecimal PHILHEALTH_MIN =
            new BigDecimal("10000");

    private static final BigDecimal PHILHEALTH_MAX =
            new BigDecimal("100000");

    private static final BigDecimal PAGIBIG_RATE_LOW =
            new BigDecimal("0.01");

    private static final BigDecimal PAGIBIG_RATE_HIGH =
            new BigDecimal("0.02");

    private static final BigDecimal PAGIBIG_THRESHOLD =
            new BigDecimal("1500");

    private static final BigDecimal PAGIBIG_MAX =
            new BigDecimal("10000");

    private static final BigDecimal SSS_RATE =
            new BigDecimal("0.05");

    private static final BigDecimal SSS_MIN =
            new BigDecimal("5000");

    private static final BigDecimal SSS_MAX =
            new BigDecimal("35000");

    private static final BigDecimal SSS_STEP =
            new BigDecimal("500");

    private final PayrollDAO payrollDAO;

    public PayrollService() {
        this.payrollDAO = new PayrollDAO();
    }

    public PayrollService(PayrollDAO payrollDAO) {
        this.payrollDAO = payrollDAO;
    }

    /**
     * Creates a payroll draft for one employee.
     * This method does not save the payroll automatically.
     */
    public Payroll generateDraft(
            int employeeId,
            LocalDate payPeriodStart,
            LocalDate payPeriodEnd,
            int processedBy
    ) {

        if (employeeId <= 0
                || payPeriodStart == null
                || payPeriodEnd == null
                || payPeriodEnd.isBefore(payPeriodStart)) {
            throw new IllegalArgumentException("Invalid payroll information.");
        }

        BigDecimal monthlySalary =
                money(payrollDAO.getMonthlyBasicSalary(employeeId));

        if (monthlySalary.compareTo(ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Employee has no valid basic salary."
            );
        }

        // Semi-monthly basic pay.
        BigDecimal basicPay = monthlySalary
                .divide(TWO, 2, RoundingMode.HALF_UP);

        // Overtime and attendance deductions remain zero until
        // their actual approved computation is integrated.
        BigDecimal overtimePay = ZERO;
        BigDecimal lateAbsenceDeduction = ZERO;

        // Employee statutory contributions.
        BigDecimal sss = calculateSSS(monthlySalary)
                .divide(TWO, 2, RoundingMode.HALF_UP);

        BigDecimal philhealth = calculatePhilHealth(monthlySalary)
                .divide(TWO, 2, RoundingMode.HALF_UP);

        BigDecimal pagibig = calculatePagibig(monthlySalary)
                .divide(TWO, 2, RoundingMode.HALF_UP);

        /*
         * Withholding tax is set to zero temporarily.
         * Do not use this draft for actual salary release until
         * the applicable BIR withholding tax table and payroll
         * period computation have been verified and implemented.
         */
        BigDecimal withholdingTax = ZERO;

        BigDecimal grossSalary = basicPay.add(overtimePay);

        BigDecimal totalDeductions = sss
                .add(philhealth)
                .add(pagibig)
                .add(withholdingTax)
                .add(lateAbsenceDeduction);

        BigDecimal netSalary = grossSalary.subtract(totalDeductions);

        Payroll payroll = new Payroll();

        payroll.setEmployeeId(employeeId);
        payroll.setPayPeriodStart(payPeriodStart);
        payroll.setPayPeriodEnd(payPeriodEnd);

        payroll.setBasicPay(basicPay);
        payroll.setOvertimePay(overtimePay);

        payroll.setSssContribution(sss);
        payroll.setPhilhealthContribution(philhealth);
        payroll.setPagibigContribution(pagibig);
        payroll.setWithholdingTax(withholdingTax);
        payroll.setLateAbsenceDeduction(lateAbsenceDeduction);

        // Important: persist calculated totals, not default zero values.
        payroll.setGrossSalary(grossSalary);
        payroll.setTotalDeductions(totalDeductions);
        payroll.setNetSalary(netSalary);

        payroll.setPayrollStatus(Payroll.STATUS_DRAFT);
        payroll.setProcessedBy(processedBy);

        return payroll;
    }

    /**
     * Saves a draft. Returns false if the payroll already exists
     * or if the database save fails.
     */
    public boolean saveDraft(Payroll payroll) {
        if (payroll == null) {
            return false;
        }

        payroll.setPayrollStatus(Payroll.STATUS_DRAFT);

        return payrollDAO.savePayroll(payroll) > 0;
    }

    public List<Payroll> getPayrollByPeriod(
            LocalDate start,
            LocalDate end
    ) {
        if (start == null || end == null || end.isBefore(start)) {
            throw new IllegalArgumentException("Invalid payroll period.");
        }

        return payrollDAO.getPayrollByPeriod(start, end);
    }

    public boolean processPayroll(int payrollId) {
        return payrollDAO.processPayroll(payrollId);
    }

    public boolean releasePayroll(int payrollId) {
        return payrollDAO.releasePayroll(payrollId);
    }

    private BigDecimal calculateSSS(BigDecimal monthlySalary) {

        BigDecimal salaryCredit = monthlySalary;

        if (salaryCredit.compareTo(SSS_MIN) < 0) {
            salaryCredit = SSS_MIN;
        }

        if (salaryCredit.compareTo(SSS_MAX) > 0) {
            salaryCredit = SSS_MAX;
        }

        BigDecimal excess = salaryCredit.subtract(SSS_MIN);

        BigDecimal steps = excess.divide(
                SSS_STEP, 0, RoundingMode.CEILING
        );

        BigDecimal monthlyCredit = SSS_MIN.add(
                steps.multiply(SSS_STEP)
        );

        if (monthlyCredit.compareTo(SSS_MAX) > 0) {
            monthlyCredit = SSS_MAX;
        }

        return monthlyCredit.multiply(SSS_RATE)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal calculatePhilHealth(BigDecimal monthlySalary) {

        BigDecimal salaryBase = monthlySalary;

        if (salaryBase.compareTo(PHILHEALTH_MIN) < 0) {
            salaryBase = PHILHEALTH_MIN;
        }

        if (salaryBase.compareTo(PHILHEALTH_MAX) > 0) {
            salaryBase = PHILHEALTH_MAX;
        }

        return salaryBase.multiply(PHILHEALTH_RATE)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal calculatePagibig(BigDecimal monthlySalary) {

        BigDecimal salaryBase = monthlySalary;

        if (salaryBase.compareTo(PAGIBIG_MAX) > 0) {
            salaryBase = PAGIBIG_MAX;
        }

        BigDecimal rate = salaryBase.compareTo(PAGIBIG_THRESHOLD) <= 0
                ? PAGIBIG_RATE_LOW
                : PAGIBIG_RATE_HIGH;

        return salaryBase.multiply(rate)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal money(BigDecimal amount) {
        return amount == null
                ? ZERO
                : amount.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * First half of the month: 1-15.
     */
    public LocalDate getFirstCutoffStart(LocalDate date) {
        return date.withDayOfMonth(1);
    }

    public LocalDate getFirstCutoffEnd(LocalDate date) {
        return date.withDayOfMonth(15);
    }

    /**
     * Second half of the month: 16-last day.
     */
    public LocalDate getSecondCutoffStart(LocalDate date) {
        return date.withDayOfMonth(16);
    }

    public LocalDate getSecondCutoffEnd(LocalDate date) {
        return date.withDayOfMonth(date.lengthOfMonth());
    }

    public List<PayrollDAO.PayrollEmployee> getActiveEmployees() {
        return payrollDAO.getActiveEmployees();
    }
}
