package service;

import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import dao.EmployeeRequestDAO;
import dao.LeaveRequestDAO;
import dao.LeaveTypeDAO;
import model.EmployeeRequest;
import model.LeaveRequest;
import model.LeaveType;
import model.RequestHistoryItem;

/** Coordinates the employee-facing request workflow across the two request tables. */
public class EmployeeRequestService {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH);

    private final EmployeeRequestDAO employeeRequestDAO;
    private final LeaveRequestDAO leaveRequestDAO;
    private final LeaveTypeDAO leaveTypeDAO;

    public EmployeeRequestService() {
        this(new EmployeeRequestDAO(), new LeaveRequestDAO(), new LeaveTypeDAO());
    }

    public EmployeeRequestService(EmployeeRequestDAO employeeRequestDAO,
                                  LeaveRequestDAO leaveRequestDAO,
                                  LeaveTypeDAO leaveTypeDAO) {
        this.employeeRequestDAO = employeeRequestDAO;
        this.leaveRequestDAO = leaveRequestDAO;
        this.leaveTypeDAO = leaveTypeDAO;
    }

    public List<LeaveType> getLeaveTypes() throws SQLException {
        return leaveTypeDAO.getAllLeaveTypesOrThrow();
    }

    public boolean submitLeaveRequest(LeaveRequest request) throws SQLException {
        return leaveRequestDAO.submitRequest(request);
    }

    public boolean submitOvertimeOrCorrection(EmployeeRequest request) throws SQLException {
        return employeeRequestDAO.submitRequest(request);
    }

    /** Merges the two storage tables into one chronological list for the Employee UI. */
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
                        + java.math.BigDecimal.valueOf(request.getOvertimeHours()).stripTrailingZeros().toPlainString() + " hr(s)";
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
}
