
package dao;

import db.DBConnection;
import model.FAQ;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class FAQDAO {

    public boolean addFAQ(FAQ faq) {
        String sql = "INSERT INTO faqs (question, answer) VALUES (?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql,
                     Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, faq.getQuestion());
            ps.setString(2, faq.getAnswer());

            if (ps.executeUpdate() > 0) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        faq.setFaqId(keys.getInt(1));
                    }
                }
                return true;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }

    public FAQ findById(int faqId) {
        String sql = "SELECT * FROM faqs WHERE faq_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, faqId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapFAQ(rs);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    public List<FAQ> getAllFAQs() {
        List<FAQ> faqs = new ArrayList<>();
        String sql = "SELECT * FROM faqs ORDER BY faq_id DESC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                faqs.add(mapFAQ(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return faqs;
    }

    public List<FAQ> searchFAQs(String keyword) {
        List<FAQ> faqs = new ArrayList<>();
        String sql = "SELECT * FROM faqs " +
                "WHERE question LIKE ? OR answer LIKE ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            String search = "%" + keyword + "%";
            ps.setString(1, search);
            ps.setString(2, search);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    faqs.add(mapFAQ(rs));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return faqs;
    }

    public boolean updateFAQ(FAQ faq) {
        String sql = "UPDATE faqs SET question = ?, answer = ? " +
                "WHERE faq_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, faq.getQuestion());
            ps.setString(2, faq.getAnswer());
            ps.setInt(3, faq.getFaqId());

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean deleteFAQ(int faqId) {
        String sql = "DELETE FROM faqs WHERE faq_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, faqId);
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    private FAQ mapFAQ(ResultSet rs) throws SQLException {
        FAQ faq = new FAQ();

        faq.setFaqId(rs.getInt("faq_id"));
        faq.setQuestion(rs.getString("question"));
        faq.setAnswer(rs.getString("answer"));

        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            faq.setCreatedAt(created.toLocalDateTime());
        }

        Timestamp updated = rs.getTimestamp("updated_at");
        if (updated != null) {
            faq.setUpdatedAt(updated.toLocalDateTime());
        }

        return faq;
    }
}
