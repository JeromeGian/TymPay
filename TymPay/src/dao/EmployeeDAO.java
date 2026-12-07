package dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;

import db.DBConnection;
import model.Employee;
import model.SystemConstants;

public class EmployeeDAO {

    private final UserDAO userDAO = new UserDAO();

    public Employee findById(int employeeId) {
        String sql = "SELECT * FROM employees WHERE employee_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                Employee e = new Employee();
                e.setEmployeeId(rs.getInt("employee_id"));
                e.setFirstName(rs.getString("first_name"));
                e.setMiddleName(rs.getString("middle_name"));
                e.setLastName(rs.getString("last_name"));
                e.setEmploymentStatus(rs.getString("employment_status"));
                e.setEmployeeStatus(rs.getString("employee_status"));
                Date hiredDate = rs.getDate("date_hired");
                if (hiredDate != null) {
                    e.setDateHired(hiredDate.toLocalDate());
                }
                return e;
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
        return null;
    }

    public boolean addEmployee(String firstName, String middleName, String lastName,
                               LocalDate dateHired, String employmentStatus, String employeeStatus,
                               int employeePin) {
        LocalDate effectiveHireDate = (dateHired != null) ? dateHired : LocalDate.now();
        String insertEmployeeSql = "INSERT INTO employees "
                + "(first_name, middle_name, last_name, date_hired, employment_status, employee_status) "
                + "VALUES (?, ?, ?, ?, ?, ?)";

        Connection conn = null;
        try {
            conn = DBConnection.getConnection();
            conn.setAutoCommit(false);

            int newEmployeeId;
            try (PreparedStatement ps = conn.prepareStatement(insertEmployeeSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, firstName);
                ps.setString(2, middleName);
                ps.setString(3, lastName);
                ps.setDate(4, Date.valueOf(effectiveHireDate));
                ps.setString(5, employmentStatus);
                ps.setString(6, employeeStatus);

                int affectedRows = ps.executeUpdate();
                if (affectedRows == 0) {
                    conn.rollback();
                    return false;
                }

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        newEmployeeId = keys.getInt(1);
                    } else {
                        conn.rollback();
                        return false;
                    }
                }
            }

            String username = userDAO.generateNextUsername(conn, effectiveHireDate.getYear());
            boolean userCreated = userDAO.addUser(
                    conn,
                    newEmployeeId,
                    username,
                    null,
                    employeePin,
                    SystemConstants.ROLE_EMPLOYEE
            );

            if (!userCreated) {
                conn.rollback();
                return false;
            }

            conn.commit();
            return true;
        } catch (SQLException ex) {
            ex.printStackTrace();
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    rollbackEx.printStackTrace();
                }
            }
            return false;
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException closeEx) {
                    closeEx.printStackTrace();
                }
            }
        }
    }

    public void getAllEmployees() {}
    public void searchEmployee() {}
    public void updateEmployee() {}
    public void deactivateEmployee() {}
}