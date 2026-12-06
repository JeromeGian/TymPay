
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

public class AttendanceDAO {

    // FIND ATTENDANCE BY EMPLOYEE AND DATE
    public Attendance findByEmployeeAndDate(int employeeId, Date date) {

        String sql = "SELECT * FROM attendance "
                   + "WHERE employee_id = ? AND attendance_date = ?";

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

    // INSERT TIME IN
    public boolean insertTimeIn(
            int employeeId, Date date, Time timeIn, String status) {

        String sql = "INSERT INTO attendance "
                   + "(employee_id, attendance_date, time_in, attendance_status) "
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

    // UPDATE TIME OUT
    public boolean updateTimeOut(
            int employeeId, Date date, Time timeOut, double totalHours) {

        double safeHours = Math.max(0.0, totalHours);

        String sql = "UPDATE attendance "
                   + "SET time_out = ?, "
                   + "total_hours = ?, "
                   + "total_working_hours = ?, "
                   + "updated_at = CURRENT_TIMESTAMP "
                   + "WHERE employee_id = ? "
                   + "AND attendance_date = ? "
                   + "AND time_in IS NOT NULL";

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

    // GET WEEKLY ATTENDANCE SUMMARY
    public int[] getWeeklySummary(
            int employeeId, Date weekStart, Date weekEnd) {

        int[] result = {0, 0};

        String sql = "SELECT COUNT(*) AS days_present, "
                   + "COALESCE(SUM(late_minutes), 0) AS late_minutes "
                   + "FROM attendance "
                   + "WHERE employee_id = ? "
                   + "AND attendance_date BETWEEN ? AND ? "
                   + "AND attendance_status IN ('Present', 'Late')";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);
            ps.setDate(2, weekStart);
            ps.setDate(3, weekEnd);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    result[0] = rs.getInt("days_present");
                    result[1] = rs.getInt("late_minutes");
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return result;
    }

    // FIND ALL ACTIVE EMPLOYEES AND THEIR ATTENDANCE FOR A DATE
    public List<Attendance> findAllByDate(Date date) {

        List<Attendance> list = new ArrayList<>();

        String sql = "SELECT e.employee_id, e.first_name, e.last_name, "
                   + "a.attendance_id, a.attendance_date, a.time_in, "
                   + "a.time_out, a.total_working_hours, "
                   + "a.attendance_status "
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

                    Attendance a = new Attendance();

                    a.setAttendanceId(rs.getInt("attendance_id"));
                    a.setEmployeeId(rs.getInt("employee_id"));

                    String firstName = rs.getString("first_name");
                    String lastName = rs.getString("last_name");

                    a.setEmployeeName(
                        (firstName == null ? "" : firstName) + " "
                        + (lastName == null ? "" : lastName)
                    );

                    a.setAttendanceDate(rs.getDate("attendance_date"));
                    a.setTimeIn(rs.getTime("time_in"));
                    a.setTimeOut(rs.getTime("time_out"));

                    a.setTotalWorkingHours(
                        rs.getDouble("total_working_hours")
                    );

                    a.setAttendanceStatus(
                        rs.getString("attendance_status")
                    );

                    list.add(a);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return list;
    }

    // COUNT PRESENT EMPLOYEES PER DAY
    public Map<Date, Integer> countPresentPerDay(Date start, Date end) {

        Map<Date, Integer> counts = new LinkedHashMap<>();

        String sql = "SELECT a.attendance_date, COUNT(*) AS present "
                   + "FROM attendance a "
                   + "JOIN employees e "
                   + "ON e.employee_id = a.employee_id "
                   + "WHERE a.attendance_date BETWEEN ? AND ? "
                   + "AND a.time_in IS NOT NULL "
                   + "AND e.employee_status = 'Active' "
                   + "GROUP BY a.attendance_date "
                   + "ORDER BY a.attendance_date";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(1, start);
            ps.setDate(2, end);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    counts.put(
                        rs.getDate("attendance_date"),
                        rs.getInt("present")
                    );
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return counts;
    }

    // MAP RESULT SET TO ATTENDANCE MODEL
    private Attendance mapAttendance(ResultSet rs) throws SQLException {

        Attendance a = new Attendance();

        a.setAttendanceId(rs.getInt("attendance_id"));
        a.setEmployeeId(rs.getInt("employee_id"));
        a.setAttendanceDate(rs.getDate("attendance_date"));
        a.setTimeIn(rs.getTime("time_in"));
        a.setTimeOut(rs.getTime("time_out"));

        a.setTotalWorkingHours(
            rs.getDouble("total_working_hours")
        );

        a.setAttendanceStatus(
            rs.getString("attendance_status")
        );

        return a;
    }
}
