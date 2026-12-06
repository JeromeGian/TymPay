
package model;

import java.time.LocalDateTime;

public class DatabaseBackup {

    private int backupId;
    private String backupName;
    private String backupPath;
    private LocalDateTime backupDate;
    private String backupStatus;
    private String createdBy;

    public DatabaseBackup() {
    }

    public DatabaseBackup(String backupName, String backupPath,
                          String backupStatus, String createdBy) {
        this.backupName = backupName;
        this.backupPath = backupPath;
        this.backupStatus = backupStatus;
        this.createdBy = createdBy;
    }

    public int getBackupId() {
        return backupId;
    }

    public void setBackupId(int backupId) {
        this.backupId = backupId;
    }

    public String getBackupName() {
        return backupName;
    }

    public void setBackupName(String backupName) {
        this.backupName = backupName;
    }

    public String getBackupPath() {
        return backupPath;
    }

    public void setBackupPath(String backupPath) {
        this.backupPath = backupPath;
    }

    public LocalDateTime getBackupDate() {
        return backupDate;
    }

    public void setBackupDate(LocalDateTime backupDate) {
        this.backupDate = backupDate;
    }

    public String getBackupStatus() {
        return backupStatus;
    }

    public void setBackupStatus(String backupStatus) {
        this.backupStatus = backupStatus;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }
}
