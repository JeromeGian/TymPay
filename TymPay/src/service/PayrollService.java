
package service;

import dao.PayrollDAO;
import model.Payroll;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class PayrollService {

    private final PayrollDAO payrollDAO = new PayrollDAO();

    public Payroll generateDraft(
            int employeeId,
            LocalDate cutoffStart,
            LocalDate cutoffEnd,
            int processedBy) throws SQLException {

        if (cutoffStart == null || cutoffEnd == null) {
            throw new IllegalArgumentException("Please select a payroll period.");
        }

        if (cutoffEnd.isBefore(cutoffStart)) {
            throw new IllegalArgumentException("Invalid payroll period.");
        }

        BigDecimal monthlySalary =
                payrollDAO.getMonthlyBasicSalary(employeeId);

        if (monthlySalary == null) {
            throw new IllegalArgumentException(
                    "Active employee or basic salary was not found.");
        }

        BigDecimal semiMonthlyBasic = monthlySalary
                .divide(new BigDecimal("2"), 2, RoundingMode.HALF_UP);

        Payroll payroll = new Payroll();

        payroll.setEmployeeId(employeeId);
        payroll.setCutoffStart(cutoffStart);
        payroll.setCutoffEnd(cutoffEnd);
        payroll.setBasicSalary(semiMonthlyBasic);

        // Overtime hours are retrieved separately.
        // Monetary overtime computation awaits the approved rate.
        payroll.setOvertimePay(BigDecimal.ZERO);

        payroll.setGrossSalary(semiMonthlyBasic);
        payroll.setTotalDeductions(BigDecimal.ZERO);
        payroll.setNetSalary(semiMonthlyBasic);
        payroll.setPayrollStatus("Draft");
        payroll.setProcessedBy(processedBy);

        return payroll;
    }

    public boolean saveDraft(Payroll payroll) throws SQLException {
        return payrollDAO.savePayroll(payroll);
    }

    public List<Payroll> getPayrollByPeriod(
            LocalDate start, LocalDate end) throws SQLException {
        return payrollDAO.getPayrollByPeriod(start, end);
    }

    public boolean releasePayroll(int payrollId) throws SQLException {
        return payrollDAO.updatePayrollStatus(payrollId, "Released");
    }
}
