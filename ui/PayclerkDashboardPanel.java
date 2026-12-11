
package ui;

import dao.PayrollDAO;
import dao.PayslipDAO;
import model.Payroll;
import model.Payslip;
import model.User;
import service.PayrollService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class PayclerkDashboardPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private final MainFrame mainFrame;
    private final User currentUser;

    private final PayrollDAO payrollDAO = new PayrollDAO();
    private final PayrollService payrollService = new PayrollService();
    private final PayslipDAO payslipDAO = new PayslipDAO();

    private final JTextField startField =
            new JTextField(10);

    private final JTextField endField =
            new JTextField(10);

    private final JComboBox<EmployeeItem> employeeCombo =
            new JComboBox<>();

    private final JTable payrollTable;
    private final DefaultTableModel payrollModel;

    private final JTable payslipTable;
    private final DefaultTableModel payslipModel;

    private final JLabel statusLabel =
            new JLabel("Ready.");

    public PayclerkDashboardPanel(MainFrame mainFrame) {
        this(mainFrame, null);
    }

    public PayclerkDashboardPanel(
            MainFrame mainFrame,
            User currentUser) {

        this.mainFrame = mainFrame;
        this.currentUser = currentUser;

        setLayout(new BorderLayout(10, 10));
        setBackground(new Color(238, 243, 246));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        LocalDate today = LocalDate.now();
        LocalDate start = today.getDayOfMonth() <= 15
                ? today.withDayOfMonth(1)
                : today.withDayOfMonth(16);

        LocalDate end = today.getDayOfMonth() <= 15
                ? today.withDayOfMonth(15)
                : today.withDayOfMonth(today.lengthOfMonth());

        startField.setText(start.toString());
        endField.setText(end.toString());

        payrollModel = new DefaultTableModel(
                new Object[]{
                        "Payroll ID",
                        "Employee",
                        "Position",
                        "Basic Pay",
                        "Overtime",
                        "Gross",
                        "Deductions",
                        "Net Pay",
                        "Status"
                }, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        payrollTable = new JTable(payrollModel);
        payrollTable.setRowHeight(25);

        payslipModel = new DefaultTableModel(
                new Object[]{
                        "Payslip ID",
                        "Payroll ID",
                        "Payslip Number",
                        "Generated At",
                        "File Path"
                }, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        payslipTable = new JTable(payslipModel);
        payslipTable.setRowHeight(25);

        add(buildHeader(), BorderLayout.NORTH);
        add(buildContent(), BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        loadEmployees();
        loadPayroll();
        loadPayslips();
    }

    private JPanel buildHeader() {

        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);

        JLabel title = new JLabel("Payroll Clerk Dashboard");
        title.setFont(new Font("SansSerif", Font.BOLD, 24));

        panel.add(title, BorderLayout.NORTH);

        JPanel controls = new JPanel(
                new FlowLayout(FlowLayout.LEFT));

        controls.setOpaque(false);

        controls.add(new JLabel("Cutoff start:"));
        controls.add(startField);

        controls.add(new JLabel("Cutoff end:"));
        controls.add(endField);

        JButton loadButton = new JButton("Load Payroll");
        loadButton.addActionListener(e -> loadPayroll());

        JButton employeeButton =
                new JButton("Refresh Employees");

        employeeButton.addActionListener(e -> loadEmployees());

        controls.add(loadButton);
        controls.add(employeeButton);

        panel.add(controls, BorderLayout.SOUTH);

        return panel;
    }

    private JPanel buildContent() {

        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setOpaque(false);

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.setOpaque(false);

        top.add(new JLabel("Employee:"));
        employeeCombo.setPreferredSize(new Dimension(250, 28));
        top.add(employeeCombo);

        JButton generateButton =
                new JButton("Generate Draft Payroll");

        generateButton.addActionListener(e -> generatePayroll());

        JButton processButton =
                new JButton("Process Selected");

        processButton.addActionListener(e -> processSelected());

        JButton releaseButton =
                new JButton("Release Selected");

        releaseButton.addActionListener(e -> releaseSelected());

        JButton generatePayslipButton =
                new JButton("Generate Payslip");

        generatePayslipButton.addActionListener(
                e -> generatePayslip());

        JButton refreshPayslipButton =
                new JButton("Refresh Payslips");

        refreshPayslipButton.addActionListener(
                e -> loadPayslips());

        top.add(generateButton);
        top.add(processButton);
        top.add(releaseButton);
        top.add(generatePayslipButton);
        top.add(refreshPayslipButton);

        panel.add(top, BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();

        tabs.addTab(
                "Payroll Processing",
                new JScrollPane(payrollTable));

        tabs.addTab(
                "Payslips",
                new JScrollPane(payslipTable));

        panel.add(tabs, BorderLayout.CENTER);

        return panel;
    }

    private LocalDate getStartDate() {
        return LocalDate.parse(startField.getText().trim());
    }

    private LocalDate getEndDate() {
        return LocalDate.parse(endField.getText().trim());
    }

    private int getProcessedBy() {
        // Set this to the logged-in system_users ID once
        // the User model's actual ID getter is confirmed.
        return 0;
    }

    private void loadEmployees() {

        employeeCombo.removeAllItems();

        try {
            List<PayrollDAO.PayrollEmployee> employees =
                    payrollDAO.getActiveEmployees();

            for (PayrollDAO.PayrollEmployee employee : employees) {
                employeeCombo.addItem(new EmployeeItem(
                        employee.getEmployeeId(),
                        employee.getName(),
                        employee.getPosition()
                ));
            }

            statusLabel.setText(
                    "Loaded " + employees.size() +
                    " active employees.");

        } catch (Exception ex) {
            showError("Unable to load employees.", ex);
        }
    }

    private void generatePayroll() {

        EmployeeItem employee =
                (EmployeeItem) employeeCombo.getSelectedItem();

        if (employee == null) {
            JOptionPane.showMessageDialog(
                    this,
                    "No active employee selected.",
                    "Payroll",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            Payroll payroll = payrollService.generateDraft(
                    employee.id,
                    getStartDate(),
                    getEndDate(),
                    getProcessedBy()
            );

            boolean saved = payrollService.saveDraft(payroll);

            if (!saved) {
                JOptionPane.showMessageDialog(
                        this,
                        "A payroll record already exists for this employee and cutoff.",
                        "Duplicate Payroll",
                        JOptionPane.WARNING_MESSAGE);
                return;
            }

            JOptionPane.showMessageDialog(
                    this,
                    "Draft payroll saved successfully.",
                    "Payroll",
                    JOptionPane.INFORMATION_MESSAGE);

            loadPayroll();

        } catch (Exception ex) {
            showError("Unable to generate payroll.", ex);
        }
    }

    private void loadPayroll() {

        payrollModel.setRowCount(0);

        try {
            List<Payroll> records =
                    payrollService.getPayrollByPeriod(
                            getStartDate(),
                            getEndDate());

            for (Payroll p : records) {
                payrollModel.addRow(new Object[]{
                        p.getPayrollId(),
                        p.getEmployeeName(),
                        p.getPosition(),
                        peso(p.getBasicPay()),
                        peso(p.getOvertimePay()),
                        peso(p.getGrossPay()),
                        peso(p.getTotalDeductions()),
                        peso(p.getNetPay()),
                        p.getPayrollStatus()
                });
            }

            statusLabel.setText(
                    "Loaded " + records.size() +
                    " payroll records.");

        } catch (Exception ex) {
            showError("Unable to load payroll records.", ex);
        }
    }

    private void processSelected() {

        int row = payrollTable.getSelectedRow();

        if (row < 0) {
            warnSelectPayroll();
            return;
        }

        int id = Integer.parseInt(
                payrollModel.getValueAt(row, 0).toString());

        try {
            boolean updated = payrollService.processPayroll(id);

            if (updated) {
                JOptionPane.showMessageDialog(
                        this,
                        "Payroll processed successfully.");
            } else {
                JOptionPane.showMessageDialog(
                        this,
                        "Payroll was not updated. It may already be released.");
            }

            loadPayroll();

        } catch (Exception ex) {
            showError("Unable to process payroll.", ex);
        }
    }

    private void releaseSelected() {

        int row = payrollTable.getSelectedRow();

        if (row < 0) {
            warnSelectPayroll();
            return;
        }

        int id = Integer.parseInt(
                payrollModel.getValueAt(row, 0).toString());

        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Release this payroll?",
                "Confirm Release",
                JOptionPane.YES_NO_OPTION);

        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            boolean updated = payrollService.releasePayroll(id);

            if (updated) {
                JOptionPane.showMessageDialog(
                        this,
                        "Payroll released successfully.");
            } else {
                JOptionPane.showMessageDialog(
                        this,
                        "Payroll was not updated. It may already be released.");
            }

            loadPayroll();

        } catch (Exception ex) {
            showError("Unable to release payroll.", ex);
        }
    }

    private void generatePayslip() {

        int row = payrollTable.getSelectedRow();

        if (row < 0) {
            warnSelectPayroll();
            return;
        }

        int payrollId = Integer.parseInt(
                payrollModel.getValueAt(row, 0).toString());

        String payrollStatus =
                payrollModel.getValueAt(row, 8).toString();

        if (!"Released".equalsIgnoreCase(payrollStatus)) {
            JOptionPane.showMessageDialog(
                    this,
                    "Release the payroll before generating its payslip.",
                    "Payslip",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            boolean generated =
                    payslipDAO.generatePayslipRecord(payrollId);

            if (generated) {
                JOptionPane.showMessageDialog(
                        this,
                        "Payslip record generated successfully.");
            } else {
                JOptionPane.showMessageDialog(
                        this,
                        "A payslip already exists for this payroll.");
            }

            loadPayslips();

        } catch (Exception ex) {
            showError("Unable to generate payslip.", ex);
        }
    }

    private void loadPayslips() {

        payslipModel.setRowCount(0);

        try {
            List<Payslip> list = payslipDAO.getPayslips();

            for (Payslip p : list) {
                payslipModel.addRow(new Object[]{
                        p.getPayslipId(),
                        p.getPayrollId(),
                        p.getPayslipNumber(),
                        p.getGeneratedAt(),
                        p.getFilePath()
                });
            }

            statusLabel.setText(
                    "Loaded " + list.size() + " payslips.");

        } catch (Exception ex) {
            showError("Unable to load payslips.", ex);
        }
    }

    private void warnSelectPayroll() {
        JOptionPane.showMessageDialog(
                this,
                "Please select a payroll record first.",
                "Payroll",
                JOptionPane.WARNING_MESSAGE);
    }

    private String peso(BigDecimal amount) {
        return "₱" + (amount == null
                ? "0.00"
                : amount.setScale(2, java.math.RoundingMode.HALF_UP)
                        .toString());
    }

    private void showError(String message, Exception ex) {
        ex.printStackTrace();

        JOptionPane.showMessageDialog(
                this,
                message + "\n" + ex.getMessage(),
                "Database Error",
                JOptionPane.ERROR_MESSAGE);

        statusLabel.setText(message);
    }

    private static class EmployeeItem {
        final int id;
        final String name;
        final String position;

        EmployeeItem(int id, String name, String position) {
            this.id = id;
            this.name = name;
            this.position = position;
        }

        @Override
        public String toString() {
            return name + " - " + position;
        }
    }
}
