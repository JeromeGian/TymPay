
-- TYMPAY DATABASE - COMPLETE CORRECTED SCHEMA
-- MySQL 8.0+

DROP DATABASE IF EXISTS tympay_db;

CREATE DATABASE tympay_db
CHARACTER SET utf8mb4
COLLATE utf8mb4_unicode_ci;

USE tympay_db;

-- 1. SHIFTS

CREATE TABLE shifts (
    shift_id INT AUTO_INCREMENT PRIMARY KEY,
    shift_name VARCHAR(100) NOT NULL UNIQUE,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    grace_period_minutes INT NOT NULL DEFAULT 15
);

-- 2. EMPLOYEES

CREATE TABLE employees (
    employee_id INT AUTO_INCREMENT PRIMARY KEY,
    employee_code VARCHAR(30) UNIQUE,
    first_name VARCHAR(100) NOT NULL,
    middle_name VARCHAR(100) NULL,
    last_name VARCHAR(100) NOT NULL,
    date_of_birth DATE NULL,
    contact_number VARCHAR(30) NULL,
    home_address TEXT NULL,
    date_hired DATE NOT NULL,
    position VARCHAR(100) NULL,
    department VARCHAR(100) NULL,
    employment_status VARCHAR(30) NOT NULL DEFAULT 'Regular',
    employee_status VARCHAR(30) NOT NULL DEFAULT 'Active',
    basic_salary DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    shift_id INT NULL,

    CONSTRAINT chk_employee_employment_status
        CHECK (employment_status IN ('Regular', 'Contractual')),

    CONSTRAINT chk_employee_status
        CHECK (employee_status IN ('Active', 'Inactive')),

    CONSTRAINT fk_employees_shift
        FOREIGN KEY (shift_id)
        REFERENCES shifts(shift_id)
        ON UPDATE CASCADE
        ON DELETE SET NULL
);

-- 3. SYSTEM USERS

CREATE TABLE system_users (
    user_id VARCHAR(30) PRIMARY KEY,
    employee_id INT NULL UNIQUE,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NULL,
    employee_pin_hash VARCHAR(255) NULL,
    user_role VARCHAR(30) NOT NULL,
    account_status VARCHAR(20) NOT NULL DEFAULT 'Active',
    login_attempts INT NOT NULL DEFAULT 0,
    last_login DATETIME NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_system_user_role
        CHECK (user_role IN ('Manager', 'Payroll Clerk', 'Employee')),

    CONSTRAINT chk_system_user_status
        CHECK (account_status IN ('Active', 'Inactive')),

    CONSTRAINT fk_system_users_employee
        FOREIGN KEY (employee_id)
        REFERENCES employees(employee_id)
        ON UPDATE CASCADE
        ON DELETE SET NULL
);

-- 4. ATTENDANCE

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
    attendance_status VARCHAR(30) NOT NULL DEFAULT 'Present',
    remarks VARCHAR(255) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT uq_attendance_employee_date
        UNIQUE (employee_id, attendance_date),

    CONSTRAINT fk_attendance_employee
        FOREIGN KEY (employee_id)
        REFERENCES employees(employee_id)
        ON UPDATE CASCADE
        ON DELETE CASCADE
);

-- 5. LEAVE TYPES

CREATE TABLE leave_types (
    leave_type_id INT AUTO_INCREMENT PRIMARY KEY,
    leave_code VARCHAR(20) NOT NULL UNIQUE,
    leave_name VARCHAR(100) NOT NULL UNIQUE,
    total_days DECIMAL(6,2) NOT NULL DEFAULT 0.00,
    leave_period VARCHAR(30) NOT NULL DEFAULT 'Annual',
    description TEXT NULL
);

-- 6. LEAVE BALANCES

