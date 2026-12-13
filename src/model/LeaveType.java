
package model;

public class LeaveType {

    private int leaveTypeId;
    private String leaveCode;
    private String leaveName;
    private double totalDays;
    private String leavePeriod;
    private String eligibleSex = "Any";
    private String dayCountRule = "WORKING_DAYS";
    private String eligibilityNote;
    private boolean requiresManagerVerification;
    private String description;

    public LeaveType() {
    }

    public int getLeaveTypeId() {
        return leaveTypeId;
    }

    public void setLeaveTypeId(int leaveTypeId) {
        this.leaveTypeId = leaveTypeId;
    }

    public String getLeaveCode() {
        return leaveCode;
    }

    public void setLeaveCode(String leaveCode) {
        this.leaveCode = leaveCode;
    }

    public String getLeaveName() {
        return leaveName;
    }

    public void setLeaveName(String leaveName) {
        this.leaveName = leaveName;
    }

    public double getTotalDays() {
        return totalDays;
    }

    public void setTotalDays(double totalDays) {
        this.totalDays = totalDays;
    }

    public String getLeavePeriod() {
        return leavePeriod;
    }

    public void setLeavePeriod(String leavePeriod) {
        this.leavePeriod = leavePeriod;
    }

    public String getEligibleSex() {
        return eligibleSex;
    }

    public void setEligibleSex(String eligibleSex) {
        this.eligibleSex = eligibleSex;
    }

    public String getDayCountRule() { return dayCountRule; }
    public void setDayCountRule(String dayCountRule) { this.dayCountRule = dayCountRule; }
    public String getEligibilityNote() { return eligibilityNote; }
    public void setEligibilityNote(String eligibilityNote) { this.eligibilityNote = eligibilityNote; }
    public boolean isRequiresManagerVerification() { return requiresManagerVerification; }
    public void setRequiresManagerVerification(boolean requiresManagerVerification) { this.requiresManagerVerification = requiresManagerVerification; }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
