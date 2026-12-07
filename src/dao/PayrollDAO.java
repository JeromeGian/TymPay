
package dao;

import db.DBConnection;
import model.Payroll;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class PayrollDAO {

    public List<ResultSet> unusedPlaceholder() {
        return new ArrayList<>();
    }

    public boolean savePayroll(Payroll payroll) throws SQLException {

        String sql = "INSERT INTO payroll "
                + "(employee_id, cutoff_start, cutoff_end, basic_salary, "
                + "overtime_pay, gross_salary, total_deductions, net_salary, "
                + "payroll_status, processed_by) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setInt(1, payroll.getEmployeeId());
            stmt.setDate(2, Date.valueOf(payroll.getCutoffStart()));
            stmt.setDate(3, Date.valueOf(payroll.getCutoffEnd()));
            stmt.setBigDecimal(4, payroll.getBasicSalary());
            stmt.setBigDecimal(5, payroll.getOvertimePay());
            stmt.setBigDecimal(6, payroll.getGrossSalary());
            stmt.setBigDecimal(7, payroll.getTotalDeductions());
            stmt.setBigDecimal(8, payroll.getNetSalary());
            stmt.setString(9, payroll.getPayrollStatus());

            if (payroll.getProcessedBy() > 0) {
                stmt.setInt(10, payroll.getProcessedBy());
            } else {
                stmt.setNull(10, java.sql.Types.INTEGER);
            }

            int affected = stmt.executeUpdate();

            if (affected > 0) {
                try (ResultSet keys = stmt.getGeneratedKeys()) {
                    if (keys.next()) {
                        payroll.setPayrollId(keys.getInt(1));
                    }
                }
                return true;
            }
        }

        return false;
    }

    public boolean updatePayrollStatus(int payrollId, String status)
            throws SQLException {

        String sql = "UPDATE payroll SET payroll_status = ? "
                + "WHERE payroll_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, status);
            stmt.setInt(2, payrollId);

            return stmt.executeUpdate() > 0;
        }
    }

    public List<Payroll> getPayrollByPeriod(
            java.time.LocalDate start,
            java.time.LocalDate end) throws SQLException {

        List<Payroll> list = new ArrayList<>();

        String sql = "SELECT * FROM payroll "
                + "WHERE cutoff_start = ? AND cutoff_end = ? "
                + "ORDER BY employee_id";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setDate(1, Date.valueOf(start));
            stmt.setDate(2, Date.valueOf(end));

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Payroll p = new Payroll();

                    p.setPayrollId(rs.getInt("payroll_id"));
                    p.setEmployeeId(rs.getInt("employee_id"));
                    p.setCutoffStart(rs.getDate("cutoff_start").toLocalDate());
                    p.setCutoffEnd(rs.getDate("cutoff_end").toLocalDate());
                    p.setBasicSalary(rs.getBigDecimal("basic_salary"));
                    p.setOvertimePay(rs.getBigDecimal("overtime_pay"));
                    p.setGrossSalary(rs.getBigDecimal("gross_salary"));
                    p.setTotalDeductions(rs.getBigDecimal("total_deductions"));
                    p.setNetSalary(rs.getBigDecimal("net_salary"));
                    p.setPayrollStatus(rs.getString("payroll_status"));
                    p.setProcessedBy(rs.getInt("processed_by"));

                    list.add(p);
                }
            }
        }

        return list;
    }

    public BigDecimal getMonthlyBasicSalary(int employeeId)
            throws SQLException {

        String sql = "SELECT basic_salary FROM employees "
                + "WHERE employee_id = ? AND employee_status = 'Active'";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, employeeId);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getBigDecimal("basic_salary");
                }
            }
        }

        return null;
    }

    public BigDecimal getTotalOvertimeHours(
            int employeeId,
            java.time.LocalDate start,
            java.time.LocalDate end) throws SQLException {

        String sql = "SELECT COALESCE(SUM(overtime_hours), 0) AS total_overtime "
                + "FROM attendance "
                + "WHERE employee_id = ? "
                + "AND attendance_date BETWEEN ? AND ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, employeeId);
            stmt.setDate(2, Date.valueOf(start));
            stmt.setDate(3, Date.valueOf(end));

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getBigDecimal("total_overtime");
                }
            }
        }

        return BigDecimal.ZERO;
    }
}
