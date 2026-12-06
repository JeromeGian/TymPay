
package dao;

import db.DBConnection;
import model.Session;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class SessionDAO {

    public boolean createSession(Session session) {
        String sql = "INSERT INTO sessions (user_id, session_status) " +
                "VALUES (?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql,
                     Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, session.getUserId());
            ps.setString(2, session.getSessionStatus() == null
                    ? "Active" : session.getSessionStatus());

            if (ps.executeUpdate() > 0) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        session.setSessionId(keys.getInt(1));
                    }
                }
                return true;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }

    public Session findById(int sessionId) {
        String sql = "SELECT * FROM sessions WHERE session_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, sessionId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapSession(rs);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    public List<Session> getByUserId(String userId) {
        List<Session> sessions = new ArrayList<>();
        String sql = "SELECT * FROM sessions WHERE user_id = ? " +
                "ORDER BY login_time DESC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, userId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    sessions.add(mapSession(rs));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return sessions;
    }

    public Session getActiveSession(String userId) {
        String sql = "SELECT * FROM sessions " +
                "WHERE user_id = ? AND session_status = 'Active' " +
                "ORDER BY login_time DESC LIMIT 1";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, userId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapSession(rs);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    public boolean endSession(int sessionId) {
        String sql = "UPDATE sessions SET logout_time = CURRENT_TIMESTAMP, " +
                "session_status = 'Inactive' WHERE session_id = ? " +
                "AND session_status = 'Active'";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, sessionId);
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public List<Session> getAllSessions() {
        List<Session> sessions = new ArrayList<>();
        String sql = "SELECT * FROM sessions ORDER BY login_time DESC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                sessions.add(mapSession(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return sessions;
    }

    private Session mapSession(ResultSet rs) throws SQLException {
        Session session = new Session();

        session.setSessionId(rs.getInt("session_id"));
        session.setUserId(rs.getString("user_id"));

        Timestamp login = rs.getTimestamp("login_time");
        if (login != null) {
            session.setLoginTime(login.toLocalDateTime());
        }

        Timestamp logout = rs.getTimestamp("logout_time");
        if (logout != null) {
            session.setLogoutTime(logout.toLocalDateTime());
        }

        session.setSessionStatus(rs.getString("session_status"));

        return session;
    }
}
