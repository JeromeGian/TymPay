package dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Types;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import db.DBConnection;
import model.Employee;
import model.SystemConstants;
import service.PasswordUtil;

public class EmployeeDAO {

    private final UserDAO userDAO = new UserDAO();

    public Employee findById(int employeeId) {
        String sql = "SELECT * FROM employees WHERE employee_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
        return null;
    }

    public List<Employee> getAllEmployees() {
        List<Employee> list = new ArrayList<>();
        String sql = "SELECT * FROM employees "
                   + "WHERE employee_status = ? "
                   + "ORDER BY employee_id ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, SystemConstants.ACCOUNT_ACTIVE);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
        return list;
    }

    public List<Employee> searchEmployee(String keyword, String department) {
        List<Employee> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT * FROM employees WHERE employee_status = ? ");

        boolean hasKeyword = keyword != null && !keyword.trim().isEmpty();
        boolean hasDept = department != null
                && !department.trim().isEmpty()
                && !"All departments".equalsIgnoreCase(department.trim());

        if (hasKeyword) {
            sql.append("AND (employee_code LIKE ? ")
               .append("OR CONCAT(first_name, ' ', last_name) LIKE ? ")
               .append("OR CONCAT(last_name, ', ', first_name) LIKE ? ")
               .append("OR CAST(employee_id AS CHAR) LIKE ?) ");
        }
        if (hasDept) {
            sql.append("AND department = ? ");
        }
        sql.append("ORDER BY employee_id ASC");

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            int idx = 1;
            ps.setString(idx++, SystemConstants.ACCOUNT_ACTIVE);

            if (hasKeyword) {
                String pattern = "%" + keyword.trim() + "%";
                ps.setString(idx++, pattern);
                ps.setString(idx++, pattern);
                ps.setString(idx++, pattern);
                ps.setString(idx++, pattern);
            }
            if (hasDept) {
                ps.setString(idx++, department.trim());
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
        return list;
    }

    /** Creates an employee record and corresponding system_users login account. */
    public String addEmployee(Employee emp, int employeePin) {
        LocalDate effectiveHireDate = (emp.getDateHired() != null) ? emp.getDateHired() : LocalDate.now();
        String employmentType = (emp.getEmploymentStatus() != null && !emp.getEmploymentStatus().isBlank())
                ? emp.getEmploymentStatus()
                : SystemConstants.EMPLOYMENT_REGULAR;
        String accountStatus = (emp.getEmployeeStatus() != null && !emp.getEmployeeStatus().isBlank())
                ? emp.getEmployeeStatus()
                : SystemConstants.ACCOUNT_ACTIVE;

        String insertEmployeeSql = "INSERT INTO employees "
                + "(employee_code, first_name, middle_name, last_name, date_of_birth, contact_number, "
                + "home_address, date_hired, position, department, employment_status, employee_status, "
                + "basic_salary, shift_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        Connection conn = null;
        try {
            conn = DBConnection.getConnection();
            conn.setAutoCommit(false);

            String username = userDAO.generateNextUsername(conn, effectiveHireDate.getYear());
            String code = (emp.getEmployeeCode() != null && !emp.getEmployeeCode().isBlank())
                    ? emp.getEmployeeCode().trim()
                    : username;

            Integer shiftId = emp.getShiftId() != null ? emp.getShiftId() : getDefaultShiftId(conn);

            int newEmployeeId;
            try (PreparedStatement ps = conn.prepareStatement(insertEmployeeSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, code);
                ps.setString(2, emp.getFirstName());
                ps.setString(3, emp.getMiddleName());
                ps.setString(4, emp.getLastName());

                if (emp.getDateOfBirth() != null) {
                    ps.setDate(5, Date.valueOf(emp.getDateOfBirth()));
                } else {
                    ps.setNull(5, Types.DATE);
                }

                ps.setString(6, emp.getContactNumber());
                ps.setString(7, emp.getHomeAddress());
                ps.setDate(8, Date.valueOf(effectiveHireDate));
                ps.setString(9, emp.getPosition());
                ps.setString(10, emp.getDepartment());
                ps.setString(11, employmentType);
                ps.setString(12, accountStatus);
                ps.setBigDecimal(13, emp.getBasicSalary() != null ? emp.getBasicSalary() : BigDecimal.ZERO);

                if (shiftId != null) {
                    ps.setInt(14, shiftId);
                } else {
                    ps.setNull(14, Types.INTEGER);
                }

                int affectedRows = ps.executeUpdate();
                if (affectedRows == 0) {
                    conn.rollback();
                    return null;
                }

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        newEmployeeId = keys.getInt(1);
                    } else {
                        conn.rollback();
                        return null;
                    }
                }
            }

            emp.setEmployeeId(newEmployeeId);
            emp.setEmployeeCode(code);
            emp.setShiftId(shiftId);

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
                return null;
            }

