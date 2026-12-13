package model;

import java.math.BigDecimal;
import java.time.LocalDate;

public class Employee {

    private int employeeId;
    private String employeeCode;

    //------------------ Personal Info ------------------
    private String firstName;
    private String middleName;
    private String lastName;
    private String sex; // Male or Female, as selected in the employee form
    private LocalDate dateOfBirth;
    private String contactNumber;
    private String homeAddress;

    //------------------ Employment Info ------------------
    private LocalDate dateHired;
    private LocalDate contractStartDate;
    private LocalDate contractEndDate;
    private String position;
    private String department;
    private String employmentStatus;
    private String employeeStatus;
    private BigDecimal basicSalary;
    private Integer shiftId;

    public Employee() {}

    //------------------ Employee ID ------------------
    public int getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(int employeeId) {
        this.employeeId = employeeId;
    }

    //------------------ Employee Code ------------------
    public String getEmployeeCode() {
        return employeeCode;
    }

    public void setEmployeeCode(String employeeCode) {
        this.employeeCode = employeeCode;
    }

    //------------------ Personal Info ------------------
    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getMiddleName() {
        return middleName;
    }

    public void setMiddleName(String middleName) {
        this.middleName = middleName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getSex() {
        return sex;
    }

    public void setSex(String sex) {
        this.sex = sex;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public void setContactNumber(String contactNumber) {
        this.contactNumber = contactNumber;
    }

    public String getHomeAddress() {
        return homeAddress;
    }

    public void setHomeAddress(String homeAddress) {
        this.homeAddress = homeAddress;
    }

    //------------------ Employment Info ------------------
    public LocalDate getDateHired() {
        return dateHired;
    }

    public void setDateHired(LocalDate dateHired) {
        this.dateHired = dateHired;
    }

    public LocalDate getContractStartDate() {
        return contractStartDate;
    }

    public void setContractStartDate(LocalDate contractStartDate) {
        this.contractStartDate = contractStartDate;
    }

    public LocalDate getContractEndDate() {
        return contractEndDate;
    }

    public void setContractEndDate(LocalDate contractEndDate) {
        this.contractEndDate = contractEndDate;
    }

    public String getPosition() {
        return position;
    }

    public void setPosition(String position) {
        this.position = position;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public String getEmploymentStatus() {
        return employmentStatus;
    }

    public void setEmploymentStatus(String employmentStatus) {
        this.employmentStatus = employmentStatus;
    }

    public String getEmployeeStatus() {
        return employeeStatus;
    }

    public void setEmployeeStatus(String employeeStatus) {
        this.employeeStatus = employeeStatus;
    }

    public BigDecimal getBasicSalary() {
        return basicSalary;
    }

    public void setBasicSalary(BigDecimal basicSalary) {
        this.basicSalary = basicSalary;
    }

    public Integer getShiftId() {
        return shiftId;
    }

    public void setShiftId(Integer shiftId) {
        this.shiftId = shiftId;
    }

    //------------------ Full Name ------------------
    public String getFullName() {
        String middle = (middleName == null || middleName.trim().isEmpty())
                ? ""
                : " " + middleName;

        return firstName + middle + " " + lastName;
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
