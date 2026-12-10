package service;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.SQLException;
import java.sql.Time;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dao.AttendanceDAO;
import dao.EmployeeDAO;
import dao.EmployeeRequestDAO;
import dao.LeaveRequestDAO;
import dao.LeaveTypeDAO;
import model.Employee;
import model.EmployeeRequest;
import model.LeaveRequest;
import model.LeaveType;
import model.PendingAdjustmentItem;
import model.RequestHistoryItem;

/** Coordinates employee request submissions and manager approvals across request tables. */
public class EmployeeRequestService {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT_DATE =
            DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    private final EmployeeRequestDAO employeeRequestDAO;
    private final LeaveRequestDAO leaveRequestDAO;
    private final LeaveTypeDAO leaveTypeDAO;
    private final EmployeeDAO employeeDAO;
    private final AttendanceDAO attendanceDAO;

    public EmployeeRequestService() {
        this(new EmployeeRequestDAO(), new LeaveRequestDAO(), new LeaveTypeDAO(),
             new EmployeeDAO(), new AttendanceDAO());
    }

    public EmployeeRequestService(EmployeeRequestDAO employeeRequestDAO,
                                  LeaveRequestDAO leaveRequestDAO,
                                  LeaveTypeDAO leaveTypeDAO) {
        this(employeeRequestDAO, leaveRequestDAO, leaveTypeDAO,
             new EmployeeDAO(), new AttendanceDAO());
    }

    public EmployeeRequestService(EmployeeRequestDAO employeeRequestDAO,
                                  LeaveRequestDAO leaveRequestDAO,
                                  LeaveTypeDAO leaveTypeDAO,
                                  EmployeeDAO employeeDAO,
                                  AttendanceDAO attendanceDAO) {
        this.employeeRequestDAO = employeeRequestDAO;
        this.leaveRequestDAO = leaveRequestDAO;
        this.leaveTypeDAO = leaveTypeDAO;
        this.employeeDAO = employeeDAO;
        this.attendanceDAO = attendanceDAO;
    }

    // =====================================================================
    // EMPLOYEE-FACING METHODS
    // =====================================================================

    public List<LeaveType> getLeaveTypes() throws SQLException {
        return leaveTypeDAO.getAllLeaveTypesOrThrow();
    }

    public boolean submitLeaveRequest(LeaveRequest request) throws SQLException {
        return leaveRequestDAO.submitRequest(request);
    }

    public boolean submitOvertimeOrCorrection(EmployeeRequest request) throws SQLException {
        return employeeRequestDAO.submitRequest(request);
    }

    public List<RequestHistoryItem> getMyRequestHistory(int employeeId) throws SQLException {
        if (employeeId <= 0) {
            throw new IllegalArgumentException("A valid employee ID is required.");
        }

        List<RequestHistoryItem> history = new ArrayList<>();

        for (LeaveRequest leave : leaveRequestDAO.getByEmployeeId(employeeId)) {
            String leaveName = leave.getLeaveTypeName() == null
                    ? "Leave" : leave.getLeaveTypeName();
            String summary = DATE_FORMAT.format(leave.getStartDate()) + " - "
                    + DATE_FORMAT.format(leave.getEndDate()) + " ("
                    + leave.getTotalDays().stripTrailingZeros().toPlainString() + " day(s))";

            history.add(new RequestHistoryItem(
                    leave.getLeaveRequestId(), "Leave", leaveName + " Leave",
                    summary, leave.getRequestStatus(), leave.getCreatedAt()));
        }

        for (EmployeeRequest request : employeeRequestDAO.getByEmployeeId(employeeId)) {
            String title;
            String summary;

            if (EmployeeRequest.TYPE_OVERTIME.equals(request.getRequestType())) {
                title = "Overtime";
                summary = DATE_FORMAT.format(request.getRequestDate()) + " - "
                        + BigDecimal.valueOf(request.getOvertimeHours()).stripTrailingZeros().toPlainString() + " hr(s)";
            } else {
                title = "Time Correction";
                String timeIn = request.getCorrectedTimeIn() == null
                        ? "unchanged" : request.getCorrectedTimeIn().toString();
                String timeOut = request.getCorrectedTimeOut() == null
                        ? "unchanged" : request.getCorrectedTimeOut().toString();
                summary = DATE_FORMAT.format(request.getRequestDate())
                        + " - In: " + timeIn + ", Out: " + timeOut;
            }

            history.add(new RequestHistoryItem(
                    request.getRequestId(), request.getRequestType(), title,
                    summary, request.getRequestStatus(), request.getCreatedAt()));
        }

        history.sort(Comparator.comparing(
                RequestHistoryItem::getCreatedAt,
                Comparator.nullsLast(Comparator.reverseOrder())));

        return history;
    }

