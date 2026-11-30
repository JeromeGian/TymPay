package dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;

import db.DBConnection;
import model.Attendance;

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


     // TODO: overtime hours (needs the employee_requests table first)

    public int[] getWeeklySummary(int employeeId, Date weekStart, Date weekEnd) {
        int[] result = {0, 0};
        String sql = "SELECT COUNT(*) AS days_present, "
                   + "IFNULL(SUM(CASE WHEN attendance_status = 'Late' "
                   + "  THEN TIMESTAMPDIFF(MINUTE, '08:00:00', time_in) ELSE 0 END), 0) AS late_minutes "
                   + "FROM attendance "
                   + "WHERE employee_id = ? AND attendance_date BETWEEN ? AND ? "
                   + "AND attendance_status IN ('Present', 'Late')";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);
            ps.setDate(2, weekStart);
            ps.setDate(3, weekEnd);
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

    // TODO: updateTimeOut, getRecentAttendance (for timesheet), getDailySummary (manager dashboard)
}
