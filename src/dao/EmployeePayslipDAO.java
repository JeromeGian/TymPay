package dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

import db.DBConnection;
import model.Payroll;

public class EmployeePayslipDAO {

    public static class PayslipRecord {
        public int payrollId;
        public Date payPeriodStart;
        public Date payPeriodEnd;
        public int workedDays;

        public String position;

        public BigDecimal basicPay;
        public BigDecimal overtimePay;
        public BigDecimal premiumPay;
        public BigDecimal grossPay;
        public BigDecimal totalDeductions;
        public BigDecimal netPay;

        public Map<String, BigDecimal> deductions =
                new LinkedHashMap<String, BigDecimal>();
    }

    public PayslipRecord getLatestReleasedPayslip(int employeeId)
            throws SQLException {

        String sql =
            "SELECT p.payroll_id, p.pay_period_start, p.pay_period_end, " +
            "p.basic_pay, p.overtime_pay, p.premium_pay, p.gross_pay, " +
            "p.total_deductions, p.net_pay, e.position, " +
            "(SELECT COUNT(DISTINCT a.attendance_date) " +
            " FROM attendance a " +
            " WHERE a.employee_id = p.employee_id " +
            " AND a.attendance_date BETWEEN p.pay_period_start AND p.pay_period_end " +
            " AND a.attendance_status IN ('Present','Late','Half Day')" +
            ") AS worked_days " +
            "FROM payroll p " +
            "INNER JOIN employees e ON e.employee_id = p.employee_id " +
            "INNER JOIN payslips ps ON ps.payroll_id = p.payroll_id " +
            "WHERE p.employee_id = ? " +
            "AND p.payroll_status = ? " +
            "ORDER BY p.pay_period_end DESC, p.payroll_id DESC " +
            "LIMIT 1";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);
            ps.setString(2, Payroll.STATUS_RELEASED);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {
                    return null;
                }

                PayslipRecord record = new PayslipRecord();

                record.payrollId = rs.getInt("payroll_id");
                record.payPeriodStart = rs.getDate("pay_period_start");
                record.payPeriodEnd = rs.getDate("pay_period_end");

                record.basicPay = rs.getBigDecimal("basic_pay");
                record.overtimePay = rs.getBigDecimal("overtime_pay");
                record.premiumPay = rs.getBigDecimal("premium_pay");
                record.grossPay = rs.getBigDecimal("gross_pay");
                record.totalDeductions = rs.getBigDecimal("total_deductions");
                record.netPay = rs.getBigDecimal("net_pay");

                record.position = rs.getString("position");
                record.workedDays = rs.getInt("worked_days");

                loadDeductions(conn, record);

                return record;
            }
        }
    }

    private void loadDeductions(Connection conn, PayslipRecord record)
            throws SQLException {

        String sql =
            "SELECT deduction_name, SUM(deduction_amount) AS amount " +
            "FROM payroll_deductions " +
            "WHERE payroll_id = ? " +
            "GROUP BY deduction_name " +
            "ORDER BY MIN(deduction_id)";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, record.payrollId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    String name = rs.getString("deduction_name");
                    BigDecimal amount = rs.getBigDecimal("amount");

                    record.deductions.put(
                        name,
                        amount == null ? BigDecimal.ZERO : amount
                    );
                }
            }
        }
    }
}