package dao;

import db.DBConnection;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

/**
 * Reads the system's national holiday calendar. Saturday and Sunday are rest days;
 * Regular Holiday and Special Non-Working dates are non-working weekdays.
 * Special Working dates remain scheduled weekdays when they fall Monday-Friday.
 */
public class HolidayCalendarDAO {

    public long countScheduledWeekdays(LocalDate start, LocalDate end) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            return countScheduledWeekdays(conn, start, end);
        }
    }

    public long countScheduledWeekdays(Connection conn, LocalDate start, LocalDate end)
            throws SQLException {
        validateRange(start, end);
        if (start == null || end == null || end.isBefore(start)) return 0;

        Set<LocalDate> nonWorkingHolidays = loadNonWorkingHolidays(conn, start, end);
        long count = 0;
        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
            DayOfWeek day = date.getDayOfWeek();
            if (day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY
                    && !nonWorkingHolidays.contains(date)) {
                count++;
            }
        }
        return count;
    }

    public boolean isScheduledWeekday(Connection conn, LocalDate date) throws SQLException {
        if (date == null) throw new IllegalArgumentException("A date is required.");
        DayOfWeek day = date.getDayOfWeek();
        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) return false;

        String sql = "SELECT holiday_type FROM holidays WHERE holiday_date = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return true;
                String type = rs.getString("holiday_type");
                return !"Regular Holiday".equalsIgnoreCase(type)
                        && !"Special Non-Working".equalsIgnoreCase(type);
            }
        }
    }

    private Set<LocalDate> loadNonWorkingHolidays(Connection conn, LocalDate start, LocalDate end)
            throws SQLException {
        Set<LocalDate> dates = new HashSet<>();
        String sql = "SELECT holiday_date FROM holidays WHERE holiday_date BETWEEN ? AND ? "
                + "AND holiday_type IN ('Regular Holiday', 'Special Non-Working')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(start));
            ps.setDate(2, Date.valueOf(end));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) dates.add(rs.getDate("holiday_date").toLocalDate());
            }
        }
        return dates;
    }

    private void validateRange(LocalDate start, LocalDate end) {
        if (start != null && end != null && end.isBefore(start)) {
            throw new IllegalArgumentException("End date cannot be earlier than start date.");
        }
    }
}
