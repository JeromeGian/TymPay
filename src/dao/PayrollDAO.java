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
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class PayrollDAO {

    public boolean savePayroll(Payroll payroll) throws SQLException {
        String sql = "INSERT INTO payroll "
                + "(employee_id, pay_period_start, pay_period_end, basic_pay, overtime_pay, "
                + "sss_contribution, philhealth_contribution, pagibig_contribution, "
                + "withholding_tax, late_absence_deduction, gross_pay, total_deductions, net_pay, "
                + "payroll_status, processed_by) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setInt(1, payroll.getEmployeeId());
            stmt.setDate(2, payroll.getPayPeriodStart() != null ? Date.valueOf(payroll.getPayPeriodStart()) : null);
            stmt.setDate(3, payroll.getPayPeriodEnd() != null ? Date.valueOf(payroll.getPayPeriodEnd()) : null);
            stmt.setBigDecimal(4, payroll.getBasicPay());
            stmt.setBigDecimal(5, payroll.getOvertimePay());
            stmt.setBigDecimal(6, payroll.getSssContribution());
            stmt.setBigDecimal(7, payroll.getPhilhealthContribution());
            stmt.setBigDecimal(8, payroll.getPagibigContribution());
            stmt.setBigDecimal(9, payroll.getWithholdingTax());
            stmt.setBigDecimal(10, payroll.getLateAbsenceDeduction());
            stmt.setBigDecimal(11, payroll.getGrossPay());
            stmt.setBigDecimal(12, payroll.getTotalDeductions());
            stmt.setBigDecimal(13, payroll.getNetPay());
            stmt.setString(14, payroll.getPayrollStatus() != null ? payroll.getPayrollStatus() : Payroll.STATUS_DRAFT);

            if (payroll.getProcessedBy() > 0) {
                stmt.setInt(15, payroll.getProcessedBy());
            } else {
                stmt.setNull(15, Types.INTEGER);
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

    public boolean updatePayrollStatus(int payrollId, String status) throws SQLException {
        String sql = "UPDATE payroll SET payroll_status = ? WHERE payroll_id = ?";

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

        String sql = "SELECT p.*, e.employee_name, e.position "
                + "FROM payroll p "
                + "LEFT JOIN employees e ON p.employee_id = e.employee_id "
                + "WHERE p.pay_period_start = ? AND p.pay_period_end = ? "
                + "ORDER BY p.employee_id";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setDate(1, Date.valueOf(start));
            stmt.setDate(2, Date.valueOf(end));

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Payroll p = new Payroll();

                    p.setPayrollId(rs.getInt("payroll_id"));
                    p.setEmployeeId(rs.getInt("employee_id"));
                    p.setEmployeeName(rs.getString("employee_name"));
                    p.setPosition(rs.getString("position"));

                    Date startDate = rs.getDate("pay_period_start");
                    Date endDate = rs.getDate("pay_period_end");
                    p.setPayPeriodStart(startDate != null ? startDate.toLocalDate() : null);
                    p.setPayPeriodEnd(endDate != null ? endDate.toLocalDate() : null);

                    p.setBasicPay(rs.getBigDecimal("basic_pay"));
                    p.setOvertimePay(rs.getBigDecimal("overtime_pay"));
                    p.setSssContribution(rs.getBigDecimal("sss_contribution"));
                    p.setPhilhealthContribution(rs.getBigDecimal("philhealth_contribution"));
                    p.setPagibigContribution(rs.getBigDecimal("pagibig_contribution"));
                    p.setWithholdingTax(rs.getBigDecimal("withholding_tax"));
                    p.setLateAbsenceDeduction(rs.getBigDecimal("late_absence_deduction"));
                    p.setPayrollStatus(rs.getString("payroll_status"));
                    p.setProcessedBy(rs.getInt("processed_by"));

                    list.add(p);
                }
            }
        }

        return list;
    }

    public BigDecimal getMonthlyBasicSalary(int employeeId) throws SQLException {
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
