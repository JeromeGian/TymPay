
package dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import db.DBConnection;
import model.EmployeeRequest;

public class EmployeeRequestDAO {

    // SUBMIT EMPLOYEE REQUEST
    public boolean submitRequest(EmployeeRequest request) {

        if (request == null || request.getReason() == null
                || request.getReason().trim().isEmpty()
                || request.getRequestType() == null) {
            return false;
        }

        String sql = "INSERT INTO employee_requests ("
                   + "employee_id, request_type, leave_type_id, leave_type, "
                   + "request_date, start_date, end_date, overtime_hours, "
                   + "corrected_time_in, corrected_time_out, reason, "
                   + "request_status, date_submitted"
                   + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, request.getEmployeeId());
            ps.setString(2, request.getRequestType());

            if (request.getLeaveTypeId() != null) {
                ps.setInt(3, request.getLeaveTypeId());
            } else {
                ps.setNull(3, Types.INTEGER);
            }

            ps.setString(4, request.getLeaveType());

            if (request.getRequestDate() != null) {
                ps.setDate(5, Date.valueOf(request.getRequestDate()));
            } else {
                ps.setNull(5, Types.DATE);
            }

            if (request.getStartDate() != null) {
                ps.setDate(6, Date.valueOf(request.getStartDate()));
            } else {
                ps.setNull(6, Types.DATE);
            }

            if (request.getEndDate() != null) {
                ps.setDate(7, Date.valueOf(request.getEndDate()));
            } else {
                ps.setNull(7, Types.DATE);
            }

            ps.setDouble(8, request.getOvertimeHours());

            if (request.getCorrectedTimeIn() != null) {
                ps.setTime(9, Time.valueOf(request.getCorrectedTimeIn()));
            } else {
                ps.setNull(9, Types.TIME);
            }

            if (request.getCorrectedTimeOut() != null) {
                ps.setTime(10, Time.valueOf(request.getCorrectedTimeOut()));
            } else {
                ps.setNull(10, Types.TIME);
            }

            ps.setString(11, request.getReason().trim());
            ps.setString(12, EmployeeRequest.STATUS_PENDING);

            LocalDateTime submitted = request.getDateSubmitted() != null
                    ? request.getDateSubmitted()
                    : LocalDateTime.now();

            ps.setTimestamp(13, Timestamp.valueOf(submitted));

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // FIND REQUEST BY ID
    public EmployeeRequest findById(int requestId) {

        String sql = "SELECT * FROM employee_requests "
                   + "WHERE request_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, requestId);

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

    // GET REQUESTS BY EMPLOYEE
    public List<EmployeeRequest> getByEmployeeId(int employeeId) {

        List<EmployeeRequest> requests = new ArrayList<>();

        String sql = "SELECT * FROM employee_requests "
                   + "WHERE employee_id = ? "
                   + "ORDER BY date_submitted DESC";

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

    // GET ALL REQUESTS
    public List<EmployeeRequest> getAllRequests() {

        List<EmployeeRequest> requests = new ArrayList<>();

        String sql = "SELECT * FROM employee_requests "
                   + "ORDER BY date_submitted DESC";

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

    // GET PENDING REQUESTS
    public List<EmployeeRequest> getPendingRequests() {

        List<EmployeeRequest> requests = new ArrayList<>();

        String sql = "SELECT * FROM employee_requests "
                   + "WHERE request_status = ? "
                   + "ORDER BY date_submitted ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, EmployeeRequest.STATUS_PENDING);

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

    // APPROVE REQUEST
    public boolean approveRequest(
            int requestId,
            String reviewerUserId,
            String adminRemarks,
            String managerRemarks) {

        return updateRequestStatus(
                requestId,
                EmployeeRequest.STATUS_APPROVED,
                reviewerUserId,
                adminRemarks,
                managerRemarks
        );
    }

    // REJECT REQUEST
    public boolean rejectRequest(
            int requestId,
            String reviewerUserId,
            String adminRemarks,
            String managerRemarks) {

        return updateRequestStatus(
                requestId,
                EmployeeRequest.STATUS_REJECTED,
                reviewerUserId,
                adminRemarks,
                managerRemarks
        );
    }

    // UPDATE REQUEST STATUS
    private boolean updateRequestStatus(
            int requestId,
            String status,
            String reviewerUserId,
            String adminRemarks,
            String managerRemarks) {

        String sql = "UPDATE employee_requests SET "
                   + "request_status = ?, "
                   + "reviewed_by = ?, "
                   + "reviewed_at = CURRENT_TIMESTAMP, "
                   + "admin_remarks = ?, "
                   + "manager_remarks = ?, "
                   + "updated_at = CURRENT_TIMESTAMP "
                   + "WHERE request_id = ? "
                   + "AND request_status = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, status);
            ps.setString(2, reviewerUserId);
            ps.setString(3, adminRemarks);
            ps.setString(4, managerRemarks);
            ps.setInt(5, requestId);
            ps.setString(6, EmployeeRequest.STATUS_PENDING);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // MAP DATABASE RECORD TO EMPLOYEE REQUEST MODEL
    private EmployeeRequest mapRequest(ResultSet rs) throws SQLException {

        EmployeeRequest request = new EmployeeRequest();

        request.setRequestId(rs.getInt("request_id"));
        request.setEmployeeId(rs.getInt("employee_id"));
        request.setRequestType(rs.getString("request_type"));

        int leaveTypeId = rs.getInt("leave_type_id");

        request.setLeaveTypeId(
                rs.wasNull() ? null : leaveTypeId
        );

        request.setLeaveType(rs.getString("leave_type"));

        Date requestDate = rs.getDate("request_date");

        if (requestDate != null) {
            request.setRequestDate(requestDate.toLocalDate());
        }

        Date startDate = rs.getDate("start_date");

        if (startDate != null) {
            request.setStartDate(startDate.toLocalDate());
        }

        Date endDate = rs.getDate("end_date");

        if (endDate != null) {
            request.setEndDate(endDate.toLocalDate());
        }

        request.setOvertimeHours(rs.getDouble("overtime_hours"));

        Time correctedTimeIn = rs.getTime("corrected_time_in");

        if (correctedTimeIn != null) {
            request.setCorrectedTimeIn(correctedTimeIn.toLocalTime());
        }

        Time correctedTimeOut = rs.getTime("corrected_time_out");

        if (correctedTimeOut != null) {
            request.setCorrectedTimeOut(correctedTimeOut.toLocalTime());
        }

        request.setReason(rs.getString("reason"));
        request.setRequestStatus(rs.getString("request_status"));
        request.setReviewedBy(rs.getString("reviewed_by"));

        request.setAdminRemarks(rs.getString("admin_remarks"));
        request.setManagerRemarks(rs.getString("manager_remarks"));

        Timestamp reviewedAt = rs.getTimestamp("reviewed_at");

        if (reviewedAt != null) {
            request.setReviewedAt(reviewedAt.toLocalDateTime());
        }

        Timestamp dateSubmitted = rs.getTimestamp("date_submitted");

        if (dateSubmitted != null) {
            request.setDateSubmitted(dateSubmitted.toLocalDateTime());
        }

        Timestamp createdAt = rs.getTimestamp("created_at");

        if (createdAt != null) {
            request.setCreatedAt(createdAt.toLocalDateTime());
        }

        Timestamp updatedAt = rs.getTimestamp("updated_at");

        if (updatedAt != null) {
            request.setUpdatedAt(updatedAt.toLocalDateTime());
        }

        return request;
    }
}
