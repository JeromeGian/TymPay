package service;

import java.sql.Date;
import java.sql.Time;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import dao.AttendanceDAO;
import model.Attendance;
import model.SystemConstants;

public class AttendanceService {

    private AttendanceDAO attendanceDAO = new AttendanceDAO();

    public Attendance getToday(int employeeId) {
        return attendanceDAO.findByEmployeeAndDate(employeeId, Date.valueOf(LocalDate.now()));
    }

    public String timeIn(int employeeId) {
        if (getToday(employeeId) != null) {
            return null;
        }

        LocalTime now = LocalTime.now().withNano(0);
        LocalTime lateAfter = LocalTime.parse(SystemConstants.SHIFT_START)
                .plusMinutes(SystemConstants.GRACE_PERIOD_MINUTES);

        String status = now.isAfter(lateAfter) ? SystemConstants.STATUS_LATE
                                               : SystemConstants.STATUS_PRESENT;

        boolean saved = attendanceDAO.insertTimeIn(employeeId,
                Date.valueOf(LocalDate.now()), Time.valueOf(now), status);
        return saved ? status : null;
    }

    public boolean timeOut(int employeeId) {
        Date today = Date.valueOf(LocalDate.now());
        Attendance current = attendanceDAO.findByEmployeeAndDate(employeeId, today);
        if (current == null || current.getTimeIn() == null || current.getTimeOut() != null) {
            return false;
        }

        LocalTime now = LocalTime.now().withNano(0);
        LocalTime inTime = current.getTimeIn().toLocalTime();
        long minutesWorked = Math.max(0L, Duration.between(inTime, now).toMinutes());
        double totalHours = Math.round((minutesWorked / 60.0) * 100.0) / 100.0;

        return attendanceDAO.updateTimeOut(employeeId, today, Time.valueOf(now), totalHours);
    }

    public int[] getWeeklySummary(int employeeId) {
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(today.getDayOfWeek().getValue() - 1); // Monday
        LocalDate end = start.plusDays(6);
        return attendanceDAO.getWeeklySummary(employeeId, Date.valueOf(start), Date.valueOf(end));
    }

    // today's attendance of all active employees (manager dashboard)
    public List<Attendance> getTodayAll() {
        return attendanceDAO.findAllByDate(Date.valueOf(LocalDate.now()));
    }

    // present count from Monday [0] to Friday [4] of the current week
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
}