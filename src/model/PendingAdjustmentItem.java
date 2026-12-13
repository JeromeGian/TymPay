package model;

import java.time.LocalDateTime;

/**
 * UI-ready item representing a pending Leave, Overtime, or Time Correction
 * request in the Manager Attendance Adjustments panel.
 */
public class PendingAdjustmentItem {

    public static final String SOURCE_EMPLOYEE_REQUEST = "EMPLOYEE_REQUEST";
    public static final String SOURCE_LEAVE_REQUEST = "LEAVE_REQUEST";

    private final int id;
    private final String sourceTable;
    private final int employeeId;
    private final String employeeName;
    private final String requestType;
    private final String summaryLine;
    private final String detailText;
    private final String reason;
    private final LocalDateTime createdAt;

    public PendingAdjustmentItem(int id, String sourceTable, int employeeId,
                                 String employeeName, String requestType,
                                 String summaryLine, String detailText,
                                 String reason, LocalDateTime createdAt) {
        this.id = id;
        this.sourceTable = sourceTable;
        this.employeeId = employeeId;
        this.employeeName = employeeName;
        this.requestType = requestType;
        this.summaryLine = summaryLine;
        this.detailText = detailText;
        this.reason = reason;
        this.createdAt = createdAt;
    }

    public int getId() { return id; }
    public String getSourceTable() { return sourceTable; }
    public int getEmployeeId() { return employeeId; }
    public String getEmployeeName() { return employeeName; }
    public String getRequestType() { return requestType; }
    public String getSummaryLine() { return summaryLine; }
    public String getDetailText() { return detailText; }
    public String getReason() { return reason; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}