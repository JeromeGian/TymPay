-- =====================================================
-- TYMPAY: EMPLOYEE ATTENDANCE AND PAYROLL SYSTEM
-- Final matched database schema
-- MySQL 8.0+
-- =====================================================

-- WARNING: This deletes the existing database and its data.
DROP DATABASE IF EXISTS tympay_db;

CREATE DATABASE tympay_db
CHARACTER SET utf8mb4
COLLATE utf8mb4_unicode_ci;

USE tympay_db;

-- =====================================================
-- 0. SHIFTS (Matches Employee.shiftId & EmployeeDAO)
-- =====================================================

CREATE TABLE shifts (
    shift_id INT AUTO_INCREMENT PRIMARY KEY,
    shift_name VARCHAR(50) NOT NULL UNIQUE,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    grace_period_minutes INT NOT NULL DEFAULT 15,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_shifts_grace_nonneg
        CHECK (grace_period_minutes >= 0)
);


-- =====================================================
-- 1. EMPLOYEES
-- =====================================================

CREATE TABLE employees (
    employee_id INT AUTO_INCREMENT PRIMARY KEY,
    employee_code VARCHAR(30) NULL UNIQUE,
    first_name VARCHAR(50) NOT NULL,
    middle_name VARCHAR(50) NULL,
    last_name VARCHAR(50) NOT NULL,
    date_of_birth DATE NULL,
    contact_number VARCHAR(30) NULL,
    home_address VARCHAR(255) NULL,
    date_hired DATE NOT NULL,
    position VARCHAR(100) NULL,
    department VARCHAR(100) NULL,
    employment_status ENUM('Regular', 'Contractual')
        NOT NULL DEFAULT 'Regular',
    contract_start_date DATE NULL,
    contract_end_date DATE NULL,
    employee_status ENUM('Active', 'Inactive')
        NOT NULL DEFAULT 'Active',
    basic_salary DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    shift_id INT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT chk_employees_salary_nonneg
        CHECK (basic_salary >= 0.00),

    CONSTRAINT chk_employees_contract_dates
        CHECK (
            contract_start_date IS NULL
            OR contract_end_date IS NULL
            OR contract_end_date >= contract_start_date
        ),

    CONSTRAINT fk_employees_shift
        FOREIGN KEY (shift_id)
        REFERENCES shifts(shift_id)
        ON UPDATE CASCADE
        ON DELETE SET NULL
);

CREATE INDEX idx_employees_status ON employees (employee_status, employment_status);


-- =====================================================
-- 2. SYSTEM USERS & LOGIN COMPATIBILITY VIEW
-- =====================================================

CREATE TABLE system_users (
    user_id INT AUTO_INCREMENT PRIMARY KEY,
    employee_id INT NULL,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NULL,
    employee_pin_hash VARCHAR(255) NULL,
    user_role ENUM('Manager', 'Payroll Clerk', 'Employee')
        NOT NULL,
    account_status ENUM('Active', 'Inactive')
        NOT NULL DEFAULT 'Active',
    login_attempts INT NOT NULL DEFAULT 0,
    last_login DATETIME NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_system_users_attempts_nonneg
        CHECK (login_attempts >= 0),

    CONSTRAINT fk_system_users_employee
        FOREIGN KEY (employee_id)
        REFERENCES employees(employee_id)
        ON UPDATE CASCADE
        ON DELETE SET NULL
);

CREATE OR REPLACE VIEW users AS
SELECT
    user_id,
    employee_id,
    username,
    password_hash,
    employee_pin_hash AS pin_hash,
    user_role AS role,
    account_status,
    login_attempts AS failed_attempts,
    last_login,
    created_at
FROM system_users;


-- =====================================================
-- 2A. PASSWORD / EMPLOYEE PIN RESET REQUESTS
-- =====================================================
-- Stores account recovery requests submitted from the login screen.
-- Managers review requests before credentials are reset.

