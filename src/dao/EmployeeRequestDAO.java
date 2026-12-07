
package dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import db.DBConnection;
import model.EmployeeRequest;

public class EmployeeRequestDAO {

    public List<String> getLeaveTypes() throws SQLException {
        List<String> leaveTypes = new ArrayList<>();

        String sql = """
            SELECT leave_name
            FROM leave_types
            ORDER BY leave_name
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                leaveTypes.add(rs.getString("leave_name"));
            }
        }

        return leaveTypes;
    }

    public boolean saveRequest(EmployeeRequest request) throws SQLException {

        String sql = """
            INSERT INTO employee_requests
            (
                employee_id,
                request_type,
                leave_type_id,
                request_date,
                start_date,
                end_date,
                overtime_hours,
                corrected_time_in,
                corrected_time_out,
                reason,
                request_status
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'Pending')
        """;

        try (Connection conn = DBConnection.getConnection()) {

            Integer leaveTypeId = null;

            if (EmployeeRequest.TYPE_LEAVE.equals(request.getRequestType())) {

                String leaveSql = """
                    SELECT leave_type_id
                    FROM leave_types
                    WHERE leave_name = ?
                    LIMIT 1
                """;

                try (PreparedStatement leavePs = conn.prepareStatement(leaveSql)) {
                    leavePs.setString(1, request.getLeaveType());

                    try (ResultSet rs = leavePs.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException(
                                "Selected leave category was not found in leave_types."
                            );
                        }

                        leaveTypeId = rs.getInt("leave_type_id");
                    }
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setInt(1, request.getEmployeeId());

                ps.setString(2, toDatabaseRequestType(request.getRequestType()));

                if (leaveTypeId == null) {
                    ps.setNull(3, Types.INTEGER);
                } else {
                    ps.setInt(3, leaveTypeId);
                }

                if (request.getRequestDate() == null) {
                    ps.setNull(4, Types.DATE);
                } else {
                    ps.setDate(4, Date.valueOf(request.getRequestDate()));
                }

                if (request.getStartDate() == null) {
                    ps.setNull(5, Types.DATE);
                } else {
                    ps.setDate(5, Date.valueOf(request.getStartDate()));
                }

                if (request.getEndDate() == null) {
                    ps.setNull(6, Types.DATE);
                } else {
                    ps.setDate(6, Date.valueOf(request.getEndDate()));
                }

                ps.setDouble(7, request.getOvertimeHours());

                if (request.getCorrectedTimeIn() == null) {
                    ps.setNull(8, Types.TIME);
                } else {
                    ps.setTime(8, Time.valueOf(request.getCorrectedTimeIn()));
                }

                if (request.getCorrectedTimeOut() == null) {
                    ps.setNull(9, Types.TIME);
                } else {
                    ps.setTime(9, Time.valueOf(request.getCorrectedTimeOut()));
                }

                ps.setString(10, request.getReason());

                return ps.executeUpdate() > 0;
            }
        }
    }

    public List<EmployeeRequest> getRequestsByEmployeeId(int employeeId)
            throws SQLException {

        List<EmployeeRequest> requests = new ArrayList<>();

        String sql = """
            SELECT
                er.request_id,
                er.employee_id,
                er.request_type,
                er.request_date,
                er.start_date,
                er.end_date,
                er.overtime_hours,
                er.corrected_time_in,
                er.corrected_time_out,
                er.reason,
                er.request_status,
                er.manager_remarks,
                er.created_at,
                lt.leave_name
            FROM employee_requests er
            LEFT JOIN leave_types lt
                ON er.leave_type_id = lt.leave_type_id
            WHERE er.employee_id = ?
            ORDER BY er.created_at DESC, er.request_id DESC
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    EmployeeRequest request = new EmployeeRequest();

                    request.setRequestId(rs.getInt("request_id"));
                    request.setEmployeeId(rs.getInt("employee_id"));

                    request.setRequestType(
                        fromDatabaseRequestType(rs.getString("request_type"))
                    );

                    request.setLeaveType(rs.getString("leave_name"));
                    request.setReason(rs.getString("reason"));

                    request.setRequestStatus(
                        fromDatabaseStatus(rs.getString("request_status"))
                    );

                    request.setAdminRemarks(rs.getString("manager_remarks"));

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

                    Time correctedIn = rs.getTime("corrected_time_in");
                    if (correctedIn != null) {
                        request.setCorrectedTimeIn(correctedIn.toLocalTime());
                    }

                    Time correctedOut = rs.getTime("corrected_time_out");
                    if (correctedOut != null) {
                        request.setCorrectedTimeOut(correctedOut.toLocalTime());
                    }

                    Timestamp createdAt = rs.getTimestamp("created_at");
                    if (createdAt != null) {
                        request.setDateSubmitted(createdAt.toLocalDateTime());
                    }

                    requests.add(request);
                }
            }
        }

        return requests;
    }

    private String toDatabaseRequestType(String type) throws SQLException {

        if (EmployeeRequest.TYPE_LEAVE.equals(type)) {
            return "Leave";
        }

        if (EmployeeRequest.TYPE_OVERTIME.equals(type)) {
            return "Overtime";
        }

        if (EmployeeRequest.TYPE_TIME_CORRECTION.equals(type)) {
            return "Time Correction";
        }

        throw new SQLException("Invalid request type: " + type);
    }

    private String fromDatabaseRequestType(String type) {

        if ("Leave".equalsIgnoreCase(type)) {
            return EmployeeRequest.TYPE_LEAVE;
        }

        if ("Overtime".equalsIgnoreCase(type)) {
            return EmployeeRequest.TYPE_OVERTIME;
        }

        return EmployeeRequest.TYPE_TIME_CORRECTION;
    }

    private String fromDatabaseStatus(String status) {

        if ("Approved".equalsIgnoreCase(status)) {
            return EmployeeRequest.STATUS_APPROVED;
        }

        if ("Rejected".equalsIgnoreCase(status)) {
            return EmployeeRequest.STATUS_REJECTED;
        }

        return EmployeeRequest.STATUS_PENDING;
    }
}
