
package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.nio.charset.StandardCharsets;

import model.User;
import db.DBConnection;

public class LoginDAO {

    public User login(String username, String password) {

        if (username == null || password == null ||
            username.trim().isEmpty() || password.isEmpty()) {
            return null;
        }

        String sql = """
            SELECT
                user_id,
                employee_id,
                username,
                password_hash,
                pin_hash,
                role,
                account_status,
                failed_attempts,
                last_login
            FROM users
            WHERE username = ?
            LIMIT 1
            """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, username.trim());

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {
                    return null;
                }

                String role = rs.getString("role");
                String status = rs.getString("account_status");

                if (!"Active".equalsIgnoreCase(status)) {
                    return null;
                }

                // All accounts currently use password_hash
                String storedHash = rs.getString("password_hash");

                if (storedHash == null || storedHash.isEmpty()) {
                    return null;
                }

                String enteredHash = sha256(password);

                if (!storedHash.equalsIgnoreCase(enteredHash)) {
                    return null;
                }

                User user = new User();

                user.setUserId(rs.getInt("user_id"));

                int employeeId = rs.getInt("employee_id");
                user.setEmployeeId(
                    rs.wasNull() ? null : employeeId
                );

                user.setUsername(rs.getString("username"));
                user.setPasswordHash(storedHash);
                user.setEmployeePinHash(rs.getString("pin_hash"));
                user.setUserRole(role);
                user.setAccountStatus(status);
                user.setLoginAttempts(rs.getInt("failed_attempts"));
                user.setLastLogin(rs.getTimestamp("last_login"));

                return user;
            }

        } catch (SQLException e) {
            e.printStackTrace();
            return null;
        }
    }

    private String sha256(String password) {

        try {
            MessageDigest digest =
                MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                password.getBytes(StandardCharsets.UTF_8)
            );

            StringBuilder hex = new StringBuilder();

            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }

            return hex.toString();

        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
