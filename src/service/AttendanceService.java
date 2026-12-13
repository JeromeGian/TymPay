package service;

import java.sql.Date;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import dao.AttendanceDAO;
import model.Attendance;
import model.SystemConstants;

public class AttendanceService {

    private final AttendanceDAO attendanceDAO = new AttendanceDAO();

    public List<Attendance> getEmployeeAttendance(int employeeId) {
        if (employeeId <= 0) {
            throw new IllegalArgumentException("A valid employee ID is required.");
        }
        return attendanceDAO.findAllByEmployee(employeeId);
    }

    public Attendance getToday(int employeeId) {
        if (employeeId <= 0) {
            throw new IllegalArgumentException("A valid employee ID is required.");
        }
        return attendanceDAO.findByEmployeeAndDate(
                employeeId, Date.valueOf(LocalDate.now()));
    }

    // TIME IN
    public String timeIn(int employeeId) {
        if (employeeId <= 0) {
            throw new IllegalArgumentException("A valid employee ID is required.");
        }

        LocalDate today = LocalDate.now();
        if (!attendanceDAO.isEmployeeEligibleForDate(employeeId, today)) {
            return null;
        }

        Attendance existing = getToday(employeeId);
        if (existing != null) {
            boolean overtimeOnlyRow = SystemConstants.STATUS_ABSENT.equalsIgnoreCase(
                    existing.getAttendanceStatus())
                    && existing.getTimeIn() == null
                    && existing.getTimeOut() == null
                    && existing.getOvertimeHours() > 0;
            if (!overtimeOnlyRow) {
                return null;
            }
        }

        LocalTime now = LocalTime.now().withNano(0);
        int lateMinutes = AttendanceRules.calculateLateMinutes(now);
        String status = AttendanceRules.isLate(now)
                ? SystemConstants.STATUS_LATE : SystemConstants.STATUS_PRESENT;

        boolean saved = attendanceDAO.insertTimeIn(
                employeeId,
                Date.valueOf(today),
                Time.valueOf(now),
                status,
                lateMinutes);

        return saved ? status : null;
    }

    // TIME OUT
    public boolean timeOut(int employeeId) {
        if (employeeId <= 0) {
            throw new IllegalArgumentException("A valid employee ID is required.");
        }

        Date today = Date.valueOf(LocalDate.now());
        Attendance current = attendanceDAO.findByEmployeeAndDate(employeeId, today);
        if (current == null || current.getTimeIn() == null || current.getTimeOut() != null) {
            return false;
        }

        LocalTime now = LocalTime.now().withNano(0);
        LocalTime inTime = current.getTimeIn().toLocalTime();
        if (!now.isAfter(inTime)) {
            return false;
        }

        final double regularHours;
        try {
            regularHours = AttendanceRules.calculateRegularHours(inTime, now);
        } catch (IllegalArgumentException ex) {
            return false;
        }

        return attendanceDAO.updateTimeOut(
                employeeId, today, Time.valueOf(now), regularHours);
    }

    public int[] getWeeklySummary(int employeeId) {
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(today.getDayOfWeek().getValue() - 1);
        LocalDate end = start.plusDays(6);
        return attendanceDAO.getWeeklySummary(
                employeeId, Date.valueOf(start), Date.valueOf(end));
    }

    public List<Attendance> getTodayAll() {
        return attendanceDAO.findAllByDate(Date.valueOf(LocalDate.now()));
    }

    public int[] getWeeklyPresentCounts() {
        LocalDate today = LocalDate.now();
        LocalDate monday = today.minusDays(today.getDayOfWeek().getValue() - 1);
        Map<Date, Integer> perDay = attendanceDAO.countPresentPerDay(
                Date.valueOf(monday), Date.valueOf(monday.plusDays(4)));

        int[] counts = new int[5];
        for (int i = 0; i < counts.length; i++) {
            counts[i] = perDay.getOrDefault(Date.valueOf(monday.plusDays(i)), 0);
        }
        return counts;
    }

    /** Manager-only operation. Returns the number of absent rows newly created. */
    public int finalizeAbsencesForDate(LocalDate date, int managerUserId)
            throws java.sql.SQLException {
        return attendanceDAO.markAbsencesForDate(date, managerUserId);
    }
}
