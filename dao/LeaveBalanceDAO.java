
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

    // FIND LEAVE BALANCES BY EMPLOYEE AND YEAR
    public List<LeaveBalance> findByEmployee(int employeeId, int year) {

        List<LeaveBalance> list = new ArrayList<>();

        String sql = "SELECT lb.*, lt.leave_name "
                   + "FROM leave_balances lb "
                   + "JOIN leave_types lt "
                   + "ON lb.leave_type_id = lt.leave_type_id "
                   + "WHERE lb.employee_id = ? "
                   + "AND lb.leave_year = ? "
                   + "ORDER BY lt.leave_name";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);
            ps.setInt(2, year);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    LeaveBalance lb = new LeaveBalance();

                    lb.setLeaveBalanceId(
                        rs.getInt("leave_balance_id")
                    );

                    lb.setEmployeeId(
                        rs.getInt("employee_id")
                    );

                    lb.setLeaveTypeId(
                        rs.getInt("leave_type_id")
                    );

                    lb.setLeaveName(
                        rs.getString("leave_name")
                    );

                    lb.setTotalLeaveCredits(
                        rs.getDouble("total_leave_credits")
                    );

                    lb.setUsedLeaveCredits(
                        rs.getDouble("used_leave_credits")
                    );

                    lb.setRemainingLeaveCredits(
                        rs.getDouble("remaining_leave_credits")
                    );

                    lb.setLeaveYear(
                        rs.getInt("leave_year")
                    );

                    list.add(lb);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return list;
    }
}
