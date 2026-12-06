
package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

import db.DBConnection;
import model.SystemConstants;
import model.User;
import service.PasswordUtil;

public class UserDAO {

    // FIND ACCOUNT USING USER ID OR USERNAME
    public User findByUsername(String username) {

        if (username == null || username.isBlank()) {
            return null;
        }

        String sql = "SELECT * FROM system_users "
                   + "WHERE user_id = ? OR username = ? LIMIT 1";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, username.trim());
            ps.setString(2, username.trim());

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    User user = new User();

                    user.setUserId(rs.getString("user_id"));

                    int employeeId = rs.getInt("employee_id");
                    user.setEmployeeId(
                            rs.wasNull() ? null : employeeId
                    );

                    user.setUsername(rs.getString("username"));
                    user.setPasswordHash(rs.getString("password_hash"));
                    user.setEmployeePinHash(
                            rs.getString("employee_pin_hash")
                    );

                    // CORRECT DATABASE COLUMN
                    user.setUserRole(rs.getString("user_role"));

                    user.setAccountStatus(
                            rs.getString("account_status")
                    );

                    user.setLoginAttempts(
                            rs.getInt("login_attempts")
                    );

                    user.setLastLogin(
                            rs.getTimestamp("last_login")
                    );

                    return user;
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    // GENERATE NEXT EMPLOYEE USERNAME
    public String generateNextUsername(Connection conn, int year)
            throws SQLException {

        String prefix = "EMP-" + String.format("%02d", year % 100);

        String sql = "SELECT username FROM system_users "
                   + "WHERE username LIKE ?";

        int nextSeq = 1;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, prefix + "%");

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    String username = rs.getString("username");

                    if (username == null
                            || !username.startsWith(prefix)) {
                        continue;
                    }

                    String suffix = username.substring(prefix.length());

                    try {
                        int sequence = Integer.parseInt(suffix);

                        if (sequence >= nextSeq) {
                            nextSeq = sequence + 1;
                        }

                    } catch (NumberFormatException ignored) {
                        // Ignore invalid sequence numbers.
                    }
                }
            }
        }

        return prefix + String.format("%02d", nextSeq);
    }

    // ADD USER USING EXISTING CONNECTION
    public boolean addUser(
            Connection conn,
            int employeeId,
            String username,
            String rawPassword,
            String employeePin,
            String userRole) throws SQLException {

        if (conn == null
                || employeeId <= 0
                || username == null
                || username.isBlank()
                || employeePin == null
                || employeePin.isBlank()) {

            return false;
        }

        String role = (userRole == null || userRole.isBlank())
                ? SystemConstants.ROLE_EMPLOYEE
                : userRole.trim();

        // CORRECT DATABASE COLUMN: user_role
        String sql = "INSERT INTO system_users "
                   + "(user_id, employee_id, username, password_hash, "
                   + "employee_pin_hash, user_role, account_status, login_attempts) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?, 0)";

        String passwordHash = null;

        if (rawPassword != null && !rawPassword.isBlank()) {
            passwordHash = PasswordUtil.hash(rawPassword);
        }

        String pinHash = PasswordUtil.hash(employeePin);

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, username.trim());
            ps.setInt(2, employeeId);
            ps.setString(3, username.trim());

            if (passwordHash == null) {
                ps.setNull(4, Types.VARCHAR);
            } else {
                ps.setString(4, passwordHash);
            }

            ps.setString(5, pinHash);
            ps.setString(6, role);
            ps.setString(7, SystemConstants.ACCOUNT_ACTIVE);

            return ps.executeUpdate() == 1;
        }
    }

    // COMPATIBILITY OVERLOAD FOR INTEGER PIN
    public boolean addUser(
            Connection conn,
            int employeeId,
            String username,
            String rawPassword,
            int employeePin,
            String userRole) throws SQLException {

        return addUser(
                conn,
                employeeId,
                username,
                rawPassword,
                String.valueOf(employeePin),
                userRole
        );
    }

    // ADD USER USING ITS OWN CONNECTION
    public boolean addUser(
            int employeeId,
            String username,
            String rawPassword,
            String employeePin,
            String userRole) {

        try (Connection conn = DBConnection.getConnection()) {

            return addUser(
                    conn,
                    employeeId,
                    username,
                    rawPassword,
                    employeePin,
                    userRole
            );

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // COMPATIBILITY OVERLOAD FOR INTEGER PIN
    public boolean addUser(
            int employeeId,
            String username,
            String rawPassword,
            int employeePin,
            String userRole) {

        return addUser(
                employeeId,
                username,
                rawPassword,
                String.valueOf(employeePin),
                userRole
        );
    }

    // UPDATE PASSWORD
    public boolean updatePassword(String userId, String newPassword) {

        if (userId == null || userId.isBlank()
                || newPassword == null || newPassword.isBlank()) {
            return false;
        }

        String sql = "UPDATE system_users "
                   + "SET password_hash = ? "
                   + "WHERE user_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, PasswordUtil.hash(newPassword));
            ps.setString(2, userId.trim());

            return ps.executeUpdate() == 1;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // UPDATE FAILED LOGIN ATTEMPTS
    public void updateLoginAttempts(String userId, int attempts) {

        if (userId == null || userId.isBlank() || attempts < 0) {
            return;
        }

        String sql = "UPDATE system_users "
                   + "SET login_attempts = ? "
                   + "WHERE user_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, attempts);
            ps.setString(2, userId.trim());

            ps.executeUpdate();

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // UPDATE LAST LOGIN AND RESET FAILED ATTEMPTS
    public void updateLastLogin(String userId) {

        if (userId == null || userId.isBlank()) {
            return;
        }

        String sql = "UPDATE system_users "
                   + "SET last_login = NOW(), login_attempts = 0 "
                   + "WHERE user_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, userId.trim());
            ps.executeUpdate();

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