    // =====================================================================
    // MANAGER-FACING ADJUSTMENT APPROVAL METHODS
    // =====================================================================

    public List<PendingAdjustmentItem> getPendingAdjustments() throws SQLException {
        List<PendingAdjustmentItem> items = new ArrayList<>();
        Map<Integer, String> nameCache = new HashMap<>();

        // 1. Pending Overtime & Time Correction requests
        for (EmployeeRequest req : employeeRequestDAO.getPendingRequests()) {
            String empName = resolveEmployeeName(req.getEmployeeId(), nameCache);
            String dateLabel = req.getRequestDate() != null ? SHORT_DATE.format(req.getRequestDate()) : "";
            String summary;
            String detail;

            if (EmployeeRequest.TYPE_OVERTIME.equals(req.getRequestType())) {
                String hrs = String.format(Locale.ENGLISH, "%.2f hrs", req.getOvertimeHours());
                summary = "Overtime - " + dateLabel + " - " + hrs;
                detail = "Type: Overtime\nDate: " + (req.getRequestDate() != null ? DATE_FORMAT.format(req.getRequestDate()) : "-")
                       + "\nHours: " + hrs;
            } else {
                if (req.getCorrectedTimeIn() != null && req.getCorrectedTimeOut() != null) {
                    summary = "Time correction - " + dateLabel + " - "
                            + TIME_FORMAT.format(req.getCorrectedTimeIn()) + " to "
                            + TIME_FORMAT.format(req.getCorrectedTimeOut());
                } else if (req.getCorrectedTimeOut() != null) {
                    summary = "Missed time-out - " + dateLabel + " - actual "
                            + TIME_FORMAT.format(req.getCorrectedTimeOut());
                } else {
                    summary = "Time-in correction - " + dateLabel + " - actual "
                            + TIME_FORMAT.format(req.getCorrectedTimeIn());
                }
                detail = "Type: Time Correction\nDate: "
                       + (req.getRequestDate() != null ? DATE_FORMAT.format(req.getRequestDate()) : "-")
                       + "\nCorrected Time In: "
                       + (req.getCorrectedTimeIn() != null ? TIME_FORMAT.format(req.getCorrectedTimeIn()) : "Unchanged")
                       + "\nCorrected Time Out: "
                       + (req.getCorrectedTimeOut() != null ? TIME_FORMAT.format(req.getCorrectedTimeOut()) : "Unchanged");
            }

            items.add(new PendingAdjustmentItem(
                    req.getRequestId(),
                    PendingAdjustmentItem.SOURCE_EMPLOYEE_REQUEST,
                    req.getEmployeeId(),
                    empName,
                    req.getRequestType(),
                    summary,
                    detail,
                    req.getReason(),
                    req.getCreatedAt()
            ));
        }

        // 2. Pending Leave requests
        for (LeaveRequest leave : leaveRequestDAO.getPendingRequests()) {
            String empName = resolveEmployeeName(leave.getEmployeeId(), nameCache);
            String leaveType = leave.getLeaveTypeName() != null ? leave.getLeaveTypeName() : "Leave";
            String range = SHORT_DATE.format(leave.getStartDate())
                    + (leave.getEndDate().equals(leave.getStartDate())
                        ? ""
                        : " - " + SHORT_DATE.format(leave.getEndDate()));
            String days = leave.getTotalDays().stripTrailingZeros().toPlainString() + "d";

            String summary = leaveType + " Leave - " + range + " (" + days + ")";
            String detail = "Type: " + leaveType + " Leave\nDates: "
                    + DATE_FORMAT.format(leave.getStartDate()) + " to " + DATE_FORMAT.format(leave.getEndDate())
                    + "\nTotal Days: " + leave.getTotalDays().stripTrailingZeros().toPlainString();

            items.add(new PendingAdjustmentItem(
                    leave.getLeaveRequestId(),
                    PendingAdjustmentItem.SOURCE_LEAVE_REQUEST,
                    leave.getEmployeeId(),
                    empName,
                    EmployeeRequest.TYPE_LEAVE,
                    summary,
                    detail,
                    leave.getReason(),
                    leave.getCreatedAt()
            ));
        }

        items.sort(Comparator.comparing(
                PendingAdjustmentItem::getCreatedAt,
                Comparator.nullsLast(Comparator.naturalOrder())));

        return items;
    }

