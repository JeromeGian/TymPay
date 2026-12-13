package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import db.DBConnection;
import model.PasswordResetRequest;
import model.SystemConstants;
import service.PasswordUtil;

/**
 * Persists password/PIN recovery requests.
 *
 * A reset request never changes a credential by itself. An active Manager
 * must review the request and complete the reset after verifying the user's
 * identity outside the application.
 */
public class PasswordResetRequestDAO {

    /**
     * Creates one pending request for an active username.
     *
     * Unknown or inactive usernames are silently ignored so the login screen
     * can always display the same confirmation message and avoid account
     * enumeration. The optional email is stored as contact information only;
     * it is not treated as verified account ownership.
     */
    public void createRequest(String username, String submittedEmail)
            throws SQLException {

        String lookupSql = """
            SELECT user_id
            FROM system_users
            WHERE username = ?
              AND account_status = ?
            LIMIT 1
            """;

        String pendingSql = """
            SELECT request_id
            FROM password_reset_requests
            WHERE user_id = ?
              AND request_status = 'Pending'
            LIMIT 1
            """;

        String insertSql = """
            INSERT INTO password_reset_requests
                (user_id, submitted_email, request_status)
            VALUES (?, ?, 'Pending')
            """;

        try (Connection conn = DBConnection.getConnection()) {
            Integer userId = null;

            try (PreparedStatement ps = conn.prepareStatement(lookupSql)) {
                ps.setString(1, username.trim());
                ps.setString(2, SystemConstants.ACCOUNT_ACTIVE);

                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        userId = rs.getInt("user_id");
                    }
                }
            }

            // Return normally for unknown/inactive accounts.
            if (userId == null) {
                return;
            }

            // Prevent repeated clicks from creating duplicate pending rows.
            try (PreparedStatement ps = conn.prepareStatement(pendingSql)) {
                ps.setInt(1, userId);

                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return;
                    }
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                ps.setInt(1, userId);

                if (submittedEmail == null || submittedEmail.trim().isEmpty()) {
                    ps.setNull(2, java.sql.Types.VARCHAR);
                } else {
                    ps.setString(2, submittedEmail.trim());
                }

                ps.executeUpdate();
            }
        }
    }

    public List<PasswordResetRequest> getPendingRequests()
            throws SQLException {

        List<PasswordResetRequest> requests = new ArrayList<>();

        String sql = """
            SELECT
                r.request_id,
                r.user_id,
                u.username,
                u.user_role,
                r.submitted_email,
                r.request_status,
                r.requested_at
            FROM password_reset_requests r
            INNER JOIN system_users u
                ON u.user_id = r.user_id
            WHERE r.request_status = 'Pending'
              AND u.account_status = 'Active'
            ORDER BY r.requested_at ASC, r.request_id ASC
            """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                PasswordResetRequest request = new PasswordResetRequest();
                request.setRequestId(rs.getInt("request_id"));
                request.setUserId(rs.getInt("user_id"));
                request.setUsername(rs.getString("username"));
                request.setUserRole(rs.getString("user_role"));
                request.setSubmittedEmail(rs.getString("submitted_email"));
                request.setRequestStatus(rs.getString("request_status"));
                request.setRequestedAt(rs.getTimestamp("requested_at"));
                requests.add(request);
            }
        }

        return requests;
    }

    /**
     * Completes a request and updates the correct credential:
     * Employee = employee_pin_hash; Manager/Payroll Clerk = password_hash.
     */
    public boolean completeRequest(
            int requestId,
            int managerUserId,
            String newCredential) throws SQLException {

        if (requestId <= 0 || managerUserId <= 0
                || newCredential == null || newCredential.isEmpty()) {
            return false;
        }

        String managerSql = """
            SELECT user_id
            FROM system_users
            WHERE user_id = ?
              AND user_role = 'Manager'
              AND account_status = 'Active'
            """;

        String requestSql = """
            SELECT r.user_id, u.user_role
            FROM password_reset_requests r
            INNER JOIN system_users u
                ON u.user_id = r.user_id
            WHERE r.request_id = ?
              AND r.request_status = 'Pending'
              AND u.account_status = 'Active'
            FOR UPDATE
            """;

        String updateEmployeePinSql = """
            UPDATE system_users
            SET employee_pin_hash = ?, login_attempts = 0
            WHERE user_id = ? AND account_status = 'Active'
            """;

        String updatePasswordSql = """
            UPDATE system_users
            SET password_hash = ?, login_attempts = 0
            WHERE user_id = ? AND account_status = 'Active'
            """;

        String markCompletedSql = """
            UPDATE password_reset_requests
            SET request_status = 'Completed',
                reviewed_by = ?,
                reviewed_at = NOW()
            WHERE request_id = ?
              AND request_status = 'Pending'
            """;

        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);

            try {
                // Authorization: only an active Manager may complete a reset.
                try (PreparedStatement ps = conn.prepareStatement(managerSql)) {
                    ps.setInt(1, managerUserId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }
                    }
                }

                int targetUserId;
                String targetRole;

                try (PreparedStatement ps = conn.prepareStatement(requestSql)) {
                    ps.setInt(1, requestId);

                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }

                        targetUserId = rs.getInt("user_id");
                        targetRole = rs.getString("user_role");
                    }
                }

                String hashedCredential = PasswordUtil.hash(newCredential);
                String credentialSql;

                if (SystemConstants.ROLE_EMPLOYEE.equals(targetRole)) {
                    credentialSql = updateEmployeePinSql;
                } else if (SystemConstants.ROLE_MANAGER.equals(targetRole)
                        || SystemConstants.ROLE_PAYROLL_CLERK.equals(targetRole)) {
                    credentialSql = updatePasswordSql;
                } else {
                    conn.rollback();
                    return false;
                }

                try (PreparedStatement ps = conn.prepareStatement(credentialSql)) {
                    ps.setString(1, hashedCredential);
                    ps.setInt(2, targetUserId);

                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        return false;
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(markCompletedSql)) {
                    ps.setInt(1, managerUserId);
                    ps.setInt(2, requestId);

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

    public boolean rejectRequest(
            int requestId,
            int managerUserId,
            String managerRemarks) throws SQLException {

        if (requestId <= 0 || managerUserId <= 0) {
            return false;
        }

        String sql = """
            UPDATE password_reset_requests r
            INNER JOIN system_users manager
                ON manager.user_id = ?
               AND manager.user_role = 'Manager'
               AND manager.account_status = 'Active'
            SET r.request_status = 'Rejected',
                r.reviewed_by = manager.user_id,
                r.reviewed_at = NOW(),S
                r.manager_remarks = ?
            WHERE r.request_id = ?
              AND r.request_status = 'Pending'
            """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, managerUserId);

            if (managerRemarks == null || managerRemarks.trim().isEmpty()) {
                ps.setNull(2, java.sql.Types.VARCHAR);
            } else {
                ps.setString(2, managerRemarks.trim());
            }

            ps.setInt(3, requestId);
            return ps.executeUpdate() == 1;
        }
    }
}
