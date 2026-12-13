package ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/** Small dependency-free Swing calendar picker used by request and history screens. */
public final class DatePickerDialog {
    private DatePickerDialog() { }

    public static LocalDate chooseDate(Component parent, LocalDate initialDate) {
        Window owner = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, "Choose date", Dialog.ModalityType.APPLICATION_MODAL);
        WindowIcon.apply(dialog);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setMinimumSize(new java.awt.Dimension(390, 390));
        dialog.setPreferredSize(new java.awt.Dimension(390, 390));

        LocalDate base = initialDate == null ? LocalDate.now() : initialDate;
        YearMonth[] month = {YearMonth.from(base)};
        LocalDate[] result = {null};
        JLabel monthTitle = new JLabel("", SwingConstants.CENTER);
        JPanel dayGrid = new JPanel(new GridLayout(0, 7, 3, 3));
        dayGrid.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        Runnable render = () -> {
            monthTitle.setText(month[0].format(DateTimeFormatter.ofPattern("MMMM yyyy")));
            dayGrid.removeAll();
            for (String day : new String[]{"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"}) {
                JLabel lbl = new JLabel(day, SwingConstants.CENTER);
                lbl.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
                dayGrid.add(lbl);
            }
            LocalDate first = month[0].atDay(1);
            int offset = first.getDayOfWeek().getValue() - 1;
            for (int i = 0; i < offset; i++) dayGrid.add(new JLabel(""));
            for (int day = 1; day <= month[0].lengthOfMonth(); day++) {
                LocalDate selected = month[0].atDay(day);
                JButton b = new JButton(Integer.toString(day));
                b.setFocusPainted(false);
                if (selected.equals(LocalDate.now())) b.setToolTipText("Today");
                b.addActionListener(e -> { result[0] = selected; dialog.dispose(); });
                dayGrid.add(b);
            }
            // Keep a consistent six-week calendar footprint so the popup
            // never collapses or clips dates in short/long months.
            int cells = dayGrid.getComponentCount();
            while (cells < 49) { dayGrid.add(new JLabel("")); cells++; }
            dayGrid.revalidate();
            dayGrid.repaint();
        };

        JButton previous = new JButton("‹");
        JButton next = new JButton("›");
        previous.addActionListener(e -> { month[0] = month[0].minusMonths(1); render.run(); });
        next.addActionListener(e -> { month[0] = month[0].plusMonths(1); render.run(); });
        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setBorder(BorderFactory.createEmptyBorder(10, 10, 0, 10));
        header.add(previous, BorderLayout.WEST);
        header.add(monthTitle, BorderLayout.CENTER);
        header.add(next, BorderLayout.EAST);

        JButton today = new JButton("Today");
        JButton cancel = new JButton("Cancel");
        today.addActionListener(e -> { result[0] = LocalDate.now(); dialog.dispose(); });
        cancel.addActionListener(e -> dialog.dispose());
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        footer.add(today);
        footer.add(cancel);

        dialog.add(header, BorderLayout.NORTH);
        dialog.add(dayGrid, BorderLayout.CENTER);
        dialog.add(footer, BorderLayout.SOUTH);
        render.run();
        dialog.pack();
        dialog.setMinimumSize(new java.awt.Dimension(390, 390));
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
        return result[0];
    }
}
