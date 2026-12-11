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

/** DAO for leave submissions, history, and manager review. */
public class LeaveRequestDAO {

    public boolean submitRequest(LeaveRequest request) throws SQLException {
        validateRequest(request);

        String sql = "INSERT INTO leave_requests "
                + "(employee_id, leave_type_id, start_date, end_date, total_days, reason, request_status) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, request.getEmployeeId());
            ps.setInt(2, request.getLeaveTypeId());
            ps.setDate(3, Date.valueOf(request.getStartDate()));
            ps.setDate(4, Date.valueOf(request.getEndDate()));
            ps.setBigDecimal(5, request.getTotalDays());
            ps.setString(6, request.getReason().trim());
            ps.setString(7, LeaveRequest.STATUS_PENDING);

            if (ps.executeUpdate() != 1) {
                return false;
            }

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    request.setLeaveRequestId(keys.getInt(1));
                }
            }
            request.setRequestStatus(LeaveRequest.STATUS_PENDING);
            return request.getLeaveRequestId() > 0;
        }
    }

    public LeaveRequest findById(int leaveRequestId) throws SQLException {
        String sql = baseSelect() + " WHERE lr.leave_request_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, leaveRequestId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRequest(rs) : null;
            }
        }
    }

    public List<LeaveRequest> getByEmployeeId(int employeeId) throws SQLException {
        String sql = baseSelect() + " WHERE lr.employee_id = ? "
                + "ORDER BY lr.created_at DESC, lr.leave_request_id DESC";
        List<LeaveRequest> requests = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    requests.add(mapRequest(rs));
                }
            }
        }
        return requests;
    }

    public List<LeaveRequest> getPendingRequests() throws SQLException {
        String sql = baseSelect() + " WHERE lr.request_status = ? "
                + "ORDER BY lr.created_at ASC, lr.leave_request_id ASC";
        List<LeaveRequest> requests = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, LeaveRequest.STATUS_PENDING);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    requests.add(mapRequest(rs));
                }
            }
        }
        return requests;
    }

    public List<LeaveRequest> getAllRequests() throws SQLException {
        String sql = baseSelect() + " ORDER BY lr.created_at DESC, lr.leave_request_id DESC";
        List<LeaveRequest> requests = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                requests.add(mapRequest(rs));
            }
        }
        return requests;
    }

    /**
     * Approves a pending leave request and deducts credits in one transaction.
     * Cross-calendar-year requests are deliberately rejected until the system
     * supports splitting one request across multiple leave-balance years.
     */
    public boolean approveRequest(int leaveRequestId, int reviewerUserId, String remarks)
            throws SQLException {
        if (leaveRequestId <= 0 || reviewerUserId <= 0) {
            return false;
        }

        String selectSql = "SELECT employee_id, leave_type_id, start_date, end_date, "
                + "total_days, request_status FROM leave_requests "
                + "WHERE leave_request_id = ? FOR UPDATE";

        String balanceSql = "UPDATE leave_balances "
                + "SET used_leave_credits = used_leave_credits + ? "
                + "WHERE employee_id = ? AND leave_type_id = ? AND leave_year = ? "
                + "AND remaining_leave_credits >= ?";

        String approveSql = "UPDATE leave_requests SET request_status = ?, reviewed_by = ?, "
                + "reviewed_at = CURRENT_TIMESTAMP, manager_remarks = ? "
                + "WHERE leave_request_id = ? AND request_status = ? "
                + "AND EXISTS (SELECT 1 FROM system_users su "
                + "WHERE su.user_id = ? AND su.user_role = 'Manager' "
                + "AND su.account_status = 'Active')";

        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int employeeId;
                int leaveTypeId;
                int leaveYear;
                BigDecimal totalDays;

                try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                    ps.setInt(1, leaveRequestId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next() || !LeaveRequest.STATUS_PENDING.equals(rs.getString("request_status"))) {
                            conn.rollback();
                            return false;
                        }

                        Date startDate = rs.getDate("start_date");
                        Date endDate = rs.getDate("end_date");
                        totalDays = rs.getBigDecimal("total_days");

                        if (startDate == null || endDate == null || totalDays == null
                                || totalDays.signum() <= 0
                                || endDate.before(startDate)
                                || startDate.toLocalDate().getYear() != endDate.toLocalDate().getYear()) {
                            conn.rollback();
                            return false;
                        }

                        employeeId = rs.getInt("employee_id");
                        leaveTypeId = rs.getInt("leave_type_id");
                        leaveYear = startDate.toLocalDate().getYear();
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(balanceSql)) {
                    ps.setBigDecimal(1, totalDays);
                    ps.setInt(2, employeeId);
                    ps.setInt(3, leaveTypeId);
                    ps.setInt(4, leaveYear);
                    ps.setBigDecimal(5, totalDays);
                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        return false; // no balance row or insufficient credits
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(approveSql)) {
                    ps.setString(1, LeaveRequest.STATUS_APPROVED);
                    ps.setInt(2, reviewerUserId);
                    ps.setString(3, remarks == null ? null : remarks.trim());
                    ps.setInt(4, leaveRequestId);
                    ps.setString(5, LeaveRequest.STATUS_PENDING);
                    ps.setInt(6, reviewerUserId);
                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        return false;
                    }
                }

                conn.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public boolean rejectRequest(int leaveRequestId, int reviewerUserId, String remarks)
            throws SQLException {
        if (leaveRequestId <= 0 || reviewerUserId <= 0) {
            return false;
        }

        String sql = "UPDATE leave_requests SET request_status = ?, reviewed_by = ?, "
                + "reviewed_at = CURRENT_TIMESTAMP, manager_remarks = ? "
                + "WHERE leave_request_id = ? AND request_status = ? "
                + "AND EXISTS (SELECT 1 FROM system_users su "
                + "WHERE su.user_id = ? AND su.user_role = 'Manager' "
                + "AND su.account_status = 'Active')";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, LeaveRequest.STATUS_REJECTED);
            ps.setInt(2, reviewerUserId);
            ps.setString(3, remarks == null ? null : remarks.trim());
            ps.setInt(4, leaveRequestId);
            ps.setString(5, LeaveRequest.STATUS_PENDING);
            ps.setInt(6, reviewerUserId);
            return ps.executeUpdate() == 1;
        }
    }

    private void validateRequest(LeaveRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Leave request cannot be null.");
        }
        if (request.getEmployeeId() <= 0 || request.getLeaveTypeId() <= 0) {
            throw new IllegalArgumentException("A valid employee and leave type are required.");
        }
        if (request.getStartDate() == null || request.getEndDate() == null) {
            throw new IllegalArgumentException("Leave start and end dates are required.");
        }
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new IllegalArgumentException("Leave end date cannot be earlier than start date.");
        }
        if (request.getStartDate().getYear() != request.getEndDate().getYear()) {
            throw new IllegalArgumentException("Cross-year leave requests are not supported yet.");
        }
        if (request.getTotalDays() == null || request.getTotalDays().signum() <= 0) {
            throw new IllegalArgumentException("Total leave days must be greater than zero.");
        }
        if (request.getReason() == null || request.getReason().trim().isEmpty()) {
            throw new IllegalArgumentException("A reason is required.");
        }
    }

    private String baseSelect() {
        return "SELECT lr.*, lt.leave_name AS leave_type_name "
                + "FROM leave_requests lr "
                + "JOIN leave_types lt ON lt.leave_type_id = lr.leave_type_id";
    }

    private LeaveRequest mapRequest(ResultSet rs) throws SQLException {
        LeaveRequest request = new LeaveRequest();
        request.setLeaveRequestId(rs.getInt("leave_request_id"));
        request.setEmployeeId(rs.getInt("employee_id"));
        request.setLeaveTypeId(rs.getInt("leave_type_id"));
        request.setLeaveTypeName(rs.getString("leave_type_name"));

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

        int reviewedBy = rs.getInt("reviewed_by");
        request.setReviewedById(rs.wasNull() ? null : reviewedBy);

        Timestamp reviewedAt = rs.getTimestamp("reviewed_at");
        if (reviewedAt != null) {
            request.setReviewedAt(reviewedAt.toLocalDateTime());
        }

        request.setManagerRemarks(rs.getString("manager_remarks"));

        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) {
            request.setCreatedAt(createdAt.toLocalDateTime());
        }
        return request;
    }
}