    public boolean approveAdjustment(PendingAdjustmentItem item, Integer reviewerUserId, String managerRemarks)
            throws SQLException {
        if (item == null) {
            return false;
        }
        int managerUserId = employeeRequestDAO.resolveManagerUserId(reviewerUserId);
        if (managerUserId <= 0) {
            throw new IllegalStateException("No active Manager account found in system_users.");
        }

        if (PendingAdjustmentItem.SOURCE_LEAVE_REQUEST.equals(item.getSourceTable())) {
            LeaveRequest leave = leaveRequestDAO.findById(item.getId());
            if (leave == null) {
                return false;
            }
            boolean approved = leaveRequestDAO.approveRequest(item.getId(), managerUserId, managerRemarks);
            if (approved) {
                attendanceDAO.applyApprovedLeaveDates(
                        leave.getEmployeeId(), leave.getStartDate(), leave.getEndDate());
            }
            return approved;
        } else {
            EmployeeRequest req = employeeRequestDAO.findById(item.getId());
            if (req == null) {
                return false;
            }
            boolean approved = employeeRequestDAO.approveRequest(item.getId(), managerUserId, managerRemarks);
            if (approved && req.getRequestDate() != null) {
                Date sqlDate = Date.valueOf(req.getRequestDate());
                if (EmployeeRequest.TYPE_OVERTIME.equals(req.getRequestType())) {
                    attendanceDAO.applyOvertimeApproval(
                            req.getEmployeeId(), sqlDate, req.getOvertimeHours());
                } else if (EmployeeRequest.TYPE_TIME_CORRECTION.equals(req.getRequestType())) {
                    Time in = req.getCorrectedTimeIn() != null ? Time.valueOf(req.getCorrectedTimeIn()) : null;
                    Time out = req.getCorrectedTimeOut() != null ? Time.valueOf(req.getCorrectedTimeOut()) : null;
                    attendanceDAO.applyTimeCorrection(req.getEmployeeId(), sqlDate, in, out);
                }
            }
            return approved;
        }
    }

    public boolean rejectAdjustment(PendingAdjustmentItem item, Integer reviewerUserId, String managerRemarks)
            throws SQLException {
        if (item == null) {
            return false;
        }
        int managerUserId = employeeRequestDAO.resolveManagerUserId(reviewerUserId);
        if (managerUserId <= 0) {
            throw new IllegalStateException("No active Manager account found in system_users.");
        }

        if (PendingAdjustmentItem.SOURCE_LEAVE_REQUEST.equals(item.getSourceTable())) {
            return leaveRequestDAO.rejectRequest(item.getId(), managerUserId, managerRemarks);
        } else {
            return employeeRequestDAO.rejectRequest(item.getId(), managerUserId, managerRemarks);
        }
    }

    private String resolveEmployeeName(int employeeId, Map<Integer, String> cache) {
        if (cache.containsKey(employeeId)) {
            return cache.get(employeeId);
        }
        Employee emp = employeeDAO.findById(employeeId);
        String name = (emp != null)
                ? (emp.getFirstName() + " " + emp.getLastName()).trim()
                : ("Employee #" + employeeId);
        cache.put(employeeId, name);
        return name;
    }
}