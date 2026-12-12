package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import db.DBConnection;
import service.PasswordUtil;

/**
 * Updates an employee's login PIN. The PIN is stored hashed in system_users.employee_pin_hash.
 * Kept as its own small DAO so UserDAO does not need to change.
 */
public class PinDAO {

    public boolean updatePin(int employeeId, String newPin) {

        if (newPin == null || newPin.isEmpty()) {
            return false;
        }

        String sql = "UPDATE system_users SET employee_pin_hash = ? WHERE employee_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, PasswordUtil.hash(newPin));
            ps.setInt(2, employeeId);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}
