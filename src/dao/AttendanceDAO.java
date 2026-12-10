package dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Types;
import java.time.Duration;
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

    // INSERT AN EMPLOYEE'S TIME-IN RECORD
    public boolean insertTimeIn(
            int employeeId,
            Date date,
            Time timeIn,
            String status) {

        String sql = "INSERT INTO attendance "
                   + "(employee_id, attendance_date, time_in, "
                   + "attendance_status, total_hours, total_working_hours) "
                   + "VALUES (?, ?, ?, ?, 0, 0)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);
            ps.setDate(2, date);
            ps.setTime(3, timeIn);
            ps.setString(4, status);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // UPDATE AN EMPLOYEE'S TIME-OUT AND WORKING HOURS
    public boolean updateTimeOut(
            int employeeId,
            Date date,
            Time timeOut,
            double totalHours) {

        if (!Double.isFinite(totalHours) || totalHours < 0) {
            return false;
        }

        String sql = "UPDATE attendance "
                   + "SET time_out = ?, total_hours = ?, total_working_hours = ? "
                   + "WHERE employee_id = ? AND attendance_date = ? "
                   + "AND time_in IS NOT NULL AND time_out IS NULL";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setTime(1, timeOut);
            ps.setDouble(2, totalHours);
            ps.setDouble(3, totalHours);
            ps.setInt(4, employeeId);
            ps.setDate(5, date);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // APPLY APPROVED TIME CORRECTION TO ATTENDANCE
    public boolean applyTimeCorrection(int employeeId, Date date,
                                       Time correctedTimeIn, Time correctedTimeOut) {
        Attendance existing = findByEmployeeAndDate(employeeId, date);

        Time effectiveIn = correctedTimeIn != null
                ? correctedTimeIn
                : (existing != null ? existing.getTimeIn() : null);
        Time effectiveOut = correctedTimeOut != null
                ? correctedTimeOut
                : (existing != null ? existing.getTimeOut() : null);

        double workingHours = 0.0;
        if (effectiveIn != null && effectiveOut != null) {
            long mins = Math.max(0L,
                    Duration.between(effectiveIn.toLocalTime(), effectiveOut.toLocalTime()).toMinutes());
            workingHours = Math.round((mins / 60.0) * 100.0) / 100.0;
        }

        int lateMinutes = 0;
        String status = SystemConstants.STATUS_PRESENT;
        if (effectiveIn != null) {
            LocalTime shiftStart = LocalTime.parse(SystemConstants.SHIFT_START);
            LocalTime graceCutoff = shiftStart.plusMinutes(SystemConstants.GRACE_PERIOD_MINUTES);
            LocalTime actualIn = effectiveIn.toLocalTime();
            if (actualIn.isAfter(graceCutoff)) {
                status = SystemConstants.STATUS_LATE;
                lateMinutes = (int) Math.max(0L, Duration.between(shiftStart, actualIn).toMinutes());
            }
        }

        if (existing != null) {
            String sql = "UPDATE attendance SET time_in = ?, time_out = ?, "
                       + "total_working_hours = ?, total_hours = ? + overtime_hours, "
                       + "late_minutes = ?, attendance_status = ? "
                       + "WHERE attendance_id = ?";
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                if (effectiveIn != null) ps.setTime(1, effectiveIn); else ps.setNull(1, Types.TIME);
                if (effectiveOut != null) ps.setTime(2, effectiveOut); else ps.setNull(2, Types.TIME);
                ps.setDouble(3, workingHours);
                ps.setDouble(4, workingHours);
                ps.setInt(5, lateMinutes);
                ps.setString(6, status);
                ps.setInt(7, existing.getAttendanceId());
                return ps.executeUpdate() > 0;
            } catch (SQLException e) {
                e.printStackTrace();
                return false;
            }
        } else {
            String sql = "INSERT INTO attendance "
                       + "(employee_id, attendance_date, time_in, time_out, "
                       + "total_hours, total_working_hours, late_minutes, attendance_status) "
                       + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, employeeId);
                ps.setDate(2, date);
                if (effectiveIn != null) ps.setTime(3, effectiveIn); else ps.setNull(3, Types.TIME);
                if (effectiveOut != null) ps.setTime(4, effectiveOut); else ps.setNull(4, Types.TIME);
                ps.setDouble(5, workingHours);
                ps.setDouble(6, workingHours);
                ps.setInt(7, lateMinutes);
                ps.setString(8, status);
                return ps.executeUpdate() > 0;
            } catch (SQLException e) {
                e.printStackTrace();
                return false;
            }
        }
    }

    // APPLY APPROVED OVERTIME HOURS TO ATTENDANCE
    public boolean applyOvertimeApproval(int employeeId, Date date, double overtimeHours) {
        if (!Double.isFinite(overtimeHours) || overtimeHours < 0) {
            return false;
        }

        Attendance existing = findByEmployeeAndDate(employeeId, date);
        if (existing != null) {
            String sql = "UPDATE attendance SET overtime_hours = ?, "
                       + "total_hours = total_working_hours + ? "
                       + "WHERE attendance_id = ?";
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setDouble(1, overtimeHours);
                ps.setDouble(2, overtimeHours);
                ps.setInt(3, existing.getAttendanceId());
                return ps.executeUpdate() > 0;
            } catch (SQLException e) {
                e.printStackTrace();
                return false;
            }
        } else {
            String sql = "INSERT INTO attendance "
                       + "(employee_id, attendance_date, overtime_hours, total_hours, attendance_status) "
                       + "VALUES (?, ?, ?, ?, ?)";
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, employeeId);
                ps.setDate(2, date);
                ps.setDouble(3, overtimeHours);
                ps.setDouble(4, overtimeHours);
                ps.setString(5, SystemConstants.STATUS_PRESENT);
                return ps.executeUpdate() > 0;
            } catch (SQLException e) {
                e.printStackTrace();
                return false;
            }
        }
    }

    // MARK APPROVED LEAVE DATES IN ATTENDANCE
    public boolean applyApprovedLeaveDates(int employeeId, LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null || endDate.isBefore(startDate)) {
            return false;
        }
        String sql = "INSERT IGNORE INTO attendance "
                   + "(employee_id, attendance_date, attendance_status) "
                   + "VALUES (?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            LocalDate cursor = startDate;
            while (!cursor.isAfter(endDate)) {
                ps.setInt(1, employeeId);
                ps.setDate(2, Date.valueOf(cursor));
                ps.setString(3, SystemConstants.STATUS_ON_LEAVE);
                ps.addBatch();
                cursor = cursor.plusDays(1);
            }
            ps.executeBatch();
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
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
                   + "WHERE e.employee_status = 'Active' "
                   + "ORDER BY e.last_name, e.first_name";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(1, date);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Attendance attendance = new Attendance();

                    attendance.setAttendanceId(rs.getInt("attendance_id"));
                    attendance.setEmployeeId(rs.getInt("employee_id"));
                    attendance.setAttendanceDate(date);
                    attendance.setTimeIn(rs.getTime("time_in"));
                    attendance.setTimeOut(rs.getTime("time_out"));
                    attendance.setTotalWorkingHours(
                            rs.getDouble("total_working_hours"));

                    String status = rs.getString("attendance_status");
                    double otHours = rs.getDouble("overtime_hours");
                    if (otHours > 0
                            && (SystemConstants.STATUS_PRESENT.equals(status)
                                || SystemConstants.STATUS_LATE.equals(status))) {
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

    private Attendance mapAttendance(ResultSet rs) throws SQLException {
        Attendance attendance = new Attendance();

        attendance.setAttendanceId(rs.getInt("attendance_id"));
        attendance.setEmployeeId(rs.getInt("employee_id"));
        attendance.setAttendanceDate(rs.getDate("attendance_date"));
        attendance.setTimeIn(rs.getTime("time_in"));
        attendance.setTimeOut(rs.getTime("time_out"));
        attendance.setTotalWorkingHours(
                rs.getDouble("total_working_hours"));
        attendance.setAttendanceStatus(
                rs.getString("attendance_status"));

        return attendance;
    }
}