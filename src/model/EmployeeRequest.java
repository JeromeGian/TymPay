package model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Model for Overtime and Time Correction requests in employee_requests.
 * Leave applications are stored in LeaveRequest/leave_requests. A few deprecated
 * accessors are retained to reduce breakage in older code during migration.
 */
public class EmployeeRequest {

    // Values match the request_type ENUM in the supplied SCHEMA.sql.
    public static final String TYPE_LEAVE = "Leave"; // legacy constant; leave uses LeaveRequestDAO
    public static final String TYPE_OVERTIME = "Overtime";
    public static final String TYPE_TIME_CORRECTION = "Time Correction";

    // Values match the request_status ENUM in the supplied SCHEMA.sql.
    public static final String STATUS_PENDING = "Pending";
    public static final String STATUS_APPROVED = "Approved";
    public static final String STATUS_REJECTED = "Rejected";

    private int requestId;
    private int employeeId;
    private String requestType;
    private String reason;
    private String requestStatus = STATUS_PENDING;

    private LocalDate requestDate;
    private double overtimeHours;
    private LocalTime correctedTimeIn;
    private LocalTime correctedTimeOut;

    private String reviewedBy; // string representation of system_users.user_id for compatibility
    private LocalDateTime reviewedAt;
    private String managerRemarks;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt; // retained for older code; not a column in the supplied schema

    // Legacy leave fields retained only for source compatibility. Leave DAO does not use them.
    private Integer leaveTypeId;
    private String leaveType;
    private LocalDate startDate;
    private LocalDate endDate;
    private String adminRemarks;
    private LocalDateTime dateSubmitted;

    public EmployeeRequest() {
        this.requestStatus = STATUS_PENDING;
        this.createdAt = LocalDateTime.now();
        this.dateSubmitted = this.createdAt;
    }

    public int getRequestId() { return requestId; }
    public void setRequestId(int requestId) { this.requestId = requestId; }

    public int getEmployeeId() { return employeeId; }
    public void setEmployeeId(int employeeId) { this.employeeId = employeeId; }

    public String getRequestType() { return requestType; }
    public void setRequestType(String requestType) { this.requestType = requestType; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getRequestStatus() { return requestStatus; }
    public void setRequestStatus(String requestStatus) { this.requestStatus = requestStatus; }

    public LocalDate getRequestDate() { return requestDate; }
    public void setRequestDate(LocalDate requestDate) { this.requestDate = requestDate; }

    public double getOvertimeHours() { return overtimeHours; }
    public void setOvertimeHours(double overtimeHours) { this.overtimeHours = overtimeHours; }

    public LocalTime getCorrectedTimeIn() { return correctedTimeIn; }
    public void setCorrectedTimeIn(LocalTime correctedTimeIn) { this.correctedTimeIn = correctedTimeIn; }

    public LocalTime getCorrectedTimeOut() { return correctedTimeOut; }
    public void setCorrectedTimeOut(LocalTime correctedTimeOut) { this.correctedTimeOut = correctedTimeOut; }

    public String getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }

    public Integer getReviewedById() {
        if (reviewedBy == null || reviewedBy.trim().isEmpty()) return null;
        try { return Integer.valueOf(reviewedBy); }
        catch (NumberFormatException ex) { return null; }
    }

    public void setReviewedById(Integer reviewedById) {
        this.reviewedBy = reviewedById == null ? null : reviewedById.toString();
    }

    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }

    public String getManagerRemarks() { return managerRemarks; }
    public void setManagerRemarks(String managerRemarks) { this.managerRemarks = managerRemarks; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
        this.dateSubmitted = createdAt;
    }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    // Legacy aliases. Do not use admin_remarks/date_submitted SQL columns; they are not in SCHEMA.sql.
    public String getAdminRemarks() { return adminRemarks != null ? adminRemarks : managerRemarks; }
    public void setAdminRemarks(String adminRemarks) { this.adminRemarks = adminRemarks; }
    public LocalDateTime getDateSubmitted() { return dateSubmitted != null ? dateSubmitted : createdAt; }
    public void setDateSubmitted(LocalDateTime dateSubmitted) {
        this.dateSubmitted = dateSubmitted;
        this.createdAt = dateSubmitted;
    }

    public Integer getLeaveTypeId() { return leaveTypeId; }
    public void setLeaveTypeId(Integer leaveTypeId) { this.leaveTypeId = leaveTypeId; }
    public String getLeaveType() { return leaveType; }
    public void setLeaveType(String leaveType) { this.leaveType = leaveType; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
}
