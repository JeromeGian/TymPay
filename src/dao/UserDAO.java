
package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import db.DBConnection;
import model.SystemConstants;
import model.User;
import service.PasswordUtil;

public class UserDAO {

    // FIND USER FOR LOGIN
    public User findByUsername(String username) {

        String sql = """
            SELECT
                user_id,
                employee_id,
                username,
                password_hash,
                employee_pin_hash,
                user_role,
                account_status,
                login_attempts,
                last_login
            FROM system_users
            WHERE username = ?
            LIMIT 1
            """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, username.trim());

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    User u = new User();

                    u.setUserId(rs.getInt("user_id"));

                    int empId = rs.getInt("employee_id");
                    u.setEmployeeId(rs.wasNull() ? null : empId);

                    u.setUsername(rs.getString("username"));
                    u.setPasswordHash(rs.getString("password_hash"));
                    u.setEmployeePinHash(
                        rs.getString("employee_pin_hash")
                    );
                    u.setUserRole(rs.getString("user_role"));
                    u.setAccountStatus(rs.getString("account_status"));
                    u.setLoginAttempts(rs.getInt("login_attempts"));
                    u.setLastLogin(rs.getTimestamp("last_login"));

                    return u;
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

        String yearTwoDigit =
                String.format("%02d", Math.abs(year) % 100);

        String prefix = "EMP-" + yearTwoDigit;

        String sql = """
            SELECT username
            FROM system_users
            WHERE username LIKE ?
            ORDER BY username DESC
            LIMIT 1
            """;

        int nextSeq = 1;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, prefix + "%");

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    String lastUsername = rs.getString("username");

                    String suffix =
                            lastUsername.substring(prefix.length());

                    try {
                        nextSeq = Integer.parseInt(suffix) + 1;
                    } catch (NumberFormatException ignored) {
                        nextSeq = 1;
                    }
                }
            }
        }

        return String.format("%s%02d", prefix, nextSeq);
    }

    // ADD EMPLOYEE USER
    public boolean addUser(
            Connection conn,
            int employeeId,
            String username,
            String rawPassword,
            String employeePin,
            String userRole) throws SQLException {

        String sql = """
            INSERT INTO system_users
            (
                employee_id,
                username,
                password_hash,
                employee_pin_hash,
                user_role,
                account_status,
                login_attempts
            )
            VALUES (?, ?, ?, ?, ?, ?, 0)
            """;

        String passwordHash =
                (rawPassword != null && !rawPassword.isEmpty())
                ? PasswordUtil.hash(rawPassword)
                : null;

        String pinHash =
                (employeePin != null && !employeePin.isEmpty())
                ? PasswordUtil.hash(employeePin)
                : null;

        String role =
                (userRole != null && !userRole.isEmpty())
                ? userRole
                : SystemConstants.ROLE_EMPLOYEE;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);
            ps.setString(2, username);
            ps.setString(3, passwordHash);
            ps.setString(4, pinHash);
            ps.setString(5, role);
            ps.setString(6, SystemConstants.ACCOUNT_ACTIVE);

            return ps.executeUpdate() > 0;
        }
    }

    // ADD USER WITH AUTOMATIC CONNECTION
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

    // OLD int-PIN VERSIONS (kept so existing callers still compile).
    // An int drops leading zeros (0123 becomes 123), so new code should pass the PIN as a String.
    public boolean addUser(
            Connection conn,
            int employeeId,
            String username,
            String rawPassword,
            int employeePin,
            String userRole) throws SQLException {

        return addUser(conn, employeeId, username, rawPassword,
                String.valueOf(employeePin), userRole);
    }

    public boolean addUser(
            int employeeId,
            String username,
            String rawPassword,
            int employeePin,
            String userRole) {

        return addUser(employeeId, username, rawPassword,
                String.valueOf(employeePin), userRole);
    }

    // UPDATE PASSWORD
    public boolean updatePassword(int userId, String newPassword) {

        if (newPassword == null || newPassword.isEmpty()) {
            return false;
        }

        String sql =
                "UPDATE system_users SET password_hash = ? WHERE user_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, PasswordUtil.hash(newPassword));
            ps.setInt(2, userId);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // UPDATE FAILED LOGIN ATTEMPTS
    public void updateLoginAttempts(int userId, int attempts) {

        String sql =
                "UPDATE system_users SET login_attempts = ? WHERE user_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, attempts);
            ps.setInt(2, userId);

            ps.executeUpdate();

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // UPDATE LAST LOGIN
    public void updateLastLogin(int userId) {

        String sql = """
            UPDATE system_users
            SET last_login = NOW(),
                login_attempts = 0
            WHERE user_id = ?
            """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ps.executeUpdate();

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}