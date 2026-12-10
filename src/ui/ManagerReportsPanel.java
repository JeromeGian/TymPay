package ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.util.Locale;

import javax.swing.JPanel;

import model.SystemConstants;

/**
 * Manager Reports content panel (810x600).
 * Displays KPI summary cards, the weekly attendance bar chart, and today's breakdown.
 */
public class ManagerReportsPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private int[] stats;        // {total, present, late, absent}
    private int[] weeklyCounts; // present per day, Mon to Fri

    public ManagerReportsPanel(int[] stats, int[] weeklyCounts) {
        this.stats = (stats != null) ? stats : new int[] {0, 0, 0, 0};
        this.weeklyCounts = (weeklyCounts != null) ? weeklyCounts : new int[] {0, 0, 0, 0, 0};

        setPreferredSize(new Dimension(
                ManagerDashboardPanel.VIEW_WIDTH,
                ManagerDashboardPanel.VIEW_HEIGHT));
        setBackground(ManagerDashboardPanel.BG);
        setLayout(null);

        rebuildContent();
    }

    public void setReportData(int[] stats, int[] weeklyCounts) {
        if (stats != null) {
            this.stats = stats;
        }
        if (weeklyCounts != null) {
            this.weeklyCounts = weeklyCounts;
        }
        rebuildContent();
    }

    private void rebuildContent() {
        removeAll();
        ManagerDashboardPanel.addHeader(this, "Reports", "Attendance summary for this week");

        double rate = stats[0] == 0 ? 0 : stats[1] * 100.0 / stats[0];
        int weekTotal = 0;
        for (int count : weeklyCounts) {
            weekTotal += count;
        }
        double average = weeklyCounts.length == 0 ? 0 : (double) weekTotal / weeklyCounts.length;

        addReportCard("Attendance rate today", String.format(Locale.ENGLISH, "%.1f%%", rate),
                "Present out of active employees", ManagerDashboardPanel.GREEN_TEXT, 16);
        addReportCard("Average present per day", String.format(Locale.ENGLISH, "%.1f", average),
                "Monday to Friday", Color.BLACK, 276);
        addReportCard("Late arrivals today", String.valueOf(stats[2]),
                "Based on assigned schedule", ManagerDashboardPanel.RED, 536);

        // Weekly chart card
        RoundedPanel chartCard = new RoundedPanel(16, Color.WHITE);
        chartCard.setBounds(16, 206, 520, 300);
        add(chartCard);
        chartCard.add(ManagerDashboardPanel.label(
                "Present per day this week", Font.BOLD, 15, Color.BLACK, 16, 10, 300, 22));
        ManagerDashboardPanel.addLine(chartCard, 42, 520);

        ManagerDashboardPanel.BarChart chart = new ManagerDashboardPanel.BarChart(weeklyCounts);
        chart.setBounds(0, 48, 520, 244);
        chartCard.add(chart);

        // Today's breakdown card
        RoundedPanel breakdown = new RoundedPanel(16, Color.WHITE);
        breakdown.setBounds(548, 206, 238, 300);
        add(breakdown);
        breakdown.add(ManagerDashboardPanel.label(
                "Today's breakdown", Font.BOLD, 15, Color.BLACK, 16, 10, 200, 22));
        ManagerDashboardPanel.addLine(breakdown, 42, 238);

        addBreakdownRow(breakdown, SystemConstants.STATUS_PRESENT, "On time", stats[1] - stats[2], 62);
        addBreakdownRow(breakdown, SystemConstants.STATUS_LATE, "Late", stats[2], 112);
        addBreakdownRow(breakdown, SystemConstants.STATUS_ABSENT, "Absent", stats[3], 162);
        ManagerDashboardPanel.addLine(breakdown, 212, 238);

        breakdown.add(ManagerDashboardPanel.label(
                "Total employees", Font.PLAIN, 12, ManagerDashboardPanel.GRAY_TEXT, 16, 224, 120, 22));
        breakdown.add(ManagerDashboardPanel.rightLabel(
                String.valueOf(stats[0]), Font.BOLD, 14, Color.BLACK, 150, 224, 72, 22));

        revalidate();
        repaint();
    }

    private void addReportCard(String title, String value, String note, Color valueColor, int x) {
        RoundedPanel card = new RoundedPanel(16, Color.WHITE);
        card.setBounds(x, 104, 250, 84);
        add(card);

        card.add(ManagerDashboardPanel.label(
                title, Font.PLAIN, 12, ManagerDashboardPanel.GRAY_TEXT, 12, 5, 230, 18));
        card.add(ManagerDashboardPanel.label(
                value, Font.BOLD, 26, valueColor, 14, 24, 220, 32));
        card.add(ManagerDashboardPanel.label(
                note, Font.PLAIN, 11, ManagerDashboardPanel.GRAY_TEXT, 12, 60, 230, 18));
    }

    private void addBreakdownRow(RoundedPanel card, String badgeStatus, String text, int value, int y) {
        ManagerDashboardPanel.StatusBadge badge = ManagerDashboardPanel.createBadge(badgeStatus);
        badge.setText(text);
        badge.setBounds(16, y, 78, 24);
        card.add(badge);
        card.add(ManagerDashboardPanel.rightLabel(
                String.valueOf(value), Font.BOLD, 18, Color.BLACK, 120, y - 2, 102, 28));
    }
}