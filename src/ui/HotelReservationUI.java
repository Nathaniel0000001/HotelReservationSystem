package ui;

import db.DBConnection;
import org.jdatepicker.impl.*;

import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.sql.*;
import java.sql.Date;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.List;
import java.util.Properties;
import java.util.regex.Pattern;

public class HotelReservationUI extends JFrame {
    private JTextField txtSearch;
    private JButton btnSearch;

    // Form fields
    private JTextField txtName;
    private JComboBox<String> cbRoom;
    private JTextField txtPricePerDay;
    private JDatePickerImpl startDatePicker, endDatePicker;
    private JComboBox<String> cbStatus;
    private JTextField txtTotal;
    private JButton btnAdd, btnLoad, btnAddRoom, btnEdit, btnDelete, btnPrintReceipt;

    // Table and model
    private JTable table;
    private DefaultTableModel model;

    // In-memory room prices cache
    private final Map<String, Double> roomPrices = new HashMap<>();

    // Track editing state
    private Integer editingReservationId = null;

    private TableRowSorter<DefaultTableModel> rowSorter;

    public HotelReservationUI() {
        setTitle("Hotel Reservation System");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(920, 560);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        // Left: form panel
        // Set a nice background color for the main window content pane
        getContentPane().setBackground(new Color(245, 245, 250)); // light off-white with bluish tint

        // Left: form panel
        JPanel left = new JPanel(new GridBagLayout());
        left.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(100, 149, 237), 2), // Cornflower blue border
                "Add / Edit Reservation",
                TitledBorder.LEFT, TitledBorder.TOP,
                new Font("Segoe UI", Font.BOLD, 16),
                new Color(30, 60, 120) // Dark Blue title color
        ));
        left.setBackground(new Color(230, 235, 255)); // subtle light blue background

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 8, 6, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        Dimension smallField = new Dimension(140, 28);

        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0;
        left.add(createLabel("Guest Name:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1;
        txtName = new JTextField();
        txtName.setPreferredSize(smallField);
        left.add(txtName, gbc);

        gbc.gridx = 0; gbc.gridy++;
        gbc.weightx = 0;
        left.add(createLabel("Room:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1;
        cbRoom = new JComboBox<>();
        cbRoom.setPreferredSize(smallField);
        left.add(cbRoom, gbc);

        gbc.gridx = 0; gbc.gridy++;
        gbc.weightx = 0;
        left.add(createLabel("Price / day:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1;
        txtPricePerDay = new JTextField();
        txtPricePerDay.setEditable(false);
        txtPricePerDay.setPreferredSize(smallField);
        left.add(txtPricePerDay, gbc);

        gbc.gridx = 0; gbc.gridy++;
        gbc.weightx = 0;
        left.add(createLabel("Start Date:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1;
        startDatePicker = createDatePicker();
        startDatePicker.setPreferredSize(smallField);
        left.add(startDatePicker, gbc);

        gbc.gridx = 0; gbc.gridy++;
        gbc.weightx = 0;
        left.add(createLabel("End Date:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1;
        endDatePicker = createDatePicker();
        endDatePicker.setPreferredSize(smallField);
        left.add(endDatePicker, gbc);

        gbc.gridx = 0; gbc.gridy++;
        gbc.weightx = 0;
        left.add(createLabel("Payment Status:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1;
        cbStatus = new JComboBox<>(new String[]{"Not Paid", "Paid"});
        cbStatus.setPreferredSize(smallField);
        left.add(cbStatus, gbc);

        int row = 5;
        // Buttons panel (spans two columns)
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;

        left.add(createLabel("Total:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1;
        txtTotal = new JTextField();
        txtTotal.setEditable(false);
        txtTotal.setPreferredSize(smallField);
        left.add(txtTotal, gbc);

        gbc.gridx = 0; gbc.gridy++;
        gbc.gridwidth = 2;
        // Main button panel with vertical layout
        JPanel btnPanel = new JPanel();
        btnPanel.setLayout(new BoxLayout(btnPanel, BoxLayout.Y_AXIS));
        btnPanel.setBackground(new Color(230, 235, 255));

        // Top row panel for Load and Add
        JPanel topRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        topRow.setBackground(new Color(230, 235, 255));

        // Bottom row panel for Add Room, Edit, Delete
        JPanel bottomRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        bottomRow.setBackground(new Color(230, 235, 255));

        btnAdd = new JButton("Add Reservation");
        btnLoad = new JButton("Load Reservations");
        btnAddRoom = new JButton("Add Room");
        btnEdit = new JButton("Edit Selected");
        btnDelete = new JButton("Delete Selected");
        btnPrintReceipt = new JButton("Print Receipt");

        btnPrintReceipt.setPreferredSize(new Dimension(120, 32));
        btnPrintReceipt.setBackground(new Color(65, 105, 225)); // royal blue
        btnPrintReceipt.setForeground(Color.WHITE);
        btnPrintReceipt.setFocusPainted(false);
        btnPrintReceipt.setFont(new Font("Segoe UI", Font.BOLD, 13));

        btnPrintReceipt.addActionListener(e -> {
            int selectedRow = table.getSelectedRow();
            if (selectedRow == -1) {
                JOptionPane.showMessageDialog(this, "Please select a reservation to print.", "No Selection", JOptionPane.WARNING_MESSAGE);
                return;
            }
            // Convert view row index to model index (because of sorting)
            int modelRow = table.convertRowIndexToModel(selectedRow);

            // Fetch data from the model
            Object id = model.getValueAt(modelRow, 0);
            Object name = model.getValueAt(modelRow, 1);
            Object room = model.getValueAt(modelRow, 2);
            Object pricePerDay = model.getValueAt(modelRow, 3);
            Object startDate = model.getValueAt(modelRow, 4);
            Object endDate = model.getValueAt(modelRow, 5);
            Object days = model.getValueAt(modelRow, 6);
            Object total = model.getValueAt(modelRow, 7);
            Object status = model.getValueAt(modelRow, 8);

            String receipt = String.format("""
        Hotel Reservation Receipt
        ---------------------------
        Reservation ID: %s
        Guest Name: %s
        Room Number: %s
        Price per Day: %s
        Start Date: %s
        End Date: %s
        Days: %s
        Total Price: %s
        Payment Status: %s
        ---------------------------
        Thank you for choosing us!
        """, id, name, room, pricePerDay, startDate, endDate, days, total, status);

            // Show receipt in dialog
            JTextArea textArea = new JTextArea(receipt);
            textArea.setEditable(false);
            textArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
            JOptionPane.showMessageDialog(this, new JScrollPane(textArea), "Print Receipt", JOptionPane.INFORMATION_MESSAGE);
        });



        // Set button background and foreground colors
        Color btnBg = new Color(65, 105, 225); // royal blue
        Color btnFg = Color.WHITE;

        for (JButton btn : List.of(btnAdd, btnLoad, btnAddRoom, btnEdit, btnDelete)) {
            btn.setPreferredSize(new Dimension(120, 32));
            btn.setBackground(btnBg);
            btn.setForeground(btnFg);
            btn.setFocusPainted(false);
            btn.setFont(new Font("Segoe UI", Font.BOLD, 13));
        }
        btnAdd.setPreferredSize(new Dimension(120, 32));
        btnLoad.setPreferredSize(new Dimension(120, 32));

        btnAddRoom.setPreferredSize(new Dimension(120, 32));
        btnEdit.setPreferredSize(new Dimension(120, 32));
        btnDelete.setPreferredSize(new Dimension(120, 32));


        topRow.add(btnLoad);
        topRow.add(btnAdd);
        topRow.add(btnPrintReceipt);

// Add remaining buttons to bottom row
        bottomRow.add(btnAddRoom);
        bottomRow.add(btnEdit);
        bottomRow.add(btnDelete);


// Add rows to main button panel
        btnPanel.add(topRow);
        btnPanel.add(Box.createRigidArea(new Dimension(0, 8))); // small vertical gap between rows
        btnPanel.add(bottomRow);

        left.add(btnPanel, gbc);



        add(left, BorderLayout.WEST);

        // Right: reservations table
        model = new DefaultTableModel(new String[]{
                "ID", "Name", "Room", "Price/Day", "Start Date", "End Date", "Days", "Total", "Status"
        }, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };

        table = new JTable(model);
        table.setRowHeight(26);
        table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 13));

// Create TableRowSorter and set it on table
        rowSorter = new TableRowSorter<>(model);
        table.setRowSorter(rowSorter);



        // Search bar panel (top-right above the table)
        JPanel rightTopPanel = new JPanel(new BorderLayout(5, 5));
        rightTopPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
        txtSearch = new JTextField();
        txtSearch.setPreferredSize(new Dimension(200, 28));
        txtSearch.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        txtSearch.setToolTipText("Search reservations...");
        rightTopPanel.add(new JLabel("Search: "), BorderLayout.WEST);
        rightTopPanel.add(txtSearch, BorderLayout.CENTER);

        // Initialize search button
        btnSearch = new JButton("Search");
        btnSearch.setPreferredSize(new Dimension(155, 28));
        btnSearch.setBackground(new Color(65, 105, 225)); // royal blue
        btnSearch.setForeground(Color.WHITE);
        btnSearch.setFocusPainted(false);
        btnSearch.setFont(new Font("Segoe UI", Font.BOLD, 13));

        // Add search text field and button to a panel (e.g., above the table or in left panel)
        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        searchPanel.setBackground(new Color(245, 245, 250));
        searchPanel.add(new JLabel("Search:"));
        searchPanel.add(txtSearch);
        searchPanel.add(btnSearch);

        add(searchPanel, BorderLayout.NORTH);


// Add listener to search field to filter table rows
        txtSearch.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            private void filter() {
                String text = txtSearch.getText();
                if (text.trim().length() == 0) {
                    rowSorter.setRowFilter(null);
                } else {
                    // (?i) for case-insensitive regex matching
                    rowSorter.setRowFilter(RowFilter.regexFilter("(?i)" + Pattern.quote(text)));
                }
            }
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { filter(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { filter(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { filter(); }
        });

        model = new DefaultTableModel(new String[]{
                "ID", "Name", "Room", "Price/Day", "Start Date", "End Date", "Days", "Total", "Status"
        }, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        table = new JTable(model);
        table.setRowHeight(26);
        table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 13));

// Set up the row sorter for filtering
        rowSorter = new TableRowSorter<>(model);
        table.setRowSorter(rowSorter);

        add(new JScrollPane(table), BorderLayout.CENTER);




        // Event listeners
        cbRoom.addActionListener(e -> updateRoomPrice());
        startDatePicker.getModel().addChangeListener(e -> calculateTotal());
        endDatePicker.getModel().addChangeListener(e -> calculateTotal());
        btnAdd.addActionListener(e -> addOrUpdateReservation());
        btnLoad.addActionListener(e -> loadReservations());
        btnAddRoom.addActionListener(e -> openAddRoomDialog());
        btnEdit.addActionListener(e -> editSelectedReservation());
        btnDelete.addActionListener(e -> deleteSelectedReservation());

        // Optional: apply FlatLaf for nice UI
        try { UIManager.setLookAndFeel(new FlatLightLaf()); SwingUtilities.updateComponentTreeUI(this); }
        catch (Exception ignored) {}

        loadRooms();
        loadReservations();
    }

    private JLabel createLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        l.setHorizontalAlignment(SwingConstants.RIGHT);
        return l;
    }

    private JDatePickerImpl createDatePicker() {
        UtilDateModel model = new UtilDateModel();
        Properties p = new Properties();
        p.put("text.today", "Today");
        p.put("text.month", "Month");
        p.put("text.year", "Year");
        JDatePanelImpl datePanel = new JDatePanelImpl(model, p);
        return new JDatePickerImpl(datePanel, new DateLabelFormatter());
    }

    private void loadRooms() {
        cbRoom.removeAllItems();
        roomPrices.clear();
        try (Connection conn = DBConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT RoomNumber, RoomType, Price FROM rooms ORDER BY RoomNumber")) {
            List<String> rooms = new ArrayList<>();
            while (rs.next()) {
                String rn = rs.getString("RoomNumber");
                double price = rs.getDouble("Price");
                roomPrices.put(rn, price);
                rooms.add(rn);
            }
            for (String rn : rooms) cbRoom.addItem(rn);
            if (!rooms.isEmpty()) {
                cbRoom.setSelectedIndex(0);
                updateRoomPrice();
            }
        } catch (SQLException ex) {
            showError("Error loading rooms: " + ex.getMessage());
        }
    }

    private void updateRoomPrice() {
        String room = (String) cbRoom.getSelectedItem();
        if (room == null) {
            txtPricePerDay.setText("");
            txtTotal.setText("");
            return;
        }
        Double price = roomPrices.get(room);
        txtPricePerDay.setText(price == null ? "" : String.format("%.2f", price));
        calculateTotal();
    }

    private LocalDate toLocalDate(java.util.Date date) {
        if (date == null) return null;
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private void calculateTotal() {
        java.util.Date s = (java.util.Date) startDatePicker.getModel().getValue();
        java.util.Date e = (java.util.Date) endDatePicker.getModel().getValue();
        if (s == null || e == null) {
            txtTotal.setText("");
            return;
        }
        LocalDate start = toLocalDate(s);
        LocalDate end = toLocalDate(e);
        long days = ChronoUnit.DAYS.between(start, end);
        if (days <= 0) {
            txtTotal.setText("0.00");
            return;
        }
        String room = (String) cbRoom.getSelectedItem();
        double price = room != null && roomPrices.containsKey(room) ? roomPrices.get(room) : 0.0;
        double total = days * price;
        txtTotal.setText(String.format("%.2f", total));
    }

    private void addOrUpdateReservation() {
        String name = txtName.getText().trim();
        String room = (String) cbRoom.getSelectedItem();
        java.util.Date s = (java.util.Date) startDatePicker.getModel().getValue();
        java.util.Date e = (java.util.Date) endDatePicker.getModel().getValue();
        String status = (String) cbStatus.getSelectedItem();

        if (name.isEmpty() || room == null || s == null || e == null) {
            showWarning("Please fill all fields.");
            return;
        }

        LocalDate start = toLocalDate(s);
        LocalDate end = toLocalDate(e);
        long days = ChronoUnit.DAYS.between(start, end);
        if (days <= 0) {
            showWarning("End date must be after start date.");
            return;
        }

        double pricePerDay = roomPrices.getOrDefault(room, 0.0);
        double total = days * pricePerDay;

        try (Connection conn = DBConnection.getConnection()) {
            if (editingReservationId == null) {
                // Insert
                String sql = "INSERT INTO reservations2(name, room_number, start_date, end_date, days, price_per_day, total_price, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
                try (PreparedStatement pst = conn.prepareStatement(sql)) {
                    pst.setString(1, name);
                    pst.setString(2, room);
                    pst.setDate(3, new java.sql.Date(s.getTime()));
                    pst.setDate(4, new java.sql.Date(e.getTime()));
                    pst.setInt(5, (int) days);
                    pst.setDouble(6, pricePerDay);
                    pst.setDouble(7, total);
                    pst.setString(8, status);
                    pst.executeUpdate();
                }
                showInfo("Reservation added.");
            } else {
                // Update
                String sql = "UPDATE reservations2 SET name=?, room_number=?, start_date=?, end_date=?, days=?, price_per_day=?, total_price=?, status=? WHERE id=?";
                try (PreparedStatement pst = conn.prepareStatement(sql)) {
                    pst.setString(1, name);
                    pst.setString(2, room);
                    pst.setDate(3, new java.sql.Date(s.getTime()));
                    pst.setDate(4, new java.sql.Date(e.getTime()));
                    pst.setInt(5, (int) days);
                    pst.setDouble(6, pricePerDay);
                    pst.setDouble(7, total);
                    pst.setString(8, status);
                    pst.setInt(9, editingReservationId);
                    pst.executeUpdate();
                }
                showInfo("Reservation updated.");
                btnAdd.setText("Add Reservation");
                editingReservationId = null;
            }
            loadReservations();
            clearForm();
        } catch (SQLException ex) {
            showError("Error saving reservation: " + ex.getMessage());
        }
    }

    private void loadReservations() {
        model.setRowCount(0);
        String sql = "SELECT id, name, room_number, price_per_day, start_date, end_date, days, total_price, status FROM reservations2 ORDER BY id DESC";
        try (Connection conn = DBConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                model.addRow(new Object[]{
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getString("room_number"),
                        String.format("%.2f", rs.getDouble("price_per_day")),
                        rs.getDate("start_date"),
                        rs.getDate("end_date"),
                        rs.getInt("days"),
                        String.format("%.2f", rs.getDouble("total_price")),
                        rs.getString("status")
                });
            }
        } catch (SQLException ex) {
            showError("Error loading reservations: " + ex.getMessage());
        }
    }

    private void openAddRoomDialog() {
        JTextField txtRoomNumber = new JTextField();
        JTextField txtRoomType = new JTextField();
        JTextField txtPrice = new JTextField();

        txtRoomNumber.setPreferredSize(new Dimension(120, 28));
        txtRoomType.setPreferredSize(new Dimension(120, 28));
        txtPrice.setPreferredSize(new Dimension(120, 28));

        JPanel p = new JPanel(new GridLayout(3, 2, 8, 8));
        p.add(new JLabel("Room Number:")); p.add(txtRoomNumber);
        p.add(new JLabel("Room Type:")); p.add(txtRoomType);
        p.add(new JLabel("Price / day:")); p.add(txtPrice);

        int res = JOptionPane.showConfirmDialog(this, p, "Add Room", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res != JOptionPane.OK_OPTION) return;

        String rn = txtRoomNumber.getText().trim();
        String rt = txtRoomType.getText().trim();
        String pr = txtPrice.getText().trim();

        if (rn.isEmpty() || rt.isEmpty() || pr.isEmpty()) {
            showWarning("All fields required.");
            return;
        }

        double price;
        try {
            price = Double.parseDouble(pr);
        } catch (NumberFormatException ex) {
            showWarning("Invalid price format.");
            return;
        }

        String sql = "INSERT INTO rooms(RoomNumber, RoomType, Price) VALUES (?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pst = conn.prepareStatement(sql)) {
            pst.setString(1, rn);
            pst.setString(2, rt);
            pst.setDouble(3, price);
            pst.executeUpdate();
            showInfo("Room added.");
            loadRooms();
        } catch (SQLException ex) {
            showError("Error adding room: " + ex.getMessage());
        }
    }

    private void editSelectedReservation() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow == -1) {
            showInfo("Select a reservation to edit.");
            return;
        }

        editingReservationId = (Integer) model.getValueAt(selectedRow, 0);
        String name = (String) model.getValueAt(selectedRow, 1);
        String roomNumber = (String) model.getValueAt(selectedRow, 2);
        String pricePerDayStr = (String) model.getValueAt(selectedRow, 3);
        Date startDate = (Date) model.getValueAt(selectedRow, 4);
        Date endDate = (Date) model.getValueAt(selectedRow, 5);
        String status = (String) model.getValueAt(selectedRow, 8);

        txtName.setText(name);
        cbRoom.setSelectedItem(roomNumber);
        txtPricePerDay.setText(pricePerDayStr);

        LocalDate sd = startDate.toLocalDate();
        startDatePicker.getModel().setDate(sd.getYear(), sd.getMonthValue() - 1, sd.getDayOfMonth());
        startDatePicker.getModel().setSelected(true);

        LocalDate ed = endDate.toLocalDate();
        endDatePicker.getModel().setDate(ed.getYear(), ed.getMonthValue() - 1, ed.getDayOfMonth());
        endDatePicker.getModel().setSelected(true);

        cbStatus.setSelectedItem(status);

        // Update total cost field
        calculateTotal();

        btnAdd.setText("Save Changes");
    }

    private void deleteSelectedReservation() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow == -1) {
            showInfo("Select a reservation to delete.");
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(this,
                "Are you sure you want to delete the selected reservation?",
                "Confirm Delete",
                JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;

        int idToDelete = (Integer) model.getValueAt(selectedRow, 0);
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pst = conn.prepareStatement("DELETE FROM reservations2 WHERE id = ?")) {
            pst.setInt(1, idToDelete);
            pst.executeUpdate();
            showInfo("Reservation deleted.");
            loadReservations();
            if (editingReservationId != null && editingReservationId == idToDelete) {
                clearForm();
                btnAdd.setText("Add Reservation");
                editingReservationId = null;
            }
        } catch (SQLException ex) {
            showError("Error deleting reservation: " + ex.getMessage());
        }
    }

    private void clearForm() {
        txtName.setText("");
        if (cbRoom.getItemCount() > 0) cbRoom.setSelectedIndex(0);
        startDatePicker.getModel().setSelected(false);
        endDatePicker.getModel().setSelected(false);
        cbStatus.setSelectedIndex(0);
        txtTotal.setText("");
        btnAdd.setText("Add Reservation");
        editingReservationId = null;
    }

    // Utilities for showing messages
    private void showError(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Error", JOptionPane.ERROR_MESSAGE);
    }

    private void showWarning(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Warning", JOptionPane.WARNING_MESSAGE);
    }

    private void showInfo(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Information", JOptionPane.INFORMATION_MESSAGE);
    }

    // Date label formatter for JDatePicker
    public static class DateLabelFormatter extends JFormattedTextField.AbstractFormatter {
        private final String pattern = "yyyy-MM-dd";
        private final SimpleDateFormat dateFormatter = new SimpleDateFormat(pattern);

        @Override
        public Object stringToValue(String text) throws ParseException {
            if (text == null || text.trim().isEmpty()) return null;
            return dateFormatter.parse(text);
        }

        @Override
        public String valueToString(Object value) {
            if (value == null) return "";
            Calendar cal = (Calendar) value;
            return dateFormatter.format(cal.getTime());
        }
    }

    // Main method to launch the UI
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            HotelReservationUI ui = new HotelReservationUI();
            ui.setVisible(true);
        });
    }
}
