package service;

import java.sql.SQLException;
import java.util.List;
import java.util.regex.Pattern;

import dao.PasswordResetRequestDAO;
import model.PasswordResetRequest;
import model.SystemConstants;

/**
 * Validation and workflow rules for password/PIN recovery.
 */
public class PasswordResetService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final PasswordResetRequestDAO requestDAO =
            new PasswordResetRequestDAO();

    public void submitRequest(String username, String optionalEmail)
            throws Exception {

        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("Please enter your username.");
        }

        String email = optionalEmail == null ? "" : optionalEmail.trim();

        if (!email.isEmpty() && !EMAIL_PATTERN.matcher(email).matches()) {
            throw new IllegalArgumentException(
                    "Please enter a valid email address or leave the field blank.");
        }

        // The DAO deliberately returns normally for unknown/inactive accounts.
        requestDAO.createRequest(username.trim(), email);
    }

    public List<PasswordResetRequest> getPendingRequests()
            throws SQLException {
        return requestDAO.getPendingRequests();
    }

    public boolean completeReset(
            int requestId,
            int managerUserId,
            String userRole,
            String newCredential) throws Exception {

        if (newCredential == null || newCredential.isEmpty()) {
            throw new IllegalArgumentException("Please enter the new credential.");
        }

        if (SystemConstants.ROLE_EMPLOYEE.equals(userRole)) {
            if (!newCredential.matches("\\d{4}")) {
                throw new IllegalArgumentException(
                        "An Employee PIN must contain exactly 4 digits.");
            }
        } else if (SystemConstants.ROLE_MANAGER.equals(userRole)
                || SystemConstants.ROLE_PAYROLL_CLERK.equals(userRole)) {
            if (newCredential.length() < 8) {
                throw new IllegalArgumentException(
                        "A password must contain at least 8 characters.");
            }
        } else {
            throw new IllegalArgumentException(
                    "The account role is not supported for credential recovery.");
        }

        return requestDAO.completeRequest(
                requestId, managerUserId, newCredential);
    }

    public boolean rejectRequest(
            int requestId,
            int managerUserId,
            String remarks) throws SQLException {
        return requestDAO.rejectRequest(requestId, managerUserId, remarks);
    }
}
