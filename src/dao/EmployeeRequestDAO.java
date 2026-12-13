package dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import db.DBConnection;
import model.EmployeeRequest;

/**
 * DAO for Overtime and Time Correction requests.
 * Leave applications are handled by LeaveRequestDAO.
 */
public class EmployeeRequestDAO {

    public boolean submitRequest(EmployeeRequest request) throws SQLException {
        validateRequest(request);

        String sql = "INSERT INTO employee_requests ("
                + "employee_id, request_type, request_date, overtime_hours, "
                + "corrected_time_in, corrected_time_out, reason, request_status"
                + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, request.getEmployeeId());
            ps.setString(2, request.getRequestType());
            ps.setDate(3, Date.valueOf(request.getRequestDate()));
            ps.setBigDecimal(4, java.math.BigDecimal.valueOf(request.getOvertimeHours()));

            if (request.getCorrectedTimeIn() == null) {
                ps.setNull(5, Types.TIME);
            } else {
                ps.setTime(5, Time.valueOf(request.getCorrectedTimeIn()));
            }

            if (request.getCorrectedTimeOut() == null) {
                ps.setNull(6, Types.TIME);
            } else {
                ps.setTime(6, Time.valueOf(request.getCorrectedTimeOut()));
            }

            ps.setString(7, request.getReason().trim());
            ps.setString(8, EmployeeRequest.STATUS_PENDING);

