package service;

import dao.PayrollDAO;
import model.Employee;
import model.AttendancePayrollSummary;
import model.Payroll;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Payroll calculations for the TymPay semi-monthly prototype.
 * Statutory and overtime calculations are configurable approximations; see
 * README_PHASE1_STEP5.md for scope and limitations before real-world use.
 */
public class PayrollService {

    private static final BigDecimal TWO = new BigDecimal("2");
    private static final BigDecimal SIXTY = new BigDecimal("60");

    // Employee shares based on the currently published 2026 schedules.
    private static final BigDecimal PHILHEALTH_EMPLOYEE_RATE = new BigDecimal("0.025");
    private static final BigDecimal PHILHEALTH_MIN_MONTHLY_BASE = new BigDecimal("10000.00");
    private static final BigDecimal PHILHEALTH_MAX_MONTHLY_BASE = new BigDecimal("100000.00");

    private static final BigDecimal PAGIBIG_LOW_THRESHOLD = new BigDecimal("1500.00");
    private static final BigDecimal PAGIBIG_MAX_FUND_SALARY = new BigDecimal("10000.00");
    private static final BigDecimal PAGIBIG_LOW_RATE = new BigDecimal("0.01");
    private static final BigDecimal PAGIBIG_STANDARD_RATE = new BigDecimal("0.02");

    private static final BigDecimal SSS_EMPLOYEE_RATE = new BigDecimal("0.05");
    private static final BigDecimal SSS_MIN_MSC = new BigDecimal("5000.00");
    private static final BigDecimal SSS_MAX_MSC = new BigDecimal("35000.00");
    private static final BigDecimal SSS_BRACKET_STEP = new BigDecimal("500.00");


    private final PayrollDAO payrollDAO = new PayrollDAO();

