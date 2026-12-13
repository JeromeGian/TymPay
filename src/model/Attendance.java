package model;

import java.sql.Date;
import java.sql.Time;

public class Attendance {
    private int attendanceId;
    private int employeeId;
    private Date attendanceDate;
    private Time timeIn;
    private Time timeOut;
    private double totalWorkingHours;
    private double totalHours;
    private double overtimeHours;
    private double approvedOvertimeHours;
    private int lateMinutes;
    private String attendanceStatus;
    private String employeeName; // from the employees table (for manager screens)

    public Attendance() {}

    public int getAttendanceId() { return attendanceId; }
    public void setAttendanceId(int attendanceId) { this.attendanceId = attendanceId; }

    public int getEmployeeId() { return employeeId; }
    public void setEmployeeId(int employeeId) { this.employeeId = employeeId; }

    public Date getAttendanceDate() { return attendanceDate; }
    public void setAttendanceDate(Date attendanceDate) { this.attendanceDate = attendanceDate; }

    public Time getTimeIn() { return timeIn; }
    public void setTimeIn(Time timeIn) { this.timeIn = timeIn; }

    public Time getTimeOut() { return timeOut; }
    public void setTimeOut(Time timeOut) { this.timeOut = timeOut; }

    public double getTotalWorkingHours() { return totalWorkingHours; }
    public void setTotalWorkingHours(double totalWorkingHours) { this.totalWorkingHours = totalWorkingHours; }

    public double getTotalHours() { return totalHours; }
    public void setTotalHours(double totalHours) { this.totalHours = totalHours; }

    public double getOvertimeHours() { return overtimeHours; }
    public void setOvertimeHours(double overtimeHours) { this.overtimeHours = overtimeHours; }
    public double getApprovedOvertimeHours() { return approvedOvertimeHours; }
    public void setApprovedOvertimeHours(double approvedOvertimeHours) { this.approvedOvertimeHours = approvedOvertimeHours; }

    public int getLateMinutes() { return lateMinutes; }
    public void setLateMinutes(int lateMinutes) { this.lateMinutes = lateMinutes; }

    public String getAttendanceStatus() { return attendanceStatus; }
    public void setAttendanceStatus(String attendanceStatus) { this.attendanceStatus = attendanceStatus; }

    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
}
