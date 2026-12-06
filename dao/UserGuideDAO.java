
package dao;

import db.DBConnection;
import model.UserGuide;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class UserGuideDAO {

    public boolean addGuide(UserGuide guide) {
        String sql = "INSERT INTO user_guides " +
                "(guide_title, guide_description, file_path) VALUES (?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql,
                     Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, guide.getGuideTitle());
            ps.setString(2, guide.getGuideDescription());
            ps.setString(3, guide.getFilePath());

            if (ps.executeUpdate() > 0) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        guide.setGuideId(keys.getInt(1));
                    }
                }
                return true;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }

    public UserGuide findById(int guideId) {
        String sql = "SELECT * FROM user_guides WHERE guide_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, guideId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapGuide(rs);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    public List<UserGuide> getAllGuides() {
        List<UserGuide> guides = new ArrayList<>();
        String sql = "SELECT * FROM user_guides ORDER BY guide_id DESC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                guides.add(mapGuide(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return guides;
    }

    public List<UserGuide> searchGuides(String keyword) {
        List<UserGuide> guides = new ArrayList<>();
        String sql = "SELECT * FROM user_guides " +
                "WHERE guide_title LIKE ? OR guide_description LIKE ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            String search = "%" + keyword + "%";
            ps.setString(1, search);
            ps.setString(2, search);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    guides.add(mapGuide(rs));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return guides;
    }

    public boolean updateGuide(UserGuide guide) {
        String sql = "UPDATE user_guides SET guide_title = ?, " +
                "guide_description = ?, file_path = ? WHERE guide_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, guide.getGuideTitle());
            ps.setString(2, guide.getGuideDescription());
            ps.setString(3, guide.getFilePath());
            ps.setInt(4, guide.getGuideId());

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean deleteGuide(int guideId) {
        String sql = "DELETE FROM user_guides WHERE guide_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, guideId);
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    private UserGuide mapGuide(ResultSet rs) throws SQLException {
        UserGuide guide = new UserGuide();

        guide.setGuideId(rs.getInt("guide_id"));
        guide.setGuideTitle(rs.getString("guide_title"));
        guide.setGuideDescription(rs.getString("guide_description"));
        guide.setFilePath(rs.getString("file_path"));

        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            guide.setCreatedAt(created.toLocalDateTime());
        }

        Timestamp updated = rs.getTimestamp("updated_at");
        if (updated != null) {
            guide.setUpdatedAt(updated.toLocalDateTime());
        }

        return guide;
    }
}
