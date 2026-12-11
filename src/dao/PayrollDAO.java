
package dao;

import db.DBConnection;
import model.Payroll;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class PayrollDAO {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    public BigDecimal getMonthlyBasicSalary(int employeeId) {
        String sql = "SELECT basic_salary FROM employees WHERE employee_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal salary = rs.getBigDecimal("basic_salary");
                    return salary == null ? ZERO : salary;
                }
            }

        } catch (SQLException e) {
            System.err.println("Error getting employee salary: " + e.getMessage());
        }

        return ZERO;
    }

    /**
     * Saves a payroll record and its itemized deductions.
     *
     * Returns:
     *   positive number = newly created payroll ID
     *   -1 = duplicate payroll or save failure
     *
     * Existing payroll records are never overwritten.
     */
    public int savePayroll(Payroll payroll) {

        if (payroll == null
                || payroll.getEmployeeId() <= 0
                || payroll.getCutoffStart() == null
                || payroll.getCutoffEnd() == null) {
            return -1;
        }

        String duplicateSql =
                "SELECT payroll_id FROM payroll " +
                "WHERE employee_id = ? AND cutoff_start = ? AND cutoff_end = ?";

        String insertSql =
                "INSERT INTO payroll " +
                "(employee_id, cutoff_start, cutoff_end, basic_salary, " +
                "overtime_pay, gross_salary, total_deductions, net_salary, " +
                "payroll_status, processed_by) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        String deductionSql =
                "INSERT INTO payroll_deductions " +
                "(payroll_id, deduction_name, deduction_amount, description) " +
                "VALUES (?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection()) {

            conn.setAutoCommit(false);

            try {
                // Prevent duplicate payroll for the same employee and cutoff.
                try (PreparedStatement check = conn.prepareStatement(duplicateSql)) {
                    check.setInt(1, payroll.getEmployeeId());
                    check.setDate(2, Date.valueOf(payroll.getCutoffStart()));
                    check.setDate(3, Date.valueOf(payroll.getCutoffEnd()));

                    try (ResultSet rs = check.executeQuery()) {
                        if (rs.next()) {
                            conn.rollback();
                            return -1;
                        }
                    }
                }

                int payrollId;

                try (PreparedStatement ps = conn.prepareStatement(
                        insertSql, Statement.RETURN_GENERATED_KEYS)) {

                    ps.setInt(1, payroll.getEmployeeId());
                    ps.setDate(2, Date.valueOf(payroll.getCutoffStart()));
                    ps.setDate(3, Date.valueOf(payroll.getCutoffEnd()));
                    ps.setBigDecimal(4, safe(payroll.getBasicSalary()));
                    ps.setBigDecimal(5, safe(payroll.getOvertimePay()));
                    ps.setBigDecimal(6, safe(payroll.getGrossSalary()));
                    ps.setBigDecimal(7, safe(payroll.getTotalDeductions()));
                    ps.setBigDecimal(8, safe(payroll.getNetSalary()));
                    ps.setString(9, payroll.getPayrollStatus());
                    ps.setInt(10, payroll.getProcessedBy());

                    if (ps.executeUpdate() == 0) {
                        conn.rollback();
                        return -1;
                    }

                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) {
                            conn.rollback();
                            return -1;
                        }

                        payrollId = keys.getInt(1);
                    }
                }

                // Save each deduction separately.
                try (PreparedStatement ps = conn.prepareStatement(deductionSql)) {

                    addDeduction(ps, payrollId, "SSS Contribution",
                            payroll.getSssContribution());

                    addDeduction(ps, payrollId, "PhilHealth Contribution",
                            payroll.getPhilhealthContribution());

                    addDeduction(ps, payrollId, "Pag-IBIG Contribution",
                            payroll.getPagibigContribution());

                    addDeduction(ps, payrollId, "Withholding Tax",
                            payroll.getWithholdingTax());

                    addDeduction(ps, payrollId, "Late/Absence Deduction",
                            payroll.getLateAbsenceDeduction());

                    ps.executeBatch();
                }

                conn.commit();
                return payrollId;

            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }

        } catch (SQLException e) {
            System.err.println("Error saving payroll: " + e.getMessage());
            return -1;
        }
    }

    private void addDeduction(
            PreparedStatement ps,
            int payrollId,
            String name,
            BigDecimal amount
    ) throws SQLException {

        BigDecimal value = safe(amount);

        if (value.compareTo(ZERO) <= 0) {
            return;
        }

        ps.setInt(1, payrollId);
        ps.setString(2, name);
        ps.setBigDecimal(3, value);
        ps.setString(4, name);
        ps.addBatch();
    }

    public boolean updatePayrollStatus(int payrollId, String status) {

        if (payrollId <= 0 || !isValidStatus(status)) {
            return false;
        }

        String sql =
                "UPDATE payroll SET payroll_status = ?, " +
                "processed_at = CASE " +
                "WHEN ? IN ('Processed', 'Released') " +
                "THEN COALESCE(processed_at, NOW()) " +
                "ELSE processed_at END " +
                "WHERE payroll_id = ? AND payroll_status <> 'Released'";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, status);
            ps.setString(2, status);
            ps.setInt(3, payrollId);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            System.err.println("Error updating payroll status: " + e.getMessage());
            return false;
        }
    }

    public boolean processPayroll(int payrollId) {
        return updatePayrollStatus(payrollId, Payroll.STATUS_PROCESSED);
    }

    public boolean releasePayroll(int payrollId) {
        return updatePayrollStatus(payrollId, Payroll.STATUS_FINALIZED);
    }

    public List<Payroll> getPayrollByPeriod(
            LocalDate cutoffStart,
            LocalDate cutoffEnd
    ) {

        List<Payroll> payrollList = new ArrayList<>();

        String sql =
                "SELECT p.*, " +
                "CONCAT_WS(' ', e.first_name, " +
                "NULLIF(e.middle_name, ''), e.last_name) AS employee_name, " +
                "e.position " +
                "FROM payroll p " +
                "INNER JOIN employees e ON p.employee_id = e.employee_id " +
                "WHERE p.cutoff_start = ? AND p.cutoff_end = ? " +
                "ORDER BY e.last_name, e.first_name";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(1, Date.valueOf(cutoffStart));
            ps.setDate(2, Date.valueOf(cutoffEnd));

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    Payroll payroll = new Payroll();

                    payroll.setPayrollId(rs.getInt("payroll_id"));
                    payroll.setEmployeeId(rs.getInt("employee_id"));
                    payroll.setEmployeeName(rs.getString("employee_name"));
                    payroll.setPosition(rs.getString("position"));

                    payroll.setCutoffStart(
                            rs.getDate("cutoff_start").toLocalDate());

                    payroll.setCutoffEnd(
                            rs.getDate("cutoff_end").toLocalDate());

                    payroll.setBasicSalary(rs.getBigDecimal("basic_salary"));
                    payroll.setOvertimePay(rs.getBigDecimal("overtime_pay"));
                    payroll.setGrossSalary(rs.getBigDecimal("gross_salary"));
                    payroll.setTotalDeductions(rs.getBigDecimal("total_deductions"));
                    payroll.setNetSalary(rs.getBigDecimal("net_salary"));
                    payroll.setPayrollStatus(rs.getString("payroll_status"));
                    payroll.setProcessedBy(rs.getInt("processed_by"));

                    payrollList.add(payroll);
                }
            }

        } catch (SQLException e) {
            System.err.println("Error retrieving payroll: " + e.getMessage());
        }

        return payrollList;
    }

    public BigDecimal getTotalOvertimeHours(
            int employeeId,
            LocalDate cutoffStart,
            LocalDate cutoffEnd
    ) {

        String sql =
                "SELECT COALESCE(SUM(overtime_hours), 0) AS total_overtime " +
                "FROM attendance " +
                "WHERE employee_id = ? " +
                "AND attendance_date BETWEEN ? AND ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);
            ps.setDate(2, Date.valueOf(cutoffStart));
            ps.setDate(3, Date.valueOf(cutoffEnd));

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return safe(rs.getBigDecimal("total_overtime"));
                }
            }

        } catch (SQLException e) {
            System.err.println("Error retrieving overtime: " + e.getMessage());
        }

        return ZERO;
    }

    public List<PayrollEmployee> getActiveEmployees() {

        List<PayrollEmployee> employees = new ArrayList<>();

        String sql =
                "SELECT employee_id, employee_code, " +
                "CONCAT_WS(' ', first_name, " +
                "NULLIF(middle_name, ''), last_name) AS employee_name, " +
                "position, basic_salary " +
                "FROM employees " +
                "WHERE employee_status = 'Active' " +
                "ORDER BY last_name, first_name";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                PayrollEmployee employee = new PayrollEmployee();

                employee.setEmployeeId(rs.getInt("employee_id"));
                employee.setEmployeeCode(rs.getString("employee_code"));
                employee.setName(rs.getString("employee_name"));
                employee.setPosition(rs.getString("position"));
                employee.setBasicSalary(rs.getBigDecimal("basic_salary"));

                employees.add(employee);
            }

        } catch (SQLException e) {
            System.err.println("Error retrieving active employees: " + e.getMessage());
        }

        return employees;
    }

    private BigDecimal safe(BigDecimal amount) {
        return amount == null ? ZERO : amount;
    }

    private boolean isValidStatus(String status) {
        return Payroll.STATUS_DRAFT.equals(status)
                || Payroll.STATUS_PROCESSED.equals(status)
                || Payroll.STATUS_FINALIZED.equals(status);
    }

    public static class PayrollEmployee {

        private int employeeId;
        private String employeeCode;
        private String name;
        private String position;
        private BigDecimal basicSalary = ZERO;

        public int getEmployeeId() {
            return employeeId;
        }

        public void setEmployeeId(int employeeId) {
            this.employeeId = employeeId;
        }

        public String getEmployeeCode() {
            return employeeCode;
        }

        public void setEmployeeCode(String employeeCode) {
            this.employeeCode = employeeCode;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getPosition() {
            return position;
        }

        public void setPosition(String position) {
            this.position = position;
        }

        public BigDecimal getBasicSalary() {
            return basicSalary;
        }

        public void setBasicSalary(BigDecimal basicSalary) {
            this.basicSalary = basicSalary == null ? ZERO : basicSalary;
        }
    }
}
