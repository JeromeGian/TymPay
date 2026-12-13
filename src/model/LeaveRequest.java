package model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;

/** Model for leave applications stored in leave_requests. */
public class LeaveRequest {

    public static final String STATUS_PENDING = "Pending";
    public static final String STATUS_APPROVED = "Approved";
    public static final String STATUS_REJECTED = "Rejected";
    public static final String STATUS_CANCELLED = "Cancelled";

    private int leaveRequestId;
    private int employeeId;
    private int leaveTypeId;
    private String leaveTypeName;
    private String leavePeriod;
    private BigDecimal leaveEntitlementDays;
    private LocalDate startDate;
    private LocalDate endDate;
    private BigDecimal totalDays;
    private String qualifyingEventReference;
    private String reason;
    private String requestStatus = STATUS_PENDING;
    private String reviewedBy; // string representation retained for compatibility
    private LocalDateTime reviewedAt;
    private String managerRemarks;
    private LocalDateTime createdAt;

    public int getLeaveRequestId() { return leaveRequestId; }
    public void setLeaveRequestId(int leaveRequestId) { this.leaveRequestId = leaveRequestId; }

    public int getEmployeeId() { return employeeId; }
    public void setEmployeeId(int employeeId) { this.employeeId = employeeId; }

    public int getLeaveTypeId() { return leaveTypeId; }
    public void setLeaveTypeId(int leaveTypeId) { this.leaveTypeId = leaveTypeId; }

    public String getLeaveTypeName() { return leaveTypeName; }
    public void setLeaveTypeName(String leaveTypeName) { this.leaveTypeName = leaveTypeName; }

    public String getLeavePeriod() { return leavePeriod; }
    public void setLeavePeriod(String leavePeriod) { this.leavePeriod = leavePeriod; }

    public BigDecimal getLeaveEntitlementDays() { return leaveEntitlementDays; }
    public void setLeaveEntitlementDays(BigDecimal leaveEntitlementDays) {
        this.leaveEntitlementDays = leaveEntitlementDays;
    }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    public BigDecimal getTotalDays() { return totalDays; }
    public void setTotalDays(BigDecimal totalDays) { this.totalDays = totalDays; }

    public String getQualifyingEventReference() { return qualifyingEventReference; }
    public void setQualifyingEventReference(String qualifyingEventReference) { this.qualifyingEventReference = qualifyingEventReference; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getRequestStatus() { return requestStatus; }
    public void setRequestStatus(String requestStatus) { this.requestStatus = requestStatus; }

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

    /** Backward-compatible aliases for older code. */
    public String getRemarks() { return managerRemarks; }
    public void setRemarks(String remarks) { this.managerRemarks = remarks; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
