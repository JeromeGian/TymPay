
package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import db.DBConnection;
import model.LeaveType;

public class LeaveTypeDAO {

    // GET ALL LEAVE TYPES
    public List<LeaveType> getAllLeaveTypes() {

        List<LeaveType> leaveTypes = new ArrayList<>();

        String sql = "SELECT * FROM leave_types "
                   + "ORDER BY leave_type_id";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                leaveTypes.add(mapLeaveType(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return leaveTypes;
    }

    // FIND LEAVE TYPE BY ID
    public LeaveType findById(int leaveTypeId) {

        if (leaveTypeId <= 0) {
            return null;
        }

        String sql = "SELECT * FROM leave_types "
                   + "WHERE leave_type_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, leaveTypeId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return mapLeaveType(rs);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    // ADD LEAVE TYPE
    public boolean addLeaveType(LeaveType leaveType) {

        if (!isValidLeaveType(leaveType)) {
            return false;
        }

        String sql = "INSERT INTO leave_types "
                   + "(leave_code, leave_name, total_days, "
                   + "leave_period, description) "
                   + "VALUES (?, ?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, leaveType.getLeaveCode().trim());
            ps.setString(2, leaveType.getLeaveName().trim());
            ps.setDouble(3, leaveType.getTotalDays());
            ps.setString(4, leaveType.getLeavePeriod().trim());
            ps.setString(5, leaveType.getDescription());

            return ps.executeUpdate() == 1;

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }

    // UPDATE LEAVE TYPE
    public boolean updateLeaveType(LeaveType leaveType) {

        if (!isValidLeaveType(leaveType)
                || leaveType.getLeaveTypeId() <= 0) {
            return false;
        }

        String sql = "UPDATE leave_types SET "
                   + "leave_code = ?, "
                   + "leave_name = ?, "
                   + "total_days = ?, "
                   + "leave_period = ?, "
                   + "description = ? "
                   + "WHERE leave_type_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, leaveType.getLeaveCode().trim());
            ps.setString(2, leaveType.getLeaveName().trim());
            ps.setDouble(3, leaveType.getTotalDays());
            ps.setString(4, leaveType.getLeavePeriod().trim());
            ps.setString(5, leaveType.getDescription());
            ps.setInt(6, leaveType.getLeaveTypeId());

            return ps.executeUpdate() == 1;

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }

    // DELETE LEAVE TYPE
    public boolean deleteLeaveType(int leaveTypeId) {

        if (leaveTypeId <= 0) {
            return false;
        }

        String sql = "DELETE FROM leave_types "
                   + "WHERE leave_type_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, leaveTypeId);

            return ps.executeUpdate() == 1;

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }

    // VALIDATE LEAVE TYPE INPUT
    private boolean isValidLeaveType(LeaveType leaveType) {

        return leaveType != null
                && leaveType.getLeaveCode() != null
                && !leaveType.getLeaveCode().isBlank()
                && leaveType.getLeaveName() != null
                && !leaveType.getLeaveName().isBlank()
                && leaveType.getTotalDays() > 0
                && leaveType.getLeavePeriod() != null
                && !leaveType.getLeavePeriod().isBlank();
    }

    // MAP DATABASE RESULT TO MODEL
    private LeaveType mapLeaveType(ResultSet rs) throws SQLException {

        LeaveType leaveType = new LeaveType();

        leaveType.setLeaveTypeId(rs.getInt("leave_type_id"));
        leaveType.setLeaveCode(rs.getString("leave_code"));
        leaveType.setLeaveName(rs.getString("leave_name"));
        leaveType.setTotalDays(rs.getDouble("total_days"));
        leaveType.setLeavePeriod(rs.getString("leave_period"));
        leaveType.setDescription(rs.getString("description"));

        return leaveType;
    }
}
