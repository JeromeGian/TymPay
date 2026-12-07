
package dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

import db.DBConnection;
import model.Attendance;

public class AttendanceDAO {

    // FIND ALL ATTENDANCE RECORDS OF AN EMPLOYEE
    public List<Attendance> findAllByEmployee(int employeeId) {

        List<Attendance> records = new ArrayList<>();

        String sql = """
            SELECT *
            FROM attendance
            WHERE employee_id = ?
            ORDER BY attendance_date DESC
        """;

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

    // FIND ATTENDANCE BY EMPLOYEE AND DATE
    public Attendance findByEmployeeAndDate(int employeeId, Date date) {

        String sql = """
            SELECT *
            FROM attendance
            WHERE employee_id = ?
            AND attendance_date = ?
            LIMIT 1
        """;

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
            int employeeId,
            Date date,
            Time timeIn,
            String status) {

        String sql = """
            INSERT INTO attendance
            (employee_id, attendance_date, time_in,
             attendance_status, total_working_hours)
            VALUES (?, ?, ?, ?, 0)
        """;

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
            int employeeId,
            Date date,
            Time timeOut,
            double totalHours) {

        String sql = """
            UPDATE attendance
            SET time_out = ?,
                total_working_hours = ?
            WHERE employee_id = ?
            AND attendance_date = ?
            AND time_out IS NULL
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setTime(1, timeOut);
            ps.setDouble(2, totalHours);
            ps.setInt(3, employeeId);
            ps.setDate(4, date);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // WEEKLY SUMMARY
    public int[] getWeeklySummary(
            int employeeId,
            Date startDate,
            Date endDate) {

        int[] summary = new int[2];

        String sql = """
            SELECT
                COUNT(CASE
                    WHEN attendance_status IN ('Present', 'Late')
                    THEN 1 END) AS days_present,
                COALESCE(SUM(
                    CASE WHEN attendance_status = 'Late'
                    THEN TIMESTAMPDIFF(
                        MINUTE,
                        CONCAT(attendance_date, ' ', '08:00:00'),
                        CONCAT(attendance_date, ' ', time_in)
                    )
                    ELSE 0 END
                ), 0) AS late_minutes
            FROM attendance
            WHERE employee_id = ?
            AND attendance_date BETWEEN ? AND ?
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);
            ps.setDate(2, startDate);
            ps.setDate(3, endDate);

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

    // FIND ALL ATTENDANCE BY DATE (MANAGER)
    public List<Attendance> findAllByDate(Date date) {

        List<Attendance> records = new ArrayList<>();

        String sql = """
            SELECT a.*, CONCAT(e.first_name, ' ', e.last_name)
            AS employee_name
            FROM attendance a
            LEFT JOIN employees e
            ON a.employee_id = e.employee_id
            WHERE a.attendance_date = ?
            ORDER BY a.time_in
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(1, date);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Attendance attendance = mapAttendance(rs);
                    attendance.setEmployeeName(
                        rs.getString("employee_name")
                    );
                    records.add(attendance);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return records;
    }

    // COUNT PRESENT EMPLOYEES PER DAY
    public Map<Date, Integer> countPresentPerDay(
            Date startDate,
            Date endDate) {

        Map<Date, Integer> counts = new LinkedHashMap<>();

        String sql = """
            SELECT attendance_date, COUNT(*) AS total
            FROM attendance
            WHERE attendance_date BETWEEN ? AND ?
            AND attendance_status IN ('Present', 'Late')
            GROUP BY attendance_date
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(1, startDate);
            ps.setDate(2, endDate);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    counts.put(
                        rs.getDate("attendance_date"),
                        rs.getInt("total")
                    );
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return counts;
    }

    // RESULT SET MAPPER
    private Attendance mapAttendance(ResultSet rs)
            throws SQLException {

        Attendance attendance = new Attendance();

        attendance.setAttendanceId(
            rs.getInt("attendance_id")
        );

        attendance.setEmployeeId(
            rs.getInt("employee_id")
        );

        attendance.setAttendanceDate(
            rs.getDate("attendance_date")
        );

        attendance.setTimeIn(
            rs.getTime("time_in")
        );

        attendance.setTimeOut(
            rs.getTime("time_out")
        );

        attendance.setTotalWorkingHours(
            rs.getDouble("total_working_hours")
        );

        attendance.setAttendanceStatus(
            rs.getString("attendance_status")
        );

        return attendance;
    }
}
