package dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import db.DBConnection;
import model.LeaveBalance;

public class LeaveBalanceDAO {

    /**
     * Creates configured Annual leave balance rows for a newly created employee.
     * Per Event entitlements are not credited to the leave_balances table because
     * they depend on a qualifying event and Manager verification.
     *
     * @return number of Annual balance rows inserted
     */
    public int initializeAnnualBalances(Connection conn, int employeeId, int year)
            throws SQLException {
        validateConnectionAndIds(conn, employeeId, year);

        int configuredAnnualTypes = countConfiguredAnnualTypes(conn);
        if (configuredAnnualTypes == 0) {
            throw new SQLException("No Annual leave types are configured. Employee creation was cancelled.");
        }

        String insertSql = "INSERT INTO leave_balances "
                + "(employee_id, leave_type_id, leave_year, total_leave_credits, used_leave_credits) "
                + "SELECT ?, leave_type_id, ?, total_days, 0 "
                + "FROM leave_types WHERE leave_period = 'Annual'";

        int inserted;
        try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
            ps.setInt(1, employeeId);
            ps.setInt(2, year);
            inserted = ps.executeUpdate();
        }

        if (inserted != configuredAnnualTypes) {
            throw new SQLException("Not all Annual leave balances were initialized. Expected "
                    + configuredAnnualTypes + " but created " + inserted + ".");
        }
        return inserted;
    }

    /**
     * Ensures Annual balance rows exist for the requested current or future year.
     * Existing balance values are never overwritten. Historical years are not
     * backfilled automatically; they must already have their original balance rows.
     *
     * @return number of Annual balance rows currently available for this employee/year
     */
    public int ensureAnnualBalances(Connection conn, int employeeId, int year)
            throws SQLException {
        validateConnectionAndIds(conn, employeeId, year);

        String employeeSql = "SELECT date_hired, employment_status, employee_status, "
                + "contract_start_date, contract_end_date "
                + "FROM employees WHERE employee_id = ? FOR UPDATE";

        LocalDate dateHired;
        LocalDate contractStart;
        LocalDate contractEnd;
        String employmentStatus;
        String employeeStatus;

        try (PreparedStatement ps = conn.prepareStatement(employeeSql)) {
            ps.setInt(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Cannot initialize leave balances: employee does not exist.");
                }
                Date hired = rs.getDate("date_hired");
                Date start = rs.getDate("contract_start_date");
                Date end = rs.getDate("contract_end_date");
                dateHired = hired == null ? null : hired.toLocalDate();
                contractStart = start == null ? null : start.toLocalDate();
                contractEnd = end == null ? null : end.toLocalDate();
                employmentStatus = rs.getString("employment_status");
                employeeStatus = rs.getString("employee_status");
            }
        }

        int configuredAnnualTypes = countConfiguredAnnualTypes(conn);
        if (configuredAnnualTypes == 0) {
            throw new SQLException("No Annual leave types are configured.");
        }

        if (!isEligibleForAnnualBalanceYear(employeeId, year, dateHired,
                employmentStatus, employeeStatus, contractStart, contractEnd)) {
            return countExistingAnnualBalances(conn, employeeId, year);
        }

        // Do not fabricate historical credits. Existing historical balances can still be used.
        if (year < LocalDate.now().getYear()) {
            return countExistingAnnualBalances(conn, employeeId, year);
        }

        String insertSql = "INSERT IGNORE INTO leave_balances "
                + "(employee_id, leave_type_id, leave_year, total_leave_credits, used_leave_credits) "
                + "SELECT ?, lt.leave_type_id, ?, lt.total_days, 0 "
                + "FROM leave_types lt WHERE lt.leave_period = 'Annual'";
        try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
            ps.setInt(1, employeeId);
            ps.setInt(2, year);
            ps.executeUpdate();
        }

        int availableRows = countExistingAnnualBalances(conn, employeeId, year);
        if (availableRows != configuredAnnualTypes) {
            throw new SQLException("Annual leave balance setup is incomplete for employee "
                    + employeeId + " in " + year + ". Expected " + configuredAnnualTypes
                    + " Annual balances but found " + availableRows + ".");
        }
        return availableRows;
    }

    public List<LeaveBalance> findByEmployee(int employeeId, int year) {
        List<LeaveBalance> list = new ArrayList<>();
        if (employeeId <= 0 || year < 1901 || year > 2155) {
            return list;
        }

        // Annual rows come from leave_balances. Per Event rows are virtual display
        // entitlements: they show the configured maximum per qualifying event and
        // are deliberately not presented as accrued/remaining annual credits.
        String sql = "SELECT COALESCE(lb.leave_balance_id, 0) AS leave_balance_id, "
                   + "e.employee_id, lt.leave_type_id, lt.leave_name, lt.leave_period, "
                   + "CASE WHEN lt.leave_period = 'Per Event' THEN lt.total_days "
                   + "ELSE lb.total_leave_credits END AS total_leave_credits, "
                   + "CASE WHEN lt.leave_period = 'Per Event' THEN 0.00 "
                   + "ELSE lb.used_leave_credits END AS used_leave_credits, "
                   + "CASE WHEN lt.leave_period = 'Per Event' THEN lt.total_days "
                   + "ELSE lb.remaining_leave_credits END AS remaining_leave_credits, "
                   + "COALESCE(lb.leave_year, ?) AS leave_year "
                   + "FROM employees e CROSS JOIN leave_types lt "
                   + "LEFT JOIN leave_balances lb ON lb.employee_id = e.employee_id "
                   + "AND lb.leave_type_id = lt.leave_type_id AND lb.leave_year = ? "
                   + "WHERE e.employee_id = ? AND ( "
                   + "(lt.leave_period = 'Annual' AND lb.leave_balance_id IS NOT NULL) "
                   + "OR (lt.leave_period = 'Per Event' AND "
                   + "(lt.eligible_sex = 'Any' OR lt.eligible_sex = e.sex)) ) "
                   + "ORDER BY lt.leave_type_id";

        try (Connection conn = DBConnection.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                ensureAnnualBalances(conn, employeeId, year);

                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setInt(1, year);
                    ps.setInt(2, year);
                    ps.setInt(3, employeeId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            LeaveBalance lb = new LeaveBalance();
                            lb.setLeaveBalanceId(rs.getInt("leave_balance_id"));
                            lb.setEmployeeId(rs.getInt("employee_id"));
                            lb.setLeaveTypeId(rs.getInt("leave_type_id"));
                            lb.setLeaveName(rs.getString("leave_name"));
                            lb.setLeavePeriod(rs.getString("leave_period"));
                            lb.setTotalLeaveCredits(rs.getDouble("total_leave_credits"));
                            lb.setUsedLeaveCredits(rs.getDouble("used_leave_credits"));
                            lb.setRemainingLeaveCredits(rs.getDouble("remaining_leave_credits"));
                            lb.setLeaveYear(rs.getInt("leave_year"));
                            list.add(lb);
                        }
                    }
                }
                conn.commit();
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    private boolean isEligibleForAnnualBalanceYear(int employeeId, int year,
            LocalDate dateHired, String employmentStatus, String employeeStatus,
            LocalDate contractStart, LocalDate contractEnd) {
        if (dateHired == null || year < dateHired.getYear()) {
            return false;
        }
        if (!"Active".equalsIgnoreCase(employeeStatus)) {
            return false;
        }
        if ("Contractual".equalsIgnoreCase(employmentStatus)) {
            if (contractStart == null || contractEnd == null) {
                return false;
            }
            LocalDate yearStart = LocalDate.of(year, 1, 1);
            LocalDate yearEnd = LocalDate.of(year, 12, 31);
            return !contractStart.isAfter(yearEnd) && !contractEnd.isBefore(yearStart);
        }
        return "Regular".equalsIgnoreCase(employmentStatus);
    }

    private int countConfiguredAnnualTypes(Connection conn) throws SQLException {
        String sql = "SELECT COUNT(*) FROM leave_types WHERE leave_period = 'Annual'";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        }
        throw new SQLException("Unable to count configured Annual leave types.");
    }

    private int countExistingAnnualBalances(Connection conn, int employeeId, int year)
            throws SQLException {
        String sql = "SELECT COUNT(*) FROM leave_balances lb "
                + "JOIN leave_types lt ON lt.leave_type_id = lb.leave_type_id "
                + "WHERE lb.employee_id = ? AND lb.leave_year = ? AND lt.leave_period = 'Annual'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, employeeId);
            ps.setInt(2, year);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private void validateConnectionAndIds(Connection conn, int employeeId, int year) {
        if (conn == null) {
            throw new IllegalArgumentException("A database connection is required.");
        }
        if (employeeId <= 0) {
            throw new IllegalArgumentException("A valid employee ID is required.");
        }
        if (year < 1901 || year > 2155) {
            throw new IllegalArgumentException("Leave year is outside the supported MySQL YEAR range.");
        }
    }
}
