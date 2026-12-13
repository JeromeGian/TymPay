package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

import db.DBConnection;
import model.User;

/** Manager-reviewed eligibility records for leave categories requiring evidence. */
public class EmployeeLeaveEligibilityDAO {

    /**
     * Records a Manager's verification of Solo Parent eligibility and creates
     * the current-year annual balance if the employee otherwise qualifies.
     * The application stores a document reference only; it does not upload files.
     */
    public void verifySoloParentEligibility(int employeeId, int managerUserId,
            String documentReference, String remarks) throws SQLException {
        if (employeeId <= 0 || managerUserId <= 0) {
            throw new IllegalArgumentException("A valid employee and Manager account are required.");
        }
        if (documentReference == null || documentReference.trim().isEmpty()) {
            throw new IllegalArgumentException("Enter the Solo Parent ID or supporting-document reference.");
        }

        try (Connection conn = DBConnection.getConnection()) {
            boolean oldAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                String managerSql = "SELECT user_id FROM system_users WHERE user_id=? "
                        + "AND user_role='Manager' AND account_status='Active' FOR UPDATE";
                try (PreparedStatement ps = conn.prepareStatement(managerSql)) {
                    ps.setInt(1, managerUserId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new IllegalStateException("Only an active Manager can verify eligibility.");
                    }
                }

                String employeeSql = "SELECT employee_id FROM employees WHERE employee_id=? AND employee_status='Active' FOR UPDATE";
                try (PreparedStatement ps = conn.prepareStatement(employeeSql)) {
                    ps.setInt(1, employeeId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new IllegalStateException("Only an active employee can receive a new Solo Parent eligibility record.");
                    }
                }

                String eligibilitySql = "INSERT INTO employee_leave_eligibility "
                        + "(employee_id,leave_type_id,eligibility_status,document_reference,verified_by,verified_at,remarks) "
                        + "SELECT ?,lt.leave_type_id,'Verified',?,?,CURRENT_TIMESTAMP,? FROM leave_types lt "
                        + "WHERE lt.leave_code='SPL' "
                        + "ON DUPLICATE KEY UPDATE eligibility_status='Verified',document_reference=VALUES(document_reference), "
                        + "verified_by=VALUES(verified_by),verified_at=CURRENT_TIMESTAMP,remarks=VALUES(remarks)";
                try (PreparedStatement ps = conn.prepareStatement(eligibilitySql)) {
                    ps.setInt(1, employeeId);
                    ps.setString(2, documentReference.trim());
                    ps.setInt(3, managerUserId);
                    ps.setString(4, remarks == null ? null : remarks.trim());
                    ps.executeUpdate();
                }
                try (PreparedStatement check = conn.prepareStatement(
                        "SELECT eligibility_id FROM employee_leave_eligibility WHERE employee_id=? AND leave_type_id=(SELECT leave_type_id FROM leave_types WHERE leave_code='SPL')")) {
                    check.setInt(1, employeeId);
                    try (ResultSet rs = check.executeQuery()) {
                        if (!rs.next()) throw new SQLException("Solo Parent leave type is not configured.");
                    }
                }

                new LeaveBalanceDAO().ensureAnnualBalances(conn, employeeId, LocalDate.now().getYear());
                conn.commit();
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(oldAutoCommit);
            }
        }
    }
}
