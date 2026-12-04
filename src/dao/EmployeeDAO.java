package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import db.DBConnection;
import model.Employee;

public class EmployeeDAO {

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
                return e;
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
        return null;
    }
    
    public void getAllEmployees() {}
    public void searchEmployee() {}
    public void addEmployee(String firstName, String middleName, String lastName, String employmentStatus, String employeeStatus, int employeePin) {
    	
    }
    public void updateEmployee() {}
    public void deactivateEmployee() {}
    // TODO: getAllEmployees, searchEmployee, addEmployee, updateEmployee, deactivateEmployee
}
