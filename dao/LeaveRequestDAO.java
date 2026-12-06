
package dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

import db.DBConnection;
import model.LeaveRequest;

public class LeaveRequestDAO {

    // SUBMIT A NEW LEAVE REQUEST
    public boolean submitRequest(LeaveRequest request) {

        if (request == null
                || request.getEmployeeId() <= 0
                || request.getLeaveTypeId() <= 0
                || request.getStartDate() == null
                || request.getEndDate() == null
                || request.getTotalDays() == null
                || request.getTotalDays().compareTo(BigDecimal.ZERO) <= 0
                || request.getReason() == null
                || request.getReason().isBlank()) {
            return false;
        }

        if (request.getEndDate().isBefore(request.getStartDate())) {
            return false;
        }

        String sql = "INSERT INTO leave_requests "
                   + "(employee_id, leave_type_id, start_date, end_date, "
                   + "total_days, reason, request_status) "
                   + "VALUES (?, ?, ?, ?, ?, ?, 'PENDING')";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, request.getEmployeeId());
            ps.setInt(2, request.getLeaveTypeId());
            ps.setDate(3, Date.valueOf(request.getStartDate()));
            ps.setDate(4, Date.valueOf(request.getEndDate()));
            ps.setBigDecimal(5, request.getTotalDays());
            ps.setString(6, request.getReason().trim());

            int affectedRows = ps.executeUpdate();

