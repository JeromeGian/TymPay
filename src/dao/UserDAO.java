package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import db.DBConnection;
import model.User;

public class UserDAO {

    public User findByUsername(String username) {
        String sql = "SELECT * FROM system_users WHERE username = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, username);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                User u = new User();
                u.setUserId(rs.getInt("user_id"));
                int empId = rs.getInt("employee_id");
                u.setEmployeeId(rs.wasNull() ? null : empId);
                u.setUsername(rs.getString("username"));
                u.setPasswordHash(rs.getString("password_hash"));
                u.setEmployeePinHash(rs.getString("employee_pin_hash"));
                u.setUserRole(rs.getString("user_role"));
                u.setAccountStatus(rs.getString("account_status"));
                u.setLoginAttempts(rs.getInt("login_attempts"));
                u.setLastLogin(rs.getTimestamp("last_login"));
                return u;
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public void updateLoginAttempts(int userId, int attempts) {
        String sql = "UPDATE system_users SET login_attempts = ? WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, attempts);
            ps.setInt(2, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public void updateLastLogin(int userId) {
        String sql = "UPDATE system_users SET last_login = NOW(), login_attempts = 0 WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // TODO: addUser, updatePassword, deactivateUser
}
