
package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

import db.DBConnection;
import model.LeaveDocument;

public class LeaveDocumentDAO {

    // ADD DOCUMENT
    public boolean addDocument(LeaveDocument document) {

        if (document == null
                || document.getFileName() == null
                || document.getFileName().trim().isEmpty()
                || document.getFilePath() == null
                || document.getFilePath().trim().isEmpty()) {
            return false;
        }

        String sql = "INSERT INTO leave_documents "
                   + "(leave_request_id, file_name, file_path) "
                   + "VALUES (?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, document.getLeaveRequestId());
            ps.setString(2, document.getFileName().trim());
            ps.setString(3, document.getFilePath().trim());

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // FIND DOCUMENT BY ID
    public LeaveDocument findById(int documentId) {

        String sql = "SELECT * FROM leave_documents "
                   + "WHERE document_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, documentId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return mapDocument(rs);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    // GET DOCUMENTS BY LEAVE REQUEST ID
    public List<LeaveDocument> findByLeaveRequestId(int leaveRequestId) {

        List<LeaveDocument> documents = new ArrayList<>();

        String sql = "SELECT * FROM leave_documents "
                   + "WHERE leave_request_id = ? "
                   + "ORDER BY uploaded_at DESC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, leaveRequestId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    documents.add(mapDocument(rs));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return documents;
    }

    // DELETE DOCUMENT
    public boolean deleteDocument(int documentId) {

        String sql = "DELETE FROM leave_documents "
                   + "WHERE document_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, documentId);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // MAP DATABASE RESULT TO MODEL
    private LeaveDocument mapDocument(ResultSet rs) throws SQLException {

        LeaveDocument document = new LeaveDocument();

        document.setDocumentId(rs.getInt("document_id"));
        document.setLeaveRequestId(rs.getInt("leave_request_id"));
        document.setFileName(rs.getString("file_name"));
        document.setFilePath(rs.getString("file_path"));

        Timestamp uploadedAt = rs.getTimestamp("uploaded_at");

        if (uploadedAt != null) {
            document.setUploadedAt(uploadedAt.toLocalDateTime());
        }

        return document;
    }
}
