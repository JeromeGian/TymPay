
package service;

import java.sql.SQLException;

import dao.EmployeePayslipDAO;
import dao.EmployeePayslipDAO.PayslipRecord;

public class EmployeePayslipService {

    private final EmployeePayslipDAO payslipDAO =
            new EmployeePayslipDAO();

    public PayslipRecord getLatestReleasedPayslip(int employeeId)
            throws SQLException {

        if (employeeId <= 0) {
            throw new IllegalArgumentException(
                "Invalid employee ID."
            );
        }

        return payslipDAO.getLatestReleasedPayslip(employeeId);
    }
}
