
package dao;

import db.DBConnection;
import model.SupportContact;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class SupportContactDAO {

    public boolean addContact(SupportContact contact) {
        String sql = "INSERT INTO support_contacts " +
                "(contact_name, contact_email, contact_number, support_description) " +
                "VALUES (?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql,
                     Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, contact.getContactName());
            ps.setString(2, contact.getContactEmail());
            ps.setString(3, contact.getContactNumber());
            ps.setString(4, contact.getSupportDescription());

            if (ps.executeUpdate() > 0) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        contact.setSupportId(keys.getInt(1));
                    }
                }
                return true;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }

    public SupportContact findById(int supportId) {
        String sql = "SELECT * FROM support_contacts WHERE support_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, supportId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapContact(rs);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    public List<SupportContact> getAllContacts() {
        List<SupportContact> contacts = new ArrayList<>();
        String sql = "SELECT * FROM support_contacts ORDER BY support_id DESC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                contacts.add(mapContact(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return contacts;
    }

    public boolean updateContact(SupportContact contact) {
        String sql = "UPDATE support_contacts SET contact_name = ?, " +
                "contact_email = ?, contact_number = ?, support_description = ? " +
                "WHERE support_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, contact.getContactName());
            ps.setString(2, contact.getContactEmail());
            ps.setString(3, contact.getContactNumber());
            ps.setString(4, contact.getSupportDescription());
            ps.setInt(5, contact.getSupportId());

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean deleteContact(int supportId) {
        String sql = "DELETE FROM support_contacts WHERE support_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, supportId);
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    private SupportContact mapContact(ResultSet rs) throws SQLException {
        SupportContact contact = new SupportContact();

        contact.setSupportId(rs.getInt("support_id"));
        contact.setContactName(rs.getString("contact_name"));
        contact.setContactEmail(rs.getString("contact_email"));
        contact.setContactNumber(rs.getString("contact_number"));
        contact.setSupportDescription(rs.getString("support_description"));

        return contact;
    }
}
