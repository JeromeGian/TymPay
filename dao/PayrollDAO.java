
package dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;

import db.DBConnection;
import model.Payroll;

public class PayrollDAO {

    // SAVE FINALIZED PAYROLL, DEDUCTIONS, AND PAYSLIP
    public int saveFinalizedPayroll(Payroll payroll) throws SQLException {

        validatePayroll(payroll);

        String payrollSQL =
                "INSERT INTO payroll "
                + "(employee_id, cutoff_start, cutoff_end, basic_salary, "
                + "overtime_pay, gross_salary, total_deductions, "
                + "net_salary, payroll_status, processed_by, processed_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'Processed', ?, NOW())";

        String deductionSQL =
                "INSERT INTO payroll_deductions "
                + "(payroll_id, deduction_name, deduction_amount, description) "
                + "VALUES (?, ?, ?, ?)";

        String payslipSQL =
                "INSERT INTO payslips "
                + "(payroll_id, payslip_number, generated_at, file_path) "
                + "VALUES (?, ?, NOW(), NULL)";

        try (Connection conn = DBConnection.getConnection()) {

            conn.setAutoCommit(false);

            try {

                int payrollId;

                // 1. SAVE PAYROLL RECORD
                try (PreparedStatement ps = conn.prepareStatement(
                        payrollSQL, Statement.RETURN_GENERATED_KEYS)) {

                    ps.setInt(1, payroll.getEmployeeId());
                    ps.setDate(2, Date.valueOf(payroll.getCutoffStart()));
                    ps.setDate(3, Date.valueOf(payroll.getCutoffEnd()));
                    ps.setBigDecimal(4, payroll.getBasicSalary());
                    ps.setBigDecimal(5, payroll.getOvertimePay());
                    ps.setBigDecimal(6, payroll.getGrossSalary());
                    ps.setBigDecimal(7, payroll.getTotalDeductions());
                    ps.setBigDecimal(8, payroll.getNetSalary());

                    if (payroll.getProcessedBy() == null
                            || payroll.getProcessedBy().isBlank()) {
                        ps.setNull(9, Types.VARCHAR);
                    } else {
                        ps.setString(9, payroll.getProcessedBy().trim());
                    }

                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Failed to save payroll record.");
                    }

                    try (ResultSet rs = ps.getGeneratedKeys()) {

                        if (rs.next()) {
                            payrollId = rs.getInt(1);
                        } else {
                            throw new SQLException(
                                    "Failed to retrieve generated payroll ID.");
                        }
                    }
                }

                // 2. SAVE PAYROLL DEDUCTIONS
                if (payroll.getDeductions() != null
                        && !payroll.getDeductions().isEmpty()) {

                    try (PreparedStatement ps =
                            conn.prepareStatement(deductionSQL)) {

                        for (Payroll.Deduction deduction
                                : payroll.getDeductions()) {

                            if (deduction == null
                                    || deduction.getDeductionName() == null
                                    || deduction.getDeductionName().isBlank()
                                    || deduction.getDeductionAmount() == null
                                    || deduction.getDeductionAmount()
                                            .compareTo(BigDecimal.ZERO) < 0) {

                                throw new SQLException(
                                        "Invalid payroll deduction.");
                            }

                            ps.setInt(1, payrollId);
                            ps.setString(2,
                                    deduction.getDeductionName().trim());
                            ps.setBigDecimal(3,
                                    deduction.getDeductionAmount());
                            ps.setString(4, deduction.getDescription());

                            ps.addBatch();
                        }

                        ps.executeBatch();
                    }
                }

                // 3. CREATE PAYSLIP DATABASE RECORD
                String payslipNumber =
                        String.format("TP-%06d", payrollId);

                try (PreparedStatement ps =
                        conn.prepareStatement(payslipSQL)) {

                    ps.setInt(1, payrollId);
                    ps.setString(2, payslipNumber);

                    if (ps.executeUpdate() != 1) {
                        throw new SQLException(
                                "Failed to create payslip record.");
                    }
                }

                // 4. COMMIT ALL DATABASE OPERATIONS
                conn.commit();

                payroll.setPayrollId(payrollId);
                payroll.setPayrollStatus("Processed");

                return payrollId;

            } catch (SQLException | RuntimeException e) {

                conn.rollback();
                throw e;

            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    // CHECK IF PAYROLL ALREADY EXISTS
    public boolean payrollExists(
            int employeeId,
            LocalDate cutoffStart,
            LocalDate cutoffEnd) throws SQLException {

        if (employeeId <= 0
                || cutoffStart == null
                || cutoffEnd == null
                || cutoffEnd.isBefore(cutoffStart)) {
            return false;
        }

        String sql =
                "SELECT COUNT(*) FROM payroll "
                + "WHERE employee_id = ? "
                + "AND cutoff_start = ? "
                + "AND cutoff_end = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);
            ps.setDate(2, Date.valueOf(cutoffStart));
            ps.setDate(3, Date.valueOf(cutoffEnd));

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    // VALIDATE PAYROLL DATA
    private void validatePayroll(Payroll payroll) throws SQLException {

        if (payroll == null) {
            throw new SQLException("Payroll cannot be null.");
        }

        if (payroll.getEmployeeId() <= 0) {
            throw new SQLException("Invalid employee ID.");
        }

        if (payroll.getCutoffStart() == null
                || payroll.getCutoffEnd() == null
                || payroll.getCutoffEnd().isBefore(
                        payroll.getCutoffStart())) {
            throw new SQLException("Invalid payroll cutoff dates.");
        }

        if (payroll.getBasicSalary() == null
                || payroll.getOvertimePay() == null
                || payroll.getGrossSalary() == null
                || payroll.getTotalDeductions() == null
                || payroll.getNetSalary() == null) {
            throw new SQLException("Payroll amounts cannot be null.");
        }

        if (payroll.getBasicSalary().compareTo(BigDecimal.ZERO) < 0
                || payroll.getOvertimePay().compareTo(BigDecimal.ZERO) < 0
                || payroll.getGrossSalary().compareTo(BigDecimal.ZERO) < 0
                || payroll.getTotalDeductions().compareTo(BigDecimal.ZERO) < 0
                || payroll.getNetSalary().compareTo(BigDecimal.ZERO) < 0) {
            throw new SQLException("Payroll amounts cannot be negative.");
        }
    }
}
