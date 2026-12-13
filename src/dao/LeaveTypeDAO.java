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

    /** Existing convenience method retained for compatibility with older screens. */
    public List<LeaveType> getAllLeaveTypes() {
        try {
            return getAllLeaveTypesOrThrow();
        } catch (SQLException e) {
            e.printStackTrace();
            return new ArrayList<>();
        }
    }

    /** Preferred method for screens that need to distinguish an empty list from a DB error. */
    public List<LeaveType> getAllLeaveTypesOrThrow() throws SQLException {
        List<LeaveType> leaveTypes = new ArrayList<>();
        String sql = "SELECT * FROM leave_types ORDER BY leave_type_id";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                leaveTypes.add(mapLeaveType(rs));
            }
        }
        return leaveTypes;
    }

    public LeaveType findById(int leaveTypeId) {
        if (leaveTypeId <= 0) {
            return null;
        }
        String sql = "SELECT * FROM leave_types WHERE leave_type_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, leaveTypeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapLeaveType(rs) : null;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return null;
        }
    }

    public boolean addLeaveType(LeaveType leaveType) {
        if (!isValidLeaveType(leaveType)) {
            return false;
        }
        String sql = "INSERT INTO leave_types "
                + "(leave_code, leave_name, total_days, leave_period, eligible_sex, description) "
                + "VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, leaveType.getLeaveCode().trim());
            ps.setString(2, leaveType.getLeaveName().trim());
            ps.setDouble(3, leaveType.getTotalDays());
            ps.setString(4, leaveType.getLeavePeriod().trim());
            ps.setString(5, normalizeEligibleSex(leaveType.getEligibleSex()));
            ps.setString(6, leaveType.getDescription());
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean updateLeaveType(LeaveType leaveType) {
        if (!isValidLeaveType(leaveType) || leaveType.getLeaveTypeId() <= 0) {
            return false;
        }
        String sql = "UPDATE leave_types SET leave_code = ?, leave_name = ?, "
                + "total_days = ?, leave_period = ?, eligible_sex = ?, description = ? "
                + "WHERE leave_type_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, leaveType.getLeaveCode().trim());
            ps.setString(2, leaveType.getLeaveName().trim());
            ps.setDouble(3, leaveType.getTotalDays());
            ps.setString(4, leaveType.getLeavePeriod().trim());
            ps.setString(5, normalizeEligibleSex(leaveType.getEligibleSex()));
            ps.setString(6, leaveType.getDescription());
            ps.setInt(7, leaveType.getLeaveTypeId());
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean deleteLeaveType(int leaveTypeId) {
        if (leaveTypeId <= 0) {
            return false;
        }
        String sql = "DELETE FROM leave_types WHERE leave_type_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, leaveTypeId);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    private boolean isValidLeaveType(LeaveType leaveType) {
        return leaveType != null
                && leaveType.getLeaveCode() != null && !leaveType.getLeaveCode().isBlank()
                && leaveType.getLeaveName() != null && !leaveType.getLeaveName().isBlank()
                && leaveType.getTotalDays() >= 0
                && leaveType.getLeavePeriod() != null && !leaveType.getLeavePeriod().isBlank()
                && ("Any".equals(normalizeEligibleSex(leaveType.getEligibleSex()))
                    || "Male".equals(normalizeEligibleSex(leaveType.getEligibleSex()))
                    || "Female".equals(normalizeEligibleSex(leaveType.getEligibleSex())));
    }

    private String normalizeEligibleSex(String value) {
        return value == null || value.isBlank() ? "Any" : value.trim();
    }

    private LeaveType mapLeaveType(ResultSet rs) throws SQLException {
        LeaveType leaveType = new LeaveType();
        leaveType.setLeaveTypeId(rs.getInt("leave_type_id"));
        leaveType.setLeaveCode(rs.getString("leave_code"));
        leaveType.setLeaveName(rs.getString("leave_name"));
        leaveType.setTotalDays(rs.getDouble("total_days"));
        leaveType.setLeavePeriod(rs.getString("leave_period"));
        leaveType.setEligibleSex(rs.getString("eligible_sex"));
        try { leaveType.setDayCountRule(rs.getString("day_count_rule")); } catch (SQLException ignored) { }
        try { leaveType.setEligibilityNote(rs.getString("eligibility_note")); } catch (SQLException ignored) { }
        try { leaveType.setRequiresManagerVerification(rs.getBoolean("requires_manager_verification")); } catch (SQLException ignored) { }
        leaveType.setDescription(rs.getString("description"));
        return leaveType;
    }
}
