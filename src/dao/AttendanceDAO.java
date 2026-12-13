package dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Types;
import java.time.Duration;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import db.DBConnection;
import model.Attendance;
import model.SystemConstants;

public class AttendanceDAO {

    // GET ALL ATTENDANCE RECORDS FOR ONE EMPLOYEE
    public List<Attendance> findAllByEmployee(int employeeId) {
        List<Attendance> records = new ArrayList<>();

        String sql = "SELECT * FROM attendance "
                   + "WHERE employee_id = ? "
                   + "ORDER BY attendance_date DESC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    records.add(mapAttendance(rs));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return records;
    }

    // GET ONE EMPLOYEE'S ATTENDANCE FOR A PARTICULAR DATE
    public Attendance findByEmployeeAndDate(int employeeId, Date date) {
        String sql = "SELECT * FROM attendance "
                   + "WHERE employee_id = ? AND attendance_date = ? "
                   + "LIMIT 1";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);
            ps.setDate(2, date);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapAttendance(rs);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    // INSERT OR COMPLETE AN EMPLOYEE'S TIME-IN RECORD.
    // An overtime-only row is stored as Absent until the employee records regular attendance.
    public boolean insertTimeIn(int employeeId, Date date, Time timeIn, String status) {
        return insertTimeIn(employeeId, date, timeIn, status, 0);
    }

