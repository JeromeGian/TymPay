
package dao;

import db.DBConnection;
import model.PayrollDeduction;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class PayrollDeductionDAO {

    public boolean addDeduction(PayrollDeduction deduction) {
        String sql = "INSERT INTO payroll_deductions " +
                "(payroll_id, deduction_name, deduction_amount, description) " +
                "VALUES (?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, deduction.getPayrollId());
            ps.setString(2, deduction.getDeductionName());
            ps.setDouble(3, deduction.getDeductionAmount());
            ps.setString(4, deduction.getDescription());

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public PayrollDeduction findById(int deductionId) {
        String sql = "SELECT * FROM payroll_deductions WHERE deduction_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, deductionId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapDeduction(rs);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    public List<PayrollDeduction> getByPayrollId(int payrollId) {
        List<PayrollDeduction> deductions = new ArrayList<>();

        String sql = "SELECT * FROM payroll_deductions " +
                "WHERE payroll_id = ? ORDER BY deduction_id";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, payrollId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    deductions.add(mapDeduction(rs));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return deductions;
    }

    public boolean updateDeduction(PayrollDeduction deduction) {
        String sql = "UPDATE payroll_deductions SET payroll_id = ?, " +
                "deduction_name = ?, deduction_amount = ?, description = ? " +
                "WHERE deduction_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, deduction.getPayrollId());
            ps.setString(2, deduction.getDeductionName());
            ps.setDouble(3, deduction.getDeductionAmount());
            ps.setString(4, deduction.getDescription());
            ps.setInt(5, deduction.getDeductionId());

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean deleteDeduction(int deductionId) {
        String sql = "DELETE FROM payroll_deductions WHERE deduction_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, deductionId);
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public double getTotalDeductionsByPayrollId(int payrollId) {
        String sql = "SELECT COALESCE(SUM(deduction_amount), 0) " +
                "FROM payroll_deductions WHERE payroll_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, payrollId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getDouble(1);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return 0.0;
    }

    private PayrollDeduction mapDeduction(ResultSet rs) throws SQLException {
        PayrollDeduction deduction = new PayrollDeduction();

        deduction.setDeductionId(rs.getInt("deduction_id"));
        deduction.setPayrollId(rs.getInt("payroll_id"));
        deduction.setDeductionName(rs.getString("deduction_name"));
        deduction.setDeductionAmount(rs.getDouble("deduction_amount"));
        deduction.setDescription(rs.getString("description"));

        return deduction;
    }
}
