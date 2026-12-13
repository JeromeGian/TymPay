package model;

import java.math.BigDecimal;

public final class AttendancePayrollSummary {
    private final BigDecimal overtimeHours;
    private final BigDecimal weightedOvertimeHours;
    private final BigDecimal premiumWeightedHours;
    private final int absentDays;
    private final int halfDays;
    private final int lateMinutes;
    private final int undertimeMinutes;

    public AttendancePayrollSummary(BigDecimal overtimeHours, BigDecimal weightedOvertimeHours,
            BigDecimal premiumWeightedHours, int absentDays, int halfDays,
            int lateMinutes, int undertimeMinutes) {
        this.overtimeHours = safeHours(overtimeHours);
        this.weightedOvertimeHours = safeHours(weightedOvertimeHours);
        this.premiumWeightedHours = safeHours(premiumWeightedHours);
        this.absentDays = Math.max(0, absentDays);
        this.halfDays = Math.max(0, halfDays);
        this.lateMinutes = Math.max(0, lateMinutes);
        this.undertimeMinutes = Math.max(0, undertimeMinutes);
    }

    public BigDecimal getOvertimeHours() { return overtimeHours; }
    public BigDecimal getWeightedOvertimeHours() { return weightedOvertimeHours; }
    public BigDecimal getPremiumWeightedHours() { return premiumWeightedHours; }
    public int getAbsentDays() { return absentDays; }
    public int getHalfDays() { return halfDays; }
    public int getLateMinutes() { return lateMinutes; }
    public int getUndertimeMinutes() { return undertimeMinutes; }

    private static BigDecimal safeHours(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value.max(BigDecimal.ZERO);
    }
}

