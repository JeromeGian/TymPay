package ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JSpinner;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

import dao.EmployeeDAO;
import model.Employee;
import model.JobPosition;
import model.SystemConstants;
import dao.JobPositionDAO;
import dao.EmployeeLeaveEligibilityDAO;
import model.User;

/**
 * Manager Employees content panel. Manages the live employee directory,
 * detail card, Add Employee form, and Edit Employee form via a responsive CardLayout.
 */
public class ManagerEmployeesPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String CARD_LIST = "List";
    private static final String CARD_ADD = "Add";
    private static final String CARD_EDIT = "Edit";

    private static final int EMPLOYEES_PER_PAGE = 8;
    private static final String SEARCH_PLACEHOLDER = "Search by name or employee ID";

    private static final DateTimeFormatter DISPLAY_HIRE_DATE =
            DateTimeFormatter.ofPattern("MMMM dd, yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter INPUT_DATE_FORMAT =
            DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.ENGLISH);

    private final EmployeeDAO employeeDAO = new EmployeeDAO();
    private final Runnable onDataChanged;
    private final User currentUser;
    private final EmployeeLeaveEligibilityDAO leaveEligibilityDAO = new EmployeeLeaveEligibilityDAO();

    private final CardLayout subLayout = new CardLayout();
    private final JPanel subHost = new JPanel(subLayout);

    private List<Employee> allEmployees = new ArrayList<>();
    private List<Employee> filteredEmployees = new ArrayList<>();
    private List<Employee> currentPageEmployees = new ArrayList<>();
    private Employee selectedEmployee;
    private int employeePage = 0;

    // Directory list components
    private JTextField txtEmployeeSearch;
    private JComboBox<String> cmbDepartmentFilter;
    private JComboBox<String> cmbEmployeeStatusFilter;
    private DefaultTableModel employeesTableModel;
    private JTable employeesTable;
    private JLabel lblEmployeePagination;
    private ManagerDashboardPanel.RoundedButton btnPrevPage;
    private ManagerDashboardPanel.RoundedButton btnNextPage;
    private JPanel employeeDetailPanel;

    // Add Employee form fields
    private JTextField txtAddFirstName;
    private JTextField txtAddLastName;
    private JTextField txtAddDob;
    private JTextField txtAddContact;
    private JTextField txtAddAddress;
    private JComboBox<String> cmbAddSex;
    private JTextField txtAddEmpCode;
    private JTextField txtAddDateHired;
    private JComboBox<JobPosition> cmbAddPosition;
    private JLabel lblAddSalaryRange;
    private JTextField txtAddBasicSalary;
    private JTextField txtAddDepartment;
    private JComboBox<String> cmbAddEmploymentType;
    private JTextField txtAddContractStartDate;
    private JTextField txtAddContractEndDate;
    private JPanel addContractDateSection;

    // Edit Employee form fields
    private Employee editingEmployee;
    private JTextField txtEditFirstName;
    private JTextField txtEditLastName;
    private JTextField txtEditDob;
    private JTextField txtEditContact;
    private JTextField txtEditAddress;
    private JComboBox<String> cmbEditSex;
    private JTextField txtEditEmpCode;
    private JTextField txtEditDateHired;
    private JComboBox<JobPosition> cmbEditPosition;
    private JLabel lblEditSalaryRange;
    private JTextField txtEditDepartment;
    private JTextField txtEditBasicSalary;
    private JComboBox<String> cmbEditEmploymentType;
    private JTextField txtEditContractStartDate;
    private JTextField txtEditContractEndDate;
    private JPanel editContractDateSection;

    public ManagerEmployeesPanel(Runnable onDataChanged) {
        this(null, onDataChanged);
    }

    public ManagerEmployeesPanel(User currentUser, Runnable onDataChanged) {
        this.currentUser = currentUser;
        this.onDataChanged = onDataChanged;

        setPreferredSize(new Dimension(
                ManagerDashboardPanel.VIEW_WIDTH,
                ManagerDashboardPanel.VIEW_HEIGHT));
        setBackground(ManagerDashboardPanel.BG);
        setLayout(new BorderLayout());

        subHost.setOpaque(false);
        add(subHost, BorderLayout.CENTER);

        loadEmployeesData();

        subHost.add(buildDirectoryView(), CARD_LIST);
        subHost.add(buildAddEmployeeView(), CARD_ADD);
        subHost.add(buildEditEmployeeView(), CARD_EDIT);

        showListAndRefresh();
    }

    public void showListAndRefresh() {
        loadEmployeesData();
        reloadDepartmentDropdown();
        refreshEmployeesTable();
        subLayout.show(subHost, CARD_LIST);
    }

    private void loadEmployeesData() {
        List<Employee> dbEmployees = employeeDAO.getAllEmployees();
        allEmployees = (dbEmployees != null) ? dbEmployees : new ArrayList<>();
    }

    // =====================================================================
    // RESPONSIVE EMPLOYEE DIRECTORY VIEW
    // =====================================================================

    private JPanel buildDirectoryView() {
        JPanel view = new JPanel(new BorderLayout(0, 14));
        view.setOpaque(false);
        view.setBorder(BorderFactory.createEmptyBorder(18, 20, 20, 20));

        // Top section: Header bar + Search/Department filter bar
        JPanel topArea = new JPanel();
        topArea.setOpaque(false);
        topArea.setLayout(new BoxLayout(topArea, BoxLayout.Y_AXIS));

        JPanel headerBar = new JPanel(new BorderLayout(16, 0));
        headerBar.setOpaque(false);
        headerBar.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel titleBox = new JPanel();
        titleBox.setOpaque(false);
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));

        JLabel lblTitle = new JLabel("Employees");
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 32));
        lblTitle.setForeground(Color.BLACK);
        titleBox.add(lblTitle);

        titleBox.add(Box.createVerticalStrut(4));

        JLabel lblSub = new JLabel("View your team's records");
        lblSub.setFont(new Font("SansSerif", Font.PLAIN, 15));
        lblSub.setForeground(ManagerDashboardPanel.GRAY_TEXT);
        titleBox.add(lblSub);

        headerBar.add(titleBox, BorderLayout.CENTER);

        JPanel addBtnHolder = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 6));
        addBtnHolder.setOpaque(false);

        ManagerDashboardPanel.RoundedButton btnAddEmployee =
                new ManagerDashboardPanel.RoundedButton(
                        "+ Add employee",
                        ManagerDashboardPanel.GREEN_BTN,
                        Color.WHITE,
                        14);
        btnAddEmployee.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnAddEmployee.setMargin(new Insets(0, 14, 0, 14));
        btnAddEmployee.setPreferredSize(new Dimension(148, 36));
        btnAddEmployee.addActionListener(e -> openAddEmployeeForm());
        addBtnHolder.add(btnAddEmployee);

        headerBar.add(addBtnHolder, BorderLayout.EAST);
        topArea.add(headerBar);

        topArea.add(Box.createVerticalStrut(14));

        // Search & Department Filter Row
        JPanel filterBar = new JPanel(new BorderLayout(12, 0));
        filterBar.setOpaque(false);
        filterBar.setAlignmentX(Component.LEFT_ALIGNMENT);
        filterBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));

        RoundedPanel searchBox = new RoundedPanel(18, Color.WHITE);
        searchBox.setLayout(new BorderLayout());
        searchBox.setPreferredSize(new Dimension(0, 40));

        txtEmployeeSearch = new JTextField(SEARCH_PLACEHOLDER);
        txtEmployeeSearch.setFont(new Font("SansSerif", Font.PLAIN, 13));
        txtEmployeeSearch.setForeground(ManagerDashboardPanel.GRAY_TEXT);
        txtEmployeeSearch.setBorder(BorderFactory.createEmptyBorder(6, 16, 6, 16));
        txtEmployeeSearch.setOpaque(false);
        txtEmployeeSearch.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                if (SEARCH_PLACEHOLDER.equals(txtEmployeeSearch.getText())) {
                    txtEmployeeSearch.setText("");
                    txtEmployeeSearch.setForeground(Color.BLACK);
                }
            }

            @Override
            public void focusLost(FocusEvent e) {
                if (txtEmployeeSearch.getText().trim().isEmpty()) {
                    txtEmployeeSearch.setText(SEARCH_PLACEHOLDER);
                    txtEmployeeSearch.setForeground(ManagerDashboardPanel.GRAY_TEXT);
                }
            }
        });
        txtEmployeeSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                employeePage = 0;
                refreshEmployeesTable();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                employeePage = 0;
                refreshEmployeesTable();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                employeePage = 0;
                refreshEmployeesTable();
            }
        });
        searchBox.add(txtEmployeeSearch, BorderLayout.CENTER);
        filterBar.add(searchBox, BorderLayout.CENTER);

        cmbEmployeeStatusFilter = new JComboBox<>(new String[] {"Active employees", "Inactive / Deactivated employees"});
        cmbEmployeeStatusFilter.setFont(new Font("SansSerif", Font.PLAIN, 12));
        cmbEmployeeStatusFilter.setBackground(Color.WHITE);
        cmbEmployeeStatusFilter.setPreferredSize(new Dimension(205, 40));
        cmbEmployeeStatusFilter.addActionListener(e -> {
            employeePage = 0;
            refreshEmployeesTable();
        });
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        filters.setOpaque(false);
        filters.add(cmbEmployeeStatusFilter);

        cmbDepartmentFilter = new JComboBox<>();
        cmbDepartmentFilter.setFont(new Font("SansSerif", Font.PLAIN, 12));
        cmbDepartmentFilter.setBackground(Color.WHITE);
        cmbDepartmentFilter.setPreferredSize(new Dimension(210, 40));
        cmbDepartmentFilter.addActionListener(e -> {
            employeePage = 0;
            refreshEmployeesTable();
        });
        filters.add(cmbDepartmentFilter);
        filterBar.add(filters, BorderLayout.EAST);

        topArea.add(filterBar);
        view.add(topArea, BorderLayout.NORTH);

        // Give the employee directory more width; detail card remains compact.
        JPanel splitHost = new JPanel(new GridBagLayout());
        splitHost.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1.0;

        gbc.gridx = 0;
        gbc.weightx = 0.72;
        gbc.insets = new Insets(0, 0, 0, 16);
        splitHost.add(buildDirectoryTableCard(), gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.28;
        gbc.insets = new Insets(0, 0, 0, 0);
        employeeDetailPanel = new RoundedPanel(16, Color.WHITE);
        employeeDetailPanel.setLayout(new BorderLayout());
        employeeDetailPanel.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        splitHost.add(employeeDetailPanel, gbc);

        view.add(splitHost, BorderLayout.CENTER);
        return view;
    }

    private JPanel buildDirectoryTableCard() {
        RoundedPanel tableCard = new RoundedPanel(16, Color.WHITE);
        tableCard.setLayout(new BorderLayout(0, 8));
        tableCard.setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));

        employeesTableModel = ManagerDashboardPanel.newTableModel("ID", "Name", "Position", "Date hired");
        employeesTable = ManagerDashboardPanel.createPlainTable(employeesTableModel, 125, 190, 175, 150);
        employeesTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        employeesTable.setRowHeight(44);
        employeesTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        employeesTable.getColumnModel().getColumn(0).setCellRenderer(new MutedCellRenderer());
        employeesTable.getColumnModel().getColumn(3).setCellRenderer(new RightAlignedCellRenderer());

        employeesTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int row = employeesTable.getSelectedRow();
                if (row >= 0 && row < currentPageEmployees.size()) {
                    selectedEmployee = currentPageEmployees.get(row);
                    rebuildEmployeeDetailCard();
                }
            }
        });

        JScrollPane scroll = new JScrollPane(employeesTable);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        scroll.getViewport().setBackground(Color.WHITE);
        tableCard.add(scroll, BorderLayout.CENTER);

        // Pagination footer
        JPanel paginationBar = new JPanel(new BorderLayout(8, 0));
        paginationBar.setOpaque(false);
        paginationBar.setBorder(BorderFactory.createEmptyBorder(4, 6, 0, 6));

        lblEmployeePagination = new JLabel("Showing 0 of 0 employees");
        lblEmployeePagination.setFont(new Font("SansSerif", Font.PLAIN, 12));
        lblEmployeePagination.setForeground(ManagerDashboardPanel.GRAY_TEXT);
        paginationBar.add(lblEmployeePagination, BorderLayout.WEST);

        JPanel pageButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        pageButtons.setOpaque(false);

        btnPrevPage = new ManagerDashboardPanel.RoundedButton(
                "Previous", Color.WHITE, ManagerDashboardPanel.GRAY_TEXT, 18);
        btnPrevPage.setBorderColor(ManagerDashboardPanel.LINE);
        btnPrevPage.setFont(new Font("SansSerif", Font.PLAIN, 12));
        btnPrevPage.setMargin(new Insets(0, 12, 0, 12));
        btnPrevPage.setPreferredSize(new Dimension(88, 30));
        btnPrevPage.addActionListener(e -> {
            if (employeePage > 0) {
                employeePage--;
                refreshEmployeesTable();
            }
        });
        pageButtons.add(btnPrevPage);

        btnNextPage = new ManagerDashboardPanel.RoundedButton(
                "Next", Color.WHITE, ManagerDashboardPanel.GRAY_TEXT, 18);
        btnNextPage.setBorderColor(ManagerDashboardPanel.LINE);
        btnNextPage.setFont(new Font("SansSerif", Font.PLAIN, 12));
        btnNextPage.setMargin(new Insets(0, 12, 0, 12));
        btnNextPage.setPreferredSize(new Dimension(76, 30));
        btnNextPage.addActionListener(e -> {
            int maxPage = Math.max(0, (filteredEmployees.size() - 1) / EMPLOYEES_PER_PAGE);
            if (employeePage < maxPage) {
                employeePage++;
                refreshEmployeesTable();
            }
        });
        pageButtons.add(btnNextPage);

        paginationBar.add(pageButtons, BorderLayout.EAST);
        tableCard.add(paginationBar, BorderLayout.SOUTH);

        return tableCard;
    }

    private void reloadDepartmentDropdown() {
        if (cmbDepartmentFilter == null) {
            return;
        }
        String previous = (String) cmbDepartmentFilter.getSelectedItem();
        Set<String> departments = new LinkedHashSet<>();
        departments.add("All departments");
        for (Employee e : allEmployees) {
            if (e.getDepartment() != null && !e.getDepartment().isBlank()) {
                departments.add(e.getDepartment().trim());
            }
        }
        cmbDepartmentFilter.removeAllItems();
        for (String dept : departments) {
            cmbDepartmentFilter.addItem(dept);
        }
        if (previous != null && departments.contains(previous)) {
            cmbDepartmentFilter.setSelectedItem(previous);
        }
    }

    private void refreshEmployeesTable() {
        if (employeesTableModel == null) {
            return;
        }

        String rawSearch = (txtEmployeeSearch == null) ? "" : txtEmployeeSearch.getText().trim();
        String query = SEARCH_PLACEHOLDER.equals(rawSearch) ? "" : rawSearch.toLowerCase(Locale.ENGLISH);
        boolean showInactive = cmbEmployeeStatusFilter != null
                && "Inactive / Deactivated employees".equals(cmbEmployeeStatusFilter.getSelectedItem());
        String selectedDept = (cmbDepartmentFilter == null || cmbDepartmentFilter.getSelectedItem() == null)
                ? "All departments"
                : cmbDepartmentFilter.getSelectedItem().toString();

        filteredEmployees = new ArrayList<>();
        for (Employee e : allEmployees) {
            boolean matchesStatus = showInactive
                    ? SystemConstants.ACCOUNT_INACTIVE.equalsIgnoreCase(e.getEmployeeStatus())
                    : SystemConstants.ACCOUNT_ACTIVE.equalsIgnoreCase(e.getEmployeeStatus());
            if (!matchesStatus) continue;
            boolean matchesDept = "All departments".equalsIgnoreCase(selectedDept)
                    || (e.getDepartment() != null && selectedDept.equalsIgnoreCase(e.getDepartment().trim()));
            if (!matchesDept) {
                continue;
            }

            if (query.isEmpty()) {
                filteredEmployees.add(e);
            } else {
                String code = getDisplayCode(e).toLowerCase(Locale.ENGLISH);
                String full = (e.getFirstName() + " " + e.getLastName()).toLowerCase(Locale.ENGLISH);
                String rev = (e.getLastName() + ", " + e.getFirstName()).toLowerCase(Locale.ENGLISH);
                if (code.contains(query) || full.contains(query) || rev.contains(query)
                        || String.valueOf(e.getEmployeeId()).contains(query)) {
                    filteredEmployees.add(e);
                }
            }
        }

        int totalFiltered = filteredEmployees.size();
        int maxPage = Math.max(0, (totalFiltered - 1) / EMPLOYEES_PER_PAGE);
        if (employeePage > maxPage) {
            employeePage = maxPage;
        }

        int start = employeePage * EMPLOYEES_PER_PAGE;
        int end = Math.min(start + EMPLOYEES_PER_PAGE, totalFiltered);

        currentPageEmployees = new ArrayList<>();
        employeesTableModel.setRowCount(0);

        for (int i = start; i < end; i++) {
            Employee e = filteredEmployees.get(i);
            currentPageEmployees.add(e);
            String tableId = getDisplayCode(e).replace("-", " - ");
            String tableName = (e.getLastName() != null ? e.getLastName() : "")
                    + ", " + (e.getFirstName() != null ? e.getFirstName() : "");
            String position = (e.getPosition() != null && !e.getPosition().isBlank()) ? e.getPosition() : "-";
            String hired = (e.getDateHired() != null) ? e.getDateHired().format(DISPLAY_HIRE_DATE) : "-";

            employeesTableModel.addRow(new Object[] {tableId, tableName, position, hired});
        }

        lblEmployeePagination.setText("Showing " + currentPageEmployees.size() + " of " + totalFiltered + " employees");
        btnPrevPage.setEnabled(employeePage > 0);
        btnNextPage.setEnabled(end < totalFiltered);

        if (!currentPageEmployees.isEmpty()) {
            int rowToSelect = 0;
            if (selectedEmployee != null) {
                for (int i = 0; i < currentPageEmployees.size(); i++) {
                    if (currentPageEmployees.get(i).getEmployeeId() == selectedEmployee.getEmployeeId()) {
                        rowToSelect = i;
                        break;
                    }
                }
            }
            employeesTable.setRowSelectionInterval(rowToSelect, rowToSelect);
            selectedEmployee = currentPageEmployees.get(rowToSelect);
        } else {
            selectedEmployee = null;
        }
        rebuildEmployeeDetailCard();
    }

    private void rebuildEmployeeDetailCard() {
        if (employeeDetailPanel == null) {
            return;
        }
        employeeDetailPanel.removeAll();

        if (selectedEmployee == null) {
            JLabel lblEmpty = new JLabel("Select an employee to view details.", SwingConstants.CENTER);
            lblEmpty.setFont(new Font("SansSerif", Font.PLAIN, 13));
            lblEmpty.setForeground(ManagerDashboardPanel.GRAY_TEXT);
            employeeDetailPanel.add(lblEmpty, BorderLayout.CENTER);
            employeeDetailPanel.revalidate();
            employeeDetailPanel.repaint();
            return;
        }

        final String first = selectedEmployee.getFirstName() != null ? selectedEmployee.getFirstName().trim() : "";
        final String last = selectedEmployee.getLastName() != null ? selectedEmployee.getLastName().trim() : "";
        final String initials = ((first.isEmpty() ? "" : first.substring(0, 1))
                + (last.isEmpty() ? "" : last.substring(0, 1))).toUpperCase(Locale.ENGLISH);

        // Top Header: Avatar + Full Name + Position/Department
        JPanel profileHeader = new JPanel(new BorderLayout(12, 0));
        profileHeader.setOpaque(false);
        profileHeader.setBorder(BorderFactory.createEmptyBorder(0, 0, 14, 0));

        JPanel avatar = new JPanel() {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = ManagerDashboardPanel.smooth(g);
                g2.setColor(ManagerDashboardPanel.NAVY_DARK);
                g2.fillOval(0, 0, getWidth(), getHeight());
                g2.setColor(Color.WHITE);
                g2.setFont(new Font("SansSerif", Font.BOLD, 16));
                FontMetrics fm = g2.getFontMetrics();
                int tx = (getWidth() - fm.stringWidth(initials)) / 2;
                int ty = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(initials, tx, ty);
                g2.dispose();
            }
        };
        avatar.setOpaque(false);
        avatar.setPreferredSize(new Dimension(48, 48));
        profileHeader.add(avatar, BorderLayout.WEST);

        JPanel nameStack = new JPanel();
        nameStack.setOpaque(false);
        nameStack.setLayout(new BoxLayout(nameStack, BoxLayout.Y_AXIS));

        String fullName = (first + " " + last).trim();
        String role = (selectedEmployee.getPosition() != null && !selectedEmployee.getPosition().isBlank())
                ? selectedEmployee.getPosition()
                : "Staff";

        JLabel lblFullName = new JLabel(fullName);
        lblFullName.setFont(new Font("SansSerif", Font.BOLD, 16));
        lblFullName.setForeground(Color.BLACK);
        nameStack.add(lblFullName);

        nameStack.add(Box.createVerticalStrut(3));

        JLabel lblRole = new JLabel(role);
        lblRole.setFont(new Font("SansSerif", Font.PLAIN, 12));
        lblRole.setForeground(ManagerDashboardPanel.GRAY_TEXT);
        nameStack.add(lblRole);

        profileHeader.add(nameStack, BorderLayout.CENTER);
        employeeDetailPanel.add(profileHeader, BorderLayout.NORTH);

        // Center Details List
        JPanel fieldsList = new JPanel();
        fieldsList.setOpaque(false);
        fieldsList.setLayout(new BoxLayout(fieldsList, BoxLayout.Y_AXIS));

        addDetailRow(fieldsList, "Employee ID", getDisplayCode(selectedEmployee));
        addDetailRow(fieldsList, "Sex", selectedEmployee.getSex() != null
                ? selectedEmployee.getSex() : "Not recorded — edit employee profile");
        addDetailRow(fieldsList, "Type of employee",
                selectedEmployee.getEmploymentStatus() != null
                        ? selectedEmployee.getEmploymentStatus()
                        : SystemConstants.EMPLOYMENT_REGULAR);
        addDetailRow(fieldsList, "Date hired",
                selectedEmployee.getDateHired() != null
                        ? selectedEmployee.getDateHired().format(DISPLAY_HIRE_DATE)
                        : "-");
        if (SystemConstants.EMPLOYMENT_CONTRACTUAL.equals(selectedEmployee.getEmploymentStatus())) {
            String contractStart = selectedEmployee.getContractStartDate() != null
                    ? selectedEmployee.getContractStartDate().format(DISPLAY_HIRE_DATE) : "-";
            String contractEnd = selectedEmployee.getContractEndDate() != null
                    ? selectedEmployee.getContractEndDate().format(DISPLAY_HIRE_DATE) : "-";
            addDetailRow(fieldsList, "Contract period", contractStart + " – " + contractEnd);
        }
        addDetailRow(fieldsList, "Contact",
                selectedEmployee.getContactNumber() != null && !selectedEmployee.getContactNumber().isBlank()
                        ? selectedEmployee.getContactNumber()
                        : "-");
        addDetailRow(fieldsList, "Work Schedule",
                employeeDAO.getShiftScheduleText(selectedEmployee.getShiftId()));

        String salaryText = selectedEmployee.getBasicSalary() != null
                ? String.format("₱%,.2f", selectedEmployee.getBasicSalary())
                : "₱0.00";
        addDetailRow(fieldsList, "Basic salary (monthly)", salaryText);

        JPanel fieldsWrapper = new JPanel(new BorderLayout());
        fieldsWrapper.setOpaque(false);
        fieldsWrapper.add(fieldsList, BorderLayout.NORTH);
        employeeDetailPanel.add(fieldsWrapper, BorderLayout.CENTER);

        // Bottom Action Buttons (Unclipped 50/50 split)
        JPanel actionBar = new JPanel(new GridLayout(1, 2, 8, 0));
        actionBar.setOpaque(false);
        actionBar.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));

        ManagerDashboardPanel.RoundedButton btnDelete =
                new ManagerDashboardPanel.RoundedButton(
                        "Delete", ManagerDashboardPanel.RED, Color.WHITE, 14);
        btnDelete.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnDelete.setMargin(new Insets(0, 8, 0, 8));
        btnDelete.setPreferredSize(new Dimension(0, 32));
        btnDelete.addActionListener(e -> handleDisableOrDeleteEmployee(selectedEmployee));
        actionBar.add(btnDelete);

        ManagerDashboardPanel.RoundedButton btnEdit =
                new ManagerDashboardPanel.RoundedButton(
                        "Edit record", ManagerDashboardPanel.NAVY_DARK, Color.WHITE, 14);
        btnEdit.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnEdit.setMargin(new Insets(0, 8, 0, 8));
        btnEdit.setPreferredSize(new Dimension(0, 32));
        btnEdit.addActionListener(e -> openEditEmployeeForm(selectedEmployee));
        actionBar.add(btnEdit);

        employeeDetailPanel.add(actionBar, BorderLayout.SOUTH);

        employeeDetailPanel.revalidate();
        employeeDetailPanel.repaint();
    }

    private void verifySoloParentEligibility(Employee employee) {
        if (employee == null || currentUser == null || currentUser.getUserId() <= 0) return;
        if (!SystemConstants.ACCOUNT_ACTIVE.equalsIgnoreCase(employee.getEmployeeStatus())) {
            JOptionPane.showMessageDialog(this,
                    "Solo Parent eligibility can only be verified for active employees.",
                    "Inactive Employee", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JTextField reference = new JTextField(24);
        JTextField remarks = new JTextField(24);
        JPanel form = new JPanel(new GridLayout(0, 1, 4, 4));
        form.add(new JLabel("Solo Parent ID / supporting-document reference (required):"));
        form.add(reference);
        form.add(new JLabel("Manager remarks (optional):"));
        form.add(remarks);
        form.add(new JLabel("This records a reference only; no document file is uploaded."));
        int choice = JOptionPane.showConfirmDialog(this, form,
                "Verify Solo Parent Eligibility — " + employee.getFullName(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) return;
        try {
            leaveEligibilityDAO.verifySoloParentEligibility(employee.getEmployeeId(), currentUser.getUserId(),
                    reference.getText(), remarks.getText());
            JOptionPane.showMessageDialog(this,
                    "Solo Parent eligibility was recorded as verified. The applicable current-year balance was initialized when eligible.",
                    "Eligibility Updated", JOptionPane.INFORMATION_MESSAGE);
            if (onDataChanged != null) onDataChanged.run();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Unable to verify eligibility.\n" + ex.getMessage(),
                    "Eligibility Verification", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void addDetailRow(JPanel container, String key, String value) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, ManagerDashboardPanel.LINE_LIGHT),
                BorderFactory.createEmptyBorder(9, 0, 9, 0)));

        JLabel lblKey = new JLabel(key);
        lblKey.setFont(new Font("SansSerif", Font.PLAIN, 12));
        lblKey.setForeground(ManagerDashboardPanel.GRAY_TEXT);
        row.add(lblKey, BorderLayout.WEST);

        JLabel lblVal = new JLabel(value, SwingConstants.RIGHT);
        lblVal.setFont(new Font("SansSerif", Font.PLAIN, 12));
        lblVal.setForeground(Color.BLACK);
        row.add(lblVal, BorderLayout.EAST);

        container.add(row);
    }

    private String getDisplayCode(Employee e) {
        if (e.getEmployeeCode() != null && !e.getEmployeeCode().isBlank()) {
            return e.getEmployeeCode();
        }
        return String.format("EMP-%03d", e.getEmployeeId());
    }

    // =====================================================================
    // ADD EMPLOYEE VIEW (CENTERED RESPONSIVE FORM)
    // =====================================================================

    private JPanel buildAddEmployeeView() {
        JPanel view = new JPanel(new BorderLayout(0, 12));
        view.setOpaque(false);
        view.setBorder(BorderFactory.createEmptyBorder(16, 20, 18, 20));

        JPanel headerBlock = new JPanel();
        headerBlock.setOpaque(false);
        headerBlock.setLayout(new BoxLayout(headerBlock, BoxLayout.Y_AXIS));

        JLabel lblHeader = new JLabel("Add employee");
        lblHeader.setFont(new Font("SansSerif", Font.BOLD, 30));
        lblHeader.setForeground(Color.BLACK);
        headerBlock.add(lblHeader);

        JLabel lblSubtitle = new JLabel("Create an employee profile and set their employment details.");
        lblSubtitle.setFont(new Font("SansSerif", Font.PLAIN, 13));
        lblSubtitle.setForeground(ManagerDashboardPanel.GRAY_TEXT);
        headerBlock.add(Box.createVerticalStrut(3));
        headerBlock.add(lblSubtitle);
        view.add(headerBlock, BorderLayout.NORTH);

        RoundedPanel card = createBorderedCard(18, Color.WHITE, ManagerDashboardPanel.NAVY_DARK);
        card.setLayout(new GridBagLayout());
        card.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));

        // Three balanced columns make better use of the manager workspace.
        addFormGridItem(card, formSectionTitle("Personal information"), 0, 0, 3, true);

        txtAddFirstName = createRoundedField();
        addFormGridItem(card, labeledField("First name *", txtAddFirstName), 0, 1, 1, false);

        txtAddLastName = createRoundedField();
        addFormGridItem(card, labeledField("Last name *", txtAddLastName), 1, 1, 1, false);

        txtAddDob = createRoundedField();
        txtAddDob.setToolTipText("MM/DD/YYYY or YYYY-MM-DD");
        addFormGridItem(card, labeledField("Date of birth *", createDatePickerInput(txtAddDob)), 2, 1, 1, false);

        txtAddContact = createRoundedField();
        addFormGridItem(card, labeledField("Contact number *", txtAddContact), 0, 2, 1, false);

        txtAddAddress = createRoundedField();
        addFormGridItem(card, labeledField("Home address", txtAddAddress), 1, 2, 1, false);

        cmbAddSex = new JComboBox<>(new String[] { "Select sex", "Male", "Female" });
        cmbAddSex.setFont(new Font("SansSerif", Font.PLAIN, 12));
        cmbAddSex.setBackground(Color.WHITE);
        cmbAddSex.setPreferredSize(new Dimension(210, 32));
        addFormGridItem(card, labeledField("Sex *", cmbAddSex), 2, 2, 1, false);

        addFormGridItem(card, formSectionTitle("Employment details"), 0, 3, 3, true);

        txtAddEmpCode = createRoundedField();
        txtAddEmpCode.setEditable(false);
        txtAddEmpCode.setToolTipText("Automatically generated from date hired.");
        addFormGridItem(card, labeledField("Employee ID", txtAddEmpCode), 0, 4, 1, false);

        txtAddDateHired = createRoundedField();
        txtAddDateHired.setToolTipText("MM/DD/YYYY or YYYY-MM-DD");
        addFormGridItem(card, labeledField("Date hired *", createDatePickerInput(txtAddDateHired)), 1, 4, 1, false);

        cmbAddPosition = createPositionCombo();
        lblAddSalaryRange = createSalaryRangeLabel();
        addFormGridItem(card, labeledField("Position *", createPositionInput(cmbAddPosition, lblAddSalaryRange)), 2, 4, 1, false);

        txtAddDepartment = createRoundedField();
        addFormGridItem(card, labeledField("Department", txtAddDepartment), 0, 5, 1, false);

        txtAddBasicSalary = createRoundedField();
        addFormGridItem(card, labeledField("Basic salary *", txtAddBasicSalary), 1, 5, 1, false);

        cmbAddEmploymentType = new JComboBox<>(new String[] {
                SystemConstants.EMPLOYMENT_REGULAR,
                SystemConstants.EMPLOYMENT_CONTRACTUAL
        });
        cmbAddEmploymentType.setFont(new Font("SansSerif", Font.PLAIN, 12));
        cmbAddEmploymentType.setBackground(Color.WHITE);
        cmbAddEmploymentType.setPreferredSize(new Dimension(210, 32));
        addFormGridItem(card, labeledField("Employment type", cmbAddEmploymentType), 2, 5, 1, false);

        txtAddContractStartDate = createRoundedField();
        txtAddContractEndDate = createRoundedField();
        addContractDateSection = createContractDateSection(
                txtAddContractStartDate, txtAddContractEndDate);
        addContractDateSection.setVisible(false);
        cmbAddEmploymentType.addActionListener(e -> updateContractDateVisibility(
                cmbAddEmploymentType, addContractDateSection,
                txtAddContractStartDate, txtAddContractEndDate, txtAddDateHired));
        addFormGridItem(card, addContractDateSection, 0, 6, 3, false);

        JLabel requiredNote = new JLabel("* Required fields");
        requiredNote.setFont(new Font("SansSerif", Font.ITALIC, 11));
        requiredNote.setForeground(ManagerDashboardPanel.GRAY_TEXT);
        addFormGridItem(card, requiredNote, 0, 7, 3, false);

        JPanel btnRow = new JPanel();
        btnRow.setLayout(new BoxLayout(btnRow, BoxLayout.X_AXIS));
        btnRow.setOpaque(false);

        Dimension backSize = new Dimension(92, 36);
        ManagerDashboardPanel.RoundedButton btnBack =
                new ManagerDashboardPanel.RoundedButton("Back", ManagerDashboardPanel.NAVY_DARK, Color.WHITE, 14);
        btnBack.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnBack.setPreferredSize(backSize);
        btnBack.setMinimumSize(backSize);
        btnBack.setMaximumSize(backSize);
        btnBack.addActionListener(e -> subLayout.show(subHost, CARD_LIST));
        btnRow.add(btnBack);

        btnRow.add(Box.createHorizontalGlue());

        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        rightBtns.setOpaque(false);

        Dimension resetSize = new Dimension(92, 36);
        ManagerDashboardPanel.RoundedButton btnReset =
                new ManagerDashboardPanel.RoundedButton("Reset", ManagerDashboardPanel.RED, Color.WHITE, 14);
        btnReset.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnReset.setPreferredSize(resetSize);
        btnReset.setMinimumSize(resetSize);
        btnReset.setMaximumSize(resetSize);
        btnReset.addActionListener(e -> resetAddEmployeeForm());
        rightBtns.add(btnReset);

        Dimension saveSize = new Dimension(145, 36);
        ManagerDashboardPanel.RoundedButton btnSave =
                new ManagerDashboardPanel.RoundedButton("Save employee", ManagerDashboardPanel.GREEN_BTN, Color.WHITE, 14);
        btnSave.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnSave.setPreferredSize(saveSize);
        btnSave.setMinimumSize(saveSize);
        btnSave.setMaximumSize(saveSize);
        btnSave.addActionListener(e -> handleSaveNewEmployee());
        rightBtns.add(btnSave);

        btnRow.add(rightBtns);
        addFormGridItem(card, btnRow, 0, 8, 3, false);

        JPanel centerWrap = new JPanel(new GridBagLayout());
        centerWrap.setOpaque(false);
        GridBagConstraints outer = new GridBagConstraints();
        outer.gridx = 0;
        outer.gridy = 0;
        outer.weightx = 1.0;
        outer.fill = GridBagConstraints.HORIZONTAL;
        outer.anchor = GridBagConstraints.NORTH;
        centerWrap.add(card, outer);

        JScrollPane formScroll = new JScrollPane(centerWrap);
        formScroll.setBorder(null);
        formScroll.setOpaque(false);
        formScroll.getViewport().setOpaque(false);
        formScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        formScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        formScroll.getVerticalScrollBar().setUnitIncrement(18);
        view.add(formScroll, BorderLayout.CENTER);

        return view;
    }


    private void openAddEmployeeForm() {
        resetAddEmployeeForm();
        txtAddDateHired.setText(LocalDate.now().format(INPUT_DATE_FORMAT));
        subLayout.show(subHost, CARD_ADD);
    }

    private void resetAddEmployeeForm() {
        txtAddFirstName.setText("");
        txtAddLastName.setText("");
        txtAddDob.setText("");
        txtAddContact.setText("");
        txtAddAddress.setText("");
        cmbAddSex.setSelectedIndex(0);
        txtAddEmpCode.setText("");
        txtAddDateHired.setText("");
        txtAddContractStartDate.setText("");
        txtAddContractEndDate.setText("");
        if (cmbAddPosition.getItemCount() > 0) cmbAddPosition.setSelectedIndex(0);
        updateSalaryRange(cmbAddPosition, lblAddSalaryRange);
        txtAddBasicSalary.setText("");
        txtAddDepartment.setText("");
        cmbAddEmploymentType.setSelectedIndex(0);
    }

    private void handleSaveNewEmployee() {
        String firstName = txtAddFirstName.getText().trim();
        String lastName = txtAddLastName.getText().trim();
        String dobText = txtAddDob.getText().trim();
        String contact = txtAddContact.getText().trim();
        String address = txtAddAddress.getText().trim();
        String sex = cmbAddSex.getSelectedIndex() > 0
                ? (String) cmbAddSex.getSelectedItem() : null;
        String empCode = txtAddEmpCode.getText().trim();
        String hiredText = txtAddDateHired.getText().trim();
        JobPosition selectedPosition = (JobPosition) cmbAddPosition.getSelectedItem();
        String position = selectedPosition == null ? "" : selectedPosition.getName();
        String salaryText = txtAddBasicSalary.getText().trim();
        String department = txtAddDepartment.getText().trim();
        String empType = (String) cmbAddEmploymentType.getSelectedItem();
        LocalDate contractStartDate = null;
        LocalDate contractEndDate = null;

        if (SystemConstants.EMPLOYMENT_CONTRACTUAL.equals(empType)) {
            contractStartDate = parseFlexibleDate(txtAddContractStartDate.getText().trim());
            contractEndDate = parseFlexibleDate(txtAddContractEndDate.getText().trim());
            if (contractStartDate == null || contractEndDate == null) {
                JOptionPane.showMessageDialog(this,
                        "Please select both the Contract start date and Contract end date for a contractual employee.",
                        "Contract Dates Required", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (contractEndDate.isBefore(contractStartDate)) {
                JOptionPane.showMessageDialog(this,
                        "Contract end date cannot be earlier than the contract start date.",
                        "Invalid Contract Period", JOptionPane.WARNING_MESSAGE);
                return;
            }
        }

        if (firstName.isEmpty() || lastName.isEmpty() || dobText.isEmpty()
                || contact.isEmpty() || hiredText.isEmpty() || position.isEmpty() || salaryText.isEmpty()
                || sex == null) {
            JOptionPane.showMessageDialog(this,
                    "Please fill in all required fields marked with *.",
                    "Missing Information", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (!contact.matches("^09[0-9]{9}$")) {
            JOptionPane.showMessageDialog(this, "Contact number must contain exactly 11 digits and start with 09 (example: 09732931237).", "Invalid Contact Number", JOptionPane.WARNING_MESSAGE);
            return;
        }

        LocalDate dob = parseFlexibleDate(dobText);
        if (dob == null) {
            JOptionPane.showMessageDialog(this,
                    "Please enter Date of birth in MM/DD/YYYY or YYYY-MM-DD format.",
                    "Invalid Date", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (dob.isAfter(LocalDate.now())) {
            JOptionPane.showMessageDialog(this,
                    "Date of birth cannot be in the future.",
                    "Invalid Date of Birth", JOptionPane.WARNING_MESSAGE);
            return;
        }

        LocalDate dateHired = parseFlexibleDate(hiredText);
        if (dateHired == null) {
            JOptionPane.showMessageDialog(this,
                    "Please enter Date hired in MM/DD/YYYY or YYYY-MM-DD format.",
                    "Invalid Date", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (dateHired.isBefore(dob)) {
            JOptionPane.showMessageDialog(this,
                    "Date hired cannot be earlier than the employee's date of birth.",
                    "Invalid Employment Date", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (SystemConstants.EMPLOYMENT_CONTRACTUAL.equals(empType)
                && (dateHired.isBefore(contractStartDate)
                    || dateHired.isAfter(contractEndDate))) {
            JOptionPane.showMessageDialog(this,
                    "Date hired must fall within the contractual employment period.",
                    "Invalid Contract Period", JOptionPane.WARNING_MESSAGE);
            return;
        }

        BigDecimal basicSalary;
        try {
            basicSalary = new BigDecimal(salaryText.replace(",", "").replace("₱", "").trim());
            BigDecimal normalizedSalary = basicSalary.stripTrailingZeros();
            if (basicSalary.signum() < 0
                    || normalizedSalary.scale() > 2
                    || normalizedSalary.precision() - normalizedSalary.scale() > 10) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this,
                    "Enter a nonnegative salary with no more than 2 decimal places (maximum 10 whole-number digits).",
                    "Invalid Salary", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (selectedPosition == null || !selectedPosition.contains(basicSalary)) {
            JOptionPane.showMessageDialog(this, selectedPosition == null ? "Please select a position." : selectedPosition.getRangeLabel(),
                    "Salary Outside Position Range", JOptionPane.WARNING_MESSAGE);
            return;
        }

        Employee newEmp = new Employee();
        newEmp.setEmployeeCode(empCode);
        newEmp.setFirstName(firstName);
        newEmp.setLastName(lastName);
        newEmp.setSex(sex);
        newEmp.setDateOfBirth(dob);
        newEmp.setContactNumber(contact);
        newEmp.setHomeAddress(address);
        newEmp.setDateHired(dateHired);
        newEmp.setContractStartDate(contractStartDate);
        newEmp.setContractEndDate(contractEndDate);
        newEmp.setPosition(position);
        newEmp.setDepartment(department.isEmpty() ? "General" : department);
        newEmp.setEmploymentStatus(empType);
        newEmp.setEmployeeStatus(SystemConstants.ACCOUNT_ACTIVE);
        newEmp.setBasicSalary(basicSalary);

        int defaultPin = 1234;
        String generatedUsername = employeeDAO.addEmployee(newEmp, defaultPin);

        if (generatedUsername != null) {
            loadEmployeesData();
            selectedEmployee = newEmp;
            reloadDepartmentDropdown();
            refreshEmployeesTable();
            if (onDataChanged != null) {
                onDataChanged.run();
            }
            JOptionPane.showMessageDialog(this,
                    "Employee added successfully!\nUsername: " + generatedUsername + "\nDefault PIN: " + defaultPin,
                    "Employee Saved", JOptionPane.INFORMATION_MESSAGE);
            subLayout.show(subHost, CARD_LIST);
        } else {
            JOptionPane.showMessageDialog(this,
                    "Unable to save employee to the database. Please check your connection and table columns.",
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // =====================================================================
    // EDIT EMPLOYEE VIEW (CENTERED RESPONSIVE FORM)
    // =====================================================================

    private JPanel buildEditEmployeeView() {
        JPanel view = new JPanel(new BorderLayout(0, 12));
        view.setOpaque(false);
        view.setBorder(BorderFactory.createEmptyBorder(16, 20, 18, 20));

        JPanel headerBlock = new JPanel();
        headerBlock.setOpaque(false);
        headerBlock.setLayout(new BoxLayout(headerBlock, BoxLayout.Y_AXIS));

        JLabel lblHeader = new JLabel("Edit employee");
        lblHeader.setFont(new Font("SansSerif", Font.BOLD, 30));
        lblHeader.setForeground(Color.BLACK);
        headerBlock.add(lblHeader);

        JLabel lblSubtitle = new JLabel("Update the employee profile and employment details.");
        lblSubtitle.setFont(new Font("SansSerif", Font.PLAIN, 13));
        lblSubtitle.setForeground(ManagerDashboardPanel.GRAY_TEXT);
        headerBlock.add(Box.createVerticalStrut(3));
        headerBlock.add(lblSubtitle);
        view.add(headerBlock, BorderLayout.NORTH);

        RoundedPanel card = createBorderedCard(18, Color.WHITE, ManagerDashboardPanel.NAVY_DARK);
        card.setLayout(new GridBagLayout());
        card.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));

        addFormGridItem(card, formSectionTitle("Personal information"), 0, 0, 3, true);

        txtEditFirstName = createRoundedField();
        addFormGridItem(card, labeledField("First name *", txtEditFirstName), 0, 1, 1, false);

        txtEditLastName = createRoundedField();
        addFormGridItem(card, labeledField("Last name *", txtEditLastName), 1, 1, 1, false);

        txtEditDob = createRoundedField();
        txtEditDob.setToolTipText("MM/DD/YYYY or YYYY-MM-DD");
        addFormGridItem(card, labeledField("Date of birth *", createDatePickerInput(txtEditDob)), 2, 1, 1, false);

        txtEditContact = createRoundedField();
        addFormGridItem(card, labeledField("Contact number *", txtEditContact), 0, 2, 1, false);

        txtEditAddress = createRoundedField();
        addFormGridItem(card, labeledField("Home address", txtEditAddress), 1, 2, 1, false);

        cmbEditSex = new JComboBox<>(new String[] { "Select sex", "Male", "Female" });
        cmbEditSex.setFont(new Font("SansSerif", Font.PLAIN, 12));
        cmbEditSex.setBackground(Color.WHITE);
        cmbEditSex.setPreferredSize(new Dimension(210, 32));
        addFormGridItem(card, labeledField("Sex *", cmbEditSex), 2, 2, 1, false);

        addFormGridItem(card, formSectionTitle("Employment details"), 0, 3, 3, true);

        txtEditEmpCode = createRoundedField();
        txtEditEmpCode.setEditable(false);
        addFormGridItem(card, labeledField("Employee ID", txtEditEmpCode), 0, 4, 1, false);

        txtEditDateHired = createRoundedField();
        txtEditDateHired.setToolTipText("MM/DD/YYYY or YYYY-MM-DD");
        addFormGridItem(card, labeledField("Date hired *", createDatePickerInput(txtEditDateHired)), 1, 4, 1, false);

        cmbEditPosition = createPositionCombo();
        lblEditSalaryRange = createSalaryRangeLabel();
        addFormGridItem(card, labeledField("Position *", createPositionInput(cmbEditPosition, lblEditSalaryRange)), 2, 4, 1, false);

        txtEditDepartment = createRoundedField();
        addFormGridItem(card, labeledField("Department", txtEditDepartment), 0, 5, 1, false);

        txtEditBasicSalary = createRoundedField();
        addFormGridItem(card, labeledField("Basic salary *", txtEditBasicSalary), 1, 5, 1, false);

        cmbEditEmploymentType = new JComboBox<>(new String[] {
                SystemConstants.EMPLOYMENT_REGULAR,
                SystemConstants.EMPLOYMENT_CONTRACTUAL
        });
        cmbEditEmploymentType.setFont(new Font("SansSerif", Font.PLAIN, 12));
        cmbEditEmploymentType.setBackground(Color.WHITE);
        cmbEditEmploymentType.setPreferredSize(new Dimension(210, 32));
        addFormGridItem(card, labeledField("Employment type", cmbEditEmploymentType), 2, 5, 1, false);

        txtEditContractStartDate = createRoundedField();
        txtEditContractEndDate = createRoundedField();
        editContractDateSection = createContractDateSection(
                txtEditContractStartDate, txtEditContractEndDate);
        editContractDateSection.setVisible(false);
        cmbEditEmploymentType.addActionListener(e -> updateContractDateVisibility(
                cmbEditEmploymentType, editContractDateSection,
                txtEditContractStartDate, txtEditContractEndDate, txtEditDateHired));
        addFormGridItem(card, editContractDateSection, 0, 6, 3, false);

        JPanel btnRow = new JPanel();
        btnRow.setLayout(new BoxLayout(btnRow, BoxLayout.X_AXIS));
        btnRow.setOpaque(false);

        Dimension backSize = new Dimension(92, 36);
        ManagerDashboardPanel.RoundedButton btnBack =
                new ManagerDashboardPanel.RoundedButton("Back", ManagerDashboardPanel.NAVY_DARK, Color.WHITE, 14);
        btnBack.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnBack.setPreferredSize(backSize);
        btnBack.setMinimumSize(backSize);
        btnBack.setMaximumSize(backSize);
        btnBack.addActionListener(e -> subLayout.show(subHost, CARD_LIST));
        btnRow.add(btnBack);

        btnRow.add(Box.createHorizontalGlue());

        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        rightBtns.setOpaque(false);

        if (currentUser != null && "Manager".equalsIgnoreCase(currentUser.getUserRole())) {
            Dimension verifySize = new Dimension(175, 36);
            ManagerDashboardPanel.RoundedButton btnVerifySoloParent =
                    new ManagerDashboardPanel.RoundedButton("Verify Solo Parent", new Color(54, 112, 83), Color.WHITE, 14);
            btnVerifySoloParent.setFont(new Font("SansSerif", Font.BOLD, 11));
            btnVerifySoloParent.setPreferredSize(verifySize);
            btnVerifySoloParent.setMinimumSize(verifySize);
            btnVerifySoloParent.setMaximumSize(verifySize);
            btnVerifySoloParent.addActionListener(e -> verifySoloParentEligibility(editingEmployee));
            rightBtns.add(btnVerifySoloParent);
        }

        Dimension disableSize = new Dimension(155, 36);
        ManagerDashboardPanel.RoundedButton btnDisable =
                new ManagerDashboardPanel.RoundedButton("Disable employee", ManagerDashboardPanel.RED, Color.WHITE, 14);
        btnDisable.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnDisable.setPreferredSize(disableSize);
        btnDisable.setMinimumSize(disableSize);
        btnDisable.setMaximumSize(disableSize);
        btnDisable.addActionListener(e -> handleDisableOrDeleteEmployee(editingEmployee));
        rightBtns.add(btnDisable);

        Dimension saveSize = new Dimension(145, 36);
        ManagerDashboardPanel.RoundedButton btnSave =
                new ManagerDashboardPanel.RoundedButton("Save employee", ManagerDashboardPanel.GREEN_BTN, Color.WHITE, 14);
        btnSave.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnSave.setPreferredSize(saveSize);
        btnSave.setMinimumSize(saveSize);
        btnSave.setMaximumSize(saveSize);
        btnSave.addActionListener(e -> handleSaveEditedEmployee());
        rightBtns.add(btnSave);

        btnRow.add(rightBtns);
        addFormGridItem(card, btnRow, 0, 7, 3, false);

        JPanel centerWrap = new JPanel(new GridBagLayout());
        centerWrap.setOpaque(false);
        GridBagConstraints outer = new GridBagConstraints();
        outer.gridx = 0;
        outer.gridy = 0;
        outer.weightx = 1.0;
        outer.fill = GridBagConstraints.HORIZONTAL;
        outer.anchor = GridBagConstraints.NORTH;
        centerWrap.add(card, outer);

        JScrollPane formScroll = new JScrollPane(centerWrap);
        formScroll.setBorder(null);
        formScroll.setOpaque(false);
        formScroll.getViewport().setOpaque(false);
        formScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        formScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        formScroll.getVerticalScrollBar().setUnitIncrement(18);
        view.add(formScroll, BorderLayout.CENTER);

        return view;
    }


    private void openEditEmployeeForm(Employee emp) {
        if (emp == null) {
            return;
        }
        editingEmployee = emp;
        txtEditFirstName.setText(emp.getFirstName() != null ? emp.getFirstName() : "");
        txtEditLastName.setText(emp.getLastName() != null ? emp.getLastName() : "");
        txtEditDob.setText(emp.getDateOfBirth() != null ? emp.getDateOfBirth().format(INPUT_DATE_FORMAT) : "");
        txtEditContact.setText(emp.getContactNumber() != null ? emp.getContactNumber() : "");
        txtEditAddress.setText(emp.getHomeAddress() != null ? emp.getHomeAddress() : "");
        cmbEditSex.setSelectedItem(emp.getSex() != null ? emp.getSex() : "Select sex");
        txtEditEmpCode.setText(getDisplayCode(emp));
        txtEditDateHired.setText(emp.getDateHired() != null ? emp.getDateHired().format(INPUT_DATE_FORMAT) : "");
        txtEditContractStartDate.setText(emp.getContractStartDate() != null
                ? emp.getContractStartDate().format(INPUT_DATE_FORMAT) : "");
        txtEditContractEndDate.setText(emp.getContractEndDate() != null
                ? emp.getContractEndDate().format(INPUT_DATE_FORMAT) : "");
        if (emp.getPosition() != null) cmbEditPosition.setSelectedItem(JobPosition.find(emp.getPosition()));
        updateSalaryRange(cmbEditPosition, lblEditSalaryRange);
        txtEditDepartment.setText(emp.getDepartment() != null ? emp.getDepartment() : "");
        txtEditBasicSalary.setText(emp.getBasicSalary() != null ? emp.getBasicSalary().toPlainString() : "0.00");

        if (SystemConstants.EMPLOYMENT_CONTRACTUAL.equalsIgnoreCase(emp.getEmploymentStatus())) {
            cmbEditEmploymentType.setSelectedItem(SystemConstants.EMPLOYMENT_CONTRACTUAL);
        } else {
            cmbEditEmploymentType.setSelectedItem(SystemConstants.EMPLOYMENT_REGULAR);
        }

        subLayout.show(subHost, CARD_EDIT);
    }

    private void handleSaveEditedEmployee() {
        if (editingEmployee == null) {
            return;
        }

        String firstName = txtEditFirstName.getText().trim();
        String lastName = txtEditLastName.getText().trim();
        String dobText = txtEditDob.getText().trim();
        String contact = txtEditContact.getText().trim();
        String address = txtEditAddress.getText().trim();
        String sex = cmbEditSex.getSelectedIndex() > 0
                ? (String) cmbEditSex.getSelectedItem() : null;
        String empCode = txtEditEmpCode.getText().trim();
        String hiredText = txtEditDateHired.getText().trim();
        JobPosition selectedPosition = (JobPosition) cmbEditPosition.getSelectedItem();
        String position = selectedPosition == null ? "" : selectedPosition.getName();
        String department = txtEditDepartment.getText().trim();
        String salaryText = txtEditBasicSalary.getText().trim();
        String empType = (String) cmbEditEmploymentType.getSelectedItem();
        LocalDate contractStartDate = null;
        LocalDate contractEndDate = null;

        if (SystemConstants.EMPLOYMENT_CONTRACTUAL.equals(empType)) {
            contractStartDate = parseFlexibleDate(txtEditContractStartDate.getText().trim());
            contractEndDate = parseFlexibleDate(txtEditContractEndDate.getText().trim());
            if (contractStartDate == null || contractEndDate == null) {
                JOptionPane.showMessageDialog(this,
                        "Please select both the Contract start date and Contract end date for a contractual employee.",
                        "Contract Dates Required", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (contractEndDate.isBefore(contractStartDate)) {
                JOptionPane.showMessageDialog(this,
                        "Contract end date cannot be earlier than the contract start date.",
                        "Invalid Contract Period", JOptionPane.WARNING_MESSAGE);
                return;
            }
        }

        if (firstName.isEmpty() || lastName.isEmpty() || dobText.isEmpty()
                || contact.isEmpty() || hiredText.isEmpty() || position.isEmpty() || salaryText.isEmpty()
                || sex == null) {
            JOptionPane.showMessageDialog(this,
                    "Please fill in all required fields marked with *.",
                    "Missing Information", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (!contact.matches("^09[0-9]{9}$")) {
            JOptionPane.showMessageDialog(this, "Contact number must contain exactly 11 digits and start with 09 (example: 09732931237).", "Invalid Contact Number", JOptionPane.WARNING_MESSAGE);
            return;
        }

        LocalDate dob = parseFlexibleDate(dobText);
        if (dob == null) {
            JOptionPane.showMessageDialog(this,
                    "Please enter Date of birth in MM/DD/YYYY or YYYY-MM-DD format.",
                    "Invalid Date", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (dob.isAfter(LocalDate.now())) {
            JOptionPane.showMessageDialog(this, "Date of birth cannot be in the future.",
                    "Invalid Date of Birth", JOptionPane.WARNING_MESSAGE);
            return;
        }

        LocalDate dateHired = parseFlexibleDate(hiredText);
        if (dateHired == null) {
            JOptionPane.showMessageDialog(this,
                    "Please enter Date hired in MM/DD/YYYY or YYYY-MM-DD format.",
                    "Invalid Date", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (dateHired.isBefore(dob)) {
            JOptionPane.showMessageDialog(this,
                    "Date hired cannot be earlier than the employee's date of birth.",
                    "Invalid Employment Date", JOptionPane.WARNING_MESSAGE);
            return;
        }

        BigDecimal basicSalary;
        try {
            basicSalary = new BigDecimal(salaryText.replace(",", "").replace("₱", "").trim());
            if (basicSalary.signum() < 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this,
                    "Please enter a valid numeric Basic salary.",
                    "Invalid Salary", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (selectedPosition == null || !selectedPosition.contains(basicSalary)) {
            JOptionPane.showMessageDialog(this, selectedPosition == null ? "Please select a position." : selectedPosition.getRangeLabel(),
                    "Salary Outside Position Range", JOptionPane.WARNING_MESSAGE);
            return;
        }

        editingEmployee.setEmployeeCode(empCode);
        editingEmployee.setFirstName(firstName);
        editingEmployee.setLastName(lastName);
        editingEmployee.setSex(sex);
        editingEmployee.setDateOfBirth(dob);
        editingEmployee.setContactNumber(contact);
        editingEmployee.setHomeAddress(address);
        editingEmployee.setDateHired(dateHired);
        editingEmployee.setContractStartDate(contractStartDate);
        editingEmployee.setContractEndDate(contractEndDate);
        editingEmployee.setPosition(position);
        editingEmployee.setDepartment(department.isEmpty() ? "General" : department);
        editingEmployee.setEmploymentStatus(empType);
        editingEmployee.setBasicSalary(basicSalary);

        boolean updated = employeeDAO.updateEmployee(editingEmployee);
        if (updated) {
            loadEmployeesData();
            selectedEmployee = editingEmployee;
            reloadDepartmentDropdown();
            refreshEmployeesTable();
            if (onDataChanged != null) {
                onDataChanged.run();
            }
            JOptionPane.showMessageDialog(this,
                    "Employee record updated successfully.",
                    "Record Updated", JOptionPane.INFORMATION_MESSAGE);
            subLayout.show(subHost, CARD_LIST);
        } else {
            JOptionPane.showMessageDialog(this,
                    "Unable to update employee record in the database.",
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleDisableOrDeleteEmployee(Employee emp) {
        if (emp == null) {
            return;
        }
        int choice = JOptionPane.showConfirmDialog(
                this,
                "Disable employee " + emp.getFirstName() + " " + emp.getLastName()
                        + " (" + getDisplayCode(emp) + ")?\nThey will be marked Inactive and removed from active records.",
                "Disable Employee",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (choice != JOptionPane.YES_OPTION) {
            return;
        }

        boolean disabled = employeeDAO.deactivateEmployee(emp.getEmployeeId());
        if (disabled) {
            loadEmployeesData();
            selectedEmployee = null;
            reloadDepartmentDropdown();
            refreshEmployeesTable();
            if (onDataChanged != null) {
                onDataChanged.run();
            }
            JOptionPane.showMessageDialog(this,
                    "Employee has been disabled.",
                    "Employee Disabled", JOptionPane.INFORMATION_MESSAGE);
            subLayout.show(subHost, CARD_LIST);
        } else {
            JOptionPane.showMessageDialog(this,
                    "Unable to disable employee in the database.",
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // =====================================================================
    // FORM & TABLE HELPERS
    // =====================================================================

    private JPanel createDatePickerInput(JTextField field) {
        JPanel wrapper = new JPanel(new BorderLayout(5, 0));
        wrapper.setOpaque(false);
        field.setToolTipText("Enter MM/DD/YYYY or choose a date from the calendar.");

        JButton calendarButton = new JButton("...");
        calendarButton.setFont(new Font("SansSerif", Font.BOLD, 13));
        calendarButton.setToolTipText("Choose date from calendar");
        calendarButton.setPreferredSize(new Dimension(38, 32));
        calendarButton.setFocusPainted(false);
        calendarButton.addActionListener(e -> showDatePicker(field));

        wrapper.add(field, BorderLayout.CENTER);
        wrapper.add(calendarButton, BorderLayout.EAST);
        return wrapper;
    }

    private JComboBox<JobPosition> createPositionCombo() {
        JComboBox<JobPosition> combo = new JComboBox<>(new JobPositionDAO().getActivePositions().toArray(new JobPosition[0]));
        combo.setFont(new Font("SansSerif", Font.PLAIN, 12));
        combo.setBackground(Color.WHITE);
        combo.setPreferredSize(new Dimension(210, 30));
        return combo;
    }

    private JLabel createSalaryRangeLabel() {
        JLabel label = new JLabel("<html><div style='width:205px'>SALARY RANGE<br>Select a position to view the allowed monthly salary.</div></html>");
        label.setFont(new Font("SansSerif", Font.PLAIN, 10));
        label.setPreferredSize(new Dimension(210, 34));
        label.setMinimumSize(new Dimension(190, 34));
        label.setForeground(new Color(45, 83, 120));
        label.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        return label;
    }

    private JPanel createPositionInput(JComboBox<JobPosition> combo, JLabel rangeLabel) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        combo.addActionListener(e -> updateSalaryRange(combo, rangeLabel));
        panel.add(combo);
        panel.add(rangeLabel);
        panel.setPreferredSize(new Dimension(210, 66));
        panel.setMinimumSize(new Dimension(180, 66));
        updateSalaryRange(combo, rangeLabel);
        return panel;
    }

    private void updateSalaryRange(JComboBox<JobPosition> combo, JLabel label) {
        if (combo == null || label == null) return;
        JobPosition position = (JobPosition) combo.getSelectedItem();
        String range = position == null ? "Select a position to view the allowed monthly salary."
                : "Allowed monthly salary: " + position.getRangeLabel();
        label.setText("<html><div style='width:205px'><b>" + range + "</b></div></html>");
    }

    private JPanel createContractDateSection(JTextField startField, JTextField endField) {
        JPanel section = new JPanel();
        section.setOpaque(false);
        section.setLayout(new BoxLayout(section, BoxLayout.Y_AXIS));
        section.add(sectionTitle("Contract period (required for contractual employees)"));
        section.add(Box.createVerticalStrut(7));

        JPanel dateRow = new JPanel(new GridLayout(1, 2, 12, 0));
        dateRow.setOpaque(false);
        dateRow.add(labeledField("Contract start date *", createDatePickerInput(startField)));
        dateRow.add(labeledField("Contract end date *", createDatePickerInput(endField)));
        section.add(dateRow);
        return section;
    }

    private void updateContractDateVisibility(JComboBox<String> employmentType,
            JPanel dateSection, JTextField startField, JTextField endField,
            JTextField dateHiredField) {
        boolean contractual = SystemConstants.EMPLOYMENT_CONTRACTUAL
                .equals(employmentType.getSelectedItem());
        dateSection.setVisible(contractual);

        if (!contractual) {
            startField.setText("");
            endField.setText("");
        } else if (startField.getText().trim().isEmpty()) {
            // Contract commencement commonly matches the employee's hire date.
            LocalDate hireDate = parseFlexibleDate(dateHiredField.getText().trim());
            if (hireDate != null) {
                startField.setText(hireDate.format(INPUT_DATE_FORMAT));
            }
        }
        if (dateSection.getParent() != null) {
            dateSection.getParent().revalidate();
            dateSection.getParent().repaint();
        }
    }

    private void showDatePicker(JTextField targetField) {
        LocalDate currentValue = parseFlexibleDate(targetField.getText().trim());
        boolean birthDateField = targetField == txtAddDob || targetField == txtEditDob;

        int minimumYear = 1900;
        int maximumYear = birthDateField
                ? LocalDate.now().getYear()
                : LocalDate.now().getYear() + 50;

        LocalDate initialDate = currentValue != null ? currentValue : LocalDate.now();
        int initialYear = Math.max(minimumYear, Math.min(maximumYear, initialDate.getYear()));
        YearMonth[] displayedMonth = { YearMonth.of(initialYear, initialDate.getMonthValue()) };
        boolean[] syncingSelectors = { false };

        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, "Select date", Dialog.ModalityType.APPLICATION_MODAL);
        WindowIcon.apply(dialog);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setLayout(new BorderLayout(8, 8));

        // Header with quick month/year navigation. The year is directly editable,
        // so choosing an older birth year does not require repeated month scrolling.
        JPanel topPanel = new JPanel(new BorderLayout(6, 6));
        topPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 4, 10));

        JPanel navigationBar = new JPanel(new BorderLayout(8, 0));
        JButton previousMonth = new JButton("<");
        JButton nextMonth = new JButton(">");
        JLabel monthLabel = new JLabel("", SwingConstants.CENTER);
        monthLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        previousMonth.setToolTipText("Previous month");
        nextMonth.setToolTipText("Next month");
        navigationBar.add(previousMonth, BorderLayout.WEST);
        navigationBar.add(monthLabel, BorderLayout.CENTER);
        navigationBar.add(nextMonth, BorderLayout.EAST);

        JPanel selectorBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 7, 0));
        JLabel monthCaption = new JLabel("Month");
        JLabel yearCaption = new JLabel("Year");
        monthCaption.setFont(new Font("SansSerif", Font.PLAIN, 11));
        yearCaption.setFont(new Font("SansSerif", Font.PLAIN, 11));

        String[] monthNames = new String[12];
        for (Month month : Month.values()) {
            monthNames[month.getValue() - 1] = month.getDisplayName(TextStyle.FULL, Locale.ENGLISH);
        }
        JComboBox<String> monthSelector = new JComboBox<>(monthNames);
        monthSelector.setPreferredSize(new Dimension(128, 28));
        monthSelector.setToolTipText("Jump directly to a month");

        JSpinner yearSelector = new JSpinner(
                new javax.swing.SpinnerNumberModel(initialYear, minimumYear, maximumYear, 1));
        JSpinner.NumberEditor yearEditor = new JSpinner.NumberEditor(yearSelector, "####");
        yearEditor.getTextField().setColumns(5);
        yearEditor.getTextField().setHorizontalAlignment(SwingConstants.CENTER);
        yearSelector.setEditor(yearEditor);
        yearSelector.setPreferredSize(new Dimension(88, 28));
        yearSelector.setToolTipText("Type a year directly or use the arrows");

        selectorBar.add(monthCaption);
        selectorBar.add(monthSelector);
        selectorBar.add(yearCaption);
        selectorBar.add(yearSelector);

        topPanel.add(navigationBar, BorderLayout.NORTH);
        topPanel.add(selectorBar, BorderLayout.SOUTH);
        dialog.add(topPanel, BorderLayout.NORTH);

        JPanel calendarBody = new JPanel(new BorderLayout(0, 5));
        calendarBody.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        JPanel weekdayHeader = new JPanel(new GridLayout(1, 7, 3, 3));
        String[] weekdays = { "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun" };
        for (String weekday : weekdays) {
            JLabel label = new JLabel(weekday, SwingConstants.CENTER);
            label.setFont(new Font("SansSerif", Font.BOLD, 11));
            weekdayHeader.add(label);
        }
        calendarBody.add(weekdayHeader, BorderLayout.NORTH);

        JPanel daysPanel = new JPanel(new GridLayout(6, 7, 4, 4));
        calendarBody.add(daysPanel, BorderLayout.CENTER);
        dialog.add(calendarBody, BorderLayout.CENTER);

        Runnable[] renderCalendar = new Runnable[1];
        renderCalendar[0] = () -> {
            syncingSelectors[0] = true;
            monthSelector.setSelectedIndex(displayedMonth[0].getMonthValue() - 1);
            yearSelector.setValue(displayedMonth[0].getYear());
            syncingSelectors[0] = false;

            monthLabel.setText(displayedMonth[0].format(
                    DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)));
            previousMonth.setEnabled(displayedMonth[0].isAfter(YearMonth.of(minimumYear, 1)));
            nextMonth.setEnabled(displayedMonth[0].isBefore(YearMonth.of(maximumYear, 12)));
            daysPanel.removeAll();

            LocalDate firstDay = displayedMonth[0].atDay(1);
            int leadingBlanks = firstDay.getDayOfWeek().getValue() - 1;
            int daysInMonth = displayedMonth[0].lengthOfMonth();

            for (int cell = 0; cell < 42; cell++) {
                int day = cell - leadingBlanks + 1;
                if (day < 1 || day > daysInMonth) {
                    daysPanel.add(new JLabel(""));
                    continue;
                }

                LocalDate date = displayedMonth[0].atDay(day);
                JButton dayButton = new JButton(String.valueOf(day));
                dayButton.setMargin(new Insets(2, 2, 2, 2));
                dayButton.setFocusPainted(false);
                dayButton.setFont(new Font("SansSerif", Font.PLAIN, 11));
                if (date.equals(currentValue)) {
                    dayButton.setBackground(new Color(190, 218, 240));
                } else if (date.equals(LocalDate.now())) {
                    dayButton.setBackground(new Color(231, 239, 247));
                }
                dayButton.addActionListener(e -> {
                    targetField.setText(date.format(INPUT_DATE_FORMAT));
                    dialog.dispose();
                });
                daysPanel.add(dayButton);
            }

            daysPanel.revalidate();
            daysPanel.repaint();
        };

        monthSelector.addActionListener(e -> {
            if (!syncingSelectors[0] && monthSelector.getSelectedIndex() >= 0) {
                displayedMonth[0] = displayedMonth[0].withMonth(monthSelector.getSelectedIndex() + 1);
                renderCalendar[0].run();
            }
        });

        yearSelector.addChangeListener(e -> {
            if (!syncingSelectors[0]) {
                displayedMonth[0] = displayedMonth[0].withYear((Integer) yearSelector.getValue());
                renderCalendar[0].run();
            }
        });

        previousMonth.addActionListener(e -> {
            if (displayedMonth[0].isAfter(YearMonth.of(minimumYear, 1))) {
                displayedMonth[0] = displayedMonth[0].minusMonths(1);
                renderCalendar[0].run();
            }
        });

        nextMonth.addActionListener(e -> {
            if (displayedMonth[0].isBefore(YearMonth.of(maximumYear, 12))) {
                displayedMonth[0] = displayedMonth[0].plusMonths(1);
                renderCalendar[0].run();
            }
        });

        JPanel bottomBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
        JButton todayButton = new JButton("Today");
        JButton clearButton = new JButton("Clear");
        JButton cancelButton = new JButton("Cancel");
        todayButton.addActionListener(e -> {
            LocalDate today = LocalDate.now();
            if (today.getYear() <= maximumYear && today.getYear() >= minimumYear) {
                targetField.setText(today.format(INPUT_DATE_FORMAT));
                dialog.dispose();
            }
        });
        clearButton.addActionListener(e -> {
            targetField.setText("");
            dialog.dispose();
        });
        cancelButton.addActionListener(e -> dialog.dispose());
        bottomBar.add(todayButton);
        bottomBar.add(clearButton);
        bottomBar.add(cancelButton);
        bottomBar.setBorder(BorderFactory.createEmptyBorder(0, 8, 6, 8));
        dialog.add(bottomBar, BorderLayout.SOUTH);

        renderCalendar[0].run();
        dialog.setSize(410, 425);
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private void addFormGridItem(JPanel card, Component component,
            int column, int row, int columnSpan, boolean isSectionHeader) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = column;
        gbc.gridy = row;
        gbc.gridwidth = columnSpan;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = columnSpan;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = isSectionHeader
                ? new Insets(12, 8, 4, 8)
                : new Insets(5, 8, 5, 8);
        card.add(component, gbc);
    }

    private JLabel formSectionTitle(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("SansSerif", Font.BOLD, 14));
        label.setForeground(ManagerDashboardPanel.NAVY_DARK);
        label.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, ManagerDashboardPanel.LINE_LIGHT),
                BorderFactory.createEmptyBorder(0, 0, 6, 0)));
        return label;
    }

    private JLabel sectionTitle(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(new Font("SansSerif", Font.BOLD, 15));
        lbl.setForeground(Color.BLACK);
        return lbl;
    }

    private JPanel labeledField(String labelText, JComponent input) {
        JPanel box = new JPanel(new BorderLayout(0, 4));
        box.setOpaque(false);

        JLabel lbl = new JLabel(labelText);
        lbl.setFont(new Font("SansSerif", Font.BOLD, 11));
        lbl.setForeground(Color.BLACK);
        box.add(lbl, BorderLayout.NORTH);

        if (input instanceof JPanel) {
            Dimension preferred = input.getPreferredSize();
            input.setPreferredSize(new Dimension(0, Math.max(32, preferred.height)));
        } else {
            input.setPreferredSize(new Dimension(0, 32));
        }
        box.add(input, BorderLayout.CENTER);
        return box;
    }

    private JTextField createRoundedField() {
        JTextField field = new JTextField();
        field.setFont(new Font("SansSerif", Font.PLAIN, 12));
        field.setPreferredSize(new Dimension(210, 32));
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(145, 145, 145), 1, true),
                BorderFactory.createEmptyBorder(4, 10, 4, 10)));
        return field;
    }

    private LocalDate parseFlexibleDate(String text) {
        try {
            return LocalDate.parse(text, INPUT_DATE_FORMAT);
        } catch (DateTimeParseException ignored) {
        }
        try {
            return LocalDate.parse(text, DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException ignored) {
        }
        return null;
    }

    private RoundedPanel createBorderedCard(int arc, Color bg, Color borderColor) {
        return new RoundedPanel(arc, bg) {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = ManagerDashboardPanel.smooth(g);
                g2.setColor(borderColor);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
                g2.dispose();
            }
        };
    }

    private static class MutedCellRenderer extends ManagerDashboardPanel.CellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            setForeground(ManagerDashboardPanel.GRAY_TEXT);
            return this;
        }
    }

    private static class RightAlignedCellRenderer extends ManagerDashboardPanel.CellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            setHorizontalAlignment(SwingConstants.RIGHT);
            setFont(new Font("SansSerif", Font.PLAIN, 11));
            return this;
        }
    }
}