CREATE TABLE password_reset_requests (
    request_id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    submitted_email VARCHAR(254) NULL,
    request_status ENUM('Pending', 'Completed', 'Rejected')
        NOT NULL DEFAULT 'Pending',
    requested_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_by INT NULL,
    reviewed_at DATETIME NULL,
    manager_remarks VARCHAR(500) NULL,

    CONSTRAINT fk_password_reset_user
        FOREIGN KEY (user_id)
        REFERENCES system_users(user_id)
        ON UPDATE CASCADE
        ON DELETE CASCADE,

    CONSTRAINT fk_password_reset_reviewer
        FOREIGN KEY (reviewed_by)
        REFERENCES system_users(user_id)
        ON UPDATE CASCADE
        ON DELETE SET NULL
);

CREATE INDEX idx_password_reset_status_date
    ON password_reset_requests (request_status, requested_at);


-- =====================================================
-- 3. ATTENDANCE
-- =====================================================

CREATE TABLE attendance (
    attendance_id INT AUTO_INCREMENT PRIMARY KEY,
    employee_id INT NOT NULL,
    attendance_date DATE NOT NULL,
    time_in TIME NULL,
    time_out TIME NULL,
    total_hours DECIMAL(6,2) NOT NULL DEFAULT 0.00,
    total_working_hours DECIMAL(6,2) NOT NULL DEFAULT 0.00,
    overtime_hours DECIMAL(6,2) NOT NULL DEFAULT 0.00,
    late_minutes INT NOT NULL DEFAULT 0,
    attendance_status ENUM(
        'Present',
        'Absent',
        'Late',
        'On Leave',
        'Half Day'
    ) NOT NULL DEFAULT 'Present',
    remarks VARCHAR(255) NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_employee_attendance
        UNIQUE (employee_id, attendance_date),

    CONSTRAINT chk_attendance_hours_nonneg
        CHECK (
            total_hours >= 0.00
            AND total_working_hours >= 0.00
            AND overtime_hours >= 0.00
            AND late_minutes >= 0
        ),

    CONSTRAINT fk_attendance_employee
        FOREIGN KEY (employee_id)
        REFERENCES employees(employee_id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT
);

CREATE INDEX idx_attendance_date_status ON attendance (attendance_date, attendance_status);


-- =====================================================
-- 4. LEAVE TYPES
-- =====================================================

CREATE TABLE leave_types (
    leave_type_id INT AUTO_INCREMENT PRIMARY KEY,
    leave_code VARCHAR(10) NOT NULL UNIQUE,
    leave_name VARCHAR(100) NOT NULL UNIQUE,
    total_days DECIMAL(6,2) NOT NULL DEFAULT 0.00,
    leave_period ENUM('Annual', 'Per Event')
        NOT NULL DEFAULT 'Annual',
    description VARCHAR(255) NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_leave_types_days_nonneg
        CHECK (total_days >= 0.00)
);


-- =====================================================
-- 5. LEAVE BALANCES
-- =====================================================

CREATE TABLE leave_balances (
    leave_balance_id INT AUTO_INCREMENT PRIMARY KEY,
    employee_id INT NOT NULL,
    leave_type_id INT NOT NULL,
    leave_year YEAR NOT NULL,
    total_leave_credits DECIMAL(6,2) NOT NULL DEFAULT 0.00,
    used_leave_credits DECIMAL(6,2) NOT NULL DEFAULT 0.00,
    remaining_leave_credits DECIMAL(6,2)
        GENERATED ALWAYS AS (total_leave_credits - used_leave_credits) STORED,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT uq_employee_leave_year
        UNIQUE (employee_id, leave_type_id, leave_year),

    CONSTRAINT chk_leave_balances_credits
        CHECK (
            total_leave_credits >= 0.00
            AND used_leave_credits >= 0.00
            AND used_leave_credits <= total_leave_credits
        ),

    CONSTRAINT fk_leave_balances_employee
        FOREIGN KEY (employee_id)
        REFERENCES employees(employee_id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT,

    CONSTRAINT fk_leave_balances_type
        FOREIGN KEY (leave_type_id)
        REFERENCES leave_types(leave_type_id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT
);


-- =====================================================
-- 6. EMPLOYEE REQUESTS
-- =====================================================

CREATE TABLE employee_requests (
    request_id INT AUTO_INCREMENT PRIMARY KEY,
    employee_id INT NOT NULL,
    request_type ENUM(
        'Leave',
        'Overtime',
        'Time Correction'
    ) NOT NULL,
    leave_type_id INT NULL,
    request_date DATE NULL,
    start_date DATE NULL,
    end_date DATE NULL,
    overtime_hours DECIMAL(6,2) NOT NULL DEFAULT 0.00,
    corrected_time_in TIME NULL,
    corrected_time_out TIME NULL,
    reason TEXT NULL,
    request_status ENUM(
        'Pending',
        'Approved',
        'Rejected'
    ) NOT NULL DEFAULT 'Pending',
    reviewed_by INT NULL,
    reviewed_at DATETIME NULL,
    manager_remarks TEXT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_employee_requests_dates
        CHECK (
            start_date IS NULL
            OR end_date IS NULL
            OR end_date >= start_date
        ),

    CONSTRAINT chk_employee_requests_ot_nonneg
        CHECK (overtime_hours >= 0.00),

    CONSTRAINT fk_employee_requests_employee
        FOREIGN KEY (employee_id)
        REFERENCES employees(employee_id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT,

    CONSTRAINT fk_employee_requests_leave_type
        FOREIGN KEY (leave_type_id)
        REFERENCES leave_types(leave_type_id)
        ON UPDATE CASCADE
        ON DELETE SET NULL,

    CONSTRAINT fk_employee_requests_reviewer
        FOREIGN KEY (reviewed_by)
        REFERENCES system_users(user_id)
        ON UPDATE CASCADE
        ON DELETE SET NULL
);

CREATE INDEX idx_employee_requests_status ON employee_requests (request_status, request_type);


-- =====================================================
-- 7. LEAVE REQUESTS
-- =====================================================

CREATE TABLE leave_requests (
    leave_request_id INT AUTO_INCREMENT PRIMARY KEY,
    employee_id INT NOT NULL,
    leave_type_id INT NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    total_days DECIMAL(6,2) NOT NULL,
    reason TEXT NULL,
    request_status ENUM(
        'Pending',
        'Approved',
        'Rejected',
        'Cancelled'
    ) NOT NULL DEFAULT 'Pending',
    reviewed_by INT NULL,
    reviewed_at DATETIME NULL,
    manager_remarks TEXT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_leave_requests_dates
        CHECK (end_date >= start_date),

    CONSTRAINT chk_leave_requests_days_pos
        CHECK (total_days > 0.00),

    CONSTRAINT fk_leave_requests_employee
        FOREIGN KEY (employee_id)
        REFERENCES employees(employee_id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT,

    CONSTRAINT fk_leave_requests_type
        FOREIGN KEY (leave_type_id)
        REFERENCES leave_types(leave_type_id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT,

    CONSTRAINT fk_leave_requests_reviewer
        FOREIGN KEY (reviewed_by)
        REFERENCES system_users(user_id)
        ON UPDATE CASCADE
        ON DELETE SET NULL
);

CREATE INDEX idx_leave_requests_status ON leave_requests (request_status, start_date);


-- =====================================================
-- 8. LEAVE DOCUMENTS
-- =====================================================

CREATE TABLE leave_documents (
    document_id INT AUTO_INCREMENT PRIMARY KEY,
    leave_request_id INT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_path VARCHAR(500) NOT NULL,
    uploaded_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_leave_documents_request
        FOREIGN KEY (leave_request_id)
        REFERENCES leave_requests(leave_request_id)
        ON UPDATE CASCADE
        ON DELETE CASCADE
);


-- =====================================================
-- 9. PAYROLL (Aligned with PayrollDAO & EmployeePayslipDAO)
-- =====================================================

CREATE TABLE payroll (
    payroll_id INT AUTO_INCREMENT PRIMARY KEY,
    employee_id INT NOT NULL,
    pay_period_start DATE NOT NULL,
    pay_period_end DATE NOT NULL,
    basic_pay DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    overtime_pay DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    gross_pay DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total_deductions DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    net_pay DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    payroll_status ENUM(
        'Draft',
        'Processed',
        'Released'
    ) NOT NULL DEFAULT 'Draft',
    processed_by INT NULL,
    processed_at DATETIME NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_employee_payroll_period
        UNIQUE (employee_id, pay_period_start, pay_period_end),

    CONSTRAINT chk_payroll_dates
        CHECK (pay_period_end >= pay_period_start),

    CONSTRAINT chk_payroll_amounts_nonneg
        CHECK (
            basic_pay >= 0.00
            AND overtime_pay >= 0.00
            AND gross_pay >= 0.00
            AND total_deductions >= 0.00
            AND net_pay >= 0.00
        ),

    CONSTRAINT fk_payroll_employee
        FOREIGN KEY (employee_id)
        REFERENCES employees(employee_id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT,

    CONSTRAINT fk_payroll_processor
        FOREIGN KEY (processed_by)
        REFERENCES system_users(user_id)
        ON UPDATE CASCADE
        ON DELETE SET NULL
);


-- =====================================================
-- 10. PAYROLL DEDUCTIONS
-- =====================================================

CREATE TABLE payroll_deductions (
    deduction_id INT AUTO_INCREMENT PRIMARY KEY,
    payroll_id INT NOT NULL,
    deduction_name VARCHAR(100) NOT NULL,
    deduction_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    description VARCHAR(255) NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_payroll_deductions_amount_nonneg
        CHECK (deduction_amount >= 0.00),

    CONSTRAINT fk_payroll_deductions_payroll
        FOREIGN KEY (payroll_id)
        REFERENCES payroll(payroll_id)
        ON UPDATE CASCADE
        ON DELETE CASCADE
);


-- =====================================================
-- 11. PAYSLIPS
-- =====================================================

CREATE TABLE payslips (
    payslip_id INT AUTO_INCREMENT PRIMARY KEY,
    payroll_id INT NOT NULL UNIQUE,
    payslip_number VARCHAR(50) NOT NULL UNIQUE,
    generated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    file_path VARCHAR(500) NULL,

    CONSTRAINT fk_payslips_payroll
        FOREIGN KEY (payroll_id)
        REFERENCES payroll(payroll_id)
        ON UPDATE CASCADE
        ON DELETE CASCADE
);


-- =====================================================
-- 12. SESSIONS
-- =====================================================

CREATE TABLE sessions (
    session_id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    login_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    logout_time DATETIME NULL,
    session_status ENUM(
        'Active',
        'Ended'
    ) NOT NULL DEFAULT 'Active',

    CONSTRAINT fk_sessions_user
        FOREIGN KEY (user_id)
        REFERENCES system_users(user_id)
        ON UPDATE CASCADE
        ON DELETE CASCADE
);


-- =====================================================
-- 13. DATABASE BACKUPS
-- =====================================================

CREATE TABLE database_backups (
    backup_id INT AUTO_INCREMENT PRIMARY KEY,
    backup_name VARCHAR(255) NOT NULL,
    backup_path VARCHAR(500) NOT NULL,
    backup_date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    backup_status ENUM(
        'Successful',
        'Failed'
    ) NOT NULL DEFAULT 'Successful',
    created_by INT NULL,

    CONSTRAINT fk_backups_user
        FOREIGN KEY (created_by)
        REFERENCES system_users(user_id)
        ON UPDATE CASCADE
        ON DELETE SET NULL
);


-- =====================================================
-- 14. FAQS
-- =====================================================

CREATE TABLE faqs (
    faq_id INT AUTO_INCREMENT PRIMARY KEY,
    question TEXT NOT NULL,
    answer TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP
);


-- =====================================================
-- 15. USER GUIDES
-- =====================================================

CREATE TABLE user_guides (
    guide_id INT AUTO_INCREMENT PRIMARY KEY,
    guide_title VARCHAR(150) NOT NULL,
    guide_description TEXT NULL,
    file_path VARCHAR(500) NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP
);


-- =====================================================
-- 16. SUPPORT CONTACTS
-- =====================================================

CREATE TABLE support_contacts (
    support_id INT AUTO_INCREMENT PRIMARY KEY,
    contact_name VARCHAR(100) NOT NULL,
    contact_email VARCHAR(150) NULL,
    contact_number VARCHAR(30) NULL,
    support_description TEXT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);


-- =====================================================
-- DEFAULT SHIFT & SAMPLE EMPLOYEE RECORDS
-- =====================================================

INSERT INTO shifts (shift_name, start_time, end_time, grace_period_minutes)
VALUES ('Standard Day Shift', '09:00:00', '17:00:00', 15);

INSERT INTO employees (
    employee_id,
    employee_code,
    first_name,
    middle_name,
    last_name,
    date_hired,
    employment_status,
    employee_status,
    shift_id
)
VALUES
(1, 'EMP-2601', 'Beatrice', 'Gayle', 'Tadina', '2026-01-01', 'Regular', 'Active', 1),
(2, 'EMP-2602', 'Jerome', 'Gian', 'Lambio', '2026-01-03', 'Regular', 'Active', 1);


-- =====================================================
-- EXACTLY 10 LEAVE TYPES
-- =====================================================

INSERT INTO leave_types (
    leave_code,
    leave_name,
    total_days,
    leave_period,
    description
)
VALUES
('SIL', 'Service Incentive', 5.00, 'Annual', 'Service Incentive Leave'),
('EL', 'Emergency', 3.00, 'Annual', 'Emergency Leave'),
('VL', 'Vacation', 15.00, 'Annual', 'Vacation Leave'),
('SL', 'Sick', 15.00, 'Annual', 'Sick Leave'),
('ML', 'Maternity', 105.00, 'Per Event', 'Maternity Leave'),
('PL', 'Paternity', 7.00, 'Per Event', 'Paternity Leave'),
('SPL', 'Solo Parent', 7.00, 'Annual', 'Solo Parent Leave'),
('SLW', 'Special Leave for Women', 30.00, 'Per Event', 'Special Leave for Women'),
('VAWC', 'VAWC', 10.00, 'Per Event', 'Violence Against Women and Their Children Leave'),
('ADL', 'Adoption', 60.00, 'Per Event', 'Adoption Leave');


-- =====================================================
-- INITIAL ANNUAL LEAVE BALANCES FOR SEEDED EMPLOYEES
-- =====================================================
-- Per Event leave types are intentionally excluded here.
-- Their credits depend on eligibility and a qualifying event.
INSERT INTO leave_balances (
    employee_id,
    leave_type_id,
    leave_year,
    total_leave_credits,
    used_leave_credits
)
SELECT
    e.employee_id,
    lt.leave_type_id,
    YEAR(CURDATE()),
    lt.total_days,
    0.00
FROM employees e
CROSS JOIN leave_types lt
WHERE lt.leave_period = 'Annual';


-- =====================================================
-- SAMPLE SYSTEM USERS
-- =====================================================

INSERT INTO system_users (
    employee_id,
    username,
    password_hash,
    employee_pin_hash,
    user_role,
    account_status
)
VALUES
(
    NULL,
    'MNG-0001',
    '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9',
    NULL,
    'Manager',
    'Active'
),
(
    NULL,
    'PRC-0001',
    '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9',
    NULL,
    'Payroll Clerk',
    'Active'
),
(
    1,
    'EMP-2601',
    '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9',
    '03ac674216f3e15c761ee1a5e255f067953623c8b388b4459e13f978d7c846f4',
    'Employee',
    'Active'
),
(
    2,
    'EMP-2602',
    '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9',
    'c57a5df4f97ed6914116e5fd1348406064834f22503d890eb571af442ac4b4c3',
    'Employee',
    'Active'
);