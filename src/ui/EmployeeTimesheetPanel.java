
package ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.sql.Date;
import java.sql.Time;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;

import model.Attendance;

public class EmployeeTimesheetPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final Color BACKGROUND = new Color(238, 243, 246);
    private static final Color TEXT = new Color(20, 20, 20);
    private static final Color MUTED = new Color(105, 105, 105);
    private static final Color DIVIDER = new Color(205, 209, 212);

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    private final TimesheetTableModel tableModel =
            new TimesheetTableModel();

    private final JTable attendanceTable =
            new JTable(tableModel);

    private final RoundedPanel tableCard =
            new RoundedPanel(18, Color.WHITE);

    private final JLabel emptyLabel =
            new JLabel("No attendance records found.", SwingConstants.CENTER);

    public EmployeeTimesheetPanel() {
        this(Collections.emptyList());
    }

    public EmployeeTimesheetPanel(List<Attendance> attendanceRecords) {

        setBackground(BACKGROUND);
        setLayout(null);
        setPreferredSize(new java.awt.Dimension(810, 600));

        initHeader();
        initAttendanceTable();

        setAttendanceRecords(attendanceRecords);
    }

    // ---------------- HEADER ----------------

    private void initHeader() {

        JLabel title = new JLabel("Timesheet");

        title.setFont(new Font("SansSerif", Font.BOLD, 42));
        title.setForeground(Color.BLACK);
        title.setBounds(34, 36, 520, 52);

        add(title);

        JLabel subtitle = new JLabel("Your recent attendance");

        subtitle.setFont(new Font("SansSerif", Font.PLAIN, 15));
        subtitle.setForeground(TEXT);
        subtitle.setBounds(45, 88, 400, 24);

        add(subtitle);
    }

    // ---------------- TABLE ----------------

    private void initAttendanceTable() {

        tableCard.setBounds(36, 150, 744, 222);
        add(tableCard);

        attendanceTable.setFont(
                new Font("SansSerif", Font.PLAIN, 11)
        );

        attendanceTable.setForeground(TEXT);
        attendanceTable.setBackground(Color.WHITE);
        attendanceTable.setRowHeight(36);
        attendanceTable.setFillsViewportHeight(true);
        attendanceTable.setShowVerticalLines(false);
        attendanceTable.setShowHorizontalLines(true);
        attendanceTable.setGridColor(DIVIDER);
        attendanceTable.setIntercellSpacing(
                new java.awt.Dimension(0, 1)
        );

        attendanceTable.setRowSelectionAllowed(false);
        attendanceTable.setCellSelectionEnabled(false);
        attendanceTable.setFocusable(false);

        attendanceTable.setSelectionBackground(Color.WHITE);
        attendanceTable.setSelectionForeground(TEXT);

        JTableHeader header = attendanceTable.getTableHeader();

        header.setFont(new Font("SansSerif", Font.PLAIN, 11));
        header.setForeground(TEXT);
        header.setBackground(Color.WHITE);
        header.setReorderingAllowed(false);
        header.setResizingAllowed(false);
        header.setPreferredSize(new java.awt.Dimension(0, 36));
        header.setDefaultRenderer(new HeaderRenderer());

        DefaultTableCellRenderer centered =
                new DefaultTableCellRenderer();

        centered.setHorizontalAlignment(SwingConstants.CENTER);
        centered.setBorder(new EmptyBorder(0, 4, 0, 4));

        attendanceTable.getColumnModel()
                .getColumn(0)
                .setCellRenderer(
                        new PaddedCellRenderer(SwingConstants.LEFT)
                );

        attendanceTable.getColumnModel()
                .getColumn(1).setCellRenderer(centered);

        attendanceTable.getColumnModel()
                .getColumn(2).setCellRenderer(centered);

        attendanceTable.getColumnModel()
                .getColumn(3).setCellRenderer(centered);

        attendanceTable.getColumnModel()
                .getColumn(4).setCellRenderer(new StatusRenderer());

        attendanceTable.getColumnModel()
                .getColumn(0).setPreferredWidth(135);

        attendanceTable.getColumnModel()
                .getColumn(1).setPreferredWidth(170);

        attendanceTable.getColumnModel()
                .getColumn(2).setPreferredWidth(170);

        attendanceTable.getColumnModel()
                .getColumn(3).setPreferredWidth(105);

        attendanceTable.getColumnModel()
                .getColumn(4).setPreferredWidth(145);

        JScrollPane scrollPane = new JScrollPane(attendanceTable);

        scrollPane.setBounds(0, 0, 744, 222);
        scrollPane.setBorder(null);
        scrollPane.getViewport().setBackground(Color.WHITE);
        scrollPane.setBackground(Color.WHITE);

        scrollPane.setHorizontalScrollBarPolicy(
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER
        );

        scrollPane.setVerticalScrollBarPolicy(
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED
        );

        tableCard.add(scrollPane);

        emptyLabel.setFont(
                new Font("SansSerif", Font.PLAIN, 13)
        );

        emptyLabel.setForeground(MUTED);
        emptyLabel.setBounds(0, 80, 744, 40);
        emptyLabel.setVisible(false);

        tableCard.add(emptyLabel);
    }

    // ---------------- LOAD DATABASE RECORDS ----------------

    public void setAttendanceRecords(List<Attendance> records) {

        Runnable update = () -> {

            List<Attendance> safeRecords = new ArrayList<>();

            if (records != null) {
                safeRecords.addAll(records);
            }

            Collections.sort(
                    safeRecords,
                    new Comparator<Attendance>() {

                        @Override
                        public int compare(
                                Attendance first,
                                Attendance second) {

                            if (first.getAttendanceDate() == null) {
                                return 1;
                            }

                            if (second.getAttendanceDate() == null) {
                                return -1;
                            }

                            return second.getAttendanceDate()
                                    .compareTo(first.getAttendanceDate());
                        }
                    }
            );

            tableModel.setRecords(safeRecords);

            boolean isEmpty = safeRecords.isEmpty();

            attendanceTable.setVisible(!isEmpty);
            emptyLabel.setVisible(isEmpty);

            tableCard.revalidate();
            tableCard.repaint();
        };

        if (SwingUtilities.isEventDispatchThread()) {
            update.run();
        } else {
            SwingUtilities.invokeLater(update);
        }
    }

    // ---------------- FORMAT DATA ----------------

    private static String formatDate(Date date) {

        return date == null
                ? "—"
                : date.toLocalDate().format(DATE_FORMAT);
    }

    private static String formatTime(Time time) {

        return time == null
                ? "—"
                : time.toLocalTime().format(TIME_FORMAT);
    }

    // ---------------- TABLE MODEL ----------------

    private static class TimesheetTableModel
            extends AbstractTableModel {

        private static final long serialVersionUID = 1L;

        private final String[] columns = {
                "Date",
                "Time In",
                "Time Out",
                "Hours",
                "Status"
        };

        private List<Attendance> records = new ArrayList<>();

        void setRecords(List<Attendance> records) {

            this.records = new ArrayList<>(records);

            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return records.size();
        }

        @Override
        public int getColumnCount() {
            return columns.length;
        }

        @Override
        public String getColumnName(int column) {
            return columns[column];
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {

            Attendance record = records.get(rowIndex);

            switch (columnIndex) {

                case 0:
                    return formatDate(record.getAttendanceDate());

                case 1:
                    return formatTime(record.getTimeIn());

                case 2:
                    return formatTime(record.getTimeOut());

                case 3:
                    return String.format(
                            Locale.ENGLISH,
                            "%.2f",
                            record.getTotalWorkingHours()
                    );

                case 4:
                    return record.getAttendanceStatus() == null
                            ? "—"
                            : record.getAttendanceStatus();

                default:
                    return "";
            }
        }
    }

    // ---------------- HEADER RENDERER ----------------

    private static class HeaderRenderer
            extends DefaultTableCellRenderer {

        private static final long serialVersionUID = 1L;

        HeaderRenderer() {

            setHorizontalAlignment(SwingConstants.CENTER);
            setBackground(Color.WHITE);
            setForeground(TEXT);
            setFont(new Font("SansSerif", Font.PLAIN, 11));

            setBorder(
                    javax.swing.BorderFactory.createMatteBorder(
                            0, 0, 1, 0, DIVIDER
                    )
            );
        }
    }

    // ---------------- CELL RENDERER ----------------

    private static class PaddedCellRenderer
            extends DefaultTableCellRenderer {

        private static final long serialVersionUID = 1L;

        PaddedCellRenderer(int alignment) {

            setHorizontalAlignment(alignment);
            setBorder(new EmptyBorder(0, 24, 0, 4));
            setBackground(Color.WHITE);
            setForeground(TEXT);
        }

        @Override
        public Component getTableCellRendererComponent(
                JTable table,
                Object value,
                boolean isSelected,
                boolean hasFocus,
                int row,
                int column) {

            Component component =
                    super.getTableCellRendererComponent(
                            table, value, false, false, row, column
                    );

            component.setBackground(Color.WHITE);
            component.setForeground(TEXT);

            return component;
        }
    }

    // ---------------- STATUS RENDERER ----------------

    private static class StatusRenderer
            extends JPanel implements TableCellRenderer {

        private static final long serialVersionUID = 1L;

        private String status = "";

        private Color pillColor = new Color(153, 235, 177);
        private Color textColor = new Color(55, 135, 79);

        StatusRenderer() {
            setOpaque(false);
        }

        @Override
        public Component getTableCellRendererComponent(
                JTable table,
                Object value,
                boolean isSelected,
                boolean hasFocus,
                int row,
                int column) {

            status = value == null ? "—" : value.toString();

            String normalized =
                    status.toLowerCase(Locale.ENGLISH);

            if ("late".equals(normalized)) {

                pillColor = new Color(255, 232, 145);
                textColor = new Color(163, 135, 45);

            } else if ("overtime".equals(normalized)) {

                pillColor = new Color(165, 202, 230);
                textColor = new Color(80, 125, 160);

            } else if ("present".equals(normalized)) {

                pillColor = new Color(153, 235, 177);
                textColor = new Color(55, 135, 79);

            } else {

                pillColor = new Color(225, 228, 231);
                textColor = new Color(95, 95, 95);
            }

            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {

            super.paintComponent(g);

            Graphics2D g2 = (Graphics2D) g.create();

            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            Font font = new Font("SansSerif", Font.PLAIN, 10);

            g2.setFont(font);

            int textWidth =
                    g2.getFontMetrics().stringWidth(status);

            int pillWidth = Math.min(
                    getWidth() - 12,
                    Math.max(66, textWidth + 24)
            );

            int pillHeight = 25;

            int x = (getWidth() - pillWidth) / 2;
            int y = (getHeight() - pillHeight) / 2;

            g2.setColor(pillColor);

            g2.fillRoundRect(
                    x, y, pillWidth, pillHeight, 22, 22
            );

            g2.setColor(textColor);

            g2.drawString(
                    status,
                    (getWidth() - textWidth) / 2,
                    y + (pillHeight
                            - g2.getFontMetrics().getHeight()) / 2
                            + g2.getFontMetrics().getAscent()
            );

            g2.dispose();
        }
    }
}
