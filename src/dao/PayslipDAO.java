package dao;

import db.DBConnection;
import model.Payroll;
import model.Payslip;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class PayslipDAO {

    public boolean generatePayslipRecord(int payrollId)
            throws SQLException {

        String checkSql =
                "SELECT payslip_id FROM payslips WHERE payroll_id = ?";

        String insertSql =
                "INSERT INTO payslips (payroll_id, payslip_number) " +
                "SELECT payroll_id, ? FROM payroll " +
                "WHERE payroll_id = ? AND payroll_status = ?";

        try (Connection conn = DBConnection.getConnection()) {

            try (PreparedStatement check =
                         conn.prepareStatement(checkSql)) {

                check.setInt(1, payrollId);

                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) {
                        return false;
                    }
                }
            }

            String number = "PAY-" + payrollId;

            try (PreparedStatement stmt =
                         conn.prepareStatement(insertSql)) {

                stmt.setString(1, number);
                stmt.setInt(2, payrollId);
                stmt.setString(3, Payroll.STATUS_RELEASED);

                return stmt.executeUpdate() > 0;
            }
        }
    }

    public List<Payslip> getPayslips() throws SQLException {

        List<Payslip> list = new ArrayList<>();

        String sql =
                "SELECT * FROM payslips ORDER BY generated_at DESC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {

                Payslip p = new Payslip();

                p.setPayslipId(rs.getInt("payslip_id"));
                p.setPayrollId(rs.getInt("payroll_id"));
                p.setPayslipNumber(rs.getString("payslip_number"));

                Timestamp generated =
                        rs.getTimestamp("generated_at");

                if (generated != null) {
                    p.setGeneratedAt(generated.toLocalDateTime());
                }

                p.setFilePath(rs.getString("file_path"));

                list.add(p);
            }
        }

        return list;
    }
}
