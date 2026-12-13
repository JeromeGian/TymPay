package dao;

import db.DBConnection;
import model.Employee;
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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class PayrollDAO {

    /** Aggregated, finalized attendance inputs used by payroll calculation. */
    public static final class AttendancePayrollSummary {
        private final BigDecimal overtimeHours;
        private final int absentDays;
        private final int halfDays;
        private final int lateMinutes;
        private final int undertimeMinutes;

        public AttendancePayrollSummary(BigDecimal overtimeHours, int absentDays,
                int halfDays, int lateMinutes, int undertimeMinutes) {
            this.overtimeHours = overtimeHours == null ? BigDecimal.ZERO : overtimeHours;
            this.absentDays = Math.max(0, absentDays);
            this.halfDays = Math.max(0, halfDays);
            this.lateMinutes = Math.max(0, lateMinutes);
            this.undertimeMinutes = Math.max(0, undertimeMinutes);
        }

        public BigDecimal getOvertimeHours() { return overtimeHours; }
        public int getAbsentDays() { return absentDays; }
        public int getHalfDays() { return halfDays; }
        public int getLateMinutes() { return lateMinutes; }
        public int getUndertimeMinutes() { return undertimeMinutes; }
    }

    /** Loads the active employee fields required to determine pay eligibility. */
    public Employee getEmployeeForPayroll(int employeeId) throws SQLException {
        String sql = "SELECT employee_id, employee_code, first_name, middle_name, last_name, "
                + "date_hired, contract_start_date, contract_end_date, position, department, "
                + "employment_status, employee_status, basic_salary "
                + "FROM employees WHERE employee_id = ? AND employee_status = 'Active'";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;

                Employee employee = new Employee();
                employee.setEmployeeId(rs.getInt("employee_id"));
                employee.setEmployeeCode(rs.getString("employee_code"));
                employee.setFirstName(rs.getString("first_name"));
                employee.setMiddleName(rs.getString("middle_name"));
                employee.setLastName(rs.getString("last_name"));
                Date dateHired = rs.getDate("date_hired");
                employee.setDateHired(dateHired == null ? null : dateHired.toLocalDate());
                Date contractStart = rs.getDate("contract_start_date");
                employee.setContractStartDate(contractStart == null ? null : contractStart.toLocalDate());
                Date contractEnd = rs.getDate("contract_end_date");
                employee.setContractEndDate(contractEnd == null ? null : contractEnd.toLocalDate());
                employee.setPosition(rs.getString("position"));
                employee.setDepartment(rs.getString("department"));
                employee.setEmploymentStatus(rs.getString("employment_status"));
                employee.setEmployeeStatus(rs.getString("employee_status"));
                employee.setBasicSalary(rs.getBigDecimal("basic_salary"));
                return employee;
            }
        }
    }

    /**
     * Reads only attendance information already written by Step 4 workflows.
     * Missing/unfinalized days are not counted as absences; a Manager must first
     * finalize the selected date as Absent.
     */
    public AttendancePayrollSummary getAttendancePayrollSummary(
            int employeeId, LocalDate start, LocalDate end,
            java.time.LocalTime graceCutoff, java.time.LocalTime scheduledEnd,
            java.time.LocalTime lunchStart, java.time.LocalTime lunchEnd,
            int scheduledPaidMinutes) throws SQLException {
        String sql = "SELECT "
                + "COALESCE(SUM(overtime_hours), 0) AS overtime_hours, "
                + "COALESCE(SUM(CASE WHEN attendance_status = 'Absent' THEN 1 ELSE 0 END), 0) AS absent_days, "
                + "COALESCE(SUM(CASE WHEN attendance_status = 'Half Day' THEN 1 ELSE 0 END), 0) AS half_days, "
                // Payroll deductions begin after the configured grace cutoff.
                + "COALESCE(SUM(CASE WHEN attendance_status = 'Late' AND time_in IS NOT NULL "
                + "THEN GREATEST(TIMESTAMPDIFF(MINUTE, CONCAT(attendance_date, ' ', ?), "
                + "CONCAT(attendance_date, ' ', time_in)), 0) ELSE 0 END), 0) AS late_minutes, "
                // Exclude the unpaid lunch overlap and cap the amount at one normal shift.
                + "COALESCE(SUM(CASE WHEN attendance_status IN ('Present', 'Late') "
                + "AND time_out IS NOT NULL AND time_out < ? THEN LEAST(?, GREATEST( "
                + "TIMESTAMPDIFF(MINUTE, CONCAT(attendance_date, ' ', time_out), "
                + "CONCAT(attendance_date, ' ', ?)) - GREATEST(TIMESTAMPDIFF(MINUTE, "
                + "CASE WHEN time_out > ? THEN CONCAT(attendance_date, ' ', time_out) "
                + "ELSE CONCAT(attendance_date, ' ', ?) END, CONCAT(attendance_date, ' ', ?)), 0), 0)) "
                + "ELSE 0 END), 0) AS undertime_minutes "
                + "FROM attendance WHERE employee_id = ? AND attendance_date BETWEEN ? AND ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTime(1, java.sql.Time.valueOf(graceCutoff));
            ps.setTime(2, java.sql.Time.valueOf(scheduledEnd));
            ps.setInt(3, scheduledPaidMinutes);
            ps.setTime(4, java.sql.Time.valueOf(scheduledEnd));
            ps.setTime(5, java.sql.Time.valueOf(lunchStart));
            ps.setTime(6, java.sql.Time.valueOf(lunchStart));
            ps.setTime(7, java.sql.Time.valueOf(lunchEnd));
            ps.setInt(8, employeeId);
            ps.setDate(9, Date.valueOf(start));
            ps.setDate(10, Date.valueOf(end));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new AttendancePayrollSummary(
                            rs.getBigDecimal("overtime_hours"),
                            rs.getInt("absent_days"),
                            rs.getInt("half_days"),
                            rs.getInt("late_minutes"),
                            rs.getInt("undertime_minutes"));
                }
            }
        }
        return new AttendancePayrollSummary(BigDecimal.ZERO, 0, 0, 0, 0);
    }

    /**
     * Releases every payroll row and creates every payslip in one database
     * transaction. A failure rolls back the whole batch instead of leaving a
     * partially released pay period.
     */
    public int finalizePayrollBatch(List<Payroll> payrolls, int payrollClerkUserId)
            throws SQLException {
        if (payrolls == null || payrolls.isEmpty()) {
            throw new IllegalArgumentException("There are no payroll records to finalize.");
        }
        if (payrollClerkUserId <= 0) {
            throw new IllegalArgumentException("An active Payroll Clerk account is required.");
        }

        if (payrolls.get(0) == null) {
            throw new IllegalArgumentException("Payroll information is missing from the batch.");
        }
        LocalDate periodStart = payrolls.get(0).getPayPeriodStart();
        LocalDate periodEnd = payrolls.get(0).getPayPeriodEnd();
        if (!isValidSemiMonthlyPeriod(periodStart, periodEnd)) {
            throw new IllegalArgumentException(
                    "Payroll periods must be either the 1st–15th or the 16th–last day of the same month.");
        }
        if (!periodEnd.isBefore(LocalDate.now())) {
            throw new IllegalStateException("A payroll period can only be released after its end date has passed.");
        }
        Set<Integer> employeeIds = new HashSet<>();
        for (Payroll payroll : payrolls) {
            if (payroll == null || payroll.getEmployeeId() <= 0
                    || !periodStart.equals(payroll.getPayPeriodStart())
                    || !periodEnd.equals(payroll.getPayPeriodEnd())) {
                throw new IllegalArgumentException("All payroll rows must belong to the same valid pay period.");
            }
            if (!employeeIds.add(payroll.getEmployeeId())) {
                throw new IllegalArgumentException("Duplicate payroll row for employee ID " + payroll.getEmployeeId());
            }
            if (payroll.getPayrollId() <= 0) validateNewPayroll(payroll);
        }

        try (Connection conn = DBConnection.getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            int releasedCount = 0;
            try {
                String clerkSql = "SELECT user_id FROM system_users WHERE user_id = ? "
                        + "AND user_role = 'Payroll Clerk' AND account_status = 'Active' FOR UPDATE";
                try (PreparedStatement clerk = conn.prepareStatement(clerkSql)) {
                    clerk.setInt(1, payrollClerkUserId);
                    try (ResultSet rs = clerk.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalStateException("Only an active Payroll Clerk can finalize payroll.");
                        }
                    }
                }

                for (Payroll payroll : payrolls) {
                    int payrollId = payroll.getPayrollId();
                    if (payrollId <= 0) {
                        payrollId = insertPayrollWithinTransaction(conn, payroll);
                        payroll.setPayrollId(payrollId);
                    }

                    String lockSql = "SELECT employee_id, pay_period_start, pay_period_end, payroll_status "
                            + "FROM payroll WHERE payroll_id = ? FOR UPDATE";
                    String storedStatus;
                    try (PreparedStatement lock = conn.prepareStatement(lockSql)) {
                        lock.setInt(1, payrollId);
                        try (ResultSet rs = lock.executeQuery()) {
                            if (!rs.next()) throw new SQLException("Payroll record " + payrollId + " was not found.");
                            Date storedStart = rs.getDate("pay_period_start");
                            Date storedEnd = rs.getDate("pay_period_end");
                            if (rs.getInt("employee_id") != payroll.getEmployeeId()
                                    || storedStart == null || storedEnd == null
                                    || !periodStart.equals(storedStart.toLocalDate())
                                    || !periodEnd.equals(storedEnd.toLocalDate())) {
                                throw new SQLException("Payroll record " + payrollId + " does not match the selected employee and period.");
                            }
                            storedStatus = rs.getString("payroll_status");
                        }
                    }

                    if (Payroll.STATUS_DRAFT.equals(storedStatus)
                            || Payroll.STATUS_PROCESSED.equals(storedStatus)) {
                        String releaseSql = "UPDATE payroll SET payroll_status = 'Released', "
                                + "processed_by = ?, processed_at = CURRENT_TIMESTAMP "
                                + "WHERE payroll_id = ? AND payroll_status IN ('Draft', 'Processed')";
                        try (PreparedStatement release = conn.prepareStatement(releaseSql)) {
                            release.setInt(1, payrollClerkUserId);
                            release.setInt(2, payrollId);
                            if (release.executeUpdate() != 1) {
                                throw new SQLException("Payroll ID " + payrollId + " could not be released.");
                            }
                        }
                        releasedCount++;
                    } else if (!Payroll.STATUS_RELEASED.equals(storedStatus)) {
                        throw new SQLException("Payroll ID " + payrollId + " has an invalid status: " + storedStatus);
                    }

                    ensurePayslipWithinTransaction(conn, payrollId);
                    payroll.setPayrollStatus(Payroll.STATUS_RELEASED);
                    payroll.setProcessedBy(payrollClerkUserId);
                    payroll.setDateProcessed(java.time.LocalDateTime.now());
                }

                conn.commit();
                return releasedCount;
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(previousAutoCommit);
            }
        }
    }

    private int insertPayrollWithinTransaction(Connection conn, Payroll payroll)
            throws SQLException {
        String sql = "INSERT INTO payroll (employee_id, pay_period_start, pay_period_end, "
                + "basic_pay, overtime_pay, gross_pay, total_deductions, net_pay, payroll_status, processed_by) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'Draft', NULL)";
        int payrollId;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, payroll.getEmployeeId());
            ps.setDate(2, Date.valueOf(payroll.getPayPeriodStart()));
            ps.setDate(3, Date.valueOf(payroll.getPayPeriodEnd()));
            ps.setBigDecimal(4, safeMoney(payroll.getBasicPay()));
            ps.setBigDecimal(5, safeMoney(payroll.getOvertimePay()));
            ps.setBigDecimal(6, safeMoney(payroll.getGrossPay()));
            ps.setBigDecimal(7, safeMoney(payroll.getTotalDeductions()));
            ps.setBigDecimal(8, safeMoney(payroll.getNetPay()));
            if (ps.executeUpdate() != 1) throw new SQLException("Unable to save payroll for employee " + payroll.getEmployeeId());
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("MySQL did not return a payroll ID.");
                payrollId = keys.getInt(1);
            }
        }

        List<PayrollDeduction> rows = payroll.getDeductions().isEmpty()
                ? payroll.toDeductionRows() : payroll.getDeductions();
        String deductionSql = "INSERT INTO payroll_deductions (payroll_id, deduction_name, deduction_amount, description) "
                + "VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(deductionSql)) {
            for (PayrollDeduction item : rows) {
                BigDecimal amount = safeMoney(item.getDeductionAmount());
                if (amount.signum() <= 0) continue;
                if (item.getDeductionName() == null || item.getDeductionName().isBlank()) {
                    throw new SQLException("A payroll deduction is missing its name.");
                }
                item.setPayrollId(payrollId);
                ps.setInt(1, payrollId);
                ps.setString(2, item.getDeductionName());
                ps.setBigDecimal(3, amount);
                ps.setString(4, item.getDescription());
                ps.addBatch();
            }
            ps.executeBatch();
        }
        return payrollId;
    }

    private void ensurePayslipWithinTransaction(Connection conn, int payrollId) throws SQLException {
        String checkSql = "SELECT payslip_id FROM payslips WHERE payroll_id = ? FOR UPDATE";
        try (PreparedStatement check = conn.prepareStatement(checkSql)) {
            check.setInt(1, payrollId);
            try (ResultSet rs = check.executeQuery()) {
                if (rs.next()) return;
            }
        }
        String insertSql = "INSERT INTO payslips (payroll_id, payslip_number) VALUES (?, ?)";
        try (PreparedStatement insert = conn.prepareStatement(insertSql)) {
            insert.setInt(1, payrollId);
            insert.setString(2, "PAY-" + payrollId);
            if (insert.executeUpdate() != 1) {
                throw new SQLException("Unable to create payslip for payroll ID " + payrollId);
            }
        }
    }

    public boolean savePayroll(Payroll payroll) throws SQLException {
        validateNewPayroll(payroll);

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

                    // processed_by records who releases the payroll, not who created a Draft.
                    stmt.setNull(10, Types.INTEGER);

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

    /**
     * Legacy API retained for source compatibility. Payroll status transitions
     * now go through the role-checked batch transaction so releases and payslips
     * cannot be committed separately.
     */
    @Deprecated
    public boolean updatePayrollStatus(int payrollId, String status) throws SQLException {
        throw new UnsupportedOperationException(
                "Direct payroll status updates are disabled. Use finalizePayrollBatch() instead.");
    }

    private boolean isValidSemiMonthlyPeriod(LocalDate start, LocalDate end) {
        if (start == null || end == null || start.getYear() != end.getYear()
                || start.getMonthValue() != end.getMonthValue()) {
            return false;
        }
        if (start.getDayOfMonth() == 1) return end.getDayOfMonth() == 15;
        return start.getDayOfMonth() == 16 && end.getDayOfMonth() == end.lengthOfMonth();
    }

    private void validateNewPayroll(Payroll payroll) {
        if (payroll == null) {
            throw new IllegalArgumentException("Payroll information is required.");
        }
        if (payroll.getEmployeeId() <= 0) {
            throw new IllegalArgumentException("A valid employee is required.");
        }
        if (!isValidSemiMonthlyPeriod(payroll.getPayPeriodStart(), payroll.getPayPeriodEnd())) {
            throw new IllegalArgumentException(
                    "Payroll periods must be either the 1st–15th or the 16th–last day of the same month.");
        }
        if (payroll.getPayrollStatus() != null
                && !Payroll.STATUS_DRAFT.equals(payroll.getPayrollStatus())) {
            throw new IllegalArgumentException("New payroll records must start as Draft.");
        }
        if (safeMoney(payroll.getBasicPay()).signum() < 0
                || safeMoney(payroll.getOvertimePay()).signum() < 0
                || safeMoney(payroll.getTotalDeductions()).signum() < 0
                || safeMoney(payroll.getNetPay()).signum() < 0) {
            throw new IllegalArgumentException("Payroll amounts cannot be negative.");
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
                    java.sql.Timestamp processedAt = rs.getTimestamp("processed_at");
                    if (processedAt != null) {
                        p.setDateProcessed(processedAt.toLocalDateTime());
                    }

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
        } else if (normalized.contains("late") || normalized.contains("absent")
                || normalized.contains("absence") || normalized.contains("attendance")) {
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