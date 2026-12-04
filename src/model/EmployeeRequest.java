package model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Represents one request submitted by an employee.
 * A request can be a leave request, an overtime request,
 * or a time-correction request.
 */
public class EmployeeRequest {

    // Use these constants instead of repeatedly typing request-type strings.
    public static final String TYPE_LEAVE = "LEAVE";
    public static final String TYPE_OVERTIME = "OVERTIME";
    public static final String TYPE_TIME_CORRECTION = "TIME_CORRECTION";

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";

    private int requestId;
    private int employeeId;

    // Common request information
    private String requestType;
    private String reason;
    private String requestStatus;
    private LocalDateTime dateSubmitted;
    private String adminRemarks;

    // Leave-specific information
    private String leaveType;
    private LocalDate startDate;
    private LocalDate endDate;

    // Overtime-specific information
    private LocalDate requestDate;
    private double overtimeHours;

    // Time-correction-specific information
    private LocalTime correctedTimeIn;
    private LocalTime correctedTimeOut;

    public EmployeeRequest() {
        this.requestStatus = STATUS_PENDING;
        this.dateSubmitted = LocalDateTime.now();
    }

    public int getRequestId() {
        return requestId;
    }

    public void setRequestId(int requestId) {
        this.requestId = requestId;
    }

    public int getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(int employeeId) {
        this.employeeId = employeeId;
    }

    public String getRequestType() {
        return requestType;
    }

    public void setRequestType(String requestType) {
        this.requestType = requestType;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getRequestStatus() {
        return requestStatus;
    }

    public void setRequestStatus(String requestStatus) {
        this.requestStatus = requestStatus;
    }

    public LocalDateTime getDateSubmitted() {
        return dateSubmitted;
    }

    public void setDateSubmitted(LocalDateTime dateSubmitted) {
        this.dateSubmitted = dateSubmitted;
    }

    public String getAdminRemarks() {
        return adminRemarks;
    }

    public void setAdminRemarks(String adminRemarks) {
        this.adminRemarks = adminRemarks;
    }

    public String getLeaveType() {
        return leaveType;
    }

    public void setLeaveType(String leaveType) {
        this.leaveType = leaveType;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    /** Date used by overtime and time-correction requests. */
    public LocalDate getRequestDate() {
        return requestDate;
    }

    public void setRequestDate(LocalDate requestDate) {
        this.requestDate = requestDate;
    }

    public double getOvertimeHours() {
        return overtimeHours;
    }

    public void setOvertimeHours(double overtimeHours) {
        this.overtimeHours = overtimeHours;
    }

    public LocalTime getCorrectedTimeIn() {
        return correctedTimeIn;
    }

    public void setCorrectedTimeIn(LocalTime correctedTimeIn) {
        this.correctedTimeIn = correctedTimeIn;
    }

    public LocalTime getCorrectedTimeOut() {
        return correctedTimeOut;
    }

    public void setCorrectedTimeOut(LocalTime correctedTimeOut) {
        this.correctedTimeOut = correctedTimeOut;
    }
}