CREATE TABLE leave_balances (
    leave_balance_id INT AUTO_INCREMENT PRIMARY KEY,
    employee_id INT NOT NULL,
    leave_type_id INT NOT NULL,
    leave_year YEAR NOT NULL,
    total_leave_credits DECIMAL(6,2) NOT NULL DEFAULT 0.00,
    used_leave_credits DECIMAL(6,2) NOT NULL DEFAULT 0.00,
    remaining_leave_credits DECIMAL(6,2)
        GENERATED ALWAYS AS
        (total_leave_credits - used_leave_credits) STORED,

    CONSTRAINT uq_leave_balance
        UNIQUE (employee_id, leave_type_id, leave_year),

    CONSTRAINT fk_leave_balances_employee
        FOREIGN KEY (employee_id)
        REFERENCES employees(employee_id)
        ON UPDATE CASCADE
        ON DELETE CASCADE,

    CONSTRAINT fk_leave_balances_type
        FOREIGN KEY (leave_type_id)
        REFERENCES leave_types(leave_type_id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT
);

-- 7. EMPLOYEE REQUESTS

CREATE TABLE employee_requests (
    request_id INT AUTO_INCREMENT PRIMARY KEY,
    employee_id INT NOT NULL,
    request_type VARCHAR(30) NOT NULL,
    leave_type_id INT NULL,
    leave_type VARCHAR(100) NULL,
    request_date DATE NULL,
    start_date DATE NULL,
    end_date DATE NULL,
    overtime_hours DECIMAL(6,2) NULL,
    corrected_time_in TIME NULL,
    corrected_time_out TIME NULL,
    reason TEXT NOT NULL,
    request_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    reviewed_by VARCHAR(30) NULL,
    reviewed_at DATETIME NULL,
    admin_remarks TEXT NULL,
    manager_remarks TEXT NULL,
    date_submitted DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_employee_requests_employee
        FOREIGN KEY (employee_id)
        REFERENCES employees(employee_id)
        ON UPDATE CASCADE
        ON DELETE CASCADE,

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

-- 8. LEAVE REQUESTS

CREATE TABLE leave_requests (
    leave_request_id INT AUTO_INCREMENT PRIMARY KEY,
    employee_id INT NOT NULL,
    leave_type_id INT NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    total_days DECIMAL(6,2) NOT NULL,
    reason TEXT NOT NULL,
    request_status VARCHAR(20) NOT NULL DEFAULT 'Pending',
    reviewed_by VARCHAR(30) NULL,
    reviewed_at DATETIME NULL,
    remarks TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_leave_requests_employee
        FOREIGN KEY (employee_id)
        REFERENCES employees(employee_id)
        ON UPDATE CASCADE
        ON DELETE CASCADE,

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

-- 9. LEAVE DOCUMENTS

CREATE TABLE leave_documents (
    document_id INT AUTO_INCREMENT PRIMARY KEY,
    leave_request_id INT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_path VARCHAR(500) NOT NULL,
    uploaded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_leave_documents_request
        FOREIGN KEY (leave_request_id)
        REFERENCES leave_requests(leave_request_id)
        ON UPDATE CASCADE
        ON DELETE CASCADE
);

-- 10. PAYROLL

CREATE TABLE payroll (
    payroll_id INT AUTO_INCREMENT PRIMARY KEY,
    employee_id INT NOT NULL,
    cutoff_start DATE NOT NULL,
    cutoff_end DATE NOT NULL,
    basic_salary DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    overtime_pay DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    gross_salary DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total_deductions DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    net_salary DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    payroll_status VARCHAR(20) NOT NULL DEFAULT 'Draft',
    processed_by VARCHAR(30) NULL,
    processed_at DATETIME NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_payroll_employee_cutoff
        UNIQUE (employee_id, cutoff_start, cutoff_end),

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

-- 11. PAYROLL DEDUCTIONS

CREATE TABLE payroll_deductions (
    deduction_id INT AUTO_INCREMENT PRIMARY KEY,
    payroll_id INT NOT NULL,
    deduction_name VARCHAR(100) NOT NULL,
    deduction_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    description TEXT NULL,

    CONSTRAINT fk_payroll_deductions_payroll
        FOREIGN KEY (payroll_id)
        REFERENCES payroll(payroll_id)
        ON UPDATE CASCADE
        ON DELETE CASCADE
);

-- 12. PAYSLIPS

CREATE TABLE payslips (
    payslip_id INT AUTO_INCREMENT PRIMARY KEY,
    payroll_id INT NOT NULL UNIQUE,
    payslip_number VARCHAR(50) NOT NULL UNIQUE,
    generated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    file_path VARCHAR(500) NULL,

    CONSTRAINT fk_payslips_payroll
        FOREIGN KEY (payroll_id)
        REFERENCES payroll(payroll_id)
        ON UPDATE CASCADE
        ON DELETE CASCADE
);

-- 13. SESSIONS

CREATE TABLE sessions (
    session_id INT AUTO_INCREMENT PRIMARY KEY,
    user_id VARCHAR(30) NOT NULL,
    login_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    logout_time DATETIME NULL,
    session_status VARCHAR(20) NOT NULL DEFAULT 'Active',

    CONSTRAINT fk_sessions_user
        FOREIGN KEY (user_id)
        REFERENCES system_users(user_id)
        ON UPDATE CASCADE
        ON DELETE CASCADE
);

-- 14. DATABASE BACKUPS

CREATE TABLE database_backups (
    backup_id INT AUTO_INCREMENT PRIMARY KEY,
    backup_name VARCHAR(255) NOT NULL,
    backup_path VARCHAR(500) NOT NULL,
    backup_date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    backup_status VARCHAR(20) NOT NULL,
    created_by VARCHAR(30) NULL,

    CONSTRAINT fk_database_backups_user
        FOREIGN KEY (created_by)
        REFERENCES system_users(user_id)
        ON UPDATE CASCADE
        ON DELETE SET NULL
);

-- 15. FAQS

CREATE TABLE faqs (
    faq_id INT AUTO_INCREMENT PRIMARY KEY,
    question TEXT NOT NULL,
    answer TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP
);

-- 16. USER GUIDES

CREATE TABLE user_guides (
    guide_id INT AUTO_INCREMENT PRIMARY KEY,
    guide_title VARCHAR(255) NOT NULL,
    guide_description TEXT NULL,
    file_path VARCHAR(500) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP
);

-- 17. SUPPORT CONTACTS

CREATE TABLE support_contacts (
    support_id INT AUTO_INCREMENT PRIMARY KEY,
    contact_name VARCHAR(150) NOT NULL,
    contact_email VARCHAR(150) NULL,
    contact_number VARCHAR(30) NULL,
    support_description TEXT NULL
);

-- INDEXES

CREATE INDEX idx_attendance_date
    ON attendance(attendance_date);

CREATE INDEX idx_employee_requests_employee
    ON employee_requests(employee_id);

CREATE INDEX idx_employee_requests_status
    ON employee_requests(request_status);

CREATE INDEX idx_leave_requests_employee
    ON leave_requests(employee_id);

CREATE INDEX idx_payroll_cutoff
    ON payroll(cutoff_start, cutoff_end);

CREATE INDEX idx_sessions_user_status
    ON sessions(user_id, session_status);