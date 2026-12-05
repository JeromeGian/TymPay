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

    public Attendance findByEmployeeAndDate(int employeeId, Date date) {
        String sql = "SELECT * FROM attendance WHERE employee_id = ? AND attendance_date = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);
            ps.setDate(2, date);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                Attendance a = new Attendance();
                a.setAttendanceId(rs.getInt("attendance_id"));
                a.setEmployeeId(rs.getInt("employee_id"));
                a.setAttendanceDate(rs.getDate("attendance_date"));
                a.setTimeIn(rs.getTime("time_in"));
                a.setTimeOut(rs.getTime("time_out"));
                a.setTotalWorkingHours(rs.getDouble("total_working_hours"));
                a.setAttendanceStatus(rs.getString("attendance_status"));
                return a;
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public boolean insertTimeIn(int employeeId, Date date, Time timeIn, String status) {
        String sql = "INSERT INTO attendance (employee_id, attendance_date, time_in, attendance_status) "
                   + "VALUES (?, ?, ?, ?)";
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

    public boolean updateTimeOut(int employeeId, Date date, Time timeOut, double totalHours) {
        double safeHours = Math.max(0.0, totalHours);
        String sql = "UPDATE attendance "
                   + "SET time_out = ?, total_hours = ?, total_working_hours = ? "
                   + "WHERE employee_id = ? AND attendance_date = ? AND time_in IS NOT NULL";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setTime(1, timeOut);
            ps.setDouble(2, safeHours);
            ps.setDouble(3, safeHours);
            ps.setInt(4, employeeId);
            ps.setDate(5, date);
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public int[] getWeeklySummary(int employeeId, Date weekStart, Date weekEnd) {
        int[] result = {0, 0};
        String sql = "SELECT COUNT(*) AS days_present, "
                   + "IFNULL(SUM(CASE WHEN a.attendance_status = 'Late' "
                   + "  THEN GREATEST(TIMESTAMPDIFF(MINUTE, COALESCE(s.start_time, ?), a.time_in), 0) "
                   + "  ELSE 0 END), 0) AS late_minutes "
                   + "FROM attendance a "
                   + "JOIN employees e ON e.employee_id = a.employee_id "
                   + "LEFT JOIN shifts s ON s.shift_id = e.shift_id "
                   + "WHERE a.employee_id = ? AND a.attendance_date BETWEEN ? AND ? "
                   + "AND a.attendance_status IN ('Present', 'Late')";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, SystemConstants.SHIFT_START);
            ps.setInt(2, employeeId);
            ps.setDate(3, weekStart);
            ps.setDate(4, weekEnd);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                result[0] = rs.getInt("days_present");
                result[1] = rs.getInt("late_minutes");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return result;
    }

    // every active employee with their attendance for the date (null time in = no record)
    public List<Attendance> findAllByDate(Date date) {
        List<Attendance> list = new ArrayList<>();
        String sql = "SELECT e.employee_id, e.first_name, e.last_name, "
                   + "a.time_in, a.time_out, a.attendance_status "
                   + "FROM employees e "
                   + "LEFT JOIN attendance a ON a.employee_id = e.employee_id "
                   + "  AND a.attendance_date = ? "
                   + "WHERE e.employee_status = 'Active' "
                   + "ORDER BY e.last_name, e.first_name";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(1, date);
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                Attendance a = new Attendance();
                a.setEmployeeId(rs.getInt("employee_id"));
                a.setEmployeeName(rs.getString("first_name") + " " + rs.getString("last_name"));
                a.setAttendanceDate(date);
                a.setTimeIn(rs.getTime("time_in"));
                a.setTimeOut(rs.getTime("time_out"));
                a.setAttendanceStatus(rs.getString("attendance_status"));
                list.add(a);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    // number of active employees who timed in, for each date in the range
    public Map<Date, Integer> countPresentPerDay(Date start, Date end) {
        Map<Date, Integer> counts = new LinkedHashMap<>();
        String sql = "SELECT a.attendance_date, COUNT(*) AS present "
                   + "FROM attendance a "
                   + "JOIN employees e ON e.employee_id = a.employee_id "
                   + "WHERE a.attendance_date BETWEEN ? AND ? "
                   + "AND a.time_in IS NOT NULL AND e.employee_status = 'Active' "
                   + "GROUP BY a.attendance_date";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(1, start);
            ps.setDate(2, end);
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                counts.put(rs.getDate("attendance_date"), rs.getInt("present"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return counts;
    }
}