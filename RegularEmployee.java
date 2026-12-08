package model;

/**
 * Represents an employee with regular employment status.
 */
public class RegularEmployee extends Employee {

    public RegularEmployee() {
        setEmploymentStatus(SystemConstants.EMPLOYMENT_REGULAR);
    }
}
