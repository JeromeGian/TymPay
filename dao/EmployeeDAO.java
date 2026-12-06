
package dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import db.DBConnection;
import model.Employee;
import model.SystemConstants;

public class EmployeeDAO {

    private final UserDAO userDAO = new UserDAO();

    // FIND EMPLOYEE BY ID
    public Employee findById(int employeeId) {

        String sql = "SELECT * FROM employees WHERE employee_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapEmployee(rs);
                }
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
        }

        return null;
    }

    // GET ALL ACTIVE EMPLOYEES
    public List<Employee> getAllActiveEmployees() {

        List<Employee> employees = new ArrayList<>();

        String sql = "SELECT * FROM employees "
                   + "WHERE employee_status = 'Active' "
                   + "ORDER BY last_name, first_name";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                employees.add(mapEmployee(rs));
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
        }

        return employees;
    }

    // GET ALL EMPLOYEES
    public List<Employee> getAllEmployees() {

        List<Employee> employees = new ArrayList<>();

        String sql = "SELECT * FROM employees "
                   + "ORDER BY last_name, first_name";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                employees.add(mapEmployee(rs));
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
        }

        return employees;
    }

    // MAP DATABASE RECORD TO EMPLOYEE MODEL
    private Employee mapEmployee(ResultSet rs) throws SQLException {

        Employee e = new Employee();

        e.setEmployeeId(rs.getInt("employee_id"));
        e.setEmployeeCode(rs.getString("employee_code"));

        e.setFirstName(rs.getString("first_name"));
        e.setMiddleName(rs.getString("middle_name"));
        e.setLastName(rs.getString("last_name"));

        Date birthDate = rs.getDate("date_of_birth");
        if (birthDate != null) {
            e.setDateOfBirth(birthDate.toLocalDate());
        }

        e.setContactNumber(rs.getString("contact_number"));
        e.setHomeAddress(rs.getString("home_address"));

        Date hiredDate = rs.getDate("date_hired");
        if (hiredDate != null) {
            e.setDateHired(hiredDate.toLocalDate());
        }

        e.setPosition(rs.getString("position"));
        e.setDepartment(rs.getString("department"));

        e.setEmploymentStatus(rs.getString("employment_status"));
        e.setEmployeeStatus(rs.getString("employee_status"));

        BigDecimal salary = rs.getBigDecimal("basic_salary");
        e.setBasicSalary(salary != null ? salary : BigDecimal.ZERO);

        int shiftId = rs.getInt("shift_id");
        e.setShiftId(rs.wasNull() ? null : shiftId);

        return e;
    }

    // ADD EMPLOYEE
    public boolean addEmployee(
            String firstName,
            String middleName,
            String lastName,
            LocalDate dateHired,
            String employmentStatus,
            String employeeStatus,
            int employeePin) {

        LocalDate effectiveHireDate =
                dateHired != null ? dateHired : LocalDate.now();

        Connection conn = null;

        try {
            conn = DBConnection.getConnection();
            conn.setAutoCommit(false);

            // Generate employee username/code first
            String username = userDAO.generateNextUsername(
                    conn, effectiveHireDate.getYear());

            String insertEmployeeSql =
                    "INSERT INTO employees "
                  + "(employee_code, first_name, middle_name, last_name, "
                  + "date_hired, employment_status, employee_status) "
                  + "VALUES (?, ?, ?, ?, ?, ?, ?)";

            int newEmployeeId;

            try (PreparedStatement ps = conn.prepareStatement(
                    insertEmployeeSql, Statement.RETURN_GENERATED_KEYS)) {

                ps.setString(1, username);
                ps.setString(2, firstName);
                ps.setString(3, middleName);
                ps.setString(4, lastName);
                ps.setDate(5, Date.valueOf(effectiveHireDate));
                ps.setString(6, employmentStatus);
                ps.setString(7, employeeStatus);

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

            // Create employee login account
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

    // PLACEHOLDERS FOR FUTURE EMPLOYEE FUNCTIONS
    public void searchEmployee() {
    }

    public void updateEmployee() {
    }

    public void deactivateEmployee() {
    }
}
