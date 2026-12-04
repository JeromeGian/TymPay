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

    // TODO: leave constants (SIL_DAYS, MATERNITY_LEAVE_DAYS, etc)
    // TODO: request type constants
}
