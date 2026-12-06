
package model;

import java.time.LocalDateTime;

public class UserGuide {

    private int guideId;
    private String guideTitle;
    private String guideDescription;
    private String filePath;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public UserGuide() {
    }

    public UserGuide(String guideTitle, String guideDescription,
                     String filePath) {
        this.guideTitle = guideTitle;
        this.guideDescription = guideDescription;
        this.filePath = filePath;
    }

    public int getGuideId() {
        return guideId;
    }

    public void setGuideId(int guideId) {
        this.guideId = guideId;
    }

    public String getGuideTitle() {
        return guideTitle;
    }

    public void setGuideTitle(String guideTitle) {
        this.guideTitle = guideTitle;
    }

    public String getGuideDescription() {
        return guideDescription;
    }

    public void setGuideDescription(String guideDescription) {
        this.guideDescription = guideDescription;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
