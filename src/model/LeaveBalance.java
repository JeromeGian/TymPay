package model;

public class LeaveBalance {
    private int leaveBalanceId;
    private int employeeId;
    private int leaveTypeId;
    private String leaveName;
    private String leavePeriod; // Annual or Per Event (Per Event rows are display-only entitlements)
    private double totalLeaveCredits;
    private double usedLeaveCredits;
    private double remainingLeaveCredits;
    private int leaveYear;
    private boolean balanceAvailable;
    private String availabilityNote;

    public LeaveBalance() {}

    public int getLeaveBalanceId() { return leaveBalanceId; }
    public void setLeaveBalanceId(int leaveBalanceId) { this.leaveBalanceId = leaveBalanceId; }

    public int getEmployeeId() { return employeeId; }
    public void setEmployeeId(int employeeId) { this.employeeId = employeeId; }

    public int getLeaveTypeId() { return leaveTypeId; }
    public void setLeaveTypeId(int leaveTypeId) { this.leaveTypeId = leaveTypeId; }

    public String getLeaveName() { return leaveName; }
    public void setLeaveName(String leaveName) { this.leaveName = leaveName; }

    public String getLeavePeriod() { return leavePeriod; }
    public void setLeavePeriod(String leavePeriod) { this.leavePeriod = leavePeriod; }

    public double getTotalLeaveCredits() { return totalLeaveCredits; }
    public void setTotalLeaveCredits(double totalLeaveCredits) { this.totalLeaveCredits = totalLeaveCredits; }

    public double getUsedLeaveCredits() { return usedLeaveCredits; }
    public void setUsedLeaveCredits(double usedLeaveCredits) { this.usedLeaveCredits = usedLeaveCredits; }

    public double getRemainingLeaveCredits() { return remainingLeaveCredits; }
    public void setRemainingLeaveCredits(double remainingLeaveCredits) { this.remainingLeaveCredits = remainingLeaveCredits; }

    public boolean isBalanceAvailable() { return balanceAvailable; }
    public void setBalanceAvailable(boolean balanceAvailable) { this.balanceAvailable = balanceAvailable; }
    public String getAvailabilityNote() { return availabilityNote; }
    public void setAvailabilityNote(String availabilityNote) { this.availabilityNote = availabilityNote; }

    public int getLeaveYear() { return leaveYear; }
    public void setLeaveYear(int leaveYear) { this.leaveYear = leaveYear; }
}
