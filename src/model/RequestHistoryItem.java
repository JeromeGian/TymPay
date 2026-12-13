package model;

import java.time.LocalDateTime;

/** Small display model that combines LeaveRequest and EmployeeRequest history. */
public class RequestHistoryItem {

    private int requestId;
    private String requestType;
    private String title;
    private String summary;
    private String requestStatus;
    private LocalDateTime createdAt;

    public RequestHistoryItem() {
    }

    public RequestHistoryItem(int requestId, String requestType, String title,
                              String summary, String requestStatus,
                              LocalDateTime createdAt) {
        this.requestId = requestId;
        this.requestType = requestType;
        this.title = title;
        this.summary = summary;
        this.requestStatus = requestStatus;
        this.createdAt = createdAt;
    }

    public int getRequestId() { return requestId; }
    public void setRequestId(int requestId) { this.requestId = requestId; }

    public String getRequestType() { return requestType; }
    public void setRequestType(String requestType) { this.requestType = requestType; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }

    public String getRequestStatus() { return requestStatus; }
    public void setRequestStatus(String requestStatus) { this.requestStatus = requestStatus; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
