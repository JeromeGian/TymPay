
package dao;

import db.DBConnection;
import model.DatabaseBackup;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class DatabaseBackupDAO {

    public boolean createBackupRecord(DatabaseBackup backup) {
        String sql = "INSERT INTO database_backups " +
                "(backup_name, backup_path, backup_status, created_by) " +
                "VALUES (?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql,
                     Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, backup.getBackupName());
            ps.setString(2, backup.getBackupPath());
            ps.setString(3, backup.getBackupStatus());
            ps.setString(4, backup.getCreatedBy());

            if (ps.executeUpdate() > 0) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        backup.setBackupId(keys.getInt(1));
                    }
                }
                return true;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }

    public DatabaseBackup findById(int backupId) {
        String sql = "SELECT * FROM database_backups WHERE backup_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, backupId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapBackup(rs);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    public List<DatabaseBackup> getAllBackups() {
        List<DatabaseBackup> backups = new ArrayList<>();
        String sql = "SELECT * FROM database_backups ORDER BY backup_date DESC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                backups.add(mapBackup(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return backups;
    }

    public boolean updateBackupStatus(int backupId, String status) {
        String sql = "UPDATE database_backups SET backup_status = ? " +
                "WHERE backup_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, status);
            ps.setInt(2, backupId);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean deleteBackupRecord(int backupId) {
        String sql = "DELETE FROM database_backups WHERE backup_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, backupId);
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    private DatabaseBackup mapBackup(ResultSet rs) throws SQLException {
        DatabaseBackup backup = new DatabaseBackup();

        backup.setBackupId(rs.getInt("backup_id"));
        backup.setBackupName(rs.getString("backup_name"));
        backup.setBackupPath(rs.getString("backup_path"));

        Timestamp timestamp = rs.getTimestamp("backup_date");
        if (timestamp != null) {
            backup.setBackupDate(timestamp.toLocalDateTime());
        }

        backup.setBackupStatus(rs.getString("backup_status"));
        backup.setCreatedBy(rs.getString("created_by"));

        return backup;
    }
}
