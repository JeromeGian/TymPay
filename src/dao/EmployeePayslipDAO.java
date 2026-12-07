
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

public class EmployeePayslipDAO {

    public static class PayslipRecord {
        public int payrollId;
        public Date cutoffStart;
        public Date cutoffEnd;
        public int workedDays;

        public String position;

        public BigDecimal basicPay;
        public BigDecimal overtimePay;
        public BigDecimal grossPay;
        public BigDecimal totalDeductions;
        public BigDecimal netPay;

        public Map<String, BigDecimal> deductions =
                new LinkedHashMap<String, BigDecimal>();
    }

    public PayslipRecord getLatestReleasedPayslip(int employeeId)
            throws SQLException {

        String sql =
            "SELECT p.payroll_id, p.cutoff_start, p.cutoff_end, " +
            "p.basic_salary, p.overtime_pay, p.gross_salary, " +
            "p.total_deductions, p.net_salary, e.position, " +
            "(SELECT COUNT(DISTINCT a.attendance_date) " +
            " FROM attendance a " +
            " WHERE a.employee_id = p.employee_id " +
            " AND a.attendance_date BETWEEN p.cutoff_start AND p.cutoff_end " +
            " AND a.attendance_status IN ('Present','Late','Half Day')" +
            ") AS worked_days " +
            "FROM payroll p " +
            "INNER JOIN employees e ON e.employee_id = p.employee_id " +
            "INNER JOIN payslips ps ON ps.payroll_id = p.payroll_id " +
            "WHERE p.employee_id = ? " +
            "AND p.payroll_status = 'Released' " +
            "ORDER BY p.cutoff_end DESC, p.payroll_id DESC " +
            "LIMIT 1";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {
                    return null;
                }

                PayslipRecord record = new PayslipRecord();

                record.payrollId = rs.getInt("payroll_id");
                record.cutoffStart = rs.getDate("cutoff_start");
                record.cutoffEnd = rs.getDate("cutoff_end");

                record.basicPay = rs.getBigDecimal("basic_salary");
                record.overtimePay = rs.getBigDecimal("overtime_pay");
                record.grossPay = rs.getBigDecimal("gross_salary");
                record.totalDeductions =
                        rs.getBigDecimal("total_deductions");
                record.netPay = rs.getBigDecimal("net_salary");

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
