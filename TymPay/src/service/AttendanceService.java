package service;

import java.sql.Date;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;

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
        // TODO: update time_out and compute total working hours
        return false;
    }

    public int[] getWeeklySummary(int employeeId) {
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(today.getDayOfWeek().getValue() - 1); // Monday
        LocalDate end = start.plusDays(6);
        return attendanceDAO.getWeeklySummary(employeeId, Date.valueOf(start), Date.valueOf(end));
    }
}
