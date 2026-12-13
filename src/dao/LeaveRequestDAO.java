package dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import db.DBConnection;
import model.LeaveRequest;

/** DAO for leave submissions, history, and atomic manager approval. */
public class LeaveRequestDAO {

    private final LeaveBalanceDAO leaveBalanceDAO;
    private final AttendanceDAO attendanceDAO;

    public LeaveRequestDAO() {
        this(new LeaveBalanceDAO(), new AttendanceDAO());
    }

    public LeaveRequestDAO(LeaveBalanceDAO leaveBalanceDAO, AttendanceDAO attendanceDAO) {
        this.leaveBalanceDAO = leaveBalanceDAO;
        this.attendanceDAO = attendanceDAO;
    }

    /**
     * Saves a leave request only after validating its dates, configured leave rule,
     * employee employment period, and overlapping requests.
     */
    public boolean submitRequest(LeaveRequest request) throws SQLException {
        validateBasicRequest(request);

        String leaveTypeSql = "SELECT leave_period, total_days, eligible_sex, day_count_rule, requires_manager_verification FROM leave_types "
                + "WHERE leave_type_id = ?";
        String insertSql = "INSERT INTO leave_requests "
                + "(employee_id, leave_type_id, start_date, end_date, total_days, qualifying_event_reference, reason, request_status) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                EmploymentInfo employment = loadEmploymentInfo(conn, request.getEmployeeId(), true);
                validateEmploymentWindow(employment, request.getStartDate(), request.getEndDate(), true);

                String leavePeriod;
                String eligibleSex;
                String dayCountRule;
                boolean requiresVerification;
                BigDecimal entitlement;
                try (PreparedStatement ps = conn.prepareStatement(leaveTypeSql)) {
                    ps.setInt(1, request.getLeaveTypeId());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("The selected leave category no longer exists.");
                        }
                        leavePeriod = rs.getString("leave_period");
                        eligibleSex = rs.getString("eligible_sex");
                        dayCountRule = rs.getString("day_count_rule");
                        requiresVerification = rs.getBoolean("requires_manager_verification");
                        entitlement = rs.getBigDecimal("total_days");
                    }
                }

                validateSexEligibility(employment.sex, eligibleSex, false);
                if ("Per Event".equalsIgnoreCase(leavePeriod) && requiresVerification
                        && (request.getQualifyingEventReference() == null || request.getQualifyingEventReference().isBlank())) {
                    throw new IllegalArgumentException("Enter a qualifying event reference for this leave request.");
                }
                validateLeaveDayCount(conn, request.getStartDate(), request.getEndDate(),
                        request.getTotalDays(), leavePeriod, entitlement, dayCountRule, false);
                ensureNoOverlappingRequest(conn, request.getEmployeeId(), 0,
                        request.getStartDate(), request.getEndDate(), false);
                ensureNoConflictingAttendanceAdjustment(conn, request.getEmployeeId(),
                        request.getStartDate(), request.getEndDate(), false);

                try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, request.getEmployeeId());
                    ps.setInt(2, request.getLeaveTypeId());
                    ps.setDate(3, Date.valueOf(request.getStartDate()));
                    ps.setDate(4, Date.valueOf(request.getEndDate()));
                    ps.setBigDecimal(5, request.getTotalDays());
                    ps.setString(6, request.getQualifyingEventReference() == null ? null : request.getQualifyingEventReference().trim());
                    ps.setString(7, request.getReason().trim());
                    ps.setString(8, LeaveRequest.STATUS_PENDING);

                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        return false;
                    }
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) {
                            request.setLeaveRequestId(keys.getInt(1));
                        }
                    }
                }

                if (request.getLeaveRequestId() <= 0) {
                    throw new SQLException("The leave request was inserted but its ID could not be retrieved.");
                }
                request.setRequestStatus(LeaveRequest.STATUS_PENDING);
                conn.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        }
    }

    public LeaveRequest findById(int leaveRequestId) throws SQLException {
        String sql = baseSelect() + " WHERE lr.leave_request_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, leaveRequestId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRequest(rs) : null;
            }
        }
    }

    public List<LeaveRequest> getByEmployeeId(int employeeId) throws SQLException {
        String sql = baseSelect() + " WHERE lr.employee_id = ? "
                + "ORDER BY lr.created_at DESC, lr.leave_request_id DESC";
        List<LeaveRequest> requests = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    requests.add(mapRequest(rs));
                }
            }
        }
        return requests;
    }

    public List<LeaveRequest> getPendingRequests() throws SQLException {
        String sql = baseSelect() + " WHERE lr.request_status = ? "
                + "ORDER BY lr.created_at ASC, lr.leave_request_id ASC";
        List<LeaveRequest> requests = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, LeaveRequest.STATUS_PENDING);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    requests.add(mapRequest(rs));
                }
            }
        }
        return requests;
    }

    public List<LeaveRequest> getAllRequests() throws SQLException {
        String sql = baseSelect() + " ORDER BY lr.created_at DESC, lr.leave_request_id DESC";
        List<LeaveRequest> requests = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                requests.add(mapRequest(rs));
            }
        }
        return requests;
    }

    /**
     * Atomically approves a pending leave request, applies the appropriate leave
     * entitlement rule, updates working-day attendance rows, and records the review.
     * Any failure rolls back every change.
     *
     * Annual leave deducts from the employee's annual balance. Per Event leave is
     * limited by leave_types.total_days and requires the Manager to verify the
     * qualifying event and employee eligibility; it does not consume Annual credits.
     */
    public boolean approveRequest(int leaveRequestId, int reviewerUserId, String remarks)
            throws SQLException {
        if (leaveRequestId <= 0 || reviewerUserId <= 0) {
            return false;
        }

        // First read the immutable employee_id without locking the request. We then
        // lock the employee row before locking leave requests, matching submission's
        // lock order and reducing deadlock risk for concurrent leave submissions/reviews.
        String findEmployeeSql = "SELECT employee_id FROM leave_requests WHERE leave_request_id = ?";
        String selectSql = "SELECT lr.employee_id, lr.leave_type_id, lr.start_date, lr.end_date, "
                + "lr.total_days, lr.qualifying_event_reference, lr.request_status, lt.leave_period, lt.total_days AS leave_entitlement, "
                + "lt.eligible_sex, lt.day_count_rule, lt.requires_manager_verification "
                + "FROM leave_requests lr JOIN leave_types lt ON lt.leave_type_id = lr.leave_type_id "
                + "WHERE lr.leave_request_id = ? FOR UPDATE";

        String balanceSql = "UPDATE leave_balances "
                + "SET used_leave_credits = used_leave_credits + ? "
                + "WHERE employee_id = ? AND leave_type_id = ? AND leave_year = ? "
                + "AND remaining_leave_credits >= ?";

        String approveSql = "UPDATE leave_requests SET request_status = ?, reviewed_by = ?, "
                + "reviewed_at = CURRENT_TIMESTAMP, manager_remarks = ? "
                + "WHERE leave_request_id = ? AND request_status = ? "
                + "AND EXISTS (SELECT 1 FROM system_users su "
                + "WHERE su.user_id = ? AND su.user_role = 'Manager' "
                + "AND su.account_status = 'Active')";

        try (Connection conn = DBConnection.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                int employeeId;
                try (PreparedStatement ps = conn.prepareStatement(findEmployeeSql)) {
                    ps.setInt(1, leaveRequestId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }
                        employeeId = rs.getInt("employee_id");
                    }
                }

                EmploymentInfo employment = loadEmploymentInfo(conn, employeeId, false);

                int lockedEmployeeId;
                int leaveTypeId;
                LocalDate startDate;
                LocalDate endDate;
                BigDecimal totalDays;
                String leavePeriod;
                String eligibleSex;
                String dayCountRule;
                String eventReference;
                boolean requiresVerification;
                BigDecimal entitlement;

                try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                    ps.setInt(1, leaveRequestId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }
                        if (!LeaveRequest.STATUS_PENDING.equals(rs.getString("request_status"))) {
                            conn.rollback();
                            return false;
                        }

                        lockedEmployeeId = rs.getInt("employee_id");
                        if (lockedEmployeeId != employeeId) {
                            conn.rollback();
                            return false;
                        }
                        leaveTypeId = rs.getInt("leave_type_id");
                        Date sqlStart = rs.getDate("start_date");
                        Date sqlEnd = rs.getDate("end_date");
                        startDate = sqlStart == null ? null : sqlStart.toLocalDate();
                        endDate = sqlEnd == null ? null : sqlEnd.toLocalDate();
                        totalDays = rs.getBigDecimal("total_days");
                        leavePeriod = rs.getString("leave_period");
                        eligibleSex = rs.getString("eligible_sex");
                        dayCountRule = rs.getString("day_count_rule");
                        eventReference = rs.getString("qualifying_event_reference");
                        requiresVerification = rs.getBoolean("requires_manager_verification");
                        entitlement = rs.getBigDecimal("leave_entitlement");
                    }
                }

                if (startDate == null || endDate == null || totalDays == null) {
                    throw new IllegalStateException("The leave request has incomplete date or day information.");
                }

                validateEmploymentWindow(employment, startDate, endDate, false);
                validateSexEligibility(employment.sex, eligibleSex, true);
                validateLeaveDayCount(conn, startDate, endDate, totalDays, leavePeriod, entitlement, dayCountRule, true);
                if ("Per Event".equalsIgnoreCase(leavePeriod) && requiresVerification) {
                    if (eventReference == null || eventReference.isBlank()) throw new IllegalStateException("The qualifying event reference is missing.");
                    ensureEventEntitlement(conn, employeeId, leaveTypeId, eventReference, startDate, endDate,
                            totalDays, entitlement, leaveRequestId, reviewerUserId);
                }
                ensureNoOverlappingRequest(conn, employeeId, leaveRequestId, startDate, endDate, true);
                ensureNoConflictingAttendanceAdjustment(conn, employeeId, startDate, endDate, true);

                if ("Annual".equalsIgnoreCase(leavePeriod)) {
                    for (int year = startDate.getYear(); year <= endDate.getYear(); year++) {
                        LocalDate yearStart = startDate.isAfter(LocalDate.of(year, 1, 1)) ? startDate : LocalDate.of(year, 1, 1);
                        LocalDate yearEnd = endDate.isBefore(LocalDate.of(year, 12, 31)) ? endDate : LocalDate.of(year, 12, 31);
                        long yearDays = countLeaveDays(conn, yearStart, yearEnd, leavePeriod, dayCountRule);
                        if (yearDays <= 0) continue;
                        leaveBalanceDAO.ensureAnnualBalances(conn, employeeId, year);
                        try (PreparedStatement ps = conn.prepareStatement(balanceSql)) {
                            BigDecimal yearAmount = BigDecimal.valueOf(yearDays);
                            ps.setBigDecimal(1, yearAmount); ps.setInt(2, employeeId); ps.setInt(3, leaveTypeId);
                            ps.setInt(4, year); ps.setBigDecimal(5, yearAmount);
                            if (ps.executeUpdate() != 1) throw new IllegalStateException(
                                    "Insufficient Annual leave credits or no balance exists for " + year + ".");
                        }
                    }
                } else if ("Per Event".equalsIgnoreCase(leavePeriod)) {
                    // Eligibility and supporting evidence are reviewed by the Manager.
                    // No annual balance row is created or deducted for this category.
                } else {
                    throw new IllegalStateException("The leave category has an unsupported leave period.");
                }

                // Attendance updates use this same connection and transaction.
                attendanceDAO.applyApprovedLeaveDates(conn, employeeId, startDate, endDate);

                try (PreparedStatement ps = conn.prepareStatement(approveSql)) {
                    ps.setString(1, LeaveRequest.STATUS_APPROVED);
                    ps.setInt(2, reviewerUserId);
                    ps.setString(3, remarks == null || remarks.isBlank() ? null : remarks.trim());
                    ps.setInt(4, leaveRequestId);
                    ps.setString(5, LeaveRequest.STATUS_PENDING);
                    ps.setInt(6, reviewerUserId);
                    if (ps.executeUpdate() != 1) {
                        throw new IllegalStateException("The request is no longer pending or the reviewing account is not an active Manager.");
                    }
                }

                conn.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        }
    }

    public boolean rejectRequest(int leaveRequestId, int reviewerUserId, String remarks)
            throws SQLException {
        if (leaveRequestId <= 0 || reviewerUserId <= 0) {
            return false;
        }

        String sql = "UPDATE leave_requests SET request_status = ?, reviewed_by = ?, "
                + "reviewed_at = CURRENT_TIMESTAMP, manager_remarks = ? "
                + "WHERE leave_request_id = ? AND request_status = ? "
                + "AND EXISTS (SELECT 1 FROM system_users su "
                + "WHERE su.user_id = ? AND su.user_role = 'Manager' "
                + "AND su.account_status = 'Active')";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, LeaveRequest.STATUS_REJECTED);
            ps.setInt(2, reviewerUserId);
            ps.setString(3, remarks == null || remarks.isBlank() ? null : remarks.trim());
            ps.setInt(4, leaveRequestId);
            ps.setString(5, LeaveRequest.STATUS_PENDING);
            ps.setInt(6, reviewerUserId);
            return ps.executeUpdate() == 1;
        }
    }

    private void validateBasicRequest(LeaveRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Leave request cannot be null.");
        }
        if (request.getEmployeeId() <= 0 || request.getLeaveTypeId() <= 0) {
            throw new IllegalArgumentException("A valid employee and leave type are required.");
        }
        if (request.getStartDate() == null || request.getEndDate() == null) {
            throw new IllegalArgumentException("Leave start and end dates are required.");
        }
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new IllegalArgumentException("Leave end date cannot be earlier than start date.");
        }
        if (request.getTotalDays() == null || request.getTotalDays().signum() <= 0) {
            throw new IllegalArgumentException("Total leave days must be greater than zero.");
        }
        if (request.getReason() == null || request.getReason().trim().isEmpty()) {
            throw new IllegalArgumentException("A reason is required.");
        }
    }

    private void validateLeaveDayCount(Connection conn, LocalDate startDate, LocalDate endDate,
                                       BigDecimal requestedDays, String leavePeriod,
                                       BigDecimal entitlement, String dayCountRule, boolean approval) throws SQLException {
        if (startDate == null || endDate == null || endDate.isBefore(startDate))
            throw validationException(approval, "The leave dates are invalid.");
        if (requestedDays == null || requestedDays.signum() <= 0 || entitlement == null || entitlement.signum() < 0)
            throw validationException(approval, "The leave day total or configured entitlement is invalid.");
        if ("CALENDAR_MONTHS".equalsIgnoreCase(dayCountRule)
                && endDate.isAfter(startDate.plusMonths(2).minusDays(1)))
            throw validationException(approval, "The requested period exceeds two calendar months.");
        long calculatedDays = countLeaveDays(conn, startDate, endDate, leavePeriod, dayCountRule);
        if (calculatedDays <= 0 || requestedDays.compareTo(BigDecimal.valueOf(calculatedDays)) != 0)
            throw validationException(approval, "The submitted leave-day total does not match the selected dates.");
        if ("Per Event".equalsIgnoreCase(leavePeriod)
                && entitlement.signum() > 0
                && !"CALENDAR_MONTHS".equalsIgnoreCase(dayCountRule)
                && requestedDays.compareTo(entitlement) > 0)
            throw validationException(approval, "The requested duration exceeds the configured event entitlement.");
        if (!"Annual".equalsIgnoreCase(leavePeriod) && !"Per Event".equalsIgnoreCase(leavePeriod))
            throw validationException(approval, "The selected leave category has an unsupported leave period.");
    }

    private long countLeaveDays(Connection conn, LocalDate startDate, LocalDate endDate,
                                String leavePeriod, String dayCountRule) throws SQLException {
        if ("CALENDAR_DAYS".equalsIgnoreCase(dayCountRule) || "CALENDAR_MONTHS".equalsIgnoreCase(dayCountRule))
            return java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate) + 1;
        return new HolidayCalendarDAO().countScheduledWeekdays(conn, startDate, endDate);
    }

    private void ensureEventEntitlement(Connection conn, int employeeId, int leaveTypeId,
            String reference, LocalDate start, LocalDate end, BigDecimal requested,
            BigDecimal entitlement, int requestId, int reviewerUserId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(total_days),0) FROM leave_requests WHERE employee_id=? AND leave_type_id=? "
                + "AND qualifying_event_reference=? AND request_status='Approved' AND leave_request_id<>? FOR UPDATE";
        BigDecimal used;
        try (PreparedStatement ps=conn.prepareStatement(sql)) {
            ps.setInt(1,employeeId); ps.setInt(2,leaveTypeId); ps.setString(3,reference.trim()); ps.setInt(4,requestId);
            try(ResultSet rs=ps.executeQuery()){rs.next(); used=rs.getBigDecimal(1);}
        }
        if ("SLW".equalsIgnoreCase(findLeaveCode(conn, leaveTypeId))) {
            if (end.isAfter(start.plusMonths(2).minusDays(1))) throw new IllegalStateException("SLW cannot exceed two calendar months for the same qualifying event.");
        } else if (entitlement.signum() > 0 && used.add(requested).compareTo(entitlement) > 0) {
            throw new IllegalStateException("This qualifying event would exceed the configured entitlement. Previously approved: " + used + " days.");
        }
        String eventSql = "INSERT INTO leave_qualifying_events (employee_id,leave_type_id,event_reference,event_start,event_end,verified_by,verified_at,event_status) "
                + "SELECT ?,?,?,?, ?, ?, CURRENT_TIMESTAMP,'Verified' ON DUPLICATE KEY UPDATE event_end=VALUES(event_end), verified_by=VALUES(verified_by), verified_at=CURRENT_TIMESTAMP, event_status='Verified'";
        try (PreparedStatement ps=conn.prepareStatement(eventSql)) {
            ps.setInt(1,employeeId); ps.setInt(2,leaveTypeId); ps.setString(3,reference.trim());
            ps.setDate(4,Date.valueOf(start)); ps.setDate(5,Date.valueOf(end)); ps.setInt(6,reviewerUserId); ps.executeUpdate();
        }
    }

    private String findLeaveCode(Connection conn, int leaveTypeId) throws SQLException {
        try(PreparedStatement ps=conn.prepareStatement("SELECT leave_code FROM leave_types WHERE leave_type_id=?")) {
            ps.setInt(1,leaveTypeId); try(ResultSet rs=ps.executeQuery()){return rs.next()?rs.getString(1):"";}
        }
    }

    private EmploymentInfo loadEmploymentInfo(Connection conn, int employeeId, boolean requireActive)
            throws SQLException {
        String sql = "SELECT date_hired, employment_status, employee_status, sex, "
                + "contract_start_date, contract_end_date "
                + "FROM employees WHERE employee_id = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw requireActive
                            ? new IllegalArgumentException("The employee record no longer exists.")
                            : new IllegalStateException("The employee record no longer exists.");
                }
                String employeeStatus = rs.getString("employee_status");
                if (requireActive && !"Active".equalsIgnoreCase(employeeStatus)) {
                    throw new IllegalArgumentException("Only active employees can submit leave requests.");
                }
                Date hired = rs.getDate("date_hired");
                Date contractStart = rs.getDate("contract_start_date");
                Date contractEnd = rs.getDate("contract_end_date");
                return new EmploymentInfo(
                        hired == null ? null : hired.toLocalDate(),
                        rs.getString("employment_status"),
                        rs.getString("sex"),
                        contractStart == null ? null : contractStart.toLocalDate(),
                        contractEnd == null ? null : contractEnd.toLocalDate());
            }
        }
    }

    private void validateSexEligibility(String employeeSex, String requiredSex, boolean approval) {
        String required = (requiredSex == null || requiredSex.isBlank()) ? "Any" : requiredSex;
        if ("Any".equalsIgnoreCase(required)) {
            return;
        }
        if (employeeSex == null || employeeSex.isBlank()) {
            throw validationException(approval,
                    "The employee's sex is not recorded. Ask the Manager to update the employee profile before this leave can be processed.");
        }
        if (!required.equalsIgnoreCase(employeeSex)) {
            String message = "This leave category is restricted to " + required
                    + " employees and is not applicable to the employee's recorded sex.";
            throw validationException(approval, message);
        }
    }

    private void validateEmploymentWindow(EmploymentInfo employment, LocalDate startDate,
                                          LocalDate endDate, boolean submission) {
        if (employment == null || employment.dateHired == null) {
            throw validationException(!submission, "The employee's hire date is missing.");
        }
        if (startDate.isBefore(employment.dateHired)) {
            throw validationException(!submission, "Leave cannot begin before the employee's hire date.");
        }
        if ("Contractual".equalsIgnoreCase(employment.employmentStatus)) {
            if (employment.contractStart == null || employment.contractEnd == null) {
                throw validationException(!submission, "The contractual employee has no complete contract period.");
            }
            if (startDate.isBefore(employment.contractStart)
                    || endDate.isAfter(employment.contractEnd)) {
                throw validationException(!submission, "The requested leave dates must fall within the employee's contract period.");
            }
        }
    }

    private void ensureNoOverlappingRequest(Connection conn, int employeeId, int excludeRequestId,
                                            LocalDate startDate, LocalDate endDate, boolean approval)
            throws SQLException {
        String sql = "SELECT leave_request_id FROM leave_requests "
                + "WHERE employee_id = ? AND leave_request_id <> ? "
                + "AND request_status IN ('Pending', 'Approved') "
                + "AND start_date <= ? AND end_date >= ? "
                + "ORDER BY leave_request_id LIMIT 1 FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, employeeId);
            ps.setInt(2, excludeRequestId);
            ps.setDate(3, Date.valueOf(endDate));
            ps.setDate(4, Date.valueOf(startDate));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    throw validationException(approval, "This employee already has another Pending or Approved leave request "
                            + "that overlaps the selected dates. Resolve the other request first.");
                }
            }
        }
    }

    private void ensureNoConflictingAttendanceAdjustment(Connection conn, int employeeId,
                                                          LocalDate startDate, LocalDate endDate,
                                                          boolean approval)
            throws SQLException {
        String sql = "SELECT request_id FROM employee_requests "
                + "WHERE employee_id = ? AND request_type IN ('Overtime', 'Time Correction') "
                + "AND request_status IN ('Pending', 'Approved') "
                + "AND request_date BETWEEN ? AND ? LIMIT 1 FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, employeeId);
            ps.setDate(2, Date.valueOf(startDate));
            ps.setDate(3, Date.valueOf(endDate));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    throw validationException(approval, "This employee has a Pending or Approved overtime/time-correction request "
                            + "within the selected leave dates. Resolve that adjustment first.");
                }
            }
        }
    }

    private RuntimeException validationException(boolean approval, String message) {
        return approval ? new IllegalStateException(message) : new IllegalArgumentException(message);
    }

    private String baseSelect() {
        return "SELECT lr.*, lt.leave_name AS leave_type_name, "
                + "lt.leave_period AS leave_period, lt.total_days AS leave_entitlement_days "
                + "FROM leave_requests lr "
                + "JOIN leave_types lt ON lt.leave_type_id = lr.leave_type_id";
    }

    private LeaveRequest mapRequest(ResultSet rs) throws SQLException {
        LeaveRequest request = new LeaveRequest();
        request.setLeaveRequestId(rs.getInt("leave_request_id"));
        request.setEmployeeId(rs.getInt("employee_id"));
        request.setLeaveTypeId(rs.getInt("leave_type_id"));
        request.setLeaveTypeName(rs.getString("leave_type_name"));
        request.setLeavePeriod(rs.getString("leave_period"));
        request.setLeaveEntitlementDays(rs.getBigDecimal("leave_entitlement_days"));

        Date startDate = rs.getDate("start_date");
        if (startDate != null) request.setStartDate(startDate.toLocalDate());
        Date endDate = rs.getDate("end_date");
        if (endDate != null) request.setEndDate(endDate.toLocalDate());

        request.setTotalDays(rs.getBigDecimal("total_days"));
        request.setQualifyingEventReference(rs.getString("qualifying_event_reference"));
        request.setReason(rs.getString("reason"));
        request.setRequestStatus(rs.getString("request_status"));

        int reviewedBy = rs.getInt("reviewed_by");
        request.setReviewedById(rs.wasNull() ? null : reviewedBy);

        Timestamp reviewedAt = rs.getTimestamp("reviewed_at");
        if (reviewedAt != null) request.setReviewedAt(reviewedAt.toLocalDateTime());
        request.setManagerRemarks(rs.getString("manager_remarks"));

        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) request.setCreatedAt(createdAt.toLocalDateTime());
        return request;
    }

    private static final class EmploymentInfo {
        private final LocalDate dateHired;
        private final String employmentStatus;
        private final String sex;
        private final LocalDate contractStart;
        private final LocalDate contractEnd;

        private EmploymentInfo(LocalDate dateHired, String employmentStatus, String sex,
                               LocalDate contractStart, LocalDate contractEnd) {
            this.dateHired = dateHired;
            this.employmentStatus = employmentStatus;
            this.sex = sex;
            this.contractStart = contractStart;
            this.contractEnd = contractEnd;
        }
    }
}
