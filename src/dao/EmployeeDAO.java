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

public class EmployeeDAO {

    private final UserDAO userDAO = new UserDAO();
    private final LeaveBalanceDAO leaveBalanceDAO = new LeaveBalanceDAO();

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
        String sql = "SELECT * FROM employees ORDER BY employee_id ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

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

    /**
     * Payroll candidates for a selected cutoff. Includes currently inactive staff
     * only when they have attendance in the cutoff or unincluded earlier attendance
     * to carry forward, so a recent deactivation does not erase earned wages.
     */
    public List<Employee> getEmployeesForPayroll(LocalDate periodStart, LocalDate periodEnd) {
        if (periodStart == null || periodEnd == null || periodEnd.isBefore(periodStart)) {
            throw new IllegalArgumentException("A valid payroll date range is required.");
        }
        List<Employee> list = new ArrayList<>();
        String sql = "SELECT e.* FROM employees e WHERE e.date_hired <= ? "
                + "AND (e.employment_status <> 'Contractual' OR "
                + "(e.contract_start_date IS NOT NULL AND e.contract_end_date IS NOT NULL "
                + "AND e.contract_start_date <= ? AND e.contract_end_date >= ?)) "
                + "AND (e.employee_status='Active' OR EXISTS (SELECT 1 FROM attendance a "
                + "WHERE a.employee_id=e.employee_id AND a.attendance_date <= ? "
                + "AND (a.attendance_date BETWEEN ? AND ? OR a.payroll_included=FALSE))) "
                + "ORDER BY e.employee_id";
        try (Connection conn = DBConnection.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(periodEnd));
            ps.setDate(2, Date.valueOf(periodEnd));
            ps.setDate(3, Date.valueOf(periodStart));
            ps.setDate(4, Date.valueOf(periodEnd));
            ps.setDate(5, Date.valueOf(periodStart));
            ps.setDate(6, Date.valueOf(periodEnd));
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) list.add(mapRow(rs)); }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load employees eligible for the selected payroll period.", ex);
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

    /**
     * Creates an employee, their Employee login, and their Annual leave balances
     * as one database transaction. If any part fails, all three operations roll back.
     */
    public String addEmployee(Employee emp, int employeePin) {
        String validationError = validateNewEmployee(emp, employeePin);
        if (validationError != null) {
            System.err.println("Employee creation validation failed: " + validationError);
            return null;
        }

        // Normalize user-entered strings before saving them.
        emp.setFirstName(emp.getFirstName().trim());
        emp.setLastName(emp.getLastName().trim());
        emp.setMiddleName(null); // Middle name is no longer collected or used by the employee UI.
        emp.setEmployeeCode(trimToNull(emp.getEmployeeCode()));
        emp.setContactNumber(trimToNull(emp.getContactNumber()));
        emp.setHomeAddress(trimToNull(emp.getHomeAddress()));
        emp.setPosition(trimToNull(emp.getPosition()));
        emp.setDepartment(trimToNull(emp.getDepartment()));

        LocalDate effectiveHireDate = emp.getDateHired() != null
                ? emp.getDateHired() : LocalDate.now();
        String employmentType = emp.getEmploymentStatus() != null
                ? emp.getEmploymentStatus() : SystemConstants.EMPLOYMENT_REGULAR;
        String accountStatus = emp.getEmployeeStatus() != null
                ? emp.getEmployeeStatus() : SystemConstants.ACCOUNT_ACTIVE;

        boolean contractual = SystemConstants.EMPLOYMENT_CONTRACTUAL.equals(employmentType);
        if (!contractual) {
            emp.setContractStartDate(null);
            emp.setContractEndDate(null);
        }

        String insertEmployeeSql = "INSERT INTO employees "
                + "(employee_code, first_name, middle_name, last_name, sex, date_of_birth, contact_number, "
                + "home_address, date_hired, position, department, employment_status, "
                + "contract_start_date, contract_end_date, employee_status, basic_salary, shift_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        Connection conn = null;
        try {
            conn = DBConnection.getConnection();
            conn.setAutoCommit(false);

            String username = userDAO.generateNextUsername(conn, effectiveHireDate.getYear());
            String code = username;

            Integer shiftId = emp.getShiftId() != null ? emp.getShiftId() : getDefaultShiftId(conn);

            int newEmployeeId;
            try (PreparedStatement ps = conn.prepareStatement(insertEmployeeSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, code);
                ps.setString(2, emp.getFirstName());
                ps.setString(3, emp.getMiddleName());
                ps.setString(4, emp.getLastName());
                ps.setString(5, emp.getSex());

                if (emp.getDateOfBirth() != null) {
                    ps.setDate(6, Date.valueOf(emp.getDateOfBirth()));
                } else {
                    ps.setNull(6, Types.DATE);
                }

                ps.setString(7, emp.getContactNumber());
                ps.setString(8, emp.getHomeAddress());
                ps.setDate(9, Date.valueOf(effectiveHireDate));
                ps.setString(10, emp.getPosition());
                ps.setString(11, emp.getDepartment());
                ps.setString(12, employmentType);
                setNullableDate(ps, 13, emp.getContractStartDate());
                setNullableDate(ps, 14, emp.getContractEndDate());
                ps.setString(15, accountStatus);
                ps.setBigDecimal(16, emp.getBasicSalary() != null ? emp.getBasicSalary() : BigDecimal.ZERO);

                if (shiftId != null) {
                    ps.setInt(17, shiftId);
                } else {
                    ps.setNull(17, Types.INTEGER);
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

            // Employee, login account, and Annual leave balances must succeed together.
            int leaveBalanceYear = Math.max(LocalDate.now().getYear(), effectiveHireDate.getYear());
            leaveBalanceDAO.initializeAnnualBalances(
                    conn, newEmployeeId, leaveBalanceYear);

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

    /** Performs DAO-level validation so invalid records cannot bypass Swing form checks. */
    private String validateNewEmployee(Employee emp, int employeePin) {
        if (emp == null) return "Employee information is missing.";
        if (isBlank(emp.getFirstName())) return "First name is required.";
        if (isBlank(emp.getLastName())) return "Last name is required.";
        if (!"Male".equals(emp.getSex()) && !"Female".equals(emp.getSex())) {
            return "Please select the employee's sex (Male or Female).";
        }
        if (emp.getFirstName().trim().length() > 50 || emp.getLastName().trim().length() > 50) {
            return "First and last names must not exceed 50 characters.";
        }
        if (emp.getEmployeeCode() != null && emp.getEmployeeCode().trim().length() > 30) {
            return "Employee code must not exceed 30 characters.";
        }
        if (emp.getContactNumber() == null || !emp.getContactNumber().trim().matches("^09[0-9]{9}$")) {
            return "Contact number must contain exactly 11 digits and start with 09.";
        }
        if (emp.getHomeAddress() != null && emp.getHomeAddress().trim().length() > 255) {
            return "Home address must not exceed 255 characters.";
        }
        if (emp.getPosition() != null && emp.getPosition().trim().length() > 100) {
            return "Position must not exceed 100 characters.";
        }
        if (emp.getDepartment() != null && emp.getDepartment().trim().length() > 100) {
            return "Department must not exceed 100 characters.";
        }
        if (emp.getDateOfBirth() != null && emp.getDateOfBirth().isAfter(LocalDate.now())) {
            return "Date of birth cannot be in the future.";
        }

        LocalDate hireDate = emp.getDateHired() != null ? emp.getDateHired() : LocalDate.now();
        if (emp.getDateOfBirth() != null && hireDate.isBefore(emp.getDateOfBirth())) {
            return "Date hired cannot be earlier than the date of birth.";
        }

        BigDecimal salary = emp.getBasicSalary() != null ? emp.getBasicSalary() : BigDecimal.ZERO;
        if (salary.signum() < 0) return "Basic salary cannot be negative.";
        model.JobPosition allowedPosition = model.JobPosition.find(emp.getPosition());
        if (allowedPosition == null || !allowedPosition.contains(salary)) {
            return "Position is invalid or salary is outside the configured position range.";
        }
        BigDecimal normalizedSalary = salary.stripTrailingZeros();
        if (normalizedSalary.scale() > 2
                || normalizedSalary.precision() - normalizedSalary.scale() > 10) {
            return "Basic salary must fit the database DECIMAL(12,2) format.";
        }

        String employmentType = emp.getEmploymentStatus() != null
                ? emp.getEmploymentStatus() : SystemConstants.EMPLOYMENT_REGULAR;
        if (!SystemConstants.EMPLOYMENT_REGULAR.equals(employmentType)
                && !SystemConstants.EMPLOYMENT_CONTRACTUAL.equals(employmentType)) {
            return "Employment type must be Regular or Contractual.";
        }

        String accountStatus = emp.getEmployeeStatus() != null
                ? emp.getEmployeeStatus() : SystemConstants.ACCOUNT_ACTIVE;
        if (!SystemConstants.ACCOUNT_ACTIVE.equals(accountStatus)
                && !SystemConstants.ACCOUNT_INACTIVE.equals(accountStatus)) {
            return "Employee status must be Active or Inactive.";
        }

        if (SystemConstants.EMPLOYMENT_CONTRACTUAL.equals(employmentType)) {
            if (!hasValidContractPeriod(emp)) {
                return "Contractual employees require valid contract start and end dates.";
            }
            if (hireDate.isBefore(emp.getContractStartDate())
                    || hireDate.isAfter(emp.getContractEndDate())) {
                return "Date hired must fall within the contractual employment period.";
            }
        } else if (emp.getContractStartDate() != null || emp.getContractEndDate() != null) {
            // Regular employees should not carry contract dates into the database.
            emp.setContractStartDate(null);
            emp.setContractEndDate(null);
        }

        if (employeePin < 1000 || employeePin > 9999) {
            return "Employee PIN must contain exactly four digits.";
        }
        return null;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private String trimToNull(String value) {
        if (value == null || value.trim().isEmpty()) return null;
        return value.trim();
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
        if (emp == null) {
            return false;
        }
        emp.setMiddleName(null); // Prevent legacy middle-name data from reappearing in updated records.
        if (!"Male".equals(emp.getSex()) && !"Female".equals(emp.getSex())) {
            System.err.println("Employee sex must be Male or Female.");
            return false;
        }
        if (emp.getContactNumber() == null || !emp.getContactNumber().trim().matches("^09[0-9]{9}$")) {
            System.err.println("Contact number must contain exactly 11 digits and start with 09.");
            return false;
        }
        if (emp.getDateOfBirth() == null || emp.getDateHired() == null
                || emp.getDateHired().isBefore(emp.getDateOfBirth())
                || emp.getDateOfBirth().isAfter(LocalDate.now())) {
            System.err.println("Date hired must not be earlier than date of birth, and date of birth cannot be in the future.");
            return false;
        }
        model.JobPosition allowedPosition = model.JobPosition.find(emp.getPosition());
        if (allowedPosition == null || !allowedPosition.contains(emp.getBasicSalary())) {
            System.err.println("Position is invalid or salary is outside the configured position range.");
            return false;
        }

        boolean contractual = SystemConstants.EMPLOYMENT_CONTRACTUAL
                .equals(emp.getEmploymentStatus());
        if (contractual && !hasValidContractPeriod(emp)) {
            System.err.println("Contractual employees require valid contract start and end dates.");
            return false;
        }
        if (!contractual) {
            emp.setContractStartDate(null);
            emp.setContractEndDate(null);
        }

        String sql = "UPDATE employees SET "
                + "employee_code = ?, first_name = ?, middle_name = ?, last_name = ?, sex = ?, "
                + "date_of_birth = ?, contact_number = ?, home_address = ?, "
                + "date_hired = ?, position = ?, department = ?, "
                + "employment_status = ?, contract_start_date = ?, contract_end_date = ?, "
                + "basic_salary = ? "
                + "WHERE employee_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            String code = (emp.getEmployeeCode() != null && !emp.getEmployeeCode().isBlank())
                    ? emp.getEmployeeCode().trim()
                    : null;
            ps.setString(1, code);
            ps.setString(2, emp.getFirstName());
            ps.setString(3, emp.getMiddleName());
            ps.setString(4, emp.getLastName());
            ps.setString(5, emp.getSex());

            if (emp.getDateOfBirth() != null) {
                ps.setDate(6, Date.valueOf(emp.getDateOfBirth()));
            } else {
                ps.setNull(6, Types.DATE);
            }

            ps.setString(7, emp.getContactNumber());
            ps.setString(8, emp.getHomeAddress());

            if (emp.getDateHired() != null) {
                ps.setDate(9, Date.valueOf(emp.getDateHired()));
            } else {
                ps.setNull(9, Types.DATE);
            }

            ps.setString(10, emp.getPosition());
            ps.setString(11, emp.getDepartment());
            ps.setString(12, emp.getEmploymentStatus() != null
                    ? emp.getEmploymentStatus()
                    : SystemConstants.EMPLOYMENT_REGULAR);
            setNullableDate(ps, 13, emp.getContractStartDate());
            setNullableDate(ps, 14, emp.getContractEndDate());
            ps.setBigDecimal(15, emp.getBasicSalary() != null
                    ? emp.getBasicSalary()
                    : BigDecimal.ZERO);
            ps.setInt(16, emp.getEmployeeId());

            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            ex.printStackTrace();
            return false;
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
        return "9:00 AM - 6:00 PM";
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

    private boolean hasValidContractPeriod(Employee emp) {
        return emp.getContractStartDate() != null
                && emp.getContractEndDate() != null
                && !emp.getContractEndDate().isBefore(emp.getContractStartDate());
    }

    private void setNullableDate(PreparedStatement ps, int parameterIndex, LocalDate value)
            throws SQLException {
        if (value == null) {
            ps.setNull(parameterIndex, Types.DATE);
        } else {
            ps.setDate(parameterIndex, Date.valueOf(value));
        }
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
        e.setSex(rs.getString("sex"));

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

        Date contractStart = rs.getDate("contract_start_date");
        if (contractStart != null) {
            e.setContractStartDate(contractStart.toLocalDate());
        }

        Date contractEnd = rs.getDate("contract_end_date");
        if (contractEnd != null) {
            e.setContractEndDate(contractEnd.toLocalDate());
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