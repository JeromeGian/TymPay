package service;

import java.time.Duration;
import java.time.LocalTime;

import model.SystemConstants;

/** Central attendance rules shared by time-in, time-out and approved corrections. */
public final class AttendanceRules {

    private AttendanceRules() { }

    public static LocalTime shiftStart() {
        return LocalTime.parse(SystemConstants.SHIFT_START);
    }

    public static LocalTime shiftEnd() {
        return LocalTime.parse(SystemConstants.SHIFT_END);
    }

    public static LocalTime lunchStart() {
        return LocalTime.parse(SystemConstants.LUNCH_BREAK_START);
    }

    public static LocalTime lunchEnd() {
        return LocalTime.parse(SystemConstants.LUNCH_BREAK_END);
    }

    /** Minutes after the scheduled start, retained for attendance display/reporting. */
    public static int calculateLateMinutes(LocalTime timeIn) {
        if (timeIn == null || !timeIn.isAfter(shiftStart())) {
            return 0;
        }
        return (int) Duration.between(shiftStart(), timeIn).toMinutes();
    }

    /** Time after the grace cutoff that is eligible for a payroll lateness deduction. */
    public static int calculateDeductibleLateMinutes(LocalTime timeIn) {
        if (timeIn == null || !timeIn.isAfter(graceCutoff())) {
            return 0;
        }
        return (int) Duration.between(graceCutoff(), timeIn).toMinutes();
    }

    public static LocalTime graceCutoff() {
        return shiftStart().plusMinutes(SystemConstants.GRACE_PERIOD_MINUTES);
    }

    public static boolean isLate(LocalTime timeIn) {
        return timeIn != null && timeIn.isAfter(graceCutoff());
    }

    /**
     * Minutes of scheduled work missed by leaving early. The configured unpaid
     * lunch interval is excluded so a departure before lunch does not count the
     * lunch break itself as undertime.
     */
    public static int calculateUndertimeMinutes(LocalTime timeOut) {
        if (timeOut == null || !timeOut.isBefore(shiftEnd())) {
            return 0;
        }
        LocalTime missedStart = timeOut.isAfter(lunchStart()) ? timeOut : lunchStart();
        long elapsed = Duration.between(timeOut, shiftEnd()).toMinutes();
        long lunchOverlap = Duration.between(missedStart, lunchEnd()).toMinutes();
        long missedMinutes = Math.max(0L, elapsed - Math.max(0L, lunchOverlap));
        return (int) Math.min(Math.round(scheduledPaidHours() * 60.0), missedMinutes);
    }

    /**
     * Calculates regular working hours. It subtracts only the portion of the
     * configured unpaid lunch break that overlaps the employee's time interval,
     * then caps regular hours at the configured normal daily shift duration.
     * Approved overtime is tracked separately in attendance.overtime_hours.
     */
    /** Normal paid working hours configured for one weekday (after the unpaid meal break). */
    public static double scheduledPaidHours() {
        long scheduledMinutes = Duration.between(shiftStart(), shiftEnd()).toMinutes();
        long lunchMinutes = Duration.between(lunchStart(), lunchEnd()).toMinutes();
        return Math.max(0L, scheduledMinutes - lunchMinutes) / 60.0;
    }

    public static double calculateRegularHours(LocalTime timeIn, LocalTime timeOut) {
        if (timeIn == null || timeOut == null) {
            return 0.0;
        }
        if (!timeOut.isAfter(timeIn)) {
            throw new IllegalArgumentException("Time-out must be later than time-in on the same workday.");
        }

        long elapsedMinutes = Duration.between(timeIn, timeOut).toMinutes();
        long lunchOverlap = overlapMinutes(timeIn, timeOut, lunchStart(), lunchEnd());
        long netMinutes = Math.max(0L, elapsedMinutes - lunchOverlap);

        long normalDailyMinutes = Math.round(scheduledPaidHours() * 60.0);

        long regularMinutes = Math.min(netMinutes, normalDailyMinutes);
        return Math.round((regularMinutes / 60.0) * 100.0) / 100.0;
    }

    private static long overlapMinutes(LocalTime firstStart, LocalTime firstEnd,
                                       LocalTime secondStart, LocalTime secondEnd) {
        LocalTime overlapStart = firstStart.isAfter(secondStart) ? firstStart : secondStart;
        LocalTime overlapEnd = firstEnd.isBefore(secondEnd) ? firstEnd : secondEnd;
        if (!overlapEnd.isAfter(overlapStart)) {
            return 0L;
        }
        return Duration.between(overlapStart, overlapEnd).toMinutes();
    }
}
