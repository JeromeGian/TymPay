package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

import db.DBConnection;
import model.LeaveDocument;

/**
 * Stores and retrieves metadata for files attached to leave requests.
 *
 * This DAO stores file names and paths in MySQL. It does not copy, upload,
 * open, or delete the physical files from the computer.
 */
public class LeaveDocumentDAO {

    /** Backward-compatible method retained for existing callers. */
    public boolean addDocument(LeaveDocument document) {
        try {
            return addDocumentOrThrow(document);
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /** Inserts document metadata and assigns the generated document ID. */
    public boolean addDocumentOrThrow(LeaveDocument document) throws SQLException {
        validateDocument(document);

        String sql = "INSERT INTO leave_documents "
                   + "(leave_request_id, file_name, file_path) "
                   + "VALUES (?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, document.getLeaveRequestId());
            ps.setString(2, document.getFileName().trim());
            ps.setString(3, document.getFilePath().trim());

            if (ps.executeUpdate() != 1) {
                return false;
            }

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    document.setDocumentId(keys.getInt(1));
                }
            }
            return true;
        }
    }

    /** Backward-compatible method retained for existing callers. */
    public LeaveDocument findById(int documentId) {
        try {
            return findByIdOrThrow(documentId);
        } catch (SQLException e) {
            e.printStackTrace();
            return null;
        }
    }

    public LeaveDocument findByIdOrThrow(int documentId) throws SQLException {
        if (documentId <= 0) {
            return null;
        }

        String sql = "SELECT document_id, leave_request_id, file_name, file_path, uploaded_at "
                   + "FROM leave_documents WHERE document_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, documentId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapDocument(rs) : null;
            }
        }
    }

    /** Backward-compatible method retained for existing callers. */
    public List<LeaveDocument> findByLeaveRequestId(int leaveRequestId) {
        try {
            return findByLeaveRequestIdOrThrow(leaveRequestId);
        } catch (SQLException e) {
            e.printStackTrace();
            return new ArrayList<>();
        }
    }

    public List<LeaveDocument> findByLeaveRequestIdOrThrow(int leaveRequestId)
            throws SQLException {
        if (leaveRequestId <= 0) {
            throw new IllegalArgumentException("Leave request ID must be greater than zero.");
        }

        List<LeaveDocument> documents = new ArrayList<>();
        String sql = "SELECT document_id, leave_request_id, file_name, file_path, uploaded_at "
                   + "FROM leave_documents WHERE leave_request_id = ? "
                   + "ORDER BY uploaded_at DESC, document_id DESC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, leaveRequestId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    documents.add(mapDocument(rs));
                }
            }
        }
        return documents;
    }

    /** Backward-compatible method retained for existing callers. */
    public boolean deleteDocument(int documentId) {
        try {
            return deleteDocumentOrThrow(documentId);
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /** Deletes the database metadata only; it does not delete the physical file. */
    public boolean deleteDocumentOrThrow(int documentId) throws SQLException {
        if (documentId <= 0) {
            return false;
        }

        String sql = "DELETE FROM leave_documents WHERE document_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, documentId);
            return ps.executeUpdate() == 1;
        }
    }

    private void validateDocument(LeaveDocument document) {
        if (document == null) {
            throw new IllegalArgumentException("Document cannot be null.");
        }
        if (document.getLeaveRequestId() <= 0) {
            throw new IllegalArgumentException("Leave request ID must be greater than zero.");
        }
        if (document.getFileName() == null || document.getFileName().isBlank()) {
            throw new IllegalArgumentException("File name is required.");
        }
        if (document.getFileName().trim().length() > 255) {
            throw new IllegalArgumentException("File name cannot exceed 255 characters.");
        }
        if (document.getFilePath() == null || document.getFilePath().isBlank()) {
            throw new IllegalArgumentException("File path is required.");
        }
        if (document.getFilePath().trim().length() > 500) {
            throw new IllegalArgumentException("File path cannot exceed 500 characters.");
        }
    }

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
