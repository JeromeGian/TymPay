
package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import db.DBConnection;
import model.LeaveBalance;

public class LeaveBalanceDAO {

    /**
     * Makes sure the four dashboard leave balances exist.
     * Only missing records are inserted.
     * Existing used and remaining credits are preserved.
     */
    public boolean ensureDefaultLeaveBalances(int employeeId, int year) {

        String checkTypesSql =
                "SELECT COUNT(*) FROM leave_types "
              + "WHERE LOWER(TRIM(leave_name)) IN "
              + "('vacation', 'sick', 'emergency', 'maternity')";

        String insertSql =
                "INSERT INTO leave_balances "
              + "(employee_id, leave_type_id, leave_year, "
              + "total_leave_credits, used_leave_credits) "
              + "SELECT ?, lt.leave_type_id, ?, 10.00, 0.00 "
              + "FROM leave_types lt "
              + "WHERE LOWER(TRIM(lt.leave_name)) IN "
              + "('vacation', 'sick', 'emergency', 'maternity') "
              + "AND NOT EXISTS ("
              + "SELECT 1 FROM leave_balances lb "
              + "WHERE lb.employee_id = ? "
              + "AND lb.leave_type_id = lt.leave_type_id "
              + "AND lb.leave_year = ?)";

        String verifySql =
                "SELECT COUNT(*) FROM leave_balances lb "
              + "INNER JOIN leave_types lt "
              + "ON lb.leave_type_id = lt.leave_type_id "
              + "WHERE lb.employee_id = ? AND lb.leave_year = ? "
              + "AND LOWER(TRIM(lt.leave_name)) IN "
              + "('vacation', 'sick', 'emergency', 'maternity')";

        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);

            try {
                // Confirm that all four required leave types exist.
                try (PreparedStatement ps = conn.prepareStatement(checkTypesSql);
                     ResultSet rs = ps.executeQuery()) {

                    if (!rs.next() || rs.getInt(1) != 4) {
                        throw new SQLException(
                                "Expected four dashboard leave types in leave_types.");
                    }
                }

                // Insert only missing balances.
                try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                    ps.setInt(1, employeeId);
                    ps.setInt(2, year);
                    ps.setInt(3, employeeId);
                    ps.setInt(4, year);
                    ps.executeUpdate();
                }

                // Verify that all four balances are now present.
                try (PreparedStatement ps = conn.prepareStatement(verifySql)) {
                    ps.setInt(1, employeeId);
                    ps.setInt(2, year);

                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next() || rs.getInt(1) != 4) {
                            throw new SQLException(
                                    "Unable to initialize all four leave balances.");
                        }
                    }
                }

                conn.commit();
                return true;

            } catch (SQLException ex) {
                conn.rollback();
                ex.printStackTrace();
                return false;

            } finally {
                conn.setAutoCommit(true);
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
            return false;
        }
    }

    /**
     * Retrieves leave balances.
     * Automatically repairs missing default balances before reading.
     */
    public List<LeaveBalance> findByEmployee(int employeeId, int year) {

        List<LeaveBalance> list = new ArrayList<>();

        if (employeeId <= 0) return list;

        // Repair missing records for existing employees such as IDs 3 and 4.
        if (!ensureDefaultLeaveBalances(employeeId, year)) {
            System.err.println(
                    "Unable to verify leave balances for employee ID: "
                    + employeeId);
        }

        String sql =
                "SELECT lb.leave_balance_id, lb.employee_id, "
              + "lb.leave_type_id, lt.leave_name, "
              + "lb.total_leave_credits, lb.used_leave_credits, "
              + "lb.remaining_leave_credits, lb.leave_year "
              + "FROM leave_balances lb "
              + "INNER JOIN leave_types lt "
              + "ON lb.leave_type_id = lt.leave_type_id "
              + "WHERE lb.employee_id = ? AND lb.leave_year = ? "
              + "AND LOWER(TRIM(lt.leave_name)) IN "
              + "('vacation', 'sick', 'emergency', 'maternity') "
              + "ORDER BY lt.leave_type_id ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);
            ps.setInt(2, year);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {

                    LeaveBalance balance = new LeaveBalance();

                    balance.setLeaveBalanceId(
                            rs.getInt("leave_balance_id"));

                    balance.setEmployeeId(
                            rs.getInt("employee_id"));

                    balance.setLeaveTypeId(
                            rs.getInt("leave_type_id"));

                    balance.setLeaveName(
                            rs.getString("leave_name"));

                    balance.setTotalLeaveCredits(
                            rs.getDouble("total_leave_credits"));

                    balance.setUsedLeaveCredits(
                            rs.getDouble("used_leave_credits"));

                    balance.setRemainingLeaveCredits(
                            rs.getDouble("remaining_leave_credits"));

                    balance.setLeaveYear(
                            rs.getInt("leave_year"));

                    list.add(balance);
                }
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
        }

        return list;
    }
}
