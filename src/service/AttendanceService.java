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
        if (existing != null && SystemConstants.STATUS_ON_LEAVE.equalsIgnoreCase(existing.getAttendanceStatus())) {
            return SystemConstants.STATUS_ON_LEAVE;
        }
        if (existing != null) {
            boolean overtimeOnlyRow = SystemConstants.STATUS_ABSENT.equalsIgnoreCase(
                    existing.getAttendanceStatus())
                    && existing.getTimeIn() == null
                    && existing.getTimeOut() == null
                    && existing.getApprovedOvertimeHours() > 0;
            if (!overtimeOnlyRow) {
                return null;
            }
        }

        LocalTime now = LocalTime.now().withNano(0);
        if (!AttendanceRules.isTimeInAllowed(now)) {
            return now.isBefore(AttendanceRules.earliestAllowedTimeIn())
                    ? "TOO_EARLY" : "TOO_LATE";
        }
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
        return timeOutAt(employeeId, LocalDate.now(), LocalTime.now().withNano(0));
    }

    private boolean timeOutAt(int employeeId, LocalDate workDate, LocalTime clockTime) {
        if (employeeId <= 0 || workDate == null || clockTime == null) return false;
        Date workSqlDate = Date.valueOf(workDate);
        Attendance current = attendanceDAO.findByEmployeeAndDate(employeeId, workSqlDate);
        if (current == null || current.getTimeIn() == null || current.getTimeOut() != null) return false;

        LocalTime inTime = current.getTimeIn().toLocalTime();
        if (!clockTime.isAfter(inTime)) return false;
        double approvedHours = current.getApprovedOvertimeHours();
        LocalTime allowedEnd = approvedHours > 0
                ? AttendanceRules.shiftEnd().plusMinutes((long) Math.round(approvedHours * 60.0))
                        .plusMinutes(SystemConstants.GRACE_PERIOD_MINUTES)
                : AttendanceRules.normalTimeOutGraceEnd();
        if (approvedHours > 0 && clockTime.isAfter(allowedEnd)) {
            // Do not assume approved overtime was actually worked when no clock-out
            // was recorded within the allowed window. Leave it for Manager review.
            try { attendanceDAO.flagUnclosedApprovedOvertime(employeeId, workDate); }
            catch (java.sql.SQLException ex) { ex.printStackTrace(); }
            return false;
        }
        LocalTime effectiveOut = clockTime.isAfter(allowedEnd) ? allowedEnd : clockTime;
        if (!effectiveOut.isAfter(inTime)) return false;
        final double regularHours;
        try { regularHours = AttendanceRules.calculateRegularHours(inTime, effectiveOut); }
        catch (IllegalArgumentException ex) { return false; }
        int overtimeMinutes = AttendanceRules.calculateActualOvertimeMinutes(effectiveOut, approvedHours);
        double actualOvertime = Math.round((overtimeMinutes / 60.0) * 100.0) / 100.0;
        return attendanceDAO.updateTimeOut(employeeId, workSqlDate, java.sql.Time.valueOf(effectiveOut), regularHours, actualOvertime);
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


    public List<Attendance> getAttendanceHistory(LocalDate start, LocalDate end, String status)
            throws java.sql.SQLException {
        return attendanceDAO.findHistory(start, end, status);
    }

    /** Closes no-overtime sessions at 18:15; approved overtime without a recorded clock-out is flagged for Manager review. */
    public int runScheduledMaintenance() {
        int closed = 0;
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();
        try {
            for (Attendance open : attendanceDAO.findOpenAttendancesForToday()) {
                if (open.getAttendanceDate() == null) continue;
                LocalDate workDate = open.getAttendanceDate().toLocalDate();
                if (open.getApprovedOvertimeHours() > 0) {
                    LocalTime overtimeEnd = AttendanceRules.shiftEnd().plusMinutes(
                            (long) Math.round(open.getApprovedOvertimeHours() * 60.0));
                    LocalTime flagAt = overtimeEnd.plusMinutes(SystemConstants.GRACE_PERIOD_MINUTES);
                    if (workDate.isBefore(today) || !now.isBefore(flagAt)) {
                        attendanceDAO.flagUnclosedApprovedOvertime(open.getEmployeeId(), workDate);
                    }
                    continue;
                }
                if (workDate.isBefore(today) || !now.isBefore(AttendanceRules.normalTimeOutGraceEnd())) {
                    if (timeOutAt(open.getEmployeeId(), workDate, AttendanceRules.normalTimeOutGraceEnd())) closed++;
                }
            }
        } catch (java.sql.SQLException ex) {
            ex.printStackTrace();
        }
        return closed + reconcileTodayAbsences();
    }

    private int reconcileTodayAbsences() {
        LocalDate today = LocalDate.now();
        if (LocalTime.now().isBefore(AttendanceRules.normalTimeOutGraceEnd())) return 0;
        try { return attendanceDAO.reconcileAbsencesForDate(today); }
        catch (java.sql.SQLException ex) { ex.printStackTrace(); return 0; }
    }

    /** One-time catch-up for recent completed workdays after application startup. */
    public int reconcileAbsences() {
        int total = 0;
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(35);
        for (LocalDate date = start; !date.isAfter(today); date = date.plusDays(1)) {
            try { total += new AttendanceDAO().reconcileAbsencesForDate(date); }
            catch (java.sql.SQLException ex) { ex.printStackTrace(); }
        }
        return total;
    }

    /** Manager-only operation retained for backward compatibility. */
    public int finalizeAbsencesForDate(LocalDate date, int managerUserId)
            throws java.sql.SQLException {
        return attendanceDAO.markAbsencesForDate(date, managerUserId);
    }
}
