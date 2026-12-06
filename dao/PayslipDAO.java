
package dao;

import db.DBConnection;
import model.Payslip;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class PayslipDAO {

    public boolean createPayslip(Payslip payslip) {
        String sql = "INSERT INTO payslips " +
                "(payroll_id, payslip_number, file_path) VALUES (?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql,
                     Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, payslip.getPayrollId());
            ps.setString(2, payslip.getPayslipNumber());
            ps.setString(3, payslip.getFilePath());

            if (ps.executeUpdate() > 0) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        payslip.setPayslipId(keys.getInt(1));
                    }
                }
                return true;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }

    public Payslip findById(int payslipId) {
        String sql = "SELECT * FROM payslips WHERE payslip_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, payslipId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapPayslip(rs);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    public Payslip findByPayrollId(int payrollId) {
        String sql = "SELECT * FROM payslips WHERE payroll_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, payrollId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapPayslip(rs);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    public Payslip findByPayslipNumber(String payslipNumber) {
        String sql = "SELECT * FROM payslips WHERE payslip_number = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, payslipNumber);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapPayslip(rs);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    public List<Payslip> getAllPayslips() {
        List<Payslip> payslips = new ArrayList<>();
        String sql = "SELECT * FROM payslips ORDER BY generated_at DESC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                payslips.add(mapPayslip(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return payslips;
    }

    public boolean updateFilePath(int payslipId, String filePath) {
        String sql = "UPDATE payslips SET file_path = ? WHERE payslip_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, filePath);
            ps.setInt(2, payslipId);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean deletePayslip(int payslipId) {
        String sql = "DELETE FROM payslips WHERE payslip_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, payslipId);
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    private Payslip mapPayslip(ResultSet rs) throws SQLException {
        Payslip payslip = new Payslip();

        payslip.setPayslipId(rs.getInt("payslip_id"));
        payslip.setPayrollId(rs.getInt("payroll_id"));
        payslip.setPayslipNumber(rs.getString("payslip_number"));

        Timestamp timestamp = rs.getTimestamp("generated_at");
        if (timestamp != null) {
            payslip.setGeneratedAt(timestamp.toLocalDateTime());
        }

        payslip.setFilePath(rs.getString("file_path"));

        return payslip;
    }
}
 