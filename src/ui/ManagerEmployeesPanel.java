package ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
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
import model.SystemConstants;
import service.EmployeeService;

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
    private final EmployeeService employeeService = new EmployeeService();
    private final Runnable onDataChanged;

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
    private JTextField txtAddEmpCode;
    private JTextField txtAddDateHired;
    private JTextField txtAddPosition;
    private JTextField txtAddBasicSalary;
    private JTextField txtAddDepartment;
    private JComboBox<String> cmbAddEmploymentType;
    private JPasswordField txtAddPin;
    private JPasswordField txtAddConfirmPin;

    // Edit Employee form fields
    private Employee editingEmployee;
    private JTextField txtEditFirstName;
    private JTextField txtEditLastName;
    private JTextField txtEditDob;
    private JTextField txtEditContact;
    private JTextField txtEditAddress;
    private JTextField txtEditEmpCode;
    private JTextField txtEditDateHired;
    private JTextField txtEditPosition;
    private JTextField txtEditDepartment;
    private JTextField txtEditBasicSalary;
    private JComboBox<String> cmbEditEmploymentType;

    public ManagerEmployeesPanel(Runnable onDataChanged) {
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

        cmbDepartmentFilter = new JComboBox<>();
        cmbDepartmentFilter.setFont(new Font("SansSerif", Font.PLAIN, 12));
        cmbDepartmentFilter.setBackground(Color.WHITE);
        cmbDepartmentFilter.setPreferredSize(new Dimension(210, 40));
        cmbDepartmentFilter.addActionListener(e -> {
            employeePage = 0;
            refreshEmployeesTable();
        });
        filterBar.add(cmbDepartmentFilter, BorderLayout.EAST);

        topArea.add(filterBar);
        view.add(topArea, BorderLayout.NORTH);

        // Main Split Area: Left Table Card (62%), Right Detail Card (38%)
        JPanel splitHost = new JPanel(new GridBagLayout());
        splitHost.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1.0;

        gbc.gridx = 0;
        gbc.weightx = 0.62;
        gbc.insets = new Insets(0, 0, 0, 16);
        splitHost.add(buildDirectoryTableCard(), gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.38;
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
        employeesTable = ManagerDashboardPanel.createPlainTable(employeesTableModel, 105, 160, 145, 140);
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
        String selectedDept = (cmbDepartmentFilter == null || cmbDepartmentFilter.getSelectedItem() == null)
                ? "All departments"
                : cmbDepartmentFilter.getSelectedItem().toString();

        filteredEmployees = new ArrayList<>();
        for (Employee e : allEmployees) {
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
        addDetailRow(fieldsList, "Type of employee",
                selectedEmployee.getEmploymentStatus() != null
                        ? selectedEmployee.getEmploymentStatus()
                        : SystemConstants.EMPLOYMENT_REGULAR);
        addDetailRow(fieldsList, "Date hired",
                selectedEmployee.getDateHired() != null
                        ? selectedEmployee.getDateHired().format(DISPLAY_HIRE_DATE)
                        : "-");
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
        JPanel buttonRow = new JPanel(new GridLayout(1, 2, 10, 0));
        buttonRow.setOpaque(false);

        ManagerDashboardPanel.RoundedButton btnDelete =
                new ManagerDashboardPanel.RoundedButton(
                        "Delete", ManagerDashboardPanel.RED, Color.WHITE, 14);
        btnDelete.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnDelete.setMargin(new Insets(0, 8, 0, 8));
        btnDelete.setPreferredSize(new Dimension(0, 32));
        btnDelete.addActionListener(e -> handleDisableOrDeleteEmployee(selectedEmployee));
        buttonRow.add(btnDelete);

        ManagerDashboardPanel.RoundedButton btnEdit =
                new ManagerDashboardPanel.RoundedButton(
                        "Edit record", ManagerDashboardPanel.NAVY_DARK, Color.WHITE, 14);
        btnEdit.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnEdit.setMargin(new Insets(0, 8, 0, 8));
        btnEdit.setPreferredSize(new Dimension(0, 32));
        btnEdit.addActionListener(e -> openEditEmployeeForm(selectedEmployee));
        buttonRow.add(btnEdit);

        ManagerDashboardPanel.RoundedButton btnChangePin =
                new ManagerDashboardPanel.RoundedButton(
                        "Change PIN", ManagerDashboardPanel.NAVY_LIGHT, Color.WHITE, 14);
        btnChangePin.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnChangePin.setMargin(new Insets(0, 8, 0, 8));
        btnChangePin.setPreferredSize(new Dimension(0, 32));
        btnChangePin.addActionListener(e -> new ChangePinDialog(
                SwingUtilities.getWindowAncestor(this),
                selectedEmployee.getEmployeeId(), fullName).setVisible(true));

        JPanel actionBar = new JPanel(new BorderLayout(0, 8));
        actionBar.setOpaque(false);
        actionBar.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));
        actionBar.add(btnChangePin, BorderLayout.NORTH);
        actionBar.add(buttonRow, BorderLayout.CENTER);

        employeeDetailPanel.add(actionBar, BorderLayout.SOUTH);

        employeeDetailPanel.revalidate();
        employeeDetailPanel.repaint();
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
        view.setBorder(BorderFactory.createEmptyBorder(18, 24, 20, 24));

        JLabel lblHeader = new JLabel("Add employee");
        lblHeader.setFont(new Font("SansSerif", Font.BOLD, 32));
        lblHeader.setForeground(Color.BLACK);
        view.add(lblHeader, BorderLayout.NORTH);

        RoundedPanel card = createBorderedCard(18, Color.WHITE, ManagerDashboardPanel.NAVY_DARK);
        card.setLayout(new GridBagLayout());
        card.setBorder(BorderFactory.createEmptyBorder(20, 24, 22, 24));
        card.setPreferredSize(new Dimension(560, 525));
        
        Dimension cardSize = new Dimension(560, 525);
        card.setPreferredSize(cardSize);
        card.setMinimumSize(cardSize);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 0.5;
        gbc.insets = new Insets(4, 6, 4, 6);

        // Section 1
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        card.add(sectionTitle("Personal information"), gbc);

        gbc.gridwidth = 1;
        gbc.gridy = 1;
        gbc.gridx = 0;
        txtAddFirstName = createRoundedField();
        card.add(labeledField("First name *", txtAddFirstName), gbc);

        gbc.gridx = 1;
        txtAddLastName = createRoundedField();
        card.add(labeledField("Last name *", txtAddLastName), gbc);

        gbc.gridy = 2;
        gbc.gridx = 0;
        txtAddDob = createRoundedField();
        txtAddDob.setToolTipText("MM/DD/YYYY or YYYY-MM-DD");
        card.add(labeledField("Date of birth *", txtAddDob), gbc);

        gbc.gridx = 1;
        txtAddContact = createRoundedField();
        card.add(labeledField("Contact number *", txtAddContact), gbc);

        gbc.gridy = 3;
        gbc.gridx = 0;
        gbc.gridwidth = 2;
        txtAddAddress = createRoundedField();
        card.add(labeledField("Home address", txtAddAddress), gbc);

        // Section 2
        gbc.gridy = 4;
        gbc.gridx = 0;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(14, 6, 4, 6);
        card.add(sectionTitle("Employment details"), gbc);

        // Employment details: 3 columns so the PIN row fits without making the card taller
        JPanel employmentGrid = new JPanel(new GridLayout(0, 3, 12, 8));
        employmentGrid.setOpaque(false);

        txtAddEmpCode = createRoundedField();
        txtAddEmpCode.setToolTipText("Leave blank to auto-generate (e.g., EMP-2603)");
        employmentGrid.add(labeledField("Employee ID", txtAddEmpCode));

        txtAddDateHired = createRoundedField();
        txtAddDateHired.setToolTipText("MM/DD/YYYY or YYYY-MM-DD");
        employmentGrid.add(labeledField("Date hired *", txtAddDateHired));

        cmbAddEmploymentType = new JComboBox<>(new String[] {
                SystemConstants.EMPLOYMENT_REGULAR,
                SystemConstants.EMPLOYMENT_CONTRACTUAL
        });
        cmbAddEmploymentType.setFont(new Font("SansSerif", Font.PLAIN, 12));
        cmbAddEmploymentType.setBackground(Color.WHITE);
        employmentGrid.add(labeledField("Employment type", cmbAddEmploymentType));

        txtAddPosition = createRoundedField();
        employmentGrid.add(labeledField("Position *", txtAddPosition));

        txtAddDepartment = createRoundedField();
        employmentGrid.add(labeledField("Department", txtAddDepartment));

        txtAddBasicSalary = createRoundedField();
        employmentGrid.add(labeledField("Basic salary *", txtAddBasicSalary));

        txtAddPin = createPinField();
        employmentGrid.add(labeledField("PIN *", txtAddPin));

        txtAddConfirmPin = createPinField();
        employmentGrid.add(labeledField("Confirm PIN *", txtAddConfirmPin));

        gbc.insets = new Insets(4, 6, 4, 6);
        gbc.gridwidth = 2;
        gbc.gridy = 5;
        gbc.gridx = 0;
        card.add(employmentGrid, gbc);

        // Footer Buttons
        gbc.gridy = 8;
        gbc.gridx = 0;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(18, 6, 4, 6);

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
        card.add(btnRow, gbc);

        JPanel centerWrap = new JPanel(new GridBagLayout());
        centerWrap.setOpaque(false);
        centerWrap.add(card);
        view.add(centerWrap, BorderLayout.CENTER);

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
        txtAddEmpCode.setText("");
        txtAddDateHired.setText("");
        txtAddPosition.setText("");
        txtAddBasicSalary.setText("");
        txtAddDepartment.setText("");
        cmbAddEmploymentType.setSelectedIndex(0);
        txtAddPin.setText("");
        txtAddConfirmPin.setText("");
    }

    private void handleSaveNewEmployee() {
        String firstName = txtAddFirstName.getText().trim();
        String lastName = txtAddLastName.getText().trim();
        String dobText = txtAddDob.getText().trim();
        String contact = txtAddContact.getText().trim();
        String address = txtAddAddress.getText().trim();
        String empCode = txtAddEmpCode.getText().trim();
        String hiredText = txtAddDateHired.getText().trim();
        String position = txtAddPosition.getText().trim();
        String salaryText = txtAddBasicSalary.getText().trim();
        String department = txtAddDepartment.getText().trim();
        String empType = (String) cmbAddEmploymentType.getSelectedItem();

        if (firstName.isEmpty() || lastName.isEmpty() || dobText.isEmpty()
                || contact.isEmpty() || hiredText.isEmpty() || position.isEmpty() || salaryText.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "Please fill in all required fields marked with *.",
                    "Missing Information", JOptionPane.WARNING_MESSAGE);
            return;
        }

        LocalDate dob = parseFlexibleDate(dobText);
        if (dob == null) {
            JOptionPane.showMessageDialog(this,
                    "Please enter Date of birth in MM/DD/YYYY or YYYY-MM-DD format.",
                    "Invalid Date", JOptionPane.WARNING_MESSAGE);
            return;
        }

        LocalDate dateHired = parseFlexibleDate(hiredText);
        if (dateHired == null) {
            JOptionPane.showMessageDialog(this,
                    "Please enter Date hired in MM/DD/YYYY or YYYY-MM-DD format.",
                    "Invalid Date", JOptionPane.WARNING_MESSAGE);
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

        String pin = new String(txtAddPin.getPassword());
        String pinError = employeeService.validatePin(pin, new String(txtAddConfirmPin.getPassword()));
        if (pinError != null) {
            JOptionPane.showMessageDialog(this, pinError, "Invalid PIN", JOptionPane.WARNING_MESSAGE);
            return;
        }

        Employee newEmp = new Employee();
        newEmp.setEmployeeCode(empCode);
        newEmp.setFirstName(firstName);
        newEmp.setLastName(lastName);
        newEmp.setDateOfBirth(dob);
        newEmp.setContactNumber(contact);
        newEmp.setHomeAddress(address);
        newEmp.setDateHired(dateHired);
        newEmp.setPosition(position);
        newEmp.setDepartment(department.isEmpty() ? "General" : department);
        newEmp.setEmploymentStatus(empType);
        newEmp.setEmployeeStatus(SystemConstants.ACCOUNT_ACTIVE);
        newEmp.setBasicSalary(basicSalary);

        String generatedUsername = employeeDAO.addEmployee(newEmp, pin);

        if (generatedUsername != null) {
            loadEmployeesData();
            selectedEmployee = newEmp;
            reloadDepartmentDropdown();
            refreshEmployeesTable();
            if (onDataChanged != null) {
                onDataChanged.run();
            }
            JOptionPane.showMessageDialog(this,
                    "Employee added successfully!\nUsername: " + generatedUsername,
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
        view.setBorder(BorderFactory.createEmptyBorder(18, 24, 20, 24));

        JLabel lblHeader = new JLabel("Edit employee");
        lblHeader.setFont(new Font("SansSerif", Font.BOLD, 32));
        lblHeader.setForeground(Color.BLACK);
        view.add(lblHeader, BorderLayout.NORTH);

        RoundedPanel card = createBorderedCard(18, Color.WHITE, ManagerDashboardPanel.NAVY_DARK);
        card.setLayout(new GridBagLayout());
        card.setBorder(BorderFactory.createEmptyBorder(20, 24, 22, 24));
        card.setPreferredSize(new Dimension(560, 525));
        
        Dimension cardSize = new Dimension(560, 525);
        card.setPreferredSize(cardSize);
        card.setMinimumSize(cardSize);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 0.5;
        gbc.insets = new Insets(4, 6, 4, 6);

        // Section 1
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        card.add(sectionTitle("Personal information"), gbc);

        gbc.gridwidth = 1;
        gbc.gridy = 1;
        gbc.gridx = 0;
        txtEditFirstName = createRoundedField();
        card.add(labeledField("First name *", txtEditFirstName), gbc);

        gbc.gridx = 1;
        txtEditLastName = createRoundedField();
        card.add(labeledField("Last name *", txtEditLastName), gbc);

        gbc.gridy = 2;
        gbc.gridx = 0;
        txtEditDob = createRoundedField();
        txtEditDob.setToolTipText("MM/DD/YYYY or YYYY-MM-DD");
        card.add(labeledField("Date of birth *", txtEditDob), gbc);

        gbc.gridx = 1;
        txtEditContact = createRoundedField();
        card.add(labeledField("Contact number *", txtEditContact), gbc);

        gbc.gridy = 3;
        gbc.gridx = 0;
        gbc.gridwidth = 2;
        txtEditAddress = createRoundedField();
        card.add(labeledField("Home address", txtEditAddress), gbc);

        // Section 2
        gbc.gridy = 4;
        gbc.gridx = 0;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(14, 6, 4, 6);
        card.add(sectionTitle("Employment details"), gbc);

        gbc.insets = new Insets(4, 6, 4, 6);
        gbc.gridwidth = 1;
        gbc.gridy = 5;
        gbc.gridx = 0;
        txtEditEmpCode = createRoundedField();
        card.add(labeledField("Employee ID", txtEditEmpCode), gbc);

        gbc.gridx = 1;
        txtEditDateHired = createRoundedField();
        txtEditDateHired.setToolTipText("MM/DD/YYYY or YYYY-MM-DD");
        card.add(labeledField("Date hired *", txtEditDateHired), gbc);

        gbc.gridy = 6;
        gbc.gridx = 0;
        txtEditPosition = createRoundedField();
        card.add(labeledField("Position *", txtEditPosition), gbc);

        gbc.gridx = 1;
        txtEditDepartment = createRoundedField();
        card.add(labeledField("Department", txtEditDepartment), gbc);

        gbc.gridy = 7;
        gbc.gridx = 0;
        txtEditBasicSalary = createRoundedField();
        card.add(labeledField("Basic salary *", txtEditBasicSalary), gbc);

        gbc.gridx = 1;
        cmbEditEmploymentType = new JComboBox<>(new String[] {
                SystemConstants.EMPLOYMENT_REGULAR,
                SystemConstants.EMPLOYMENT_CONTRACTUAL
        });
        cmbEditEmploymentType.setFont(new Font("SansSerif", Font.PLAIN, 12));
        cmbEditEmploymentType.setBackground(Color.WHITE);
        cmbEditEmploymentType.setPreferredSize(new Dimension(210, 32));
        card.add(labeledField("Employment type", cmbEditEmploymentType), gbc);

     // Footer Buttons
        gbc.gridy = 8;
        gbc.gridx = 0;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(18, 6, 4, 6);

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
        card.add(btnRow, gbc);

        JPanel centerWrap = new JPanel(new GridBagLayout());
        centerWrap.setOpaque(false);
        centerWrap.add(card);
        view.add(centerWrap, BorderLayout.CENTER);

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
        txtEditEmpCode.setText(getDisplayCode(emp));
        txtEditDateHired.setText(emp.getDateHired() != null ? emp.getDateHired().format(INPUT_DATE_FORMAT) : "");
        txtEditPosition.setText(emp.getPosition() != null ? emp.getPosition() : "");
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
        String empCode = txtEditEmpCode.getText().trim();
        String hiredText = txtEditDateHired.getText().trim();
        String position = txtEditPosition.getText().trim();
        String department = txtEditDepartment.getText().trim();
        String salaryText = txtEditBasicSalary.getText().trim();
        String empType = (String) cmbEditEmploymentType.getSelectedItem();

        if (firstName.isEmpty() || lastName.isEmpty() || dobText.isEmpty()
                || contact.isEmpty() || hiredText.isEmpty() || position.isEmpty() || salaryText.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "Please fill in all required fields marked with *.",
                    "Missing Information", JOptionPane.WARNING_MESSAGE);
            return;
        }

        LocalDate dob = parseFlexibleDate(dobText);
        if (dob == null) {
            JOptionPane.showMessageDialog(this,
                    "Please enter Date of birth in MM/DD/YYYY or YYYY-MM-DD format.",
                    "Invalid Date", JOptionPane.WARNING_MESSAGE);
            return;
        }

        LocalDate dateHired = parseFlexibleDate(hiredText);
        if (dateHired == null) {
            JOptionPane.showMessageDialog(this,
                    "Please enter Date hired in MM/DD/YYYY or YYYY-MM-DD format.",
                    "Invalid Date", JOptionPane.WARNING_MESSAGE);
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

        editingEmployee.setEmployeeCode(empCode);
        editingEmployee.setFirstName(firstName);
        editingEmployee.setLastName(lastName);
        editingEmployee.setDateOfBirth(dob);
        editingEmployee.setContactNumber(contact);
        editingEmployee.setHomeAddress(address);
        editingEmployee.setDateHired(dateHired);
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

        input.setPreferredSize(new Dimension(0, 32));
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

    private JPasswordField createPinField() {
        JPasswordField field = new JPasswordField();
        field.setFont(new Font("SansSerif", Font.PLAIN, 12));
        field.setPreferredSize(new Dimension(210, 32));
        field.setToolTipText(EmployeeService.PIN_MIN_LENGTH + " to " + EmployeeService.PIN_MAX_LENGTH + " digits");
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