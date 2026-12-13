package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import db.DBConnection;
import model.JobPosition;

public class JobPositionDAO {
    public List<JobPosition> getActivePositions() {
        List<JobPosition> result = new ArrayList<>();
        String sql = "SELECT position_name, minimum_salary, maximum_salary FROM job_positions WHERE is_active = 1 ORDER BY position_id";
        try (Connection c = DBConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(new JobPosition(rs.getString(1), rs.getBigDecimal(2).toPlainString(), rs.getBigDecimal(3).toPlainString()));
            }
        } catch (SQLException ex) { ex.printStackTrace(); }
        return result.isEmpty() ? JobPosition.standardPositions() : result;
    }

    public boolean isSalaryWithinRange(Connection conn, String position, BigDecimal salary) throws SQLException {
        String sql = "SELECT 1 FROM job_positions WHERE position_name = ? AND is_active = 1 AND ? BETWEEN minimum_salary AND maximum_salary";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, position);
            ps.setBigDecimal(2, salary);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }
}