    public boolean insertTimeIn(int employeeId, Date date, Time timeIn,
                                String status, int lateMinutes) {
        if (employeeId <= 0 || date == null || timeIn == null
                || lateMinutes < 0 || status == null) {
            return false;
        }

        String sql = "INSERT INTO attendance "
                + "(employee_id, attendance_date, time_in, attendance_status, "
                + "late_minutes, total_hours, total_working_hours) "
                + "VALUES (?, ?, ?, ?, ?, 0, 0) "
                + "ON DUPLICATE KEY UPDATE "
                + "attendance_status = IF(attendance_status = 'Absent' AND time_in IS NULL "
                + "AND time_out IS NULL, VALUES(attendance_status), attendance_status), "
                + "late_minutes = IF(attendance_status IN ('Present', 'Late') "
                + "AND time_in IS NULL AND time_out IS NULL, VALUES(late_minutes), late_minutes), "
                + "time_in = IF(attendance_status IN ('Present', 'Late') "
                + "AND time_in IS NULL AND time_out IS NULL, VALUES(time_in), time_in)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, employeeId);
            ps.setDate(2, date);
            ps.setTime(3, timeIn);
            ps.setString(4, status);
            ps.setInt(5, lateMinutes);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // UPDATE TIME-OUT. totalWorkingHours is regular time after unpaid-break rules.
    public boolean updateTimeOut(int employeeId, Date date, Time timeOut, double totalWorkingHours) {
        return updateTimeOut(employeeId, date, timeOut, totalWorkingHours, 0.0);
    }

    public boolean updateTimeOut(int employeeId, Date date, Time timeOut, double totalWorkingHours, double actualOvertimeHours) {
        if (employeeId <= 0 || date == null || timeOut == null
                || !Double.isFinite(totalWorkingHours) || totalWorkingHours < 0
                || !Double.isFinite(actualOvertimeHours) || actualOvertimeHours < 0) {
            return false;
        }

        String sql = "UPDATE attendance "
                + "SET time_out = ?, total_working_hours = ?, overtime_hours = ?, "
                + "total_hours = ? + ?, payroll_included = FALSE "
                + "WHERE employee_id = ? AND attendance_date = ? "
                + "AND time_in IS NOT NULL AND time_out IS NULL AND time_in < ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTime(1, timeOut);
            ps.setDouble(2, totalWorkingHours);
            ps.setDouble(3, actualOvertimeHours);
            ps.setDouble(4, totalWorkingHours);
            ps.setDouble(5, actualOvertimeHours);
            ps.setInt(6, employeeId);
            ps.setDate(7, date);
            ps.setTime(8, timeOut);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // APPLY APPROVED TIME CORRECTION. The connection overload participates in
    // the caller's transaction with the request status update.
    public boolean applyTimeCorrection(int employeeId, Date date,
                                       Time correctedTimeIn, Time correctedTimeOut) {
        try (Connection conn = DBConnection.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                applyTimeCorrection(conn, employeeId, date, correctedTimeIn, correctedTimeOut);
                conn.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public void applyTimeCorrection(Connection conn, int employeeId, Date date,
                                    Time correctedTimeIn, Time correctedTimeOut) throws SQLException {
        if (conn == null || employeeId <= 0 || date == null
                || (correctedTimeIn == null && correctedTimeOut == null)) {
            throw new IllegalArgumentException("Valid employee, date and corrected time are required.");
        }

        Attendance existing = null;
        String findSql = "SELECT * FROM attendance WHERE employee_id = ? "
                + "AND attendance_date = ? FOR UPDATE";
        try (PreparedStatement find = conn.prepareStatement(findSql)) {
            find.setInt(1, employeeId);
            find.setDate(2, date);
            try (ResultSet rs = find.executeQuery()) {
                if (rs.next()) {
                    existing = mapAttendance(rs);
                }
            }
        }

        if (existing != null && SystemConstants.STATUS_ON_LEAVE.equalsIgnoreCase(existing.getAttendanceStatus())) {
            throw new IllegalStateException("Time correction cannot be applied because the date is already approved as leave.");
        }

        Time effectiveIn = correctedTimeIn != null
                ? correctedTimeIn : (existing == null ? null : existing.getTimeIn());
        Time effectiveOut = correctedTimeOut != null
                ? correctedTimeOut : (existing == null ? null : existing.getTimeOut());

        if (effectiveIn == null) {
            throw new IllegalStateException("A time-in value is required before a time-out can be corrected.");
        }
        if (effectiveOut != null && !effectiveOut.after(effectiveIn)) {
            throw new IllegalArgumentException("Corrected time-out must be later than time-in.");
        }

        double regularHours = effectiveOut == null ? 0.0
                : service.AttendanceRules.calculateRegularHours(
                        effectiveIn.toLocalTime(), effectiveOut.toLocalTime());
        int lateMinutes = service.AttendanceRules.calculateLateMinutes(effectiveIn.toLocalTime());
        String status = service.AttendanceRules.isLate(effectiveIn.toLocalTime())
                ? SystemConstants.STATUS_LATE : SystemConstants.STATUS_PRESENT;
        double overtimeHours = existing == null ? 0.0 : existing.getOvertimeHours();
        double totalHours = regularHours + overtimeHours;

        if (existing == null) {
            String insertSql = "INSERT INTO attendance "
                    + "(employee_id, attendance_date, time_in, time_out, total_hours, "
                    + "total_working_hours, overtime_hours, late_minutes, attendance_status) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                ps.setInt(1, employeeId);
                ps.setDate(2, date);
                ps.setTime(3, effectiveIn);
                if (effectiveOut == null) ps.setNull(4, Types.TIME); else ps.setTime(4, effectiveOut);
                ps.setDouble(5, totalHours);
                ps.setDouble(6, regularHours);
                ps.setDouble(7, overtimeHours);
                ps.setInt(8, lateMinutes);
                ps.setString(9, status);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Unable to create the corrected attendance record.");
                }
            }
        } else {
            String approvedHours = existing == null ? "0" : Double.toString(existing.getApprovedOvertimeHours());
            double approved = Double.parseDouble(approvedHours);
            double actualOvertime = effectiveOut == null ? 0.0
                    : service.AttendanceRules.calculateActualOvertimeMinutes(effectiveOut.toLocalTime(), approved) / 60.0;
            String updateSql = "UPDATE attendance SET time_in = ?, time_out = ?, "
                    + "total_working_hours = ?, overtime_hours = ?, total_hours = ?, "
                    + "late_minutes = ?, attendance_status = ?, payroll_included = FALSE WHERE attendance_id = ?";
            try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                ps.setTime(1, effectiveIn);
                if (effectiveOut == null) ps.setNull(2, Types.TIME); else ps.setTime(2, effectiveOut);
                ps.setDouble(3, regularHours);
                ps.setDouble(4, actualOvertime);
                ps.setDouble(5, regularHours + actualOvertime);
                ps.setInt(6, lateMinutes);
                ps.setString(7, status);
                ps.setInt(8, existing.getAttendanceId());
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Unable to update the corrected attendance record.");
                }
            }
        }
    }