            if (affectedRows > 0) {

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        request.setLeaveRequestId(keys.getInt(1));
                    }
                }

                return true;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }

    // FIND LEAVE REQUEST BY ID
    public LeaveRequest findById(int leaveRequestId) {

        String sql = "SELECT * FROM leave_requests "
                   + "WHERE leave_request_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, leaveRequestId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return mapRequest(rs);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    // GET LEAVE REQUESTS BY EMPLOYEE
    public List<LeaveRequest> getByEmployeeId(int employeeId) {

        List<LeaveRequest> requests = new ArrayList<>();

        String sql = "SELECT * FROM leave_requests "
                   + "WHERE employee_id = ? "
                   + "ORDER BY created_at DESC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    requests.add(mapRequest(rs));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return requests;
    }

    // GET PENDING LEAVE REQUESTS
    public List<LeaveRequest> getPendingRequests() {

        List<LeaveRequest> requests = new ArrayList<>();

        String sql = "SELECT * FROM leave_requests "
                   + "WHERE request_status = 'PENDING' "
                   + "ORDER BY created_at ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                requests.add(mapRequest(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return requests;
    }

    // GET ALL LEAVE REQUESTS
    public List<LeaveRequest> getAllRequests() {

        List<LeaveRequest> requests = new ArrayList<>();

        String sql = "SELECT * FROM leave_requests "
                   + "ORDER BY created_at DESC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                requests.add(mapRequest(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return requests;
    }

    // APPROVE REQUEST AND DEDUCT LEAVE CREDITS
    public boolean approveRequest(
            int leaveRequestId,
            String reviewerUserId,
            String remarks) {

        String selectSql = "SELECT employee_id, leave_type_id, "
                         + "start_date, end_date, total_days, "
                         + "request_status "
                         + "FROM leave_requests "
                         + "WHERE leave_request_id = ? "
                         + "FOR UPDATE";

        String balanceSql = "UPDATE leave_balances "
                          + "SET used_leave_credits = "
                          + "used_leave_credits + ? "
                          + "WHERE employee_id = ? "
                          + "AND leave_type_id = ? "
                          + "AND leave_year = ? "
                          + "AND remaining_leave_credits >= ?";

        String approveSql = "UPDATE leave_requests "
                          + "SET request_status = 'APPROVED', "
                          + "reviewed_by = ?, "
                          + "reviewed_at = CURRENT_TIMESTAMP, "
                          + "remarks = ? "
                          + "WHERE leave_request_id = ? "
                          + "AND request_status = 'PENDING'";

        try (Connection conn = DBConnection.getConnection()) {

            conn.setAutoCommit(false);

            try {

                int employeeId;
                int leaveTypeId;
                int leaveYear;
                BigDecimal totalDays;

                // LOCK AND READ THE REQUEST
                try (PreparedStatement ps =
                        conn.prepareStatement(selectSql)) {

                    ps.setInt(1, leaveRequestId);

                    try (ResultSet rs = ps.executeQuery()) {

                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }

                        if (!"PENDING".equalsIgnoreCase(
                                rs.getString("request_status"))) {

                            conn.rollback();
                            return false;
                        }

                        Date startDate = rs.getDate("start_date");
                        Date endDate = rs.getDate("end_date");

                        totalDays = rs.getBigDecimal("total_days");

                        if (startDate == null
                                || endDate == null
                                || totalDays == null
                                || totalDays.compareTo(BigDecimal.ZERO) <= 0) {

                            conn.rollback();
                            return false;
                        }

                        leaveYear = startDate.toLocalDate().getYear();

                        // CROSS-YEAR REQUESTS ARE NOT SUPPORTED YET
                        if (endDate.toLocalDate().getYear() != leaveYear) {
                            conn.rollback();
                            return false;
                        }

                        employeeId = rs.getInt("employee_id");
                        leaveTypeId = rs.getInt("leave_type_id");
                    }
                }

                // DEDUCT LEAVE CREDITS IF BALANCE IS SUFFICIENT
                try (PreparedStatement ps =
                        conn.prepareStatement(balanceSql)) {

                    ps.setBigDecimal(1, totalDays);
                    ps.setInt(2, employeeId);
                    ps.setInt(3, leaveTypeId);
                    ps.setInt(4, leaveYear);
                    ps.setBigDecimal(5, totalDays);

                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        return false;
                    }
                }

                // UPDATE REQUEST STATUS
                try (PreparedStatement ps =
                        conn.prepareStatement(approveSql)) {

                    ps.setString(1, reviewerUserId);
                    ps.setString(2, remarks);
                    ps.setInt(3, leaveRequestId);

                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        return false;
                    }
                }

                conn.commit();
                return true;

            } catch (SQLException e) {

                conn.rollback();
                throw e;

            } finally {
                conn.setAutoCommit(true);
            }

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // REJECT PENDING LEAVE REQUEST
    public boolean rejectRequest(
            int leaveRequestId,
            String reviewerUserId,
            String remarks) {

        String sql = "UPDATE leave_requests "
                   + "SET request_status = 'REJECTED', "
                   + "reviewed_by = ?, "
                   + "reviewed_at = CURRENT_TIMESTAMP, "
                   + "remarks = ? "
                   + "WHERE leave_request_id = ? "
                   + "AND request_status = 'PENDING'";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, reviewerUserId);
            ps.setString(2, remarks);
            ps.setInt(3, leaveRequestId);

            return ps.executeUpdate() == 1;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // MAP DATABASE RESULT TO LEAVE REQUEST MODEL
    private LeaveRequest mapRequest(ResultSet rs) throws SQLException {

        LeaveRequest request = new LeaveRequest();

        request.setLeaveRequestId(rs.getInt("leave_request_id"));
        request.setEmployeeId(rs.getInt("employee_id"));
        request.setLeaveTypeId(rs.getInt("leave_type_id"));

        Date startDate = rs.getDate("start_date");

        if (startDate != null) {
            request.setStartDate(startDate.toLocalDate());
        }

        Date endDate = rs.getDate("end_date");

        if (endDate != null) {
            request.setEndDate(endDate.toLocalDate());
        }

        request.setTotalDays(rs.getBigDecimal("total_days"));
        request.setReason(rs.getString("reason"));
        request.setRequestStatus(rs.getString("request_status"));
        request.setReviewedBy(rs.getString("reviewed_by"));

        Timestamp reviewedAt = rs.getTimestamp("reviewed_at");

        if (reviewedAt != null) {
            request.setReviewedAt(reviewedAt.toLocalDateTime());
        }

        request.setRemarks(rs.getString("remarks"));

        Timestamp createdAt = rs.getTimestamp("created_at");

        if (createdAt != null) {
            request.setCreatedAt(createdAt.toLocalDateTime());
        }

        return request;
    }
}
