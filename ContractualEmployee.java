package model;

/**
 * Represents an employee with contractual employment status.
 */
public class ContractualEmployee extends Employee {

    public ContractualEmployee() {
        setEmploymentStatus(SystemConstants.EMPLOYMENT_CONTRACTUAL);
    }
}