            if (ps.executeUpdate() != 1) {
                return false;
            }

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    request.setRequestId(keys.getInt(1));
                }
            }

            request.setRequestStatus(EmployeeRequest.STATUS_PENDING);
            return request.getRequestId() > 0;
        }
    }

    public EmployeeRequest findById(int requestId) throws SQLException {
        String sql = "SELECT * FROM employee_requests WHERE request_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, requestId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRequest(rs) : null;
            }
        }
    }

    public List<EmployeeRequest> getByEmployeeId(int employeeId) throws SQLException {
        String sql = "SELECT * FROM employee_requests "
                + "WHERE employee_id = ? AND request_type IN (?, ?) "
                + "ORDER BY created_at DESC, request_id DESC";
        List<EmployeeRequest> requests = new ArrayList<>();

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, employeeId);
            ps.setString(2, EmployeeRequest.TYPE_OVERTIME);
            ps.setString(3, EmployeeRequest.TYPE_TIME_CORRECTION);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    requests.add(mapRequest(rs));
                }
            }
        }
        return requests;
    }

    public List<EmployeeRequest> getAllRequests() throws SQLException {
        String sql = "SELECT * FROM employee_requests "
                + "WHERE request_type IN (?, ?) "
                + "ORDER BY created_at DESC, request_id DESC";
        List<EmployeeRequest> requests = new ArrayList<>();

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, EmployeeRequest.TYPE_OVERTIME);
            ps.setString(2, EmployeeRequest.TYPE_TIME_CORRECTION);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    requests.add(mapRequest(rs));
                }
            }
        }
        return requests;
    }

    public List<EmployeeRequest> getPendingRequests() throws SQLException {
        String sql = "SELECT * FROM employee_requests "
                + "WHERE request_status = ? AND request_type IN (?, ?) "
                + "ORDER BY created_at ASC, request_id ASC";
        List<EmployeeRequest> requests = new ArrayList<>();

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, EmployeeRequest.STATUS_PENDING);
            ps.setString(2, EmployeeRequest.TYPE_OVERTIME);
            ps.setString(3, EmployeeRequest.TYPE_TIME_CORRECTION);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    requests.add(mapRequest(rs));
                }
            }
        }
        return requests;
    }

    /** Manager action. reviewerUserId is system_users.user_id, not employee_id. */
    public boolean approveRequest(int requestId, int reviewerUserId, String managerRemarks)
            throws SQLException {
        return updateRequestStatus(requestId, reviewerUserId,
                EmployeeRequest.STATUS_APPROVED, managerRemarks);
    }

    /** Manager action. reviewerUserId is system_users.user_id, not employee_id. */
    public boolean rejectRequest(int requestId, int reviewerUserId, String managerRemarks)
            throws SQLException {
        return updateRequestStatus(requestId, reviewerUserId,
                EmployeeRequest.STATUS_REJECTED, managerRemarks);
    }

    /**
     * Approves an Overtime or Time Correction request and applies its attendance
     * effect in the same transaction. A failure in either operation rolls back both.
     */
    public boolean approveRequestAndApplyAttendance(
            int requestId, int reviewerUserId, String managerRemarks,
            AttendanceDAO attendanceDAO) throws SQLException {
        if (requestId <= 0 || reviewerUserId <= 0 || attendanceDAO == null) {
            throw new IllegalArgumentException("A valid request, Manager and attendance DAO are required.");
        }

        try (Connection conn = DBConnection.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                String managerSql = "SELECT user_id FROM system_users "
                        + "WHERE user_id = ? AND user_role = 'Manager' "
                        + "AND account_status = 'Active' FOR UPDATE";
                try (PreparedStatement manager = conn.prepareStatement(managerSql)) {
                    manager.setInt(1, reviewerUserId);
                    try (ResultSet rs = manager.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalStateException("Only an active Manager can approve this request.");
                        }
                    }
                }

                EmployeeRequest request;
                String lockSql = "SELECT * FROM employee_requests WHERE request_id = ? FOR UPDATE";
                try (PreparedStatement lock = conn.prepareStatement(lockSql)) {
                    lock.setInt(1, requestId);
                    try (ResultSet rs = lock.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }
                        request = mapRequest(rs);
                    }
                }

                if (!EmployeeRequest.STATUS_PENDING.equals(request.getRequestStatus())) {
                    conn.rollback();
                    return false;
                }
                if (request.getRequestDate() == null) {
                    throw new IllegalStateException("The request has no valid attendance date.");
                }

                Date requestDate = Date.valueOf(request.getRequestDate());
                if (EmployeeRequest.TYPE_OVERTIME.equals(request.getRequestType())) {
                    attendanceDAO.applyOvertimeApproval(
                            conn, request.getEmployeeId(), requestDate, request.getOvertimeHours());
                } else if (EmployeeRequest.TYPE_TIME_CORRECTION.equals(request.getRequestType())) {
                    Time correctedIn = request.getCorrectedTimeIn() == null
                            ? null : Time.valueOf(request.getCorrectedTimeIn());
                    Time correctedOut = request.getCorrectedTimeOut() == null
                            ? null : Time.valueOf(request.getCorrectedTimeOut());
                    attendanceDAO.applyTimeCorrection(
                            conn, request.getEmployeeId(), requestDate, correctedIn, correctedOut);
                } else {
                    throw new IllegalStateException("Unsupported employee adjustment request type.");
                }

                String updateSql = "UPDATE employee_requests SET request_status = ?, "
                        + "reviewed_by = ?, reviewed_at = CURRENT_TIMESTAMP, manager_remarks = ? "
                        + "WHERE request_id = ? AND request_status = ?";
                try (PreparedStatement update = conn.prepareStatement(updateSql)) {
                    update.setString(1, EmployeeRequest.STATUS_APPROVED);
                    update.setInt(2, reviewerUserId);
                    update.setString(3, managerRemarks == null ? null : managerRemarks.trim());
                    update.setInt(4, requestId);
                    update.setString(5, EmployeeRequest.STATUS_PENDING);
                    if (update.executeUpdate() != 1) {
                        throw new SQLException("The request was no longer pending during approval.");
                    }
                }

                conn.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        }
    }

    private boolean updateRequestStatus(int requestId, int reviewerUserId,
                                        String status, String managerRemarks)
            throws SQLException {
        if (requestId <= 0 || reviewerUserId <= 0) {
            return false;
        }

        String sql = "UPDATE employee_requests SET "
                + "request_status = ?, reviewed_by = ?, reviewed_at = CURRENT_TIMESTAMP, "
                + "manager_remarks = ? "
                + "WHERE request_id = ? AND request_status = ? "
                + "AND request_type IN (?, ?) "
                + "AND EXISTS (SELECT 1 FROM system_users su "
                + "WHERE su.user_id = ? AND su.user_role = 'Manager' "
                + "AND su.account_status = 'Active')";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, reviewerUserId);
            ps.setString(3, managerRemarks == null ? null : managerRemarks.trim());
            ps.setInt(4, requestId);
            ps.setString(5, EmployeeRequest.STATUS_PENDING);
            ps.setString(6, EmployeeRequest.TYPE_OVERTIME);
            ps.setString(7, EmployeeRequest.TYPE_TIME_CORRECTION);
            ps.setInt(8, reviewerUserId);
            return ps.executeUpdate() == 1;
        }
    }

    private void validateRequest(EmployeeRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request cannot be null.");
        }
        if (request.getEmployeeId() <= 0) {
            throw new IllegalArgumentException("A valid employee ID is required.");
        }
        if (request.getReason() == null || request.getReason().trim().isEmpty()) {
            throw new IllegalArgumentException("A reason is required.");
        }
        if (request.getRequestDate() == null) {
            throw new IllegalArgumentException("A request date is required.");
        }

        if (EmployeeRequest.TYPE_OVERTIME.equals(request.getRequestType())) {
            if (!Double.isFinite(request.getOvertimeHours())
                    || request.getOvertimeHours() <= 0
                    || request.getOvertimeHours() > 24) {
                throw new IllegalArgumentException("Overtime hours must be greater than 0 and no more than 24.");
            }
            if (request.getCorrectedTimeIn() != null || request.getCorrectedTimeOut() != null) {
                throw new IllegalArgumentException("Overtime requests cannot contain corrected attendance times.");
            }
        } else if (EmployeeRequest.TYPE_TIME_CORRECTION.equals(request.getRequestType())) {
            if (request.getCorrectedTimeIn() == null && request.getCorrectedTimeOut() == null) {
                throw new IllegalArgumentException("At least one corrected time is required.");
            }
            if (request.getCorrectedTimeIn() != null
                    && request.getCorrectedTimeOut() != null
                    && request.getCorrectedTimeOut().isBefore(request.getCorrectedTimeIn())) {
                throw new IllegalArgumentException("Corrected time-out cannot be earlier than corrected time-in.");
            }
            request.setOvertimeHours(0.0);
        } else {
            throw new IllegalArgumentException("EmployeeRequestDAO only accepts Overtime or Time Correction.");
        }
    }

    private EmployeeRequest mapRequest(ResultSet rs) throws SQLException {
        EmployeeRequest request = new EmployeeRequest();
        request.setRequestId(rs.getInt("request_id"));
        request.setEmployeeId(rs.getInt("employee_id"));
        request.setRequestType(rs.getString("request_type"));

        Date requestDate = rs.getDate("request_date");
        if (requestDate != null) {
            request.setRequestDate(requestDate.toLocalDate());
        }

        java.math.BigDecimal hours = rs.getBigDecimal("overtime_hours");
        request.setOvertimeHours(hours == null ? 0.0 : hours.doubleValue());

        Time timeIn = rs.getTime("corrected_time_in");
        if (timeIn != null) {
            request.setCorrectedTimeIn(timeIn.toLocalTime());
        }

        Time timeOut = rs.getTime("corrected_time_out");
        if (timeOut != null) {
            request.setCorrectedTimeOut(timeOut.toLocalTime());
        }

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
    
    /**
     * Returns preferredUserId if it belongs to an active Manager in system_users,
     * otherwise falls back to the first active Manager account.
     */
    public int resolveManagerUserId(Integer preferredUserId) throws SQLException {
        String checkSql = "SELECT user_id FROM system_users "
                + "WHERE user_id = ? AND user_role = 'Manager' AND account_status = 'Active'";
        String fallbackSql = "SELECT user_id FROM system_users "
                + "WHERE user_role = 'Manager' AND account_status = 'Active' "
                + "ORDER BY user_id ASC LIMIT 1";

        try (Connection conn = DBConnection.getConnection()) {
            if (preferredUserId != null && preferredUserId > 0) {
                try (PreparedStatement ps = conn.prepareStatement(checkSql)) {
                    ps.setInt(1, preferredUserId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            return rs.getInt("user_id");
                        }
                    }
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(fallbackSql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("user_id");
                }
            }
        }
        return 0;
    }
}