    // APPLY APPROVED OVERTIME. Approved hours accumulate instead of replacing
    // earlier approvals for the same employee/date.
    public boolean applyOvertimeApproval(int employeeId, Date date, double overtimeHours) {
        try (Connection conn = DBConnection.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                applyOvertimeApproval(conn, employeeId, date, overtimeHours);
                conn.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public void applyOvertimeApproval(Connection conn, int employeeId,
                                      Date date, double overtimeHours) throws SQLException {
        if (conn == null || employeeId <= 0 || date == null
                || !Double.isFinite(overtimeHours) || overtimeHours <= 0 || overtimeHours > 24) {
            throw new IllegalArgumentException("Overtime must be greater than zero and no more than 24 hours.");
        }

        String findSql = "SELECT attendance_id, attendance_status, total_working_hours, "
                + "approved_overtime_hours, overtime_hours, time_in, time_out FROM attendance "
                + "WHERE employee_id = ? AND attendance_date = ? FOR UPDATE";
        boolean exists = false;
        int attendanceId = 0;
        String status = null;
        double regularHours = 0.0;
        double existingOvertime = 0.0;
        try (PreparedStatement find = conn.prepareStatement(findSql)) {
            find.setInt(1, employeeId);
            find.setDate(2, date);
            try (ResultSet rs = find.executeQuery()) {
                if (rs.next()) {
                    exists = true;
                    attendanceId = rs.getInt("attendance_id");
                    status = rs.getString("attendance_status");
                    regularHours = rs.getBigDecimal("total_working_hours").doubleValue();
                    existingOvertime = rs.getBigDecimal("approved_overtime_hours").doubleValue();
                    if (SystemConstants.STATUS_ON_LEAVE.equalsIgnoreCase(status)) {
                        throw new IllegalStateException("Overtime cannot be approved on an approved leave date.");
                    }
                }
            }
        }

        double newOvertime = existingOvertime + overtimeHours;
        if (newOvertime > 24.0) {
            throw new IllegalStateException("Approved overtime for one date cannot exceed 24 hours.");
        }
        double newTotal = regularHours + newOvertime;
        if (exists) {
            String updateSql = "UPDATE attendance SET approved_overtime_hours = ?, payroll_included = FALSE "
                    + "WHERE attendance_id = ?";
            try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                ps.setDouble(1, newOvertime);
                ps.setInt(2, attendanceId);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Unable to apply approved overtime to attendance.");
                }
            }
        } else {
            // Keep the date out of Present counts until actual time-in is recorded.
            String insertSql = "INSERT INTO attendance "
                    + "(employee_id, attendance_date, approved_overtime_hours, attendance_status) "
                    + "VALUES (?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                ps.setInt(1, employeeId);
                ps.setDate(2, date);
                ps.setDouble(3, newOvertime);
                ps.setString(4, SystemConstants.STATUS_ABSENT);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Unable to create an overtime attendance record.");
                }
            }
        }
    }

    // APPLY APPROVED LEAVE DATES USING THE CALLER'S TRANSACTION.
    // Only scheduled weekdays receive attendance rows. Existing worked records
    // are never overwritten; a conflict aborts the surrounding leave transaction.
    public void applyApprovedLeaveDates(
            Connection conn,
            int employeeId,
            LocalDate startDate,
            LocalDate endDate) throws SQLException {

        if (conn == null) {
            throw new IllegalArgumentException("A database connection is required.");
        }
        if (employeeId <= 0 || startDate == null || endDate == null
                || endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("Valid employee and leave dates are required.");
        }

        String findSql = "SELECT attendance_id, time_in, time_out, total_hours, "
                + "total_working_hours, overtime_hours, attendance_status "
                + "FROM attendance WHERE employee_id = ? AND attendance_date = ? FOR UPDATE";
        String updateSql = "UPDATE attendance SET attendance_status = ?, payroll_included = FALSE "
                + "WHERE attendance_id = ?";
        String insertSql = "INSERT INTO attendance "
                + "(employee_id, attendance_date, attendance_status) VALUES (?, ?, ?)";

        try (PreparedStatement find = conn.prepareStatement(findSql);
             PreparedStatement update = conn.prepareStatement(updateSql);
             PreparedStatement insert = conn.prepareStatement(insertSql)) {

            for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
                if (!new HolidayCalendarDAO().isScheduledWeekday(conn, date)) {
                    continue;
                }

                find.setInt(1, employeeId);
                find.setDate(2, Date.valueOf(date));

                int attendanceId = 0;
                String existingStatus = null;
                boolean rowExists = false;

                try (ResultSet rs = find.executeQuery()) {
                    if (rs.next()) {
                        rowExists = true;
                        attendanceId = rs.getInt("attendance_id");
                        existingStatus = rs.getString("attendance_status");

                        boolean hasTimeIn = rs.getTime("time_in") != null;
                        boolean hasTimeOut = rs.getTime("time_out") != null;
                        java.math.BigDecimal totalHours = rs.getBigDecimal("total_hours");
                        java.math.BigDecimal workingHours = rs.getBigDecimal("total_working_hours");
                        java.math.BigDecimal overtimeHours = rs.getBigDecimal("overtime_hours");

                        boolean hasRecordedHours = isPositive(totalHours)
                                || isPositive(workingHours) || isPositive(overtimeHours);
                        boolean safeStatus = "Absent".equalsIgnoreCase(existingStatus)
                                || "On Leave".equalsIgnoreCase(existingStatus);

                        if (hasTimeIn || hasTimeOut || hasRecordedHours || !safeStatus) {
                            throw new IllegalStateException(
                                    "Cannot approve leave for " + date
                                    + " because an attendance record already contains work or a conflicting status. "
                                    + "Resolve that attendance record first.");
                        }
                    }
                }

                if (rowExists) {
                    if (!"On Leave".equalsIgnoreCase(existingStatus)) {
                        update.setString(1, SystemConstants.STATUS_ON_LEAVE);
                        update.setInt(2, attendanceId);
                        if (update.executeUpdate() != 1) {
                            throw new SQLException("Unable to update attendance for " + date + ".");
                        }
                    }
                } else {
                    insert.setInt(1, employeeId);
                    insert.setDate(2, Date.valueOf(date));
                    insert.setString(3, SystemConstants.STATUS_ON_LEAVE);
                    if (insert.executeUpdate() != 1) {
                        throw new SQLException("Unable to create On Leave attendance for " + date + ".");
                    }
                }
            }
        }
    }

    /**
     * Backward-compatible standalone wrapper. New approval workflows should use
     * the Connection overload so attendance and leave approval share one transaction.
     */
    public boolean applyApprovedLeaveDates(int employeeId, LocalDate startDate, LocalDate endDate) {
        try (Connection conn = DBConnection.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                applyApprovedLeaveDates(conn, employeeId, startDate, endDate);
                conn.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                ex.printStackTrace();
                return false;
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    private boolean isPositive(java.math.BigDecimal value) {
        return value != null && value.signum() > 0;
    }

    /** Returns whether the employee is active, hired and within a valid contract on the date. */
    public boolean isEmployeeEligibleForDate(int employeeId, LocalDate date) {
        if (employeeId <= 0 || date == null) {
            return false;
        }
        String sql = "SELECT 1 FROM employees WHERE employee_id = ? "
                + "AND employee_status = 'Active' AND date_hired <= ? "
                + "AND (employment_status <> 'Contractual' OR "
                + "(contract_start_date IS NOT NULL AND contract_end_date IS NOT NULL "
                + "AND contract_start_date <= ? AND contract_end_date >= ?)) LIMIT 1";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            Date sqlDate = Date.valueOf(date);
            ps.setInt(1, employeeId);
            ps.setDate(2, sqlDate);
            ps.setDate(3, sqlDate);
            ps.setDate(4, sqlDate);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }


    public List<Attendance> findHistory(LocalDate start, LocalDate end, String status) throws SQLException {
        if (start == null || end == null || end.isBefore(start)) throw new IllegalArgumentException("Choose a valid attendance date range.");
        List<Attendance> list = new ArrayList<>();
        String sql = "SELECT a.*, CONCAT(e.first_name, ' ', e.last_name) AS employee_name FROM attendance a "
                + "JOIN employees e ON e.employee_id=a.employee_id WHERE a.attendance_date BETWEEN ? AND ? "
                + (status == null || status.isBlank() || "All".equalsIgnoreCase(status) ? "" : "AND a.attendance_status = ? ")
                + "ORDER BY a.attendance_date DESC, e.last_name, e.first_name";
        try (Connection c = DBConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(start)); ps.setDate(2, Date.valueOf(end));
            if (status != null && !status.isBlank() && !"All".equalsIgnoreCase(status)) ps.setString(3, status);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) list.add(mapAttendance(rs)); }
        }
        return list;
    }

    /** Automatically closes missing attendance rows for a completed scheduled workday. */
    public int reconcileAbsencesForDate(LocalDate date) throws SQLException {
        if (date == null || date.isAfter(LocalDate.now())) return 0;
        if (date.equals(LocalDate.now())
                && java.time.LocalTime.now().isBefore(service.AttendanceRules.normalTimeOutGraceEnd())) return 0;
        try (Connection holidayConn = DBConnection.getConnection()) {
            if (!new HolidayCalendarDAO().isScheduledWeekday(holidayConn, date)) return 0;
        }
        String sql = "INSERT IGNORE INTO attendance (employee_id, attendance_date, attendance_status, remarks) "
                + "SELECT e.employee_id, ?, 'Absent', 'Automatically reconciled after scheduled workday' "
                + "FROM employees e WHERE e.employee_status='Active' AND e.date_hired <= ? "
                + "AND (e.employment_status <> 'Contractual' OR (e.contract_start_date <= ? AND e.contract_end_date >= ?)) "
                + "AND NOT EXISTS (SELECT 1 FROM attendance a WHERE a.employee_id=e.employee_id AND a.attendance_date=?) "
                + "AND NOT EXISTS (SELECT 1 FROM leave_requests lr WHERE lr.employee_id=e.employee_id "
                + "AND lr.request_status='Approved' AND ? BETWEEN lr.start_date AND lr.end_date)";
        try (Connection c = DBConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            Date d=Date.valueOf(date); ps.setDate(1,d); ps.setDate(2,d); ps.setDate(3,d); ps.setDate(4,d); ps.setDate(5,d); ps.setDate(6,d);
            return ps.executeUpdate();
        }
    }

    /**
     * Finalizes a completed scheduled weekday by inserting Absent rows for eligible
     * active employees who have no attendance row for that date. National non-working
     * holidays and weekends are rejected using the shared holiday calendar.
     */
    public int markAbsencesForDate(LocalDate date, int managerUserId) throws SQLException {
        if (date == null || managerUserId <= 0) {
            throw new IllegalArgumentException("A valid date and Manager account are required.");
        }
        if (!date.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Only a completed date before today can be finalized.");
        }
        try (Connection conn = DBConnection.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                String managerSql = "SELECT user_id FROM system_users "
                        + "WHERE user_id = ? AND user_role = 'Manager' "
                        + "AND account_status = 'Active' FOR UPDATE";
                try (PreparedStatement manager = conn.prepareStatement(managerSql)) {
                    manager.setInt(1, managerUserId);
                    try (ResultSet rs = manager.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalStateException("Only an active Manager can finalize attendance.");
                        }
                    }
                }

                if (!new HolidayCalendarDAO().isScheduledWeekday(conn, date)) {
                    throw new IllegalArgumentException(
                            "Absence finalization is only available for scheduled workdays, excluding weekends and national non-working holidays.");
                }

                String insertSql = "INSERT INTO attendance "
                        + "(employee_id, attendance_date, attendance_status) "
                        + "SELECT e.employee_id, ?, 'Absent' FROM employees e "
                        + "WHERE e.employee_status = 'Active' AND e.date_hired <= ? "
                        + "AND (e.employment_status <> 'Contractual' OR "
                        + "(e.contract_start_date IS NOT NULL AND e.contract_end_date IS NOT NULL "
                        + "AND e.contract_start_date <= ? AND e.contract_end_date >= ?)) "
                        + "AND NOT EXISTS (SELECT 1 FROM attendance a "
                        + "WHERE a.employee_id = e.employee_id AND a.attendance_date = ?) "
                        + "AND NOT EXISTS (SELECT 1 FROM leave_requests lr "
                        + "WHERE lr.employee_id = e.employee_id AND lr.request_status = 'Approved' "
                        + "AND ? BETWEEN lr.start_date AND lr.end_date)";

                int inserted;
                try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                    Date sqlDate = Date.valueOf(date);
                    ps.setDate(1, sqlDate);
                    ps.setDate(2, sqlDate);
                    ps.setDate(3, sqlDate);
                    ps.setDate(4, sqlDate);
                    ps.setDate(5, sqlDate);
                    ps.setDate(6, sqlDate);
                    inserted = ps.executeUpdate();
                }
                conn.commit();
                return inserted;
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        }
    }

    // GET WEEKLY SUMMARY: DAYS PRESENT AND TOTAL LATE MINUTES
    public int[] getWeeklySummary(
            int employeeId,
            Date weekStart,
            Date weekEnd) {

        int[] summary = {0, 0};

        String sql = "SELECT "
                   + "COUNT(CASE WHEN attendance_status IN ('Present', 'Late') "
                   + "THEN 1 END) AS days_present, "
                   + "COALESCE(SUM(CASE WHEN attendance_status = 'Late' "
                   + "THEN GREATEST(TIMESTAMPDIFF(MINUTE, "
                   + "CONCAT(attendance_date, ' ', ?), "
                   + "CONCAT(attendance_date, ' ', time_in)), 0) "
                   + "ELSE 0 END), 0) AS late_minutes "
                   + "FROM attendance "
                   + "WHERE employee_id = ? "
                   + "AND attendance_date BETWEEN ? AND ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, SystemConstants.SHIFT_START);
            ps.setInt(2, employeeId);
            ps.setDate(3, weekStart);
            ps.setDate(4, weekEnd);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    summary[0] = rs.getInt("days_present");
                    summary[1] = rs.getInt("late_minutes");
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return summary;
    }

    // MANAGER VIEW: GET ALL ACTIVE EMPLOYEES AND THEIR ATTENDANCE FOR A DATE
    public List<Attendance> findAllByDate(Date date) {
        List<Attendance> records = new ArrayList<>();

        String sql = "SELECT a.*, e.first_name, e.last_name, "
                   + "CONCAT(e.first_name, ' ', e.last_name) AS employee_name "
                   + "FROM employees e "
                   + "LEFT JOIN attendance a "
                   + "ON a.employee_id = e.employee_id "
                   + "AND a.attendance_date = ? "
                   + "WHERE e.employee_status = 'Active' AND e.date_hired <= ? "
                   + "AND (e.employment_status <> 'Contractual' OR "
                   + "(e.contract_start_date IS NOT NULL AND e.contract_end_date IS NOT NULL "
                   + "AND e.contract_start_date <= ? AND e.contract_end_date >= ?)) "
                   + "ORDER BY e.last_name, e.first_name";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(1, date);
            ps.setDate(2, date);
            ps.setDate(3, date);
            ps.setDate(4, date);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Attendance attendance = new Attendance();

                    attendance.setAttendanceId(rs.getInt("attendance_id"));
                    attendance.setEmployeeId(rs.getInt("employee_id"));
                    attendance.setAttendanceDate(date);
                    attendance.setTimeIn(rs.getTime("time_in"));
                    attendance.setTimeOut(rs.getTime("time_out"));
                    attendance.setTotalWorkingHours(rs.getDouble("total_working_hours"));
                    attendance.setTotalHours(rs.getDouble("total_hours"));
                    attendance.setOvertimeHours(rs.getDouble("overtime_hours"));
                    attendance.setLateMinutes(rs.getInt("late_minutes"));

                    String status = rs.getString("attendance_status");
                    double otHours = rs.getDouble("overtime_hours");
                    boolean hasTimeIn = rs.getTime("time_in") != null;
                    if (otHours > 0 && !hasTimeIn) {
                        status = "Overtime";
                    }
                    attendance.setAttendanceStatus(status);
                    attendance.setEmployeeName(
                            rs.getString("employee_name"));

                    records.add(attendance);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return records;
    }

    // COUNT EMPLOYEES WITH PRESENT OR LATE ATTENDANCE PER DAY
    public Map<Date, Integer> countPresentPerDay(Date startDate, Date endDate) {
        Map<Date, Integer> counts = new LinkedHashMap<>();

        String sql = "SELECT attendance_date, COUNT(*) AS total "
                   + "FROM attendance "
                   + "WHERE attendance_date BETWEEN ? AND ? "
                   + "AND attendance_status IN ('Present', 'Late') "
                   + "GROUP BY attendance_date "
                   + "ORDER BY attendance_date";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(1, startDate);
            ps.setDate(2, endDate);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    counts.put(
                            rs.getDate("attendance_date"),
                            rs.getInt("total"));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return counts;
    }

    public List<Attendance> findOpenAttendancesForToday() throws SQLException {
        List<Attendance> list = new ArrayList<>();
        String sql = "SELECT * FROM attendance WHERE attendance_date BETWEEN DATE_SUB(CURDATE(), INTERVAL 35 DAY) AND CURDATE() "
                + "AND time_in IS NOT NULL AND time_out IS NULL";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapAttendance(rs));
        }
        return list;
    }

    public void flagUnclosedApprovedOvertime(int employeeId, LocalDate date) throws SQLException {
        String sql = "UPDATE attendance SET remarks = 'Approved overtime was not clocked out; Manager review is required.' "
                + "WHERE employee_id=? AND attendance_date=? AND time_in IS NOT NULL AND time_out IS NULL";
        try (Connection conn=DBConnection.getConnection(); PreparedStatement ps=conn.prepareStatement(sql)) {
            ps.setInt(1, employeeId); ps.setDate(2, Date.valueOf(date)); ps.executeUpdate();
        }
    }

    private Attendance mapAttendance(ResultSet rs) throws SQLException {
        Attendance attendance = new Attendance();
        attendance.setAttendanceId(rs.getInt("attendance_id"));
        attendance.setEmployeeId(rs.getInt("employee_id"));
        attendance.setAttendanceDate(rs.getDate("attendance_date"));
        attendance.setTimeIn(rs.getTime("time_in"));
        attendance.setTimeOut(rs.getTime("time_out"));
        attendance.setTotalWorkingHours(rs.getDouble("total_working_hours"));
        attendance.setTotalHours(rs.getDouble("total_hours"));
        attendance.setOvertimeHours(rs.getDouble("overtime_hours"));
        attendance.setLateMinutes(rs.getInt("late_minutes"));
        attendance.setAttendanceStatus(rs.getString("attendance_status"));
        try { attendance.setApprovedOvertimeHours(rs.getDouble("approved_overtime_hours")); } catch (SQLException ignored) { }
        try { attendance.setEmployeeName(rs.getString("employee_name")); } catch (SQLException ignored) { }
        return attendance;
    }
}