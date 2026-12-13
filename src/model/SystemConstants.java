package model;

public class SystemConstants {

	
    public static final int GRACE_PERIOD_MINUTES = 15;
    public static final int MAX_LOGIN_ATTEMPTS = 5;
    public static final int SESSION_TIMEOUT_MINUTES = 10;

    // roles
    public static final String ROLE_MANAGER = "Manager";
    public static final String ROLE_PAYROLL_CLERK = "Payroll Clerk";
    public static final String ROLE_EMPLOYEE = "Employee";

    // attendance status
    public static final String STATUS_PRESENT = "Present";
    public static final String STATUS_LATE = "Late";
    public static final String STATUS_ABSENT = "Absent";
    public static final String STATUS_ON_LEAVE = "On Leave";

    // employment
    public static final String EMPLOYMENT_REGULAR = "Regular";
    public static final String EMPLOYMENT_CONTRACTUAL = "Contractual";

    // account
    public static final String ACCOUNT_ACTIVE = "Active";
    public static final String ACCOUNT_INACTIVE = "Inactive";

    // request status
    public static final String REQUEST_PENDING = "Pending";
    public static final String REQUEST_APPROVED = "Approved";
    public static final String REQUEST_REJECTED = "Rejected";

    // shift 
    public static final String SHIFT_START = "09:00:00";
    public static final String SHIFT_END = "17:00:00";

    // Default unpaid meal break. Adjust these values in one place if company policy differs.
    public static final String LUNCH_BREAK_START = "12:00:00";
    public static final String LUNCH_BREAK_END = "13:00:00";

    
    // leave constants
    public static final int SIL_DAYS = 5;
    public static final int MATERNITY_LEAVE_DAYS = 105;
    public static final int PATERNITY_LEAVE_DAYS = 7;
    public static final int SOLO_PARENT_LEAVE_DAYS = 7;
    public static final int SLW_DAYS = 30;
    public static final int VAWC_DAYS = 10;
    public static final int ADOPTION_LEAVE_DAYS = 60;
    public static final int VL_DAYS = 15;
    public static final int SL_DAYS = 15;
    public static final int EL_DAYS = 3;
    
    // request type constants
    public static final String LEAVE_REQUEST = "Leave";
    public static final String OVERTIME_REQUEST = "Overtime";
    public static final String CORRECTION_REQUEST = "Time Correction";
}