            conn.commit();
            return username;
        } catch (SQLException ex) {
            ex.printStackTrace();
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    rollbackEx.printStackTrace();
                }
            }
            return null;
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

    /** Preserved original overload for backward compatibility. */
    public boolean addEmployee(String firstName, String middleName, String lastName,
                               LocalDate dateHired, String employmentStatus, String employeeStatus,
                               int employeePin) {
        Employee emp = new Employee();
        emp.setFirstName(firstName);
        emp.setMiddleName(middleName);
        emp.setLastName(lastName);
        emp.setDateHired(dateHired);
        emp.setEmploymentStatus(employmentStatus);
        emp.setEmployeeStatus(employeeStatus);
        return addEmployee(emp, employeePin) != null;
    }

    public boolean updateEmployee(Employee emp) {
        return updateEmployee(emp, null);
    }

    /**
     * Updates employee details and, when supplied, the employee login PIN.
     * The PIN is stored only as a one-way hash in system_users.
     */
    public boolean updateEmployee(Employee emp, String newPin) {
        String sql = "UPDATE employees SET "
                + "employee_code = ?, first_name = ?, middle_name = ?, last_name = ?, "
                + "date_of_birth = ?, contact_number = ?, home_address = ?, "
                + "date_hired = ?, position = ?, department = ?, "
                + "employment_status = ?, basic_salary = ? "
                + "WHERE employee_id = ?";
        String pinSql = "UPDATE system_users SET employee_pin_hash = ? WHERE employee_id = ?";

        Connection conn = null;
        try {
            conn = DBConnection.getConnection();
            conn.setAutoCommit(false);

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                String code = (emp.getEmployeeCode() != null && !emp.getEmployeeCode().isBlank())
                        ? emp.getEmployeeCode().trim()
                        : null;
                ps.setString(1, code);
                ps.setString(2, emp.getFirstName());
                ps.setString(3, emp.getMiddleName());
                ps.setString(4, emp.getLastName());

                if (emp.getDateOfBirth() != null) {
                    ps.setDate(5, Date.valueOf(emp.getDateOfBirth()));
                } else {
                    ps.setNull(5, Types.DATE);
                }

                ps.setString(6, emp.getContactNumber());
                ps.setString(7, emp.getHomeAddress());

                if (emp.getDateHired() != null) {
                    ps.setDate(8, Date.valueOf(emp.getDateHired()));
                } else {
                    ps.setNull(8, Types.DATE);
                }

                ps.setString(9, emp.getPosition());
                ps.setString(10, emp.getDepartment());
                ps.setString(11, emp.getEmploymentStatus() != null
                        ? emp.getEmploymentStatus()
                        : SystemConstants.EMPLOYMENT_REGULAR);
                ps.setBigDecimal(12, emp.getBasicSalary() != null
                        ? emp.getBasicSalary()
                        : BigDecimal.ZERO);
                ps.setInt(13, emp.getEmployeeId());

                if (ps.executeUpdate() <= 0) {
                    conn.rollback();
                    return false;
                }
            }

            if (newPin != null && !newPin.isBlank()) {
                if (!newPin.matches("\\d{4}")) {
                    conn.rollback();
                    return false;
                }
                try (PreparedStatement psPin = conn.prepareStatement(pinSql)) {
                    psPin.setString(1, PasswordUtil.hash(newPin));
                    psPin.setInt(2, emp.getEmployeeId());
                    if (psPin.executeUpdate() <= 0) {
                        conn.rollback();
                        return false;
                    }
                }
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

    /** Marks both the employee record and their system_users login as Inactive. */
    public boolean deactivateEmployee(int employeeId) {
        String empSql = "UPDATE employees SET employee_status = ? WHERE employee_id = ?";
        String userSql = "UPDATE system_users SET account_status = ? WHERE employee_id = ?";

        Connection conn = null;
        try {
            conn = DBConnection.getConnection();
            conn.setAutoCommit(false);

            int updatedEmp;
            try (PreparedStatement psEmp = conn.prepareStatement(empSql)) {
                psEmp.setString(1, SystemConstants.ACCOUNT_INACTIVE);
                psEmp.setInt(2, employeeId);
                updatedEmp = psEmp.executeUpdate();
            }

            try (PreparedStatement psUser = conn.prepareStatement(userSql)) {
                psUser.setString(1, SystemConstants.ACCOUNT_INACTIVE);
                psUser.setInt(2, employeeId);
                psUser.executeUpdate();
            }

            conn.commit();
            return updatedEmp > 0;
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

    public String getShiftScheduleText(Integer shiftId) {
        if (shiftId != null && shiftId > 0) {
            String sql = "SELECT start_time, end_time FROM shifts WHERE shift_id = ?";
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, shiftId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        Time start = rs.getTime("start_time");
                        Time end = rs.getTime("end_time");
                        if (start != null && end != null) {
                            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
                            return start.toLocalTime().format(fmt) + " - " + end.toLocalTime().format(fmt);
                        }
                    }
                }
            } catch (SQLException ignored) {
            }
        }
        return "9:00 AM - 5:00 PM";
    }

    private Integer getDefaultShiftId(Connection conn) {
        String sql = "SELECT shift_id FROM shifts ORDER BY shift_id ASC LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getInt("shift_id");
            }
        } catch (SQLException ignored) {
        }
        return null;
    }

    private Employee mapRow(ResultSet rs) throws SQLException {
        Employee e = new Employee();
        int id = rs.getInt("employee_id");
        e.setEmployeeId(id);

        String code = rs.getString("employee_code");
        e.setEmployeeCode(code != null && !code.isBlank() ? code : String.format("EMP-%03d", id));

        e.setFirstName(rs.getString("first_name"));
        e.setMiddleName(rs.getString("middle_name"));
        e.setLastName(rs.getString("last_name"));

        Date dob = rs.getDate("date_of_birth");
        if (dob != null) {
            e.setDateOfBirth(dob.toLocalDate());
        }

        e.setContactNumber(rs.getString("contact_number"));
        e.setHomeAddress(rs.getString("home_address"));

        Date hired = rs.getDate("date_hired");
        if (hired != null) {
            e.setDateHired(hired.toLocalDate());
        }

        e.setPosition(rs.getString("position"));
        e.setDepartment(rs.getString("department"));
        e.setEmploymentStatus(rs.getString("employment_status"));
        e.setEmployeeStatus(rs.getString("employee_status"));
        e.setBasicSalary(rs.getBigDecimal("basic_salary"));

        int shiftId = rs.getInt("shift_id");
        if (!rs.wasNull()) {
            e.setShiftId(shiftId);
        }
        return e;
    }
}