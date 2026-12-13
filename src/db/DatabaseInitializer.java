package db;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import service.PasswordUtil;

/** Safe first-run setup. Never drops or truncates an existing database. */
public final class DatabaseInitializer {
    public static final String MANAGER_USERNAME = "MNG-0001";
    public static final String PAYROLL_USERNAME = "PRC-0001";
    public static final String MANAGER_DEFAULT_PASSWORD = "TymPayMgr#2026";
    public static final String PAYROLL_DEFAULT_PASSWORD = "TymPayPay#2026";
    private static final String DB_NAME = "tympay_db";
    private DatabaseInitializer() { }

    public static void initialize() throws Exception {
        String serverUrl = DBConnection.getServerUrl();
        String user = DBConnection.getDatabaseUser();
        String password = DBConnection.getDatabasePassword();
        try (Connection server = DriverManager.getConnection(serverUrl, user, password);
             Statement st = server.createStatement()) {
            st.execute("CREATE DATABASE IF NOT EXISTS " + DB_NAME + " CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        }
        try (Connection conn = DBConnection.getConnection()) {
            int currentVersion = getCurrentSchemaVersion(conn);
            if (currentVersion < 14) {
                // Execute the IF NOT EXISTS schema on fresh installs and incomplete/
                // older installations. Seed statements are idempotent and migration
                // metadata is recorded only after every required operation succeeds.
                executeSchema(conn);
                ensureRuntimeTables(conn);
                recordVersion(conn, 14);
            }
            // Restore only a missing default account; never reset an existing password.
            ensureDefaultAccounts(conn);
        }
    }

    private static void executeSchema(Connection conn) throws Exception {
        String script = readSchema();
        script = script.replaceAll("(?m)^\\s*CREATE DATABASE IF NOT EXISTS[^;]*;", "");
        script = script.replaceAll("(?m)^\\s*USE\\s+tympay_db\\s*;", "");
        script = script.replaceAll("(?m)^\\s*--.*$", "");
        script = script.replaceAll("(?s)/\\*.*?\\*/", "");

        for (String statement : splitSqlStatements(script)) {
            if (statement.isEmpty()) continue;
            try (Statement st = conn.createStatement()) {
                st.execute(statement);
            } catch (SQLException ex) {
                // Ignore only duplicate-object / duplicate-entry errors from interrupted runs.
                if (ex.getErrorCode() != 1061 && ex.getErrorCode() != 1050 && ex.getErrorCode() != 1062) {
                    throw ex;
                }
            }
        }
    }

    private static List<String> splitSqlStatements(String script) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingleQuote = false;
        boolean inDoubleQuote = false;

        for (int i = 0; i < script.length(); i++) {
            char c = script.charAt(i);
            char prev = i > 0 ? script.charAt(i - 1) : '\0';

            if (c == '\'' && !inDoubleQuote && prev != '\\') {
                inSingleQuote = !inSingleQuote;
                current.append(c);
            } else if (c == '"' && !inSingleQuote && prev != '\\') {
                inDoubleQuote = !inDoubleQuote;
                current.append(c);
            } else if (c == ';' && !inSingleQuote && !inDoubleQuote) {
                statements.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }

        String tail = current.toString().trim();
        if (!tail.isEmpty()) {
            statements.add(tail);
        }
        return statements;
    }

    private static String readSchema() throws IOException {
        try (InputStream in = DatabaseInitializer.class.getResourceAsStream("/db/SCHEMA.sql")) {
            if (in != null) return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        Path[] candidates = {Path.of("src", "db", "SCHEMA.sql"), Path.of("TymPay-main", "src", "db", "SCHEMA.sql")};
        for (Path candidate : candidates) if (Files.isRegularFile(candidate)) return Files.readString(candidate, StandardCharsets.UTF_8);
        throw new IOException("SCHEMA.sql was not found. Keep it in src/db/SCHEMA.sql when packaging TymPay.");
    }

    private static void ensureRuntimeTables(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS schema_version (version_number INT PRIMARY KEY, applied_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            st.execute("CREATE TABLE IF NOT EXISTS employee_code_sequences (hire_year SMALLINT PRIMARY KEY, next_sequence INT NOT NULL)");
            st.execute("CREATE TABLE IF NOT EXISTS job_positions (position_id INT AUTO_INCREMENT PRIMARY KEY, position_name VARCHAR(120) NOT NULL UNIQUE, minimum_salary DECIMAL(12,2) NOT NULL, maximum_salary DECIMAL(12,2) NOT NULL, is_active BOOLEAN NOT NULL DEFAULT TRUE)");
            st.execute("CREATE TABLE IF NOT EXISTS leave_qualifying_events (event_id BIGINT AUTO_INCREMENT PRIMARY KEY, employee_id INT NOT NULL, leave_type_id INT NOT NULL, event_reference VARCHAR(100) NOT NULL, event_start DATE NOT NULL, event_end DATE NULL, verified_by INT NULL, verified_at DATETIME NULL, event_status ENUM('Pending','Verified','Rejected','Closed') NOT NULL DEFAULT 'Pending', remarks VARCHAR(500) NULL, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, UNIQUE KEY uq_leave_event_ref (employee_id, leave_type_id, event_reference), FOREIGN KEY (employee_id) REFERENCES employees(employee_id), FOREIGN KEY (leave_type_id) REFERENCES leave_types(leave_type_id), FOREIGN KEY (verified_by) REFERENCES system_users(user_id) ON DELETE SET NULL)");
            st.execute("CREATE TABLE IF NOT EXISTS employee_leave_eligibility (eligibility_id BIGINT AUTO_INCREMENT PRIMARY KEY, employee_id INT NOT NULL, leave_type_id INT NOT NULL, eligibility_status ENUM('Pending','Verified','Rejected') NOT NULL DEFAULT 'Pending', document_reference VARCHAR(255) NULL, verified_by INT NULL, verified_at DATETIME NULL, remarks VARCHAR(500) NULL, UNIQUE KEY uq_employee_leave_eligibility (employee_id, leave_type_id), FOREIGN KEY (employee_id) REFERENCES employees(employee_id) ON DELETE CASCADE, FOREIGN KEY (leave_type_id) REFERENCES leave_types(leave_type_id), FOREIGN KEY (verified_by) REFERENCES system_users(user_id) ON DELETE SET NULL)");
        }
        // Backward-compatible additive columns for existing Step 7 databases.
        addColumnIfMissing(conn, "attendance", "approved_overtime_hours", "DECIMAL(6,2) NOT NULL DEFAULT 0.00 AFTER overtime_hours");
        addColumnIfMissing(conn, "attendance", "payroll_included", "BOOLEAN NOT NULL DEFAULT FALSE AFTER approved_overtime_hours");
        addColumnIfMissing(conn, "leave_requests", "qualifying_event_reference", "VARCHAR(100) NULL AFTER total_days");
        addColumnIfMissing(conn, "leave_types", "day_count_rule", "ENUM('WORKING_DAYS','CALENDAR_DAYS','CALENDAR_MONTHS') NOT NULL DEFAULT 'WORKING_DAYS'");
        addColumnIfMissing(conn, "leave_types", "eligibility_note", "VARCHAR(500) NULL");
        addColumnIfMissing(conn, "leave_types", "requires_manager_verification", "BOOLEAN NOT NULL DEFAULT FALSE");

        try (Statement st = conn.createStatement()) {
            st.executeUpdate("INSERT INTO job_positions (position_name, minimum_salary, maximum_salary) VALUES "
                    + "('IT Helpdesk / Technical Support',17700,22500),('Junior Software Developer',27000,32000),"
                    + "('QA Automation Engineer',35000,43000),('Senior Systems & Network Administrator',52000,67000) "
                    + "ON DUPLICATE KEY UPDATE minimum_salary=VALUES(minimum_salary), maximum_salary=VALUES(maximum_salary)");
            // Update leave policy metadata while retaining current employee balances.
            st.executeUpdate("UPDATE leave_types SET day_count_rule = CASE leave_code WHEN 'ML' THEN 'CALENDAR_DAYS' WHEN 'PL' THEN 'WORKING_DAYS' WHEN 'SLW' THEN 'CALENDAR_MONTHS' WHEN 'VAWC' THEN 'WORKING_DAYS' WHEN 'ADL' THEN 'CALENDAR_DAYS' ELSE 'WORKING_DAYS' END, requires_manager_verification = CASE WHEN leave_code IN ('SIL','ML','PL','SPL','SLW','VAWC','ADL') THEN TRUE ELSE FALSE END WHERE leave_code IS NOT NULL");
            st.executeUpdate("UPDATE leave_types SET total_days = 60 WHERE leave_code='SLW' AND total_days=30");
            st.executeUpdate("UPDATE leave_types SET total_days = 0 WHERE leave_code='ADL' AND total_days=60");
            st.executeUpdate("UPDATE leave_types SET eligibility_note = CASE leave_code WHEN 'SIL' THEN 'Verify statutory service requirement (generally one year) and applicable exemptions.' WHEN 'SPL' THEN 'Requires verified solo-parent qualification and valid documentation.' WHEN 'ML' THEN 'Qualifying event and statutory conditions must be verified.' WHEN 'PL' THEN 'Qualifying married male employee and statutory conditions must be verified.' WHEN 'SLW' THEN 'Up to two months for qualifying surgery due to gynecological disorders.' WHEN 'VAWC' THEN 'Requires qualifying victim status and supporting documents.' WHEN 'ADL' THEN 'Verify applicable adoptive-parent benefit; no universal fixed days are configured.' ELSE eligibility_note END WHERE leave_code IS NOT NULL");
        }
    }

    private static void addColumnIfMissing(Connection c, String table, String column, String definition) throws SQLException {
        if (!columnExists(c, table, column)) try (Statement st = c.createStatement()) { st.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition); }
    }

    private static int getCurrentSchemaVersion(Connection c) throws SQLException {
        if (!tableExists(c, "schema_version")) return 0;
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(version_number), 0) FROM schema_version")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static boolean tableExists(Connection c, String table) throws SQLException {
        try (ResultSet rs = c.getMetaData().getTables(c.getCatalog(), null, table, new String[]{"TABLE"})) { return rs.next(); }
    }
    private static boolean columnExists(Connection c, String table, String column) throws SQLException {
        try (ResultSet rs = c.getMetaData().getColumns(c.getCatalog(), null, table, column)) { return rs.next(); }
    }
    private static void ensureDefaultAccounts(Connection c) throws SQLException {
        String sql = "INSERT INTO system_users (employee_id, username, password_hash, user_role, account_status) "
                + "VALUES (NULL, ?, ?, ?, 'Active')";
        ensureAccount(c, sql, MANAGER_USERNAME, "Manager", MANAGER_DEFAULT_PASSWORD);
        ensureAccount(c, sql, PAYROLL_USERNAME, "Payroll Clerk", PAYROLL_DEFAULT_PASSWORD);
    }
    private static void ensureAccount(Connection c, String sql, String username, String role, String rawPassword) throws SQLException {
        try (PreparedStatement check = c.prepareStatement("SELECT user_id FROM system_users WHERE username=? LIMIT 1")) {
            check.setString(1, username);
            try (ResultSet rs = check.executeQuery()) {
                if (rs.next()) return; // Never reset or overwrite an existing account.
            }
        }
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, PasswordUtil.hash(rawPassword));
            ps.setString(3, role);
            ps.executeUpdate();
        }
    }
    private static void recordVersion(Connection c, int version) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT IGNORE INTO schema_version(version_number) VALUES (?)")) { ps.setInt(1, version); ps.executeUpdate(); }
    }
}
