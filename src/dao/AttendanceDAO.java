package dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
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

    // GET WEEKLY SUMMARY: DAYS PRESENT AND TOTAL LATE MINUTES
    // Uses the fixed shift start time in SystemConstants, not a shifts table.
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

    // MANAGER VIEW: GET ALL ACTIVE EMPLOYEES AND THEIR ATTENDANCE FOR A DATE.
    // Employees who have not timed in yet are still included with null time values.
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

                    // For employees without an attendance row, attendance_id will be 0.
                    attendance.setAttendanceId(rs.getInt("attendance_id"));
                    attendance.setEmployeeId(rs.getInt("employee_id"));
                    attendance.setAttendanceDate(date);
                    attendance.setTimeIn(rs.getTime("time_in"));
                    attendance.setTimeOut(rs.getTime("time_out"));
                    attendance.setTotalWorkingHours(
                            rs.getDouble("total_working_hours"));
                    attendance.setAttendanceStatus(
                            rs.getString("attendance_status"));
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

    // MAP A DATABASE ROW TO THE ATTENDANCE MODEL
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
