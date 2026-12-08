package model;

public class Employee {
    private int employeeId;
    private String firstName;
    private String middleName;
    private String lastName;
    private String employmentStatus;
    private String employeeStatus;

    public Employee() {}

    public int getEmployeeId() { return employeeId; }
    public void setEmployeeId(int employeeId) { this.employeeId = employeeId; }

    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }

    public String getMiddleName() { return middleName; }
    public void setMiddleName(String middleName) { this.middleName = middleName; }

    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }

    public String getEmploymentStatus() { return employmentStatus; }
    public void setEmploymentStatus(String employmentStatus) { this.employmentStatus = employmentStatus; }

    public String getEmployeeStatus() { return employeeStatus; }
    public void setEmployeeStatus(String employeeStatus) { this.employeeStatus = employeeStatus; }

    public String getFullName() {
        return firstName + " " + lastName;
    }

    public static class RegularEmployee extends Employee {
        public RegularEmployee() {
            setEmploymentStatus(SystemConstants.EMPLOYMENT_REGULAR);
        }
    }

    public static class ContractualEmployee extends Employee {
        public ContractualEmployee() {
            setEmploymentStatus(SystemConstants.EMPLOYMENT_CONTRACTUAL);
        }
    }
}
