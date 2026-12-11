package dao;

import db.DBConnection;
import model.Payroll;
import model.PayrollDeduction;
import model.SystemConstants;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class PayrollDAO {

    public boolean savePayroll(Payroll payroll) throws SQLException {
        String insertPayrollSql = "INSERT INTO payroll "
                + "(employee_id, pay_period_start, pay_period_end, basic_pay, overtime_pay, "
                + "gross_pay, total_deductions, net_pay, payroll_status, processed_by) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        String insertDeductionSql = "INSERT INTO payroll_deductions "
                + "(payroll_id, deduction_name, deduction_amount, description) "
                + "VALUES (?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                int generatedId = 0;

                try (PreparedStatement stmt = conn.prepareStatement(
                        insertPayrollSql, Statement.RETURN_GENERATED_KEYS)) {

                    stmt.setInt(1, payroll.getEmployeeId());
                    stmt.setDate(2, payroll.getPayPeriodStart() != null
                            ? Date.valueOf(payroll.getPayPeriodStart()) : null);
                    stmt.setDate(3, payroll.getPayPeriodEnd() != null
                            ? Date.valueOf(payroll.getPayPeriodEnd()) : null);
                    stmt.setBigDecimal(4, safeMoney(payroll.getBasicPay()));
                    stmt.setBigDecimal(5, safeMoney(payroll.getOvertimePay()));
                    stmt.setBigDecimal(6, safeMoney(payroll.getGrossPay()));
                    stmt.setBigDecimal(7, safeMoney(payroll.getTotalDeductions()));
                    stmt.setBigDecimal(8, safeMoney(payroll.getNetPay()));
                    stmt.setString(9, payroll.getPayrollStatus() != null
                            ? payroll.getPayrollStatus() : Payroll.STATUS_DRAFT);

                    if (payroll.getProcessedBy() > 0) {
                        stmt.setInt(10, payroll.getProcessedBy());
                    } else {
                        stmt.setNull(10, Types.INTEGER);
                    }

                    int affected = stmt.executeUpdate();
                    if (affected == 0) {
                        conn.rollback();
                        return false;
                    }

                    try (ResultSet keys = stmt.getGeneratedKeys()) {
                        if (keys.next()) {
                            generatedId = keys.getInt(1);
                            payroll.setPayrollId(generatedId);
                        }
                    }
                }

                List<PayrollDeduction> deductionRows = payroll.getDeductions().isEmpty()
                        ? payroll.toDeductionRows()
                        : payroll.getDeductions();

                if (!deductionRows.isEmpty() && generatedId > 0) {
                    try (PreparedStatement dedStmt = conn.prepareStatement(insertDeductionSql)) {
                        for (PayrollDeduction item : deductionRows) {
                            BigDecimal amount = safeMoney(item.getDeductionAmount());
                            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                                continue;
                            }
                            item.setPayrollId(generatedId);
                            dedStmt.setInt(1, generatedId);
                            dedStmt.setString(2, item.getDeductionName());
                            dedStmt.setBigDecimal(3, amount);
                            dedStmt.setString(4, item.getDescription());
                            dedStmt.addBatch();
                        }
                        dedStmt.executeBatch();
                    }
                }

                conn.commit();
                return true;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(previousAutoCommit);
            }
        }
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

    public List<Payroll> getPayrollByPeriod(LocalDate start, LocalDate end) throws SQLException {
        List<Payroll> list = new ArrayList<>();
        Map<Integer, Payroll> byPayrollId = new HashMap<>();

        String sql = "SELECT p.*, e.first_name, e.middle_name, e.last_name, e.position "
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

                    int payrollId = rs.getInt("payroll_id");
                    p.setPayrollId(payrollId);
                    p.setEmployeeId(rs.getInt("employee_id"));
                    p.setEmployeeName(formatFullName(
                            rs.getString("first_name"),
                            rs.getString("middle_name"),
                            rs.getString("last_name")
                    ));
                    p.setPosition(rs.getString("position"));

                    Date startDate = rs.getDate("pay_period_start");
                    Date endDate = rs.getDate("pay_period_end");
                    p.setPayPeriodStart(startDate != null ? startDate.toLocalDate() : null);
                    p.setPayPeriodEnd(endDate != null ? endDate.toLocalDate() : null);

                    p.setBasicPay(rs.getBigDecimal("basic_pay"));
                    p.setOvertimePay(rs.getBigDecimal("overtime_pay"));
                    p.setPayrollStatus(rs.getString("payroll_status"));
                    p.setProcessedBy(rs.getInt("processed_by"));

                    list.add(p);
                    byPayrollId.put(payrollId, p);
                }
            }

            if (!byPayrollId.isEmpty()) {
                loadDeductionsForPayrolls(conn, byPayrollId);
            }
        }

        return list;
    }

    private void loadDeductionsForPayrolls(Connection conn, Map<Integer, Payroll> byPayrollId)
            throws SQLException {

        StringBuilder placeholders = new StringBuilder();
        for (int i = 0; i < byPayrollId.size(); i++) {
            if (i > 0) {
                placeholders.append(", ");
            }
            placeholders.append("?");
        }

        String sql = "SELECT deduction_id, payroll_id, deduction_name, deduction_amount, "
                + "description, created_at "
                + "FROM payroll_deductions "
                + "WHERE payroll_id IN (" + placeholders + ") "
                + "ORDER BY deduction_id";

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            int idx = 1;
            for (Integer payrollId : byPayrollId.keySet()) {
                stmt.setInt(idx++, payrollId);
            }

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    int payrollId = rs.getInt("payroll_id");
                    Payroll payroll = byPayrollId.get(payrollId);
                    if (payroll == null) {
                        continue;
                    }

                    PayrollDeduction item = new PayrollDeduction();
                    item.setDeductionId(rs.getInt("deduction_id"));
                    item.setPayrollId(payrollId);
                    item.setDeductionName(rs.getString("deduction_name"));
                    item.setDeductionAmount(rs.getBigDecimal("deduction_amount"));
                    item.setDescription(rs.getString("description"));
                    item.setCreatedAt(rs.getTimestamp("created_at"));

                    payroll.getDeductions().add(item);
                    applyDeductionToField(payroll, item.getDeductionName(), item.getDeductionAmount());
                }
            }
        }
    }

    private void applyDeductionToField(Payroll payroll, String name, BigDecimal amount) {
        if (name == null) {
            return;
        }
        String normalized = name.trim().toLowerCase(Locale.ENGLISH);
        BigDecimal value = safeMoney(amount);

        if (normalized.contains("sss")) {
            payroll.setSssContribution(safeMoney(payroll.getSssContribution()).add(value));
        } else if (normalized.contains("philhealth")) {
            payroll.setPhilhealthContribution(safeMoney(payroll.getPhilhealthContribution()).add(value));
        } else if (normalized.contains("pag-ibig") || normalized.contains("pagibig") || normalized.contains("hdmf")) {
            payroll.setPagibigContribution(safeMoney(payroll.getPagibigContribution()).add(value));
        } else if (normalized.contains("tax") || normalized.contains("withholding")) {
            payroll.setWithholdingTax(safeMoney(payroll.getWithholdingTax()).add(value));
        } else if (normalized.contains("late") || normalized.contains("absent") || normalized.contains("absence")) {
            payroll.setLateAbsenceDeduction(safeMoney(payroll.getLateAbsenceDeduction()).add(value));
        }
    }

    public BigDecimal getMonthlyBasicSalary(int employeeId) throws SQLException {
        String sql = "SELECT basic_salary FROM employees "
                + "WHERE employee_id = ? AND employee_status = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, employeeId);
            stmt.setString(2, SystemConstants.ACCOUNT_ACTIVE);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getBigDecimal("basic_salary");
                }
            }
        }

        return null;
    }

    public BigDecimal getTotalOvertimeHours(int employeeId, LocalDate start, LocalDate end)
            throws SQLException {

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

    private String formatFullName(String first, String middle, String last) {
        StringBuilder sb = new StringBuilder();
        if (first != null && !first.isBlank()) {
            sb.append(first.trim());
        }
        if (middle != null && !middle.isBlank()) {
            if (sb.length() > 0) {
                sb.append(" ");
            }
            sb.append(middle.trim());
        }
        if (last != null && !last.isBlank()) {
            if (sb.length() > 0) {
                sb.append(" ");
            }
            sb.append(last.trim());
        }
        return sb.toString();
    }

    private BigDecimal safeMoney(BigDecimal value) {
        return Objects.requireNonNullElse(value, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }
}