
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

    // Generates a yearly EMP-YYNN code from a row-locked counter. Call inside a transaction.
    public String generateNextUsername(Connection conn, int year) throws SQLException {
        int yearTwoDigits = Math.abs(year) % 100;
        String prefix = String.format("EMP-%02d", yearTwoDigits);
        String seedSql = "INSERT IGNORE INTO employee_code_sequences (hire_year, next_sequence) "
                + "SELECT ?, COALESCE(MAX(CAST(SUBSTRING(username, 7) AS UNSIGNED)), 0) + 1 "
                + "FROM system_users WHERE username LIKE ?";
        try (PreparedStatement ps = conn.prepareStatement(seedSql)) {
            ps.setInt(1, year);
            ps.setString(2, prefix + "%");
            ps.executeUpdate();
        }
        int storedNext;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT next_sequence FROM employee_code_sequences WHERE hire_year = ? FOR UPDATE")) {
            ps.setInt(1, year);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Unable to reserve employee code sequence.");
                storedNext = rs.getInt(1);
            }
        }
        // Reconcile the counter with imported/migrated employee codes and usernames.
        String maxSql = "SELECT GREATEST("
                + "COALESCE((SELECT MAX(CAST(SUBSTRING(username,7) AS UNSIGNED)) FROM system_users WHERE username LIKE ?),0),"
                + "COALESCE((SELECT MAX(CAST(SUBSTRING(employee_code,7) AS UNSIGNED)) FROM employees WHERE employee_code LIKE ?),0)"
                + ") + 1";
        int next;
        try (PreparedStatement ps = conn.prepareStatement(maxSql)) {
            ps.setString(1, prefix + "%");
            ps.setString(2, prefix + "%");
            try (ResultSet rs = ps.executeQuery()) { rs.next(); next = Math.max(storedNext, rs.getInt(1)); }
        }
        if (next < 1 || next > 99) {
            throw new SQLException("The EMP-YYNN sequence is full for hire year " + year
                    + ". Expand the employee-code format before adding another employee for this year.");
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE employee_code_sequences SET next_sequence = ? WHERE hire_year = ?")) {
            ps.setInt(1, next + 1);
            ps.setInt(2, year);
            if (ps.executeUpdate() != 1) throw new SQLException("Unable to advance employee code sequence.");
        }
        return prefix + String.format("%02d", next);
    }

    // ADD EMPLOYEE USER
    public boolean addUser(
            Connection conn,
            int employeeId,
            String username,
            String rawPassword,
            int employeePin,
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
                PasswordUtil.hash(String.valueOf(employeePin));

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
            int employeePin,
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

    public void updateCredentialHash(int userId, String role, String newHash) {
        String column = SystemConstants.ROLE_EMPLOYEE.equals(role) ? "employee_pin_hash" : "password_hash";
        String sql = "UPDATE system_users SET " + column + " = ? WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newHash);
            ps.setInt(2, userId);
            ps.executeUpdate();
        } catch (SQLException e) { e.printStackTrace(); }
    }

}