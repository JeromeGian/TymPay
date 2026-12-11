package service;

import dao.PayrollDAO;
import model.Payroll;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public class PayrollService {

    private static final BigDecimal TWO = new BigDecimal("2");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    // 2026 PhilHealth: 5% total (2.5% employee share), ₱10,000 floor, ₱100,000 ceiling
    private static final BigDecimal PHILHEALTH_EMPLOYEE_RATE = new BigDecimal("0.025");
    private static final BigDecimal PHILHEALTH_MIN_MONTHLY_BASE = new BigDecimal("10000.00");
    private static final BigDecimal PHILHEALTH_MAX_MONTHLY_BASE = new BigDecimal("100000.00");

    // 2026 Pag-IBIG: 1% up to ₱1,500, 2% above ₱1,500, capped at ₱10,000 MFS (₱200/mo max EE)
    private static final BigDecimal PAGIBIG_LOW_THRESHOLD = new BigDecimal("1500.00");
    private static final BigDecimal PAGIBIG_MAX_FUND_SALARY = new BigDecimal("10000.00");
    private static final BigDecimal PAGIBIG_LOW_RATE = new BigDecimal("0.01");
    private static final BigDecimal PAGIBIG_STANDARD_RATE = new BigDecimal("0.02");

    // 2026 SSS: 5% employee share of Monthly Salary Credit (MSC), ₱5,000 floor to ₱35,000 ceiling
    private static final BigDecimal SSS_EMPLOYEE_RATE = new BigDecimal("0.05");
    private static final BigDecimal SSS_MIN_MSC = new BigDecimal("5000.00");
    private static final BigDecimal SSS_MAX_MSC = new BigDecimal("35000.00");
    private static final BigDecimal SSS_BRACKET_STEP = new BigDecimal("500.00");

    private final PayrollDAO payrollDAO = new PayrollDAO();

    public Payroll generateDraft(
            int employeeId,
            LocalDate payPeriodStart,
            LocalDate payPeriodEnd,
            int processedBy) throws SQLException {

        if (payPeriodStart == null || payPeriodEnd == null) {
            throw new IllegalArgumentException("Please select a payroll period.");
        }

        if (payPeriodEnd.isBefore(payPeriodStart)) {
            throw new IllegalArgumentException("Invalid payroll period.");
        }

        BigDecimal monthlySalary = payrollDAO.getMonthlyBasicSalary(employeeId);
        if (monthlySalary == null) {
            throw new IllegalArgumentException(
                    "Active employee or basic salary was not found.");
        }

        BigDecimal monthlyBasic = scaleMoney(monthlySalary);
        BigDecimal semiMonthlyBasic = scaleMoney(monthlyBasic.divide(TWO, 4, RoundingMode.HALF_UP));

        // Overtime hours can be fetched via payrollDAO.getTotalOvertimeHours(...),
        // while monetary overtime pay awaits an approved hourly/overtime multiplier.
        BigDecimal overtimePay = scaleMoney(BigDecimal.ZERO);

        // Compute monthly statutory contributions from monthly basic salary,
        // then split semi-monthly for a semi-monthly cutoff.
        BigDecimal monthlySss = computeMonthlySssEmployeeShare(monthlyBasic);
        BigDecimal monthlyPhilhealth = computeMonthlyPhilhealthEmployeeShare(monthlyBasic);
        BigDecimal monthlyPagibig = computeMonthlyPagibigEmployeeShare(monthlyBasic);

        BigDecimal sssSemiMonthly = scaleMoney(monthlySss.divide(TWO, 4, RoundingMode.HALF_UP));
        BigDecimal philhealthSemiMonthly = scaleMoney(monthlyPhilhealth.divide(TWO, 4, RoundingMode.HALF_UP));
        BigDecimal pagibigSemiMonthly = scaleMoney(monthlyPagibig.divide(TWO, 4, RoundingMode.HALF_UP));

        // Late/absence deductions can be plugged in once attendance tardiness/undertime rules are added.
        BigDecimal lateAbsenceDeduction = scaleMoney(BigDecimal.ZERO);

        BigDecimal semiMonthlyGross = scaleMoney(semiMonthlyBasic.add(overtimePay));
        BigDecimal nonTaxDeductions = scaleMoney(
                sssSemiMonthly.add(philhealthSemiMonthly).add(pagibigSemiMonthly).add(lateAbsenceDeduction));
        BigDecimal taxableSemiMonthlyIncome = semiMonthlyGross.subtract(nonTaxDeductions);
        if (taxableSemiMonthlyIncome.compareTo(BigDecimal.ZERO) < 0) {
            taxableSemiMonthlyIncome = BigDecimal.ZERO;
        }

        BigDecimal withholdingTaxSemiMonthly = computeSemiMonthlyWithholdingTax(taxableSemiMonthlyIncome);

        Payroll payroll = new Payroll();
        payroll.setEmployeeId(employeeId);
        payroll.setPayPeriodStart(payPeriodStart);
        payroll.setPayPeriodEnd(payPeriodEnd);
        payroll.setBasicPay(semiMonthlyBasic);
        payroll.setOvertimePay(overtimePay);
        payroll.setSssContribution(sssSemiMonthly);
        payroll.setPhilhealthContribution(philhealthSemiMonthly);
        payroll.setPagibigContribution(pagibigSemiMonthly);
        payroll.setLateAbsenceDeduction(lateAbsenceDeduction);
        payroll.setWithholdingTax(withholdingTaxSemiMonthly);
        payroll.setPayrollStatus(Payroll.STATUS_DRAFT);
        payroll.setProcessedBy(processedBy);

        return payroll;
    }

    /**
     * Computes the employee's monthly SSS share (5% of Monthly Salary Credit).
     * Rounds monthly basic salary into ₱500 MSC brackets between ₱5,000 and ₱35,000.
     */
    public BigDecimal computeMonthlySssEmployeeShare(BigDecimal monthlyBasicSalary) {
        BigDecimal basic = scaleMoney(monthlyBasicSalary);
        BigDecimal msc;

        if (basic.compareTo(SSS_MIN_MSC) <= 0) {
            msc = SSS_MIN_MSC;
        } else if (basic.compareTo(SSS_MAX_MSC) >= 0) {
            msc = SSS_MAX_MSC;
        } else {
            // Standard SSS bracket rule: brackets step by ₱500 starting at ₱5,000
            // (e.g., ₱5,000 to ₱5,249.99 -> ₱5,000 MSC; ₱5,250 to ₱5,749.99 -> ₱5,500 MSC)
            BigDecimal offset = basic.subtract(SSS_MIN_MSC);
            BigDecimal steps = offset.divide(SSS_BRACKET_STEP, 0, RoundingMode.HALF_UP);
            msc = SSS_MIN_MSC.add(steps.multiply(SSS_BRACKET_STEP)).min(SSS_MAX_MSC);
        }

        return scaleMoney(msc.multiply(SSS_EMPLOYEE_RATE));
    }

    /**
     * Computes the employee's monthly PhilHealth share (half of the 5% premium = 2.5%),
     * bounded by the ₱10,000 floor and ₱100,000 ceiling.
     */
    public BigDecimal computeMonthlyPhilhealthEmployeeShare(BigDecimal monthlyBasicSalary) {
        BigDecimal basic = scaleMoney(monthlyBasicSalary);
        BigDecimal base;
        if (basic.compareTo(PHILHEALTH_MIN_MONTHLY_BASE) <= 0) {
            base = PHILHEALTH_MIN_MONTHLY_BASE;
        } else if (basic.compareTo(PHILHEALTH_MAX_MONTHLY_BASE) >= 0) {
            base = PHILHEALTH_MAX_MONTHLY_BASE;
        } else {
            base = basic;
        }
        return scaleMoney(base.multiply(PHILHEALTH_EMPLOYEE_RATE));
    }

    /**
     * Computes the employee's monthly Pag-IBIG share:
     * 1% if monthly compensation is ₱1,500 or below; 2% above ₱1,500, capped at ₱10,000 MFS.
     */
    public BigDecimal computeMonthlyPagibigEmployeeShare(BigDecimal monthlyBasicSalary) {
        BigDecimal basic = scaleMoney(monthlyBasicSalary);
        if (basic.compareTo(BigDecimal.ZERO) <= 0) {
            return scaleMoney(BigDecimal.ZERO);
        }
        if (basic.compareTo(PAGIBIG_LOW_THRESHOLD) <= 0) {
            return scaleMoney(basic.multiply(PAGIBIG_LOW_RATE));
        }
        BigDecimal fundSalary = basic.min(PAGIBIG_MAX_FUND_SALARY);
        return scaleMoney(fundSalary.multiply(PAGIBIG_STANDARD_RATE));
    }

    /**
     * Computes semi-monthly withholding tax under the TRAIN tax brackets on
     * semi-monthly taxable compensation (after SSS, PhilHealth, Pag-IBIG, and non-taxable deductions).
     */
    public BigDecimal computeSemiMonthlyWithholdingTax(BigDecimal semiMonthlyTaxableIncome) {
        BigDecimal taxable = scaleMoney(semiMonthlyTaxableIncome);

        BigDecimal b1 = new BigDecimal("10417.00");
        BigDecimal b2 = new BigDecimal("16667.00");
        BigDecimal b3 = new BigDecimal("33333.00");
        BigDecimal b4 = new BigDecimal("83333.00");
        BigDecimal b5 = new BigDecimal("333333.00");

        if (taxable.compareTo(b1) <= 0) {
            return scaleMoney(BigDecimal.ZERO);
        }
        if (taxable.compareTo(b2) < 0) {
            return scaleMoney(taxable.subtract(b1).multiply(new BigDecimal("0.15")));
        }
        if (taxable.compareTo(b3) < 0) {
            BigDecimal baseTax = new BigDecimal("937.50");
            return scaleMoney(baseTax.add(taxable.subtract(b2).multiply(new BigDecimal("0.20"))));
        }
        if (taxable.compareTo(b4) < 0) {
            BigDecimal baseTax = new BigDecimal("4270.83");
            return scaleMoney(baseTax.add(taxable.subtract(b3).multiply(new BigDecimal("0.25"))));
        }
        if (taxable.compareTo(b5) < 0) {
            BigDecimal baseTax = new BigDecimal("16770.83");
            return scaleMoney(baseTax.add(taxable.subtract(b4).multiply(new BigDecimal("0.30"))));
        }

        BigDecimal baseTax = new BigDecimal("91770.83");
        return scaleMoney(baseTax.add(taxable.subtract(b5).multiply(new BigDecimal("0.35"))));
    }

    public boolean saveDraft(Payroll payroll) throws SQLException {
        return payrollDAO.savePayroll(payroll);
    }

    public List<Payroll> getPayrollByPeriod(LocalDate start, LocalDate end) throws SQLException {
        return payrollDAO.getPayrollByPeriod(start, end);
    }

    public boolean releasePayroll(int payrollId) throws SQLException {
        return payrollDAO.updatePayrollStatus(payrollId, Payroll.STATUS_FINALIZED);
    }

    private BigDecimal scaleMoney(BigDecimal value) {
        return Objects.requireNonNullElse(value, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }
    
    /** Returns the semi-monthly cutoff start (1st or 16th) containing {@code date}. */
    public LocalDate cutoffStartFor(LocalDate date) {
        LocalDate target = Objects.requireNonNull(date, "date must not be null");
        return LocalDate.of(target.getYear(), target.getMonth(), target.getDayOfMonth() <= 15 ? 1 : 16);
    }

    /** Returns the semi-monthly cutoff end (15th or last day of month) containing {@code date}. */
    public LocalDate cutoffEndFor(LocalDate date) {
        LocalDate target = Objects.requireNonNull(date, "date must not be null");
        if (target.getDayOfMonth() <= 15) {
            return LocalDate.of(target.getYear(), target.getMonth(), 15);
        }
        return target.withDayOfMonth(target.lengthOfMonth());
    }

    /** Returns {@code [start, end]} for the Nth semi-monthly period of {@code yearMonth} (1 = 1st–15th, 2 = 16th–end). */
    public LocalDate[] semiMonthlyCutoff(java.time.YearMonth yearMonth, int halfOfMonth) {
        java.time.YearMonth ym = Objects.requireNonNull(yearMonth, "yearMonth must not be null");
        if (halfOfMonth == 1) {
            return new LocalDate[] { ym.atDay(1), ym.atDay(15) };
        }
        if (halfOfMonth == 2) {
            return new LocalDate[] { ym.atDay(16), ym.atEndOfMonth() };
        }
        throw new IllegalArgumentException("halfOfMonth must be 1 (1st-15th) or 2 (16th-end).");
    }

    /** Returns the next semi-monthly cutoff range {@code [nextStart, nextEnd]} after {@code currentCutoffStart}. */
    public LocalDate[] nextSemiMonthlyCutoff(LocalDate currentCutoffStart) {
        LocalDate start = cutoffStartFor(currentCutoffStart);
        if (start.getDayOfMonth() == 1) {
            return new LocalDate[] {
                LocalDate.of(start.getYear(), start.getMonth(), 16),
                start.withDayOfMonth(start.lengthOfMonth())
            };
        }
        LocalDate nextMonth = start.plusMonths(1);
        return new LocalDate[] {
            LocalDate.of(nextMonth.getYear(), nextMonth.getMonth(), 1),
            LocalDate.of(nextMonth.getYear(), nextMonth.getMonth(), 15)
        };
    }

    /** Returns the previous semi-monthly cutoff range {@code [prevStart, prevEnd]} before {@code currentCutoffStart}. */
    public LocalDate[] previousSemiMonthlyCutoff(LocalDate currentCutoffStart) {
        LocalDate start = cutoffStartFor(currentCutoffStart);
        if (start.getDayOfMonth() == 16) {
            return new LocalDate[] {
                LocalDate.of(start.getYear(), start.getMonth(), 1),
                LocalDate.of(start.getYear(), start.getMonth(), 15)
            };
        }
        LocalDate prevMonth = start.minusMonths(1);
        return new LocalDate[] {
            LocalDate.of(prevMonth.getYear(), prevMonth.getMonth(), 16),
            prevMonth.withDayOfMonth(prevMonth.lengthOfMonth())
        };
    }
}