    /**
     * Builds a payroll draft only for an employee who is employed for at least
     * one scheduled weekday in the selected semi-monthly cutoff.
     */
    public Payroll generateDraft(
            int employeeId,
            LocalDate payPeriodStart,
            LocalDate payPeriodEnd,
            int processedBy) throws SQLException {

        validateSemiMonthlyPeriod(payPeriodStart, payPeriodEnd);
        if (employeeId <= 0) {
            throw new IllegalArgumentException("A valid employee is required.");
        }
        if (processedBy <= 0) {
            throw new IllegalArgumentException("An active Payroll Clerk account is required.");
        }

        Employee employee = payrollDAO.getEmployeeForPayroll(employeeId);
        if (employee == null) {
            throw new IllegalArgumentException("Employee or salary information was not found.");
        }

        BigDecimal monthlySalary = money(employee.getBasicSalary());
        if (monthlySalary.signum() <= 0) {
            throw new IllegalArgumentException("The employee's monthly basic salary must be greater than zero.");
        }

        LocalDate employedStart = employee.getDateHired();
        if (employedStart == null) {
            throw new IllegalArgumentException("The employee's hire date is missing.");
        }
        if ("Contractual".equalsIgnoreCase(employee.getEmploymentStatus())) {
            if (employee.getContractStartDate() == null || employee.getContractEndDate() == null) {
                throw new IllegalArgumentException("The contractual employee is missing a contract start or end date.");
            }
            if (employee.getContractEndDate().isBefore(employee.getContractStartDate())) {
                throw new IllegalArgumentException("The employee's contract date range is invalid.");
            }
            if (employee.getContractStartDate().isAfter(employedStart)) {
                employedStart = employee.getContractStartDate();
            }
        }

        LocalDate employedEnd = payPeriodEnd;
        if ("Contractual".equalsIgnoreCase(employee.getEmploymentStatus())
                && employee.getContractEndDate().isBefore(employedEnd)) {
            employedEnd = employee.getContractEndDate();
        }

        LocalDate eligibleStart = payPeriodStart.isAfter(employedStart) ? payPeriodStart : employedStart;
        LocalDate eligibleEnd = payPeriodEnd.isBefore(employedEnd) ? payPeriodEnd : employedEnd;

        // No overlap between the employee's employment/contract and this cutoff.
        // Avoid passing a reversed date range to the holiday calendar DAO.
        if (eligibleStart.isAfter(eligibleEnd)) {
            return null;
        }

        int cutoffWeekdays = payrollDAO.countScheduledWorkdays(payPeriodStart, payPeriodEnd);
        int eligibleWeekdays = payrollDAO.countScheduledWorkdays(eligibleStart, eligibleEnd);
        if (cutoffWeekdays == 0) {
            throw new IllegalArgumentException("The selected payroll cutoff contains no scheduled weekdays.");
        }
        if (eligibleWeekdays == 0) {
            return null;
        }

        BigDecimal eligibilityRatio = BigDecimal.valueOf(eligibleWeekdays)
                .divide(BigDecimal.valueOf(cutoffWeekdays), 8, RoundingMode.HALF_UP);
        BigDecimal halfMonthlySalary = monthlySalary.divide(TWO, 8, RoundingMode.HALF_UP);
        BigDecimal dailyRate = computeDailyRate(monthlySalary);
        BigDecimal hourlyRate = computeHourlyRate(monthlySalary);

        BigDecimal basicPay = money(halfMonthlySalary.multiply(eligibilityRatio));
        // The DAO includes prior, not-yet-paid attendance carryovers as well as
        // this cutoff's attendance. Employment eligibility is still calculated
        // only for the selected cutoff above.
        AttendancePayrollSummary attendance = payrollDAO.getAttendancePayrollSummary(
                employeeId, payPeriodStart, payPeriodEnd);

        BigDecimal absenceDeduction = dailyRate.multiply(BigDecimal.valueOf(attendance.getAbsentDays()));
        BigDecimal halfDayDeduction = dailyRate.multiply(BigDecimal.valueOf(attendance.getHalfDays()))
                .divide(TWO, 8, RoundingMode.HALF_UP);
        BigDecimal lateDeduction = hourlyRate
                .multiply(BigDecimal.valueOf(attendance.getLateMinutes()))
                .divide(SIXTY, 8, RoundingMode.HALF_UP);
        BigDecimal undertimeDeduction = hourlyRate
                .multiply(BigDecimal.valueOf(attendance.getUndertimeMinutes()))
                .divide(SIXTY, 8, RoundingMode.HALF_UP);
        BigDecimal lateAbsenceDeduction = money(absenceDeduction.add(halfDayDeduction)
                .add(lateDeduction).add(undertimeDeduction));
        // Never deduct more than the employee's basic pay for this cutoff.
        if (lateAbsenceDeduction.compareTo(basicPay) > 0) {
            lateAbsenceDeduction = basicPay;
        }

        BigDecimal overtimePay = money(attendance.getWeightedOvertimeHours().multiply(hourlyRate));
        BigDecimal premiumPay = money(attendance.getPremiumWeightedHours().multiply(hourlyRate));

        BigDecimal monthlySss = computeMonthlySssEmployeeShare(monthlySalary);
        BigDecimal monthlyPhilhealth = computeMonthlyPhilhealthEmployeeShare(monthlySalary);
        BigDecimal monthlyPagibig = computeMonthlyPagibigEmployeeShare(monthlySalary);

        // Semi-monthly employee shares are prorated only for a partial employment/contract cutoff.
        BigDecimal sssSemiMonthly = money(monthlySss.divide(TWO, 8, RoundingMode.HALF_UP)
                .multiply(eligibilityRatio));
        BigDecimal philhealthSemiMonthly = money(monthlyPhilhealth.divide(TWO, 8, RoundingMode.HALF_UP)
                .multiply(eligibilityRatio));
        BigDecimal pagibigSemiMonthly = money(monthlyPagibig.divide(TWO, 8, RoundingMode.HALF_UP)
                .multiply(eligibilityRatio));

        // BIR classifies basic salary as regular compensation and overtime/holiday
        // premiums as supplementary compensation. Mandatory employee shares are
        // excluded from taxable regular compensation. Attendance deductions reduce
        // the actual regular pay for this cutoff.
        BigDecimal taxableRegularCompensation = basicPay
                .subtract(lateAbsenceDeduction)
                .subtract(sssSemiMonthly)
                .subtract(philhealthSemiMonthly)
                .subtract(pagibigSemiMonthly)
                .max(BigDecimal.ZERO);
        BigDecimal taxableSupplementaryCompensation = overtimePay.add(premiumPay)
                .max(BigDecimal.ZERO);
        BigDecimal withholdingTax = computeSemiMonthlyWithholdingTax(
                taxableRegularCompensation, taxableSupplementaryCompensation);

        Payroll payroll = new Payroll();
        payroll.setEmployeeId(employeeId);
        payroll.setEmployeeName(employee.getFullName());
        payroll.setPosition(employee.getPosition());
        payroll.setPayPeriodStart(payPeriodStart);
        payroll.setPayPeriodEnd(payPeriodEnd);
        payroll.setBasicPay(basicPay);
        payroll.setOvertimePay(overtimePay);
        payroll.setPremiumPay(premiumPay);
        payroll.setSssContribution(sssSemiMonthly);
        payroll.setPhilhealthContribution(philhealthSemiMonthly);
        payroll.setPagibigContribution(pagibigSemiMonthly);
        payroll.setLateAbsenceDeduction(lateAbsenceDeduction);
        payroll.setWithholdingTax(withholdingTax);
        payroll.setPayrollStatus(Payroll.STATUS_DRAFT);
        payroll.setProcessedBy(processedBy);

        if (payroll.getNetPay().signum() < 0) {
            throw new IllegalStateException("Calculated net pay is negative. Review the salary and deduction inputs.");
        }
        return payroll;
    }

    public boolean isFinalizationWindow(LocalDate periodStart, LocalDate today) {
        return payrollDAO.isFinalizationWindow(periodStart, today);
    }

    public String finalizationWindowLabel(LocalDate periodStart) {
        return payrollDAO.finalizationWindowLabel(periodStart);
    }

    public boolean isValidSemiMonthlyPeriod(LocalDate start, LocalDate end) {
        if (start == null || end == null || !start.getMonth().equals(end.getMonth())
                || start.getYear() != end.getYear()) {
            return false;
        }
        if (start.getDayOfMonth() == 1) {
            return end.getDayOfMonth() == 15;
        }
        return start.getDayOfMonth() == 16 && end.getDayOfMonth() == end.lengthOfMonth();
    }

    private void validateSemiMonthlyPeriod(LocalDate start, LocalDate end) {
        if (!isValidSemiMonthlyPeriod(start, end)) {
            throw new IllegalArgumentException(
                    "Payroll periods must be either the 1st–15th or the 16th–last day of the same month.");
        }
    }

    /** NWPC 365-day equivalent daily rate for a monthly-paid employee. */
    public BigDecimal computeDailyRate(BigDecimal monthlyBasicSalary) {
        BigDecimal monthly = money(monthlyBasicSalary);
        if (monthly.signum() < 0) throw new IllegalArgumentException("Monthly salary cannot be negative.");
        return monthly.multiply(new BigDecimal("12"))
                .divide(new BigDecimal("365"), 8, RoundingMode.HALF_UP);
    }

    /** Hourly equivalent based on an eight-hour normal workday. */
    public BigDecimal computeHourlyRate(BigDecimal monthlyBasicSalary) {
        return computeDailyRate(monthlyBasicSalary)
                .divide(new BigDecimal("8"), 8, RoundingMode.HALF_UP);
    }

    public BigDecimal computeMonthlySssEmployeeShare(BigDecimal monthlyBasicSalary) {
        BigDecimal basic = money(monthlyBasicSalary);
        BigDecimal msc;
        if (basic.compareTo(SSS_MIN_MSC) <= 0) {
            msc = SSS_MIN_MSC;
        } else if (basic.compareTo(SSS_MAX_MSC) >= 0) {
            msc = SSS_MAX_MSC;
        } else {
            BigDecimal offset = basic.subtract(SSS_MIN_MSC);
            BigDecimal steps = offset.divide(SSS_BRACKET_STEP, 0, RoundingMode.HALF_UP);
            msc = SSS_MIN_MSC.add(steps.multiply(SSS_BRACKET_STEP)).min(SSS_MAX_MSC);
        }
        return money(msc.multiply(SSS_EMPLOYEE_RATE));
    }

    public BigDecimal computeMonthlyPhilhealthEmployeeShare(BigDecimal monthlyBasicSalary) {
        BigDecimal basic = money(monthlyBasicSalary);
        BigDecimal base = basic.max(PHILHEALTH_MIN_MONTHLY_BASE).min(PHILHEALTH_MAX_MONTHLY_BASE);
        return money(base.multiply(PHILHEALTH_EMPLOYEE_RATE));
    }

    public BigDecimal computeMonthlyPagibigEmployeeShare(BigDecimal monthlyBasicSalary) {
        BigDecimal basic = money(monthlyBasicSalary);
        if (basic.signum() <= 0) {
            return money(BigDecimal.ZERO);
        }
        if (basic.compareTo(PAGIBIG_LOW_THRESHOLD) <= 0) {
            return money(basic.multiply(PAGIBIG_LOW_RATE));
        }
        return money(basic.min(PAGIBIG_MAX_FUND_SALARY).multiply(PAGIBIG_STANDARD_RATE));
    }

    /**
     * Semi-monthly Annex E calculation for a standard payroll period.
     * The bracket is selected using regular taxable compensation, while the
     * marginal rate is applied to total regular + supplementary compensation.
     *
     * BIR exceptional cumulative-average cases (exempt regular compensation
     * with supplementary pay, supplementary >= regular compensation, or a
     * previous employer in the same year) require year-to-date and prior-employer
     * information that TymPay does not yet store. Those cases use the ordinary
     * combined-period table as a clearly documented estimate.
     */
    public BigDecimal computeSemiMonthlyWithholdingTax(
            BigDecimal regularTaxableIncome,
            BigDecimal supplementaryTaxableIncome) {
        BigDecimal regular = money(regularTaxableIncome).max(BigDecimal.ZERO);
        BigDecimal supplementary = money(supplementaryTaxableIncome).max(BigDecimal.ZERO);
        BigDecimal total = regular.add(supplementary);
        if (total.signum() <= 0) return money(BigDecimal.ZERO);

        BigDecimal firstThreshold = new BigDecimal("10417.00");
        BigDecimal secondThreshold = new BigDecimal("16667.00");
        BigDecimal thirdThreshold = new BigDecimal("33333.00");
        BigDecimal fourthThreshold = new BigDecimal("83333.00");
        BigDecimal fifthThreshold = new BigDecimal("333333.00");

        // BIR requires cumulative-average withholding for these exceptional cases.
        // Until year-to-date/previous-employer records are added, retain a visible
        // estimate rather than pretending the exceptional method was applied.
        if (regular.compareTo(firstThreshold) <= 0
                || supplementary.compareTo(regular) >= 0) {
            return computeSemiMonthlyWithholdingTax(total);
        }

        BigDecimal threshold;
        BigDecimal baseTax;
        BigDecimal rate;
        if (regular.compareTo(secondThreshold) < 0) {
            threshold = firstThreshold;
            baseTax = BigDecimal.ZERO;
            rate = new BigDecimal("0.15");
        } else if (regular.compareTo(thirdThreshold) < 0) {
            threshold = secondThreshold;
            baseTax = new BigDecimal("937.50");
            rate = new BigDecimal("0.20");
        } else if (regular.compareTo(fourthThreshold) < 0) {
            threshold = thirdThreshold;
            baseTax = new BigDecimal("4270.70");
            rate = new BigDecimal("0.25");
        } else if (regular.compareTo(fifthThreshold) < 0) {
            threshold = fourthThreshold;
            baseTax = new BigDecimal("16770.70");
            rate = new BigDecimal("0.30");
        } else {
            threshold = fifthThreshold;
            baseTax = new BigDecimal("91770.70");
            rate = new BigDecimal("0.35");
        }

        BigDecimal excess = total.subtract(threshold).max(BigDecimal.ZERO);
        return money(baseTax.add(excess.multiply(rate)));
    }

    /**
     * Ordinary semi-monthly table helper retained for the cumulative-average
     * approximation and compatibility with existing callers.
     */
    public BigDecimal computeSemiMonthlyWithholdingTax(BigDecimal semiMonthlyTaxableIncome) {
        BigDecimal taxable = money(semiMonthlyTaxableIncome).max(BigDecimal.ZERO);
        BigDecimal b1 = new BigDecimal("10417.00");
        BigDecimal b2 = new BigDecimal("16667.00");
        BigDecimal b3 = new BigDecimal("33333.00");
        BigDecimal b4 = new BigDecimal("83333.00");
        BigDecimal b5 = new BigDecimal("333333.00");

        if (taxable.compareTo(b1) <= 0) return money(BigDecimal.ZERO);
        if (taxable.compareTo(b2) < 0) {
            return money(taxable.subtract(b1).multiply(new BigDecimal("0.15")));
        }
        if (taxable.compareTo(b3) < 0) {
            return money(new BigDecimal("937.50")
                    .add(taxable.subtract(b2).multiply(new BigDecimal("0.20"))));
        }
        if (taxable.compareTo(b4) < 0) {
            return money(new BigDecimal("4270.70")
                    .add(taxable.subtract(b3).multiply(new BigDecimal("0.25"))));
        }
        if (taxable.compareTo(b5) < 0) {
            return money(new BigDecimal("16770.70")
                    .add(taxable.subtract(b4).multiply(new BigDecimal("0.30"))));
        }
        return money(new BigDecimal("91770.70")
                .add(taxable.subtract(b5).multiply(new BigDecimal("0.35"))));
    }

    public boolean saveDraft(Payroll payroll) throws SQLException {
        return payrollDAO.savePayroll(payroll);
    }

    public int finalizePayrollBatch(List<Payroll> payrolls, int payrollClerkUserId) throws SQLException {
        return payrollDAO.finalizePayrollBatch(payrolls, payrollClerkUserId);
    }

    public List<Payroll> getPayrollByPeriod(LocalDate start, LocalDate end) throws SQLException {
        validateSemiMonthlyPeriod(start, end);
        return payrollDAO.getPayrollByPeriod(start, end);
    }

    /**
     * Legacy method retained so older source files still compile. Individual
     * release is disabled to preserve batch atomicity and role verification.
     */
    @Deprecated
    public boolean releasePayroll(int payrollId) throws SQLException {
        throw new UnsupportedOperationException(
                "Individual payroll release is disabled. Use finalizePayrollBatch() with the active Payroll Clerk ID.");
    }

    private BigDecimal money(BigDecimal value) {
        return Objects.requireNonNullElse(value, BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public LocalDate cutoffStartFor(LocalDate date) {
        LocalDate target = Objects.requireNonNull(date, "date must not be null");
        return LocalDate.of(target.getYear(), target.getMonth(), target.getDayOfMonth() <= 15 ? 1 : 16);
    }

    public LocalDate cutoffEndFor(LocalDate date) {
        LocalDate target = Objects.requireNonNull(date, "date must not be null");
        return target.getDayOfMonth() <= 15
                ? LocalDate.of(target.getYear(), target.getMonth(), 15)
                : target.withDayOfMonth(target.lengthOfMonth());
    }

    public LocalDate[] semiMonthlyCutoff(java.time.YearMonth yearMonth, int halfOfMonth) {
        java.time.YearMonth ym = Objects.requireNonNull(yearMonth, "yearMonth must not be null");
        if (halfOfMonth == 1) return new LocalDate[] {ym.atDay(1), ym.atDay(15)};
        if (halfOfMonth == 2) return new LocalDate[] {ym.atDay(16), ym.atEndOfMonth()};
        throw new IllegalArgumentException("halfOfMonth must be 1 (1st-15th) or 2 (16th-end).");
    }

    public LocalDate[] nextSemiMonthlyCutoff(LocalDate currentCutoffStart) {
        LocalDate start = cutoffStartFor(currentCutoffStart);
        if (start.getDayOfMonth() == 1) {
            return new LocalDate[] {LocalDate.of(start.getYear(), start.getMonth(), 16), start.withDayOfMonth(start.lengthOfMonth())};
        }
        LocalDate nextMonth = start.plusMonths(1);
        return new LocalDate[] {LocalDate.of(nextMonth.getYear(), nextMonth.getMonth(), 1), LocalDate.of(nextMonth.getYear(), nextMonth.getMonth(), 15)};
    }

    public LocalDate[] previousSemiMonthlyCutoff(LocalDate currentCutoffStart) {
        LocalDate start = cutoffStartFor(currentCutoffStart);
        if (start.getDayOfMonth() == 16) {
            return new LocalDate[] {LocalDate.of(start.getYear(), start.getMonth(), 1), LocalDate.of(start.getYear(), start.getMonth(), 15)};
        }
        LocalDate prevMonth = start.minusMonths(1);
        return new LocalDate[] {LocalDate.of(prevMonth.getYear(), prevMonth.getMonth(), 16), prevMonth.withDayOfMonth(prevMonth.lengthOfMonth())};
    }
}
