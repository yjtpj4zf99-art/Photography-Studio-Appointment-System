package PhotoStudio;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout; // Specific AWT layout manager
import java.awt.Image;
import java.awt.Insets;
import java.awt.event.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.regex.Pattern;

public class PhotoStudio {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            LoginGUI loginGUI = new LoginGUI();
            loginGUI.setVisible(true);
        });
    }
}

class User {
    private String name;
    private String email;
    private String contact;
    private String password;
    private String role;

    public User(String name, String email, String contact, String password, String role) {
        this.name = name;
        this.email = email;
        this.contact = contact;
        this.password = password;
        this.role = role;
    }

    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getContact() { return contact; }
    public String getPassword() { return password; }
    public String getRole() { return role; }

    public void setName(String name) { this.name = name; }
    public void setEmail(String email) { this.email = email; }
    public void setContact(String contact) { this.contact = contact; }
}

class UserManager {
    private static final String USER_FILE = "user.txt";
    private static List<User> users = new ArrayList<>();

    static { loadUsers(); }

    public static void loadUsers() {
        users.clear();
        File file = new File(USER_FILE);
        System.out.println("Looking for user.txt at: " + file.getAbsolutePath());
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            int lineNumber = 0;
            while ((line = br.readLine()) != null) {
                lineNumber++;
                line = line.trim();
                if (line.isEmpty()) {
                    System.out.println("Skipping empty line at " + lineNumber);
                    continue;
                }
                String[] parts = line.split(",");
                if (parts.length == 5) {
                    String name = parts[0].trim();
                    String email = parts[1].trim();
                    String contact = parts[2].trim();
                    String password = parts[3].trim();
                    String role = parts[4].trim();
                    users.add(new User(name, email, contact, password, role));
                    System.out.println("Loaded user: " + name + ", Role: " + role);
                } else {
                    System.out.println("Invalid format at line " + lineNumber + ": " + line);
                }
            }
            System.out.println("Total users loaded: " + users.size());
        } catch (IOException e) {
            System.out.println("Error reading user.txt: " + e.getMessage());
            System.out.println("No users loaded. Please ensure user.txt exists and is readable.");
        }
    }

    public static void saveUsers() {
        try (PrintWriter pw = new PrintWriter(new FileWriter(USER_FILE))) {
            for (User user : users) {
                pw.println(user.getName() + "," + user.getEmail() + "," + user.getContact() + "," + user.getPassword() + "," + user.getRole());
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static List<User> getUsers() {
        return users;
    }

    public static String validateName(String name) {
        return name.trim().isEmpty() ? "Name is required" : "";
    }

    public static String validateEmail(String email) {
        if (email.trim().isEmpty())
            return "Email is required";
        String emailRegex = "^[A-Za-z0-9+_.-]+@(.+)$";
        if (!Pattern.matches(emailRegex, email))
            return "Invalid email format";
        for (User user : users) {
            if (user.getEmail().equals(email) && !user.getEmail().equals(UserManager.getUserByEmail(email).getEmail()))
                return "Email already registered";
        }
        return "";
    }

    public static String validateContact(String contact, String currentEmail) {
        contact = contact.trim();
        if (contact.isEmpty())
            return "Contact number is required";
        if (!contact.matches("\\d{10,12}"))
            return "Invalid contact number (10-12 digits)";
        User currentUser = getUserByEmail(currentEmail);
        for (User user : users) {
            if (user.getContact().equals(contact) && (currentUser == null || !user.getEmail().equals(currentUser.getEmail())))
                return "Contact already registered";
        }
        return "";
    }

    public static String validatePassword(String password) {
        if (password.isEmpty())
            return "Password is required";
        if (password.length() < 6)
            return "Password must be at least 6 characters";
        return "";
    }

    public static boolean registerUser(String name, String email, String contact, String password, String role) {
        User newUser = new User(name, email, contact, password, role);
        users.add(newUser);
        saveUsers();
        return true;
    }

    public static User getUserByEmail(String email) {
        for (User user : users) {
            if (user.getEmail().equals(email))
                return user;
        }
        return null;
    }

    public static boolean removeUser(String email) {
        for (Iterator<User> iterator = users.iterator(); iterator.hasNext();) {
            User user = iterator.next();
            if (user.getEmail().equals(email)) {
                iterator.remove();
                saveUsers();
                return true;
            }
        }
        return false;
    }

    public static boolean updateUser(User user, String newName, String newEmail, String newContact) {
        user.setName(newName);
        user.setEmail(newEmail);
        user.setContact(newContact);
        saveUsers();
        return true;
    }
}

class Admin {
    private AdminGui gui;
    protected TableRowSorter<DefaultTableModel> userSorter;
    protected TableRowSorter<DefaultTableModel> providerSorter;
    protected TableRowSorter<DefaultTableModel> reservationSorter;

    public Admin(AdminGui gui) {
        this.gui = gui;

        userSorter = new TableRowSorter<>((DefaultTableModel) gui.userTable.getModel());
        providerSorter = new TableRowSorter<>((DefaultTableModel) gui.providerTable.getModel());
        reservationSorter = new TableRowSorter<>((DefaultTableModel) gui.reservationTable.getModel());

        gui.userTable.setRowSorter(userSorter);
        gui.providerTable.setRowSorter(providerSorter);
        gui.reservationTable.setRowSorter(reservationSorter);

        loadUsersFromFile();
        loadProvidersFromFile();
        loadReservationsFromFile();
    }

    protected void searchUsers(String keyword) {
        if (keyword.trim().isEmpty()) {
            userSorter.setRowFilter(null);
        } else {
            RowFilter<DefaultTableModel, Object> uf = RowFilter.regexFilter("(?i)" + keyword);
            userSorter.setRowFilter(uf);
        }
    }

    protected void searchProviders(String keyword) {
        if (keyword.trim().isEmpty()) {
            providerSorter.setRowFilter(null);
        } else {
            RowFilter<DefaultTableModel, Object> pf = RowFilter.regexFilter("(?i)" + keyword);
            providerSorter.setRowFilter(pf);
        }
    }

    protected void searchReservations(String keyword) {
        if (keyword.trim().isEmpty()) {
            reservationSorter.setRowFilter(null);
        } else {
            RowFilter<DefaultTableModel, Object> rf = RowFilter.regexFilter("(?i)" + Pattern.quote(keyword));
            reservationSorter.setRowFilter(rf);
        }
    }

    protected void filterProviders(String keyword, String filterBy) {
        RowFilter<DefaultTableModel, Object> filter = null;
        if (!keyword.isEmpty() && !"All".equals(filterBy)) {
            int column = 0;
            if ("Name".equals(filterBy)) column = 0;
            else if ("Service Type".equals(filterBy)) column = 2;
            else if ("Availability".equals(filterBy)) column = 5;
            filter = RowFilter.regexFilter("(?i)" + keyword, column);
        }
        providerSorter.setRowFilter(filter);
    }

    protected void removeUser() {
        int selectedRow = gui.userTable.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(null, "Please select a user to delete.", "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int modelRow = gui.userTable.convertRowIndexToModel(selectedRow);
        DefaultTableModel model = (DefaultTableModel) gui.userTable.getModel();
        String email = (String) model.getValueAt(modelRow, 1);
        int confirm = JOptionPane.showConfirmDialog(null, "Are you sure you want to delete user with email '" + email + "'?", "Confirm Deletion", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm == JOptionPane.YES_OPTION) {
            boolean removed = UserManager.removeUser(email);
            if (removed) {
                model.removeRow(modelRow);
                JOptionPane.showMessageDialog(null, "User with email '" + email + "' has been deleted successfully.", "User Deleted", JOptionPane.INFORMATION_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(null, "Error: User with email '" + email + "' not found.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    protected void removeProvider() {
        int selectedRow = gui.providerTable.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(null, "Please select a service provider to delete.", "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int modelRow = gui.providerTable.convertRowIndexToModel(selectedRow);
        DefaultTableModel model = (DefaultTableModel) gui.providerTable.getModel();
        String providerName = (String) model.getValueAt(modelRow, 0);
        int confirm = JOptionPane.showConfirmDialog(null, "Are you sure you want to delete service provider '" + providerName + "'?", "Confirm Deletion", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm == JOptionPane.YES_OPTION) {
            model.removeRow(modelRow);
            saveProvidersToFile();
            JOptionPane.showMessageDialog(null, "Service provider '" + providerName + "' has been deleted successfully.", "Service Provider Deleted", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    protected void saveProvidersToFile() {
        List<Provider> providers = new ArrayList<>();
        DefaultTableModel model = (DefaultTableModel) gui.providerTable.getModel();
        for (int i = 0; i < model.getRowCount(); i++) {
            providers.add(new Provider(
                (String) model.getValueAt(i, 0),
                (String) model.getValueAt(i, 1),
                (String) model.getValueAt(i, 2),
                (String) model.getValueAt(i, 3),
                (String) model.getValueAt(i, 4),
                (String) model.getValueAt(i, 5),
                ProviderManager.getProviderRating((String) model.getValueAt(i, 0))
            ));
        }
        ProviderManager.saveProviders(providers);
    }

    protected void loadProvidersFromFile() {
        DefaultTableModel model = (DefaultTableModel) gui.providerTable.getModel();
        model.setRowCount(0);
        List<Provider> providers = ProviderManager.loadProviders();
        for (Provider p : providers) {
            model.addRow(new Object[]{
                p.getName(), p.getContact(), p.getServiceType(), p.getDescription(), p.getPricing(), p.getAvailability(),
                String.format("%.1f", p.getRating())
            });
        }
    }

    protected void loadUsersFromFile() {
        SwingUtilities.invokeLater(() -> {
            DefaultTableModel model = (DefaultTableModel) gui.userTable.getModel();
            model.setRowCount(0);
            UserManager.loadUsers();
            for (User u : UserManager.getUsers()) {
                if (!"admin".equals(u.getRole())) {
                    model.addRow(new Object[]{u.getName(), u.getEmail(), u.getContact()});
                    System.out.println("Added to userTable: " + u.getName() + ", " + u.getEmail() + ", " + u.getContact());
                }
            }
            System.out.println("Total rows in userTable: " + model.getRowCount());
            if (model.getRowCount() == 0) {
                JOptionPane.showMessageDialog(gui, "No client users found.", "Info", JOptionPane.INFORMATION_MESSAGE);
            }
            gui.userTable.repaint();
        });
    }

    protected void loadReservationsFromFile() {
        DefaultTableModel model = (DefaultTableModel) gui.reservationTable.getModel();
        model.setRowCount(0);
        List<String> reservations = ReservationManager.loadReservations();
        for (String line : reservations) {
            String[] parts = line.split(",");
            if (parts.length == 7) {
                model.addRow(parts);
            }
        }
    }

    protected void viewUserReservation() {
        int selectedRow = gui.userTable.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(null, "Please select a user.", "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            int modelRow = gui.userTable.convertRowIndexToModel(selectedRow);
            String username = gui.userTable.getModel().getValueAt(modelRow, 0).toString();
            JFrame reservationFrame = new JFrame(username + "'s Appointments");
            reservationFrame.setSize(700, 400);
            reservationFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            reservationFrame.getContentPane().setBackground(new Color(70, 130, 180)); // Blue background
            String[] columns = {"Name", "Contact", "Photographer", "Service", "Date", "Status", "Payment"};
            DefaultTableModel model = new DefaultTableModel(columns, 0);
            JTable reservationTableLocal = new JTable(model);
            List<String> reservations = ReservationManager.loadReservations();
            for (String line : reservations) {
                String[] parts = line.split(",");
                if (parts.length == 7 && parts[0].trim().equalsIgnoreCase(username.trim())) {
                    model.addRow(parts);
                }
            }
            JScrollPane scrollPane = new JScrollPane(reservationTableLocal);
            reservationFrame.add(scrollPane, BorderLayout.CENTER);
            reservationFrame.setLocationRelativeTo(null);
            reservationFrame.setVisible(true);
        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(gui, "Unexpected error: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    protected void removeReservation() {
        int selectedRow = gui.reservationTable.getSelectedRow();
        if (selectedRow != -1) {
            int modelRow = gui.reservationTable.convertRowIndexToModel(selectedRow);
            List<String> reservations = ReservationManager.loadReservations();
            reservations.remove(modelRow);
            ReservationManager.saveReservations(reservations);
            loadReservationsFromFile();
        } else {
            JOptionPane.showMessageDialog(gui, "Please select an appointment to delete.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    protected void editReservation() {
        int selectedRow = gui.reservationTable.getSelectedRow();
        if (selectedRow != -1) {
            int modelRow = gui.reservationTable.convertRowIndexToModel(selectedRow);
            List<String> reservations = ReservationManager.loadReservations();
            String selected = reservations.get(modelRow);
            String[] parts = selected.split(",");
            JTextField serviceField = new JTextField(parts[3]);
            serviceField.setBackground(Color.WHITE);
            JTextField dateField = new JTextField(parts[4].split(" ")[0]);
            dateField.setBackground(Color.WHITE);
            JComboBox<String> statusField = new JComboBox<>(new String[]{"Pending", "Confirmed", "Cancelled"});
            statusField.setBackground(new Color(100, 149, 237));
            statusField.setForeground(Color.WHITE);
            statusField.setSelectedItem(parts[5]);
            JComboBox<String> paymentField = new JComboBox<>(new String[]{"Unpaid", "Paid"});
            paymentField.setBackground(new Color(100, 149, 237));
            paymentField.setForeground(Color.WHITE);
            paymentField.setSelectedItem(parts[6]);
            Object[] message = {
                "Service:", serviceField,
                "Date:", dateField,
                "Status:", statusField,
                "Payment:", paymentField
            };
            int option = JOptionPane.showConfirmDialog(gui, message, "Edit Appointment", JOptionPane.OK_CANCEL_OPTION);
            if (option == JOptionPane.OK_OPTION) {
                String newAppt = parts[0] + "," + parts[1] + "," + parts[2] + "," + serviceField.getText() + "," + dateField.getText() + "," + statusField.getSelectedItem() + "," + paymentField.getSelectedItem();
                reservations.set(modelRow, newAppt);
                ReservationManager.saveReservations(reservations);
                loadReservationsFromFile();
            }
        } else {
            JOptionPane.showMessageDialog(gui, "Please select an appointment to edit.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}

class AdminGui extends JFrame {
    private JTabbedPane tabbedPane;
    public JTable userTable;
    public JTable providerTable;
    public JTable reservationTable;
    private JTextField userSearchField;
    private JTextField providerSearchField;
    private JTextField reservationSearchField;
    private JTextField filterField;
    private JComboBox<String> filterByCombo;
    private Admin admin;

    public AdminGui() {
        setTitle("Admin Dashboard");
        setSize(800, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        getContentPane().setBackground(new Color(70, 130, 180)); // Blue background

        // Initialize tables first
        String[] userColumns = {"Name", "Email", "Contact Number"};
        userTable = new JTable(new DefaultTableModel(new Object[]{"Name", "Email", "Contact Number"}, 0));
        String[] providerColumns = {"Name", "Contact", "Service Type", "Description", "Pricing", "Availability", "Rating"};
        providerTable = new JTable(new DefaultTableModel(providerColumns, 0));
        String[] reservationColumns = {"Name", "Contact", "Photographer", "Service", "Date", "Status", "Payment"};
        reservationTable = new JTable(new DefaultTableModel(reservationColumns, 0));

        // Now create Admin instance
        admin = new Admin(this);

        tabbedPane = new JTabbedPane();
        tabbedPane.setBackground(new Color(70, 130, 180)); // Blue tab background
        
        JButton logoutButton = new JButton("Logout");
        logoutButton.addActionListener(e -> {
            dispose();
            new LoginGUI().setVisible(true);
        });
        
        // User Management Tab
        JPanel userPanel = new JPanel(new BorderLayout());
        userPanel.setBackground(new Color(70, 130, 180));
        JScrollPane userScrollPane = new JScrollPane(userTable);
        userPanel.add(userScrollPane, BorderLayout.CENTER);

        JPanel userButtonPanel = new JPanel();
        userButtonPanel.setBackground(new Color(70, 130, 180));
        JButton viewUserButton = new JButton("View User");
        viewUserButton.setBackground(new Color(100, 149, 237)); // Lighter blue
        viewUserButton.setForeground(Color.WHITE);
        JButton deleteUserButton = new JButton("Delete User");
        deleteUserButton.setBackground(new Color(100, 149, 237));
        deleteUserButton.setForeground(Color.WHITE);
        JButton refreshUsersButton = new JButton("Refresh");
        refreshUsersButton.setBackground(new Color(100, 149, 237));
        refreshUsersButton.setForeground(Color.WHITE);
        userSearchField = new JTextField(20);
        userSearchField.setBackground(Color.WHITE);
        JButton userSearchButton = new JButton("Search");
        userSearchButton.setBackground(new Color(100, 149, 237));
        userSearchButton.setForeground(Color.WHITE);

        userButtonPanel.add(new JLabel("Search:"));
        userButtonPanel.add(userSearchField);
        userButtonPanel.add(userSearchButton);
        userButtonPanel.add(viewUserButton);
        userButtonPanel.add(deleteUserButton);
        userButtonPanel.add(refreshUsersButton);
        userButtonPanel.add(logoutButton);
        userPanel.add(userButtonPanel, BorderLayout.SOUTH);

        
        // Provider Management Tab
        JPanel providerPanel = new JPanel(new BorderLayout());
        providerPanel.setBackground(new Color(70, 130, 180));
        JScrollPane providerScrollPane = new JScrollPane(providerTable);
        providerPanel.add(providerScrollPane, BorderLayout.CENTER);

        JPanel providerButtonPanel = new JPanel();
        providerButtonPanel.setBackground(new Color(70, 130, 180));
        JButton addProviderButton = new JButton("Add Provider");
        addProviderButton.setBackground(new Color(100, 149, 237));
        addProviderButton.setForeground(Color.WHITE);
        JButton deleteProviderButton = new JButton("Delete Provider");
        deleteProviderButton.setBackground(new Color(100, 149, 237));
        deleteProviderButton.setForeground(Color.WHITE);
        providerSearchField = new JTextField(20);
        providerSearchField.setBackground(Color.WHITE);
        JButton providerSearchButton = new JButton("Search");
        providerSearchButton.setBackground(new Color(100, 149, 237));
        providerSearchButton.setForeground(Color.WHITE);
        filterField = new JTextField(20);
        filterField.setBackground(Color.WHITE);
        filterByCombo = new JComboBox<>(new String[]{"All", "Name", "Service Type", "Availability"});
        filterByCombo.setBackground(new Color(100, 149, 237));
        filterByCombo.setForeground(Color.WHITE);
        JButton filterButton = new JButton("Filter");
        filterButton.setBackground(new Color(100, 149, 237));
        filterButton.setForeground(Color.WHITE);

        providerButtonPanel.add(new JLabel("Search:"));
        providerButtonPanel.add(providerSearchField);
        providerButtonPanel.add(providerSearchButton);
        providerButtonPanel.add(new JLabel("Filter by:"));
        providerButtonPanel.add(filterByCombo);
        providerButtonPanel.add(filterField);
        providerButtonPanel.add(filterButton);
        providerButtonPanel.add(addProviderButton);
        providerButtonPanel.add(deleteProviderButton);
        providerButtonPanel.add(logoutButton);
        providerPanel.add(providerButtonPanel, BorderLayout.SOUTH);

        // Reservation Management Tab
        JPanel reservationPanel = new JPanel(new BorderLayout());
        reservationPanel.setBackground(new Color(70, 130, 180));
        JScrollPane reservationScrollPane = new JScrollPane(reservationTable);
        reservationPanel.add(reservationScrollPane, BorderLayout.CENTER);

        JPanel reservationButtonPanel = new JPanel();
        reservationButtonPanel.setBackground(new Color(70, 130, 180));
        reservationSearchField = new JTextField(20);
        reservationSearchField.setBackground(Color.WHITE);
        JButton reservationSearchButton = new JButton("Search");
        reservationSearchButton.setBackground(new Color(100, 149, 237));
        reservationSearchButton.setForeground(Color.WHITE);
        JButton editReservationButton = new JButton("Edit Appointment");
        editReservationButton.setBackground(new Color(100, 149, 237));
        editReservationButton.setForeground(Color.WHITE);
        JButton deleteReservationButton = new JButton("Delete Appointment");
        deleteReservationButton.setBackground(new Color(100, 149, 237));
        deleteReservationButton.setForeground(Color.WHITE);
        
        

        reservationButtonPanel.add(new JLabel("Search:"));
        reservationButtonPanel.add(reservationSearchField);
        reservationButtonPanel.add(reservationSearchButton);
        reservationButtonPanel.add(editReservationButton);
        reservationButtonPanel.add(deleteReservationButton);
        reservationButtonPanel.add(logoutButton);
        reservationPanel.add(reservationButtonPanel, BorderLayout.SOUTH);

        tabbedPane.addTab("User Management", userPanel);
        tabbedPane.addTab("Service Provider Management", providerPanel);
        tabbedPane.addTab("Reservation Management", reservationPanel);
        
        add(tabbedPane);

        // Event Listeners
        userSearchButton.addActionListener(e -> admin.searchUsers(userSearchField.getText()));
        providerSearchButton.addActionListener(e -> admin.searchProviders(providerSearchField.getText()));
        reservationSearchButton.addActionListener(e -> admin.searchReservations(reservationSearchField.getText()));
        filterButton.addActionListener(e -> admin.filterProviders(filterField.getText(), (String) filterByCombo.getSelectedItem()));
        viewUserButton.addActionListener(e -> admin.viewUserReservation());
        deleteUserButton.addActionListener(e -> admin.removeUser());
        addProviderButton.addActionListener(e -> addProvider());
        deleteProviderButton.addActionListener(e -> admin.removeProvider());
        editReservationButton.addActionListener(e -> admin.editReservation());
        deleteReservationButton.addActionListener(e -> admin.removeReservation());
    }

    private void addProvider() {
        JTextField nameField = new JTextField(20);
        nameField.setBackground(Color.WHITE);
        JTextField contactField = new JTextField(20);
        contactField.setBackground(Color.WHITE);
        JTextField serviceTypeField = new JTextField(20);
        serviceTypeField.setBackground(Color.WHITE);
        JTextField descriptionField = new JTextField(20);
        descriptionField.setBackground(Color.WHITE);
        JTextField pricingField = new JTextField(20);
        pricingField.setBackground(Color.WHITE);
        JTextField availabilityField = new JTextField(20);
        availabilityField.setBackground(Color.WHITE);

        Object[] message = {
            "Name:", nameField,
            "Contact:", contactField,
            "Service Type:", serviceTypeField,
            "Description:", descriptionField,
            "Pricing:", pricingField,
            "Availability:", availabilityField
        };

        int option = JOptionPane.showConfirmDialog(this, message, "Add New Provider", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE, null);
        if (option == JOptionPane.OK_OPTION) {
            DefaultTableModel model = (DefaultTableModel) providerTable.getModel();
            model.addRow(new Object[]{
                nameField.getText(),
                contactField.getText(),
                serviceTypeField.getText(),
                descriptionField.getText(),
                pricingField.getText(),
                availabilityField.getText(),
                "0.0"
            });
            admin.saveProvidersToFile();
        }
    }
}

class Provider {
    private String name;
    private String contact;
    private String serviceType;
    private String description;
    private String pricing;
    private String availability;
    private double rating;
    private List<String> reviews;


    public Provider(String name, String contact, String serviceType, String description, String pricing, String availability, double rating) {
        this.name = name;
        this.contact = contact;
        this.serviceType = serviceType;
        this.description = description;
        this.pricing = pricing;
        this.availability = availability;
        this.rating = rating;
        this.reviews = new ArrayList<>();
    }

    public String getName() { return name; }
    public String getContact() { return contact; }
    public String getServiceType() { return serviceType; }
    public String getDescription() { return description; }
    public String getPricing() { return pricing; }
    public String getAvailability() { return availability; }
    public double getRating() { return rating; }
    public List<String> getReviews() { return reviews; }

    public void addReview(String review) {
        reviews.add(review);
    }

    public void setRating(double rating) { this.rating = rating; }
}

class ProviderManager {
    private static final String PROVIDER_FILE = "providers.txt";
    private static final String REVIEWS_FILE = "reviews.txt";

    public static List<Provider> loadProviders() {
        List<Provider> providers = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(PROVIDER_FILE))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length >= 6) {
                    String name = parts[0];
                    String contact = parts[1];
                    String serviceType = parts[2];
                    String description = parts[3];
                    String pricing = parts[4];
                    String availability = parts[5];
                    double rating = parts.length > 6 ? Double.parseDouble(parts[6]) : 0.0;
                    Provider p = new Provider(name, contact, serviceType, description, pricing, availability, rating);
                    providers.add(p);
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        loadReviews(providers);
        return providers;
    }

    public static void saveProviders(List<Provider> providers) {
        try (PrintWriter pw = new PrintWriter(new FileWriter(PROVIDER_FILE))) {
            for (Provider p : providers) {
                pw.println(p.getName() + "," + p.getContact() + "," + p.getServiceType() + "," +
                           p.getDescription() + "," + p.getPricing() + "," + p.getAvailability() + "," +
                           String.format("%.1f", p.getRating()));
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        saveReviews(providers);
    }

    private static void loadReviews(List<Provider> providers) {
        try (BufferedReader br = new BufferedReader(new FileReader(REVIEWS_FILE))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split(",", 2);
                if (parts.length == 2) {
                    String providerName = parts[0];
                    String review = parts[1];
                    for (Provider p : providers) {
                        if (p.getName().equals(providerName)) {
                            p.addReview(review);
                            break;
                        }
                    }
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static void saveReviews(List<Provider> providers) {
        try (PrintWriter pw = new PrintWriter(new FileWriter(REVIEWS_FILE))) {
            for (Provider p : providers) {
                for (String review : p.getReviews()) {
                    pw.println(p.getName() + "," + review);
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static double getProviderRating(String providerName) {
        List<Provider> providers = loadProviders();
        for (Provider p : providers) {
            if (p.getName().equals(providerName)) {
                return p.getRating();
            }
        }
        return 0.0;
    }

    public static void updateProviderRating(String providerName, double newRating, String review) {
        List<Provider> providers = loadProviders();
        for (Provider p : providers) {
            if (p.getName().equals(providerName)) {
                p.addReview(review);
                List<Double> ratings = new ArrayList<>();
                try (BufferedReader br = new BufferedReader(new FileReader(REVIEWS_FILE))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        String[] parts = line.split(",", 2);
                        if (parts.length == 2 && parts[0].equals(providerName)) {
                            String[] reviewParts = parts[1].split(":", 2);
                            if (reviewParts.length == 2) {
                                ratings.add(Double.parseDouble(reviewParts[0]));
                            }
                        }
                    }
                } catch (IOException e) {
                    e.printStackTrace();
                }
                ratings.add(newRating);
                double averageRating = ratings.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
                p.setRating(averageRating);
                break;
            }
        }
        saveProviders(providers);
    }

    public static List<String> getProviderReviews(String providerName) {
        List<Provider> providers = loadProviders();
        for (Provider p : providers) {
            if (p.getName().equals(providerName)) {
                return p.getReviews();
            }
        }
        return new ArrayList<>();
    }

    public static List<String> getAvailablePhotographers() {
        List<String> availablePhotographers = new ArrayList<>();
        for (Provider p : loadProviders()) {
            if ("Available".equalsIgnoreCase(p.getAvailability())) {
                availablePhotographers.add(p.getName());
            }
        }
        return availablePhotographers;
    }
}

class ReservationManager {
    private static final String FILE_NAME = "reservations.txt";

    public static List<String> loadReservations() {
        List<String> reservations = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(FILE_NAME))) {
            String line;
            while ((line = br.readLine()) != null) {
                reservations.add(line);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return reservations;
    }

    public static void saveReservations(List<String> reservations) {
        try (PrintWriter pw = new PrintWriter(new FileWriter(FILE_NAME))) {
            for (String reservation : reservations) {
                pw.println(reservation);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}

class LoginGUI extends JFrame {
    private JTextField emailField;
    private JPasswordField passwordField;

    public LoginGUI() {
        setTitle("Login");
        setSize(800, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        // Custom panel with darkened background image
        BackgroundPanel background = new BackgroundPanel(new ImageIcon("background.jpg").getImage());
        background.setLayout(new BorderLayout());
        setContentPane(background);

        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.anchor = GridBagConstraints.CENTER;

        // Welcome message
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        JLabel welcomeLabel = new JLabel("Welcome to CANDIDLY, providing photography services to capture beautiful moments in your life.");
        welcomeLabel.setForeground(Color.WHITE);
        welcomeLabel.setFont(new Font("Arial", Font.BOLD, 16));
        panel.add(welcomeLabel, gbc);

        // Log In Now message
        gbc.gridy = 1;
        JLabel loginPromptLabel = new JLabel("Log In NOW to Book your photography appointments");
        loginPromptLabel.setForeground(Color.WHITE);
        loginPromptLabel.setFont(new Font("Arial", Font.PLAIN, 14));
        panel.add(loginPromptLabel, gbc);

        // Create labels and fields
        JLabel emailLabel = new JLabel("Email:   ");
        emailLabel.setForeground(Color.WHITE);
        emailField = new JTextField(20);

        JLabel passwordLabel = new JLabel("Password:");
        passwordLabel.setForeground(Color.WHITE);
        passwordField = new JPasswordField(20);

        // Ensure equal label width
        int labelWidth = Math.max(emailLabel.getPreferredSize().width, passwordLabel.getPreferredSize().width);
        Dimension labelSize = new Dimension(labelWidth, emailLabel.getPreferredSize().height);
        emailLabel.setPreferredSize(labelSize);
        passwordLabel.setPreferredSize(labelSize);

        // Email row
        JPanel emailRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        emailRow.setOpaque(false);
        emailRow.add(emailLabel);
        emailRow.add(emailField);

        gbc.gridy = 2;
        gbc.gridwidth = 2;
        panel.add(emailRow, gbc);

        // Password row
        JPanel passwordRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        passwordRow.setOpaque(false);
        passwordRow.add(passwordLabel);
        passwordRow.add(passwordField);

        gbc.gridy = 3;
        panel.add(passwordRow, gbc);

        // Login button
        gbc.gridy = 4;
        JButton loginButton = new JButton("Login");
        loginButton.setBackground(new Color(100, 149, 237));
        loginButton.setForeground(Color.WHITE);
        panel.add(loginButton, gbc);

        // Don't have an account message
        gbc.gridy = 5;
        JLabel registerPromptLabel = new JLabel("Don't have an account? Register Now.");
        registerPromptLabel.setForeground(Color.WHITE);
        registerPromptLabel.setFont(new Font("Arial", Font.PLAIN, 12));
        panel.add(registerPromptLabel, gbc);

        // Register button
        gbc.gridy = 6;
        JButton registerButton = new JButton("Register");
        registerButton.setBackground(new Color(100, 149, 237));
        registerButton.setForeground(Color.WHITE);
        panel.add(registerButton, gbc);

        background.add(panel, BorderLayout.CENTER);

        loginButton.addActionListener(e -> login());
        registerButton.addActionListener(e -> {
            RegisterGUI registerGUI = new RegisterGUI();
            registerGUI.setVisible(true);
        });
    }

    private void login() {
        String email = emailField.getText();
        String password = new String(passwordField.getPassword());
        User user = UserManager.getUserByEmail(email);
        if (user != null && user.getPassword().equals(password)) {
            if ("admin".equals(user.getRole())) {
                AdminGui adminGui = new AdminGui();
                adminGui.setVisible(true);
                dispose();
            } else {
                ClientDashboard clientDashboard = new ClientDashboard(user);
                clientDashboard.showInitialPage();
                dispose();
            }
        } else {
            JOptionPane.showMessageDialog(this, "Invalid credentials", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}

// Custom panel to handle darkened background image
class BackgroundPanel extends JPanel {
    private Image backgroundImage;

    public BackgroundPanel(Image image) {
        this.backgroundImage = image;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (backgroundImage != null) {
            // Draw the background image
            g.drawImage(backgroundImage, 0, 0, getWidth(), getHeight(), this);

            // Overlay a semi-transparent dark layer
            Graphics2D g2d = (Graphics2D) g;
            g2d.setColor(new Color(0, 0, 0, 150)); // Black with 150 alpha (moderately dark)
            g2d.fillRect(0, 0, getWidth(), getHeight());
        }
    }
}

class RegisterGUI extends JFrame {
    private JTextField nameField;
    private JTextField emailField;
    private JTextField contactField;
    private JPasswordField passwordField;

    public RegisterGUI() {
        setTitle("Register");
        setSize(300, 250);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLocationRelativeTo(null);
        getContentPane().setBackground(new Color(70, 130, 180)); // Blue background

        JPanel panel = new JPanel(new GridLayout(5, 2));
        panel.setBackground(new Color(70, 130, 180));
        JLabel nameLabel = new JLabel("Name:");
        nameLabel.setForeground(Color.WHITE);
        nameField = new JTextField(20);
        nameField.setBackground(Color.WHITE);
        JLabel emailLabel = new JLabel("Email:");
        emailLabel.setForeground(Color.WHITE);
        emailField = new JTextField(20);
        emailField.setBackground(Color.WHITE);
        JLabel contactLabel = new JLabel("Contact:");
        contactLabel.setForeground(Color.WHITE);
        contactField = new JTextField(20);
        contactField.setBackground(Color.WHITE);
        JLabel passwordLabel = new JLabel("Password:");
        passwordLabel.setForeground(Color.WHITE);
        passwordField = new JPasswordField(20);
        passwordField.setBackground(Color.WHITE);
        JButton registerButton = new JButton("Register");
        registerButton.setBackground(new Color(100, 149, 237)); // Lighter blue
        registerButton.setForeground(Color.WHITE);

        panel.add(nameLabel);
        panel.add(nameField);
        panel.add(emailLabel);
        panel.add(emailField);
        panel.add(contactLabel);
        panel.add(contactField);
        panel.add(passwordLabel);
        panel.add(passwordField);
        panel.add(new JLabel());
        panel.add(registerButton);

        add(panel);

        registerButton.addActionListener(e -> register());
    }

    private void register() {
        String name = nameField.getText();
        String email = emailField.getText();
        String contact = contactField.getText();
        String password = new String(passwordField.getPassword());

        String nameError = UserManager.validateName(name);
        String emailError = UserManager.validateEmail(email);
        String contactError = UserManager.validateContact(contact, null);
        String passwordError = UserManager.validatePassword(password);

        if (!nameError.isEmpty()) {
            JOptionPane.showMessageDialog(this, nameError, "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (!emailError.isEmpty()) {
            JOptionPane.showMessageDialog(this, emailError, "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (!contactError.isEmpty()) {
            JOptionPane.showMessageDialog(this, contactError, "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (!passwordError.isEmpty()) {
            JOptionPane.showMessageDialog(this, passwordError, "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        UserManager.registerUser(name, email, contact, password, "client");
        JOptionPane.showMessageDialog(this, "Registration successful", "Success", JOptionPane.INFORMATION_MESSAGE);
        dispose();
    }
}

class ClientDashboard extends JFrame {
    private User user;
    private JTable bookNowTable;
    private JTable invoiceTable;
    private JTable bookingHistoryTable;
    private JComboBox<String> serviceCombo;
    private JComboBox<String> dateTimeCombo;
    private JComboBox<String> photographerCombo;
    private JLabel notificationLabel;
    private JTabbedPane tabbedPane;
    private JTextField profileNameField;
    private JTextField profileEmailField;
    private JTextField profileContactField;
    private JComboBox<String> bookingCategoryCombo;
    private JButton cancelButton;
    private JButton rateReviewButton;

    public ClientDashboard(User user) {
        this.user = user;
        setTitle("Client Dashboard - " + user.getName());
        setSize(800, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        getContentPane().setBackground(new Color(70, 130, 180)); // Blue background
    }

    public void showInitialPage() {
        // Clear existing content
        getContentPane().removeAll();

        JPanel buttonPanel = new JPanel(new GridLayout(4, 1, 10, 10));
        buttonPanel.setBackground(new Color(70, 130, 180));

        JButton bookNowButton = new JButton("Book Now");
        bookNowButton.setBackground(new Color(100, 149, 237)); // Lighter blue
        bookNowButton.setForeground(Color.WHITE);
        JButton invoicesButton = new JButton("Invoices");
        invoicesButton.setBackground(new Color(100, 149, 237));
        invoicesButton.setForeground(Color.WHITE);
        JButton bookingHistoryButton = new JButton("Booking History");
        bookingHistoryButton.setBackground(new Color(100, 149, 237));
        bookingHistoryButton.setForeground(Color.WHITE);
        JButton profileButton = new JButton("Profile");
        profileButton.setBackground(new Color(100, 149, 237));
        profileButton.setForeground(Color.WHITE);

        buttonPanel.add(bookNowButton);
        buttonPanel.add(invoicesButton);
        buttonPanel.add(bookingHistoryButton);
        buttonPanel.add(profileButton);

        getContentPane().add(buttonPanel, BorderLayout.CENTER);

        // Action listeners
        bookNowButton.addActionListener(e -> {
            setupTabbedInterface();
            tabbedPane.setSelectedIndex(0);
            revalidate();
            repaint();
        });
        invoicesButton.addActionListener(e -> {
            setupTabbedInterface();
            tabbedPane.setSelectedIndex(1);
            revalidate();
            repaint();
        });
        bookingHistoryButton.addActionListener(e -> {
            setupTabbedInterface();
            tabbedPane.setSelectedIndex(2);
            revalidate();
            repaint();
        });
        profileButton.addActionListener(e -> {
            setupTabbedInterface();
            tabbedPane.setSelectedIndex(3);
            revalidate();
            repaint();
        });

        setVisible(true);
    }

    private void setupTabbedInterface() {
        if (tabbedPane == null) {
            tabbedPane = new JTabbedPane();
            tabbedPane.setBackground(new Color(70, 130, 180)); // Blue tab background
            setupBookNowTab();
            setupInvoicesTab();
            setupBookingHistoryTab();
            setupProfileTab();

            // Create a panel to hold tabbedPane and logout button
            JPanel tabPanel = new JPanel(new BorderLayout());
            tabPanel.setBackground(new Color(70, 130, 180));
            tabPanel.add(tabbedPane, BorderLayout.CENTER);

            // Logout button
            JButton logoutButton = new JButton("Logout");
            logoutButton.setBackground(new Color(100, 149, 237));
            logoutButton.setForeground(Color.WHITE);
            logoutButton.addActionListener(e -> {
                dispose(); // Dispose of the current frame
                LoginGUI loginGUI = new LoginGUI();
                loginGUI.setVisible(true);
            });

            // Panel for the logout button, aligned to the right
            JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
            buttonPanel.setBackground(new Color(70, 130, 180));
            buttonPanel.add(logoutButton);
            tabPanel.add(buttonPanel, BorderLayout.EAST);

            // Clear existing content and add tab panel
            getContentPane().removeAll();
            getContentPane().add(tabPanel, BorderLayout.CENTER);

            revalidate();
            repaint();
        }
    }

    private void setupBookNowTab() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(new Color(70, 130, 180));

        // Service selection buttons
        JPanel buttonPanel = new JPanel(new GridBagLayout());
        buttonPanel.setBackground(new Color(70, 130, 180));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weightx = 1.0;
        gbc.weighty = 1.0;

        JButton photoshootButton = new JButton("Photoshoot");
        photoshootButton.setBackground(new Color(100, 149, 237));
        photoshootButton.setForeground(Color.WHITE);
        photoshootButton.setFont(new Font("Arial", Font.BOLD, 16));
        photoshootButton.setPreferredSize(new Dimension(200, 100));
        gbc.gridx = 0;
        gbc.gridy = 0;
        buttonPanel.add(photoshootButton, gbc);

        JButton eventCoverageButton = new JButton("Event Coverage");
        eventCoverageButton.setBackground(new Color(100, 149, 237));
        eventCoverageButton.setForeground(Color.WHITE);
        eventCoverageButton.setFont(new Font("Arial", Font.BOLD, 16));
        eventCoverageButton.setPreferredSize(new Dimension(200, 100));
        gbc.gridx = 1;
        gbc.gridy = 0;
        buttonPanel.add(eventCoverageButton, gbc);

        JButton studioSessionButton = new JButton("Studio Session");
        studioSessionButton.setBackground(new Color(100, 149, 237));
        studioSessionButton.setForeground(Color.WHITE);
        studioSessionButton.setFont(new Font("Arial", Font.BOLD, 16));
        studioSessionButton.setPreferredSize(new Dimension(200, 100));
        gbc.gridx = 2;
        gbc.gridy = 0;
        buttonPanel.add(studioSessionButton, gbc);

        panel.add(buttonPanel, BorderLayout.CENTER);

        // Back button
        JButton backButton = new JButton("Back");
        backButton.setBackground(new Color(100, 149, 237));
        backButton.setForeground(Color.WHITE);
        JPanel backPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        backPanel.setBackground(new Color(70, 130, 180));
        backPanel.add(backButton);
        panel.add(backPanel, BorderLayout.NORTH);

        // Action listeners for service buttons
        photoshootButton.addActionListener(e -> showServiceOptions("Photoshoot"));
        eventCoverageButton.addActionListener(e -> showServiceOptions("Event Coverage"));
        studioSessionButton.addActionListener(e -> showServiceOptions("Studio Session"));

        tabbedPane.addTab("Book Now", panel);
    }

    private void showServiceOptions(String serviceType) {
        JFrame serviceFrame = new JFrame("Available " + serviceType + " Services");
        serviceFrame.setSize(500, 400);
        serviceFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        serviceFrame.setLocationRelativeTo(null);
        serviceFrame.getContentPane().setBackground(new Color(70, 130, 180));

        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(new Color(70, 130, 180));

        // Table for service options with wrapped text for description
        String[] columns = {"Photographer", "Phone Number", "Price", "Description", "Rating"};
        DefaultTableModel model = new DefaultTableModel(columns, 0);
        JTable serviceTable = new JTable(model) {
            @Override
            public boolean getScrollableTracksViewportWidth() {
                return getPreferredSize().width < getParent().getWidth();
            }
        };
        serviceTable.setBackground(new Color(70, 130, 180));
        serviceTable.setForeground(Color.WHITE);
        serviceTable.setRowHeight(50); // Increased row height for wrapped text
        serviceTable.getColumnModel().getColumn(3).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                JLabel label = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                label.setText("<html><p style='width:150px;'>" + value + "</p></html>");
                return label;
            }
        });
        JScrollPane scrollPane = new JScrollPane(serviceTable);
        panel.add(scrollPane, BorderLayout.CENTER);

        // Populate table with available providers
        List<Provider> providers = ProviderManager.loadProviders();
        for (Provider p : providers) {
            if (p.getServiceType().equals(serviceType) && "Available".equalsIgnoreCase(p.getAvailability())) {
                model.addRow(new Object[]{p.getName(), p.getContact(), p.getPricing(), p.getDescription(), String.format("%.1f", p.getRating()) + "/5"});
            }
        }

        // Back button
        JButton backButton = new JButton("Back");
        backButton.setBackground(new Color(100, 149, 237));
        backButton.setForeground(Color.WHITE);
        backButton.addActionListener(e -> serviceFrame.dispose());
        JPanel backPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        backPanel.setBackground(new Color(70, 130, 180));
        backPanel.add(backButton);
        panel.add(backPanel, BorderLayout.NORTH);

        // Select service button
        JButton selectButton = new JButton("Select Service");
        selectButton.setBackground(new Color(100, 149, 237));
        selectButton.setForeground(Color.WHITE);
        selectButton.addActionListener(e -> {
            int selectedRow = serviceTable.getSelectedRow();
            if (selectedRow != -1) {
                String photographer = (String) model.getValueAt(selectedRow, 0);
                String phoneNumber = (String) model.getValueAt(selectedRow, 1);
                String description = (String) model.getValueAt(selectedRow, 3);
                serviceFrame.dispose();
                showBookingForm(serviceType, photographer, phoneNumber, description);
            } else {
                JOptionPane.showMessageDialog(serviceFrame, "Please select a service to proceed.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        });
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonPanel.setBackground(new Color(70, 130, 180));
        buttonPanel.add(selectButton);
        panel.add(buttonPanel, BorderLayout.SOUTH);

        serviceFrame.add(panel);
        serviceFrame.setVisible(true);
    }

    private void showBookingForm(String serviceType, String photographer, String phoneNumber, String description) {
        JFrame bookingFrame = new JFrame("Booking Form - " + serviceType);
        bookingFrame.setSize(450, 400);
        bookingFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        bookingFrame.setLocationRelativeTo(null);
        bookingFrame.getContentPane().setBackground(new Color(70, 130, 180));

        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBackground(new Color(70, 130, 180));

        // Form panel with organized layout
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBackground(new Color(70, 130, 180));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.anchor = GridBagConstraints.WEST;

        // Photographer
        gbc.gridx = 0;
        gbc.gridy = 0;
        JLabel photographerLabel = new JLabel("Photographer:");
        photographerLabel.setForeground(Color.WHITE);
        formPanel.add(photographerLabel, gbc);

        gbc.gridx = 1;
        gbc.gridy = 0;
        JLabel photographerValue = new JLabel(photographer);
        photographerValue.setForeground(Color.WHITE);
        formPanel.add(photographerValue, gbc);

        // Phone Number
        gbc.gridx = 0;
        gbc.gridy = 1;
        JLabel phoneLabel = new JLabel("Phone Number:");
        phoneLabel.setForeground(Color.WHITE);
        formPanel.add(phoneLabel, gbc);

        gbc.gridx = 1;
        gbc.gridy = 1;
        JLabel phoneValue = new JLabel(phoneNumber);
        phoneValue.setForeground(Color.WHITE);
        formPanel.add(phoneValue, gbc);

        // Service Type
        gbc.gridx = 0;
        gbc.gridy = 2;
        JLabel serviceLabel = new JLabel("Service Type:");
        serviceLabel.setForeground(Color.WHITE);
        formPanel.add(serviceLabel, gbc);

        gbc.gridx = 1;
        gbc.gridy = 2;
        JLabel serviceValue = new JLabel(serviceType);
        serviceValue.setForeground(Color.WHITE);
        formPanel.add(serviceValue, gbc);

        // Description
        gbc.gridx = 0;
        gbc.gridy = 3;
        JLabel descriptionLabel = new JLabel("Description:");
        descriptionLabel.setForeground(Color.WHITE);
        formPanel.add(descriptionLabel, gbc);

        gbc.gridx = 1;
        gbc.gridy = 3;
        JLabel descriptionValue = new JLabel("<html><p style='width:200px;'>" + description + "</p></html>");
        descriptionValue.setForeground(Color.WHITE);
        formPanel.add(descriptionValue, gbc);

        // Start Time
        gbc.gridx = 0;
        gbc.gridy = 4;
        JLabel startTimeLabel = new JLabel("Start Time:");
        startTimeLabel.setForeground(Color.WHITE);
        formPanel.add(startTimeLabel, gbc);

        gbc.gridx = 1;
        gbc.gridy = 4;
        JComboBox<String> startTimeCombo = new JComboBox<>();
        startTimeCombo.setBackground(new Color(100, 149, 237));
        startTimeCombo.setForeground(Color.WHITE);
        for (int hour = 9; hour <= 17; hour++) {
            startTimeCombo.addItem(String.format("%02d:00", hour));
        }
        formPanel.add(startTimeCombo, gbc);

        // End Time
        gbc.gridx = 0;
        gbc.gridy = 5;
        JLabel endTimeLabel = new JLabel("End Time:");
        endTimeLabel.setForeground(Color.WHITE);
        formPanel.add(endTimeLabel, gbc);

        gbc.gridx = 1;
        gbc.gridy = 5;
        JComboBox<String> endTimeCombo = new JComboBox<>();
        endTimeCombo.setBackground(new Color(100, 149, 237));
        endTimeCombo.setForeground(Color.WHITE);
        for (int hour = 10; hour <= 18; hour++) {
            endTimeCombo.addItem(String.format("%02d:00", hour));
        }
        formPanel.add(endTimeCombo, gbc);

        // Confirm Button
        gbc.gridx = 1;
        gbc.gridy = 6;
        gbc.anchor = GridBagConstraints.EAST;
        JButton confirmButton = new JButton("Confirm Booking");
        confirmButton.setBackground(new Color(100, 149, 237));
        confirmButton.setForeground(Color.WHITE);
        formPanel.add(confirmButton, gbc);

        mainPanel.add(formPanel, BorderLayout.CENTER);

        // Back button
        JButton backButton = new JButton("Back");
        backButton.setBackground(new Color(100, 149, 237));
        backButton.setForeground(Color.WHITE);
        backButton.addActionListener(e -> {
            bookingFrame.dispose();
            showServiceOptions(serviceType);
        });
        JPanel backPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        backPanel.setBackground(new Color(70, 130, 180));
        backPanel.add(backButton);
        mainPanel.add(backPanel, BorderLayout.NORTH);

        bookingFrame.add(mainPanel);

        confirmButton.addActionListener(e -> {
            String startTime = (String) startTimeCombo.getSelectedItem();
            String endTime = (String) endTimeCombo.getSelectedItem();
            if (startTime == null || endTime == null || startTime.compareTo(endTime) >= 0) {
                JOptionPane.showMessageDialog(bookingFrame, "Please select a valid start and end time (end time must be after start time).", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            bookingFrame.dispose();
            showPaymentPage(serviceType, photographer, phoneNumber, startTime, endTime, description);
        });

        bookingFrame.setVisible(true);
    }

    private void showPaymentPage(String serviceType, String photographer, String phoneNumber, String startTime, String endTime, String description) {
        JFrame paymentFrame = new JFrame("Payment - " + serviceType);
        paymentFrame.setSize(400, 200);
        paymentFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        paymentFrame.setLocationRelativeTo(null);
        paymentFrame.getContentPane().setBackground(new Color(70, 130, 180));

        JPanel panel = new JPanel(new GridLayout(3, 2));
        panel.setBackground(new Color(70, 130, 180));

        JLabel paymentLabel = new JLabel("Payment Method:");
        paymentLabel.setForeground(Color.WHITE);
        String[] paymentOptions = {"Credit/Debit Card", "Online Banking", "GrabPay", "Touch’n Go"};
        JComboBox<String> paymentCombo = new JComboBox<>(paymentOptions);
        paymentCombo.setBackground(new Color(100, 149, 237));
        paymentCombo.setForeground(Color.WHITE);
        JLabel amountLabel = new JLabel("Amount:");
        amountLabel.setForeground(Color.WHITE);
        JLabel amountValue = new JLabel(getServicePrice(serviceType));
        amountValue.setForeground(Color.WHITE);
        JButton payButton = new JButton("Pay Now");
        payButton.setBackground(new Color(100, 149, 237));
        payButton.setForeground(Color.WHITE);

        panel.add(paymentLabel);
        panel.add(paymentCombo);
        panel.add(amountLabel);
        panel.add(amountValue);
        panel.add(new JLabel());
        panel.add(payButton);

        // Back button
        JButton backButton = new JButton("Back");
        backButton.setBackground(new Color(100, 149, 237));
        backButton.setForeground(Color.WHITE);
        backButton.addActionListener(e -> {
            paymentFrame.dispose();
            showBookingForm(serviceType, photographer, phoneNumber, description);
        });
        JPanel backPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        backPanel.setBackground(new Color(70, 130, 180));
        backPanel.add(backButton);
        paymentFrame.add(backPanel, BorderLayout.NORTH);

        paymentFrame.add(panel);

        payButton.addActionListener(e -> {
            String paymentMethod = (String) paymentCombo.getSelectedItem();
            if (paymentMethod != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
                sdf.setTimeZone(TimeZone.getTimeZone("GMT+08:00"));
                Calendar cal = Calendar.getInstance();
                cal.setTime(new Date()); // 2025-09-14 22:17
                cal.set(Calendar.MONTH, Calendar.OCTOBER);
                cal.set(Calendar.DAY_OF_MONTH, 1);
                String date = sdf.format(cal.getTime()); // Start from October 1st, 2025
                String reservation = user.getName() + "," + user.getContact() + "," + photographer + "," +
                                    serviceType + "," + date + " " + startTime + "-" + endTime + "," +
                                    "Pending," + paymentMethod;
                List<String> reservations = ReservationManager.loadReservations();
                reservations.add(reservation);
                ReservationManager.saveReservations(reservations);
                paymentFrame.dispose();
                JOptionPane.showMessageDialog(this, "Payment processed successfully! Booking confirmed for " + date + " " + startTime + "-" + endTime + ".", "Success", JOptionPane.INFORMATION_MESSAGE);
                refreshAppointments();
                checkNotifications();
            }
        });

        paymentFrame.setVisible(true);
    }

    private String getServicePrice(String serviceType) {
        List<Provider> providers = ProviderManager.loadProviders();
        for (Provider p : providers) {
            if (p.getServiceType().equals(serviceType) && "Available".equalsIgnoreCase(p.getAvailability())) {
                return p.getPricing();
            }
        }
        return serviceType.equals("Event Coverage") ? "$200" : serviceType.equals("Studio Session") ? "$150" : "$100";
    }

    

    private void setupInvoicesTab() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(new Color(70, 130, 180));

        // Invoice Table
        String[] columns = {"Service", "Photographer", "Date", "Cost", "Payment Status"};
        invoiceTable = new JTable(new DefaultTableModel(columns, 0));
        JScrollPane scrollPane = new JScrollPane(invoiceTable);
        panel.add(scrollPane, BorderLayout.CENTER);

        // Notification Label
        notificationLabel = new JLabel("No upcoming appointments within next day.");
        notificationLabel.setForeground(Color.WHITE);
        panel.add(notificationLabel, BorderLayout.SOUTH);

        tabbedPane.addTab("Invoices", panel);

        refreshInvoices();
    }

    private void setupProfileTab() {
        JPanel panel = new JPanel(new GridLayout(4, 2));
        panel.setBackground(new Color(70, 130, 180));

        JLabel nameLabel = new JLabel("Name:");
        nameLabel.setForeground(Color.WHITE);
        profileNameField = new JTextField(user.getName(), 20);
        profileNameField.setBackground(Color.WHITE);
        JLabel emailLabel = new JLabel("Email:");
        emailLabel.setForeground(Color.WHITE);
        profileEmailField = new JTextField(user.getEmail(), 20);
        profileEmailField.setBackground(Color.WHITE);
        JLabel contactLabel = new JLabel("Contact:");
        contactLabel.setForeground(Color.WHITE);
        profileContactField = new JTextField(user.getContact(), 20);
        profileContactField.setBackground(Color.WHITE);
        JButton saveButton = new JButton("Save Profile");
        saveButton.setBackground(new Color(100, 149, 237));
        saveButton.setForeground(Color.WHITE);

        panel.add(nameLabel);
        panel.add(profileNameField);
        panel.add(emailLabel);
        panel.add(profileEmailField);
        panel.add(contactLabel);
        panel.add(profileContactField);
        panel.add(new JLabel());
        panel.add(saveButton);

        tabbedPane.addTab("Profile", panel);

        saveButton.addActionListener(e -> updateProfile());
    }

    private void setupBookingHistoryTab() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(new Color(70, 130, 180));

        // Category Selection
        JPanel categoryPanel = new JPanel();
        categoryPanel.setBackground(new Color(70, 130, 180));
        JLabel categoryLabel = new JLabel("Select Category:");
        categoryLabel.setForeground(Color.WHITE);
        bookingCategoryCombo = new JComboBox<>(new String[]{"Upcoming Bookings", "Current Bookings", "Past Bookings"});
        bookingCategoryCombo.setBackground(new Color(100, 149, 237));
        bookingCategoryCombo.setForeground(Color.WHITE);
        JButton refreshButton = new JButton("Refresh");
        refreshButton.setBackground(new Color(100, 149, 237));
        refreshButton.setForeground(Color.WHITE);
        categoryPanel.add(categoryLabel);
        categoryPanel.add(bookingCategoryCombo);
        categoryPanel.add(refreshButton);
        panel.add(categoryPanel, BorderLayout.NORTH);

        // Booking History Table
        String[] columns = {"Service Type", "Photographer", "Date", "Start-End Time", "Description", "Status"};
        bookingHistoryTable = new JTable(new DefaultTableModel(columns, 0));
        JScrollPane scrollPane = new JScrollPane(bookingHistoryTable);
        panel.add(scrollPane, BorderLayout.CENTER);

        // Buttons
        JPanel buttonPanel = new JPanel();
        buttonPanel.setBackground(new Color(70, 130, 180));
        cancelButton = new JButton("Cancel Booking");
        cancelButton.setBackground(new Color(100, 149, 237));
        cancelButton.setForeground(Color.WHITE);
        rateReviewButton = new JButton("Rate & Review");
        rateReviewButton.setBackground(new Color(100, 149, 237));
        rateReviewButton.setForeground(Color.WHITE);
        cancelButton.setEnabled(false);
        rateReviewButton.setEnabled(false);
        buttonPanel.add(cancelButton);
        buttonPanel.add(rateReviewButton);
        panel.add(buttonPanel, BorderLayout.SOUTH);

        // Back button
        JButton backButton = new JButton("Back");
        backButton.setBackground(new Color(100, 149, 237));
        backButton.setForeground(Color.WHITE);
        backButton.addActionListener(e -> {
            showInitialPage();
            dispose();
        });
        JPanel backPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        backPanel.setBackground(new Color(70, 130, 180));
        backPanel.add(backButton);
        panel.add(backPanel, BorderLayout.NORTH);

        tabbedPane.addTab("Booking History", panel);

        // Event Listeners
        bookingCategoryCombo.addActionListener(e -> {
            refreshBookingHistory();
            updateButtonStates();
        });
        refreshButton.addActionListener(e -> {
            refreshBookingHistory();
            updateButtonStates();
        });
        cancelButton.addActionListener(e -> cancelBookingFromHistory());
        rateReviewButton.addActionListener(e -> rateAndReviewBooking());

        // Initial Refresh
        refreshBookingHistory();
        updateButtonStates();
    }

    private void updateButtonStates() {
        boolean isPastBooking = "Past Bookings".equals(bookingCategoryCombo.getSelectedItem());
        boolean hasSelection = bookingHistoryTable.getSelectedRow() != -1;
        cancelButton.setEnabled(!isPastBooking && hasSelectedConfirmedBooking());
        rateReviewButton.setEnabled(isPastBooking && hasSelection);
    }
    
    private void refreshAppointments() {
        DefaultTableModel model = (DefaultTableModel) bookNowTable.getModel();
        model.setRowCount(0);
        List<String> reservations = ReservationManager.loadReservations();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        sdf.setTimeZone(TimeZone.getTimeZone("GMT+08:00"));
        Date currentDate = new Date(); // 2025-09-14
        for (String line : reservations) {
            String[] parts = line.split(",");
            if (parts.length >= 7 && parts[0].trim().equalsIgnoreCase(user.getName().trim())) {
                try {
                    Date apptDate = sdf.parse(parts[4].split(" ")[0]);
                    if (!apptDate.before(currentDate)) {
                        model.addRow(parts);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
    }

    private void refreshInvoices() {
        DefaultTableModel model = (DefaultTableModel) invoiceTable.getModel();
        model.setRowCount(0);
        List<String> reservations = ReservationManager.loadReservations();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        sdf.setTimeZone(TimeZone.getTimeZone("GMT+08:00"));
        Date currentDate = new Date(); // 2025-09-14
        for (String line : reservations) {
            String[] parts = line.split(",");
            if (parts.length == 7 && parts[0].trim().equalsIgnoreCase(user.getName().trim())) {
                try {
                    Date apptDate = sdf.parse(parts[4]);
                    if (apptDate.before(currentDate)) {
                        String cost = parts[3].contains("Event Coverage") ? "RM800" : parts[3].contains("Studio Session") ? "RM450" : "RM400";
                        model.addRow(new Object[]{parts[3], parts[2], parts[4], cost, parts[6]});
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
    }

    private void checkNotifications() {
        List<String> reservations = ReservationManager.loadReservations();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        sdf.setTimeZone(TimeZone.getTimeZone("GMT+08:00"));
        Date currentDate = new Date(); // 2025-09-14
        Calendar cal = Calendar.getInstance();
        cal.setTime(currentDate);
        cal.add(Calendar.DAY_OF_YEAR, 1);
        Date nextDay = cal.getTime();

        for (String line : reservations) {
            String[] parts = line.split(",");
            if (parts.length == 7 && parts[0].trim().equalsIgnoreCase(user.getName().trim())) {
                try {
                    Date apptDate = sdf.parse(parts[4]);
                    if (apptDate.equals(currentDate) || apptDate.equals(nextDay)) {
                        notificationLabel.setText("Reminder: You have an appointment with " + parts[2] + " on " + parts[4] + ".");
                        return;
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
        notificationLabel.setText("No upcoming appointments within next day.");
    }

    private void updateProfile() {
        String newName = profileNameField.getText().trim();
        String newEmail = profileEmailField.getText().trim();
        String newContact = profileContactField.getText().trim();

        String nameError = UserManager.validateName(newName);
        String emailError = UserManager.validateEmail(newEmail);
        String contactError = UserManager.validateContact(newContact, user.getEmail());

        if (!nameError.isEmpty() || !emailError.isEmpty() || !contactError.isEmpty()) {
            JOptionPane.showMessageDialog(this, (nameError.isEmpty() ? "" : nameError + "\n") +
                (emailError.isEmpty() ? "" : emailError + "\n") +
                (contactError.isEmpty() ? "" : contactError), "Validation Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        if (UserManager.updateUser(user, newName, newEmail, newContact)) {
            JOptionPane.showMessageDialog(this, "Profile Updated Successfully", "Success", JOptionPane.INFORMATION_MESSAGE);
            profileNameField.setText(newName);
            profileEmailField.setText(newEmail);
            profileContactField.setText(newContact);
            user.setName(newName);
            user.setEmail(newEmail);
            user.setContact(newContact);
            setTitle("Client Dashboard - " + newName);
        }
    }

    private void refreshPhotographers() {
        photographerCombo.removeAllItems();
        for (String photographer : ProviderManager.getAvailablePhotographers()) {
            photographerCombo.addItem(photographer);
        }
    }

    private void refreshBookingHistory() {
        DefaultTableModel model = (DefaultTableModel) bookingHistoryTable.getModel();
        model.setRowCount(0);
        List<String> reservations = ReservationManager.loadReservations();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        sdf.setTimeZone(TimeZone.getTimeZone("GMT+08:00"));
        Date currentDate = new Date(); // 2025-09-14
        String category = (String) bookingCategoryCombo.getSelectedItem();

        for (String line : reservations) {
            String[] parts = line.split(",");
            if (parts.length >= 7 && parts[0].trim().equalsIgnoreCase(user.getName().trim())) {
                try {
                    String dateTime = parts[4]; // e.g., "2025-10-01 09:00-10:00"
                    String[] dateTimeParts = dateTime.split(" ");
                    Date apptDate = sdf.parse(dateTimeParts[0]);
                    String startEndTime = dateTimeParts.length > 1 ? dateTimeParts[1] : "";
                    String status = parts[5];
                    boolean isUpcoming = apptDate.after(currentDate);
                    boolean isCurrent = apptDate.equals(currentDate);
                    boolean isPast = apptDate.before(currentDate);

                    if ((status.equals("Pending")) ||
                        (status.equals("Confirmed")) ||
                        (category.equals("Past Bookings") && isPast)) {
                        model.addRow(new Object[]{parts[3], parts[2], dateTimeParts[0], startEndTime, parts.length > 6 ? parts[6] : "", status});
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
    }

    private boolean hasSelectedConfirmedBooking() {
        int selectedRow = bookingHistoryTable.getSelectedRow();
        if (selectedRow != -1) {
            int modelRow = bookingHistoryTable.convertRowIndexToModel(selectedRow);
            String status = (String) ((DefaultTableModel) bookingHistoryTable.getModel()).getValueAt(modelRow, 4);
            return status.equals("Confirmed");
        }
        return false;
    }

    private void cancelBookingFromHistory() {
        int selectedRow = bookingHistoryTable.getSelectedRow();
        if (selectedRow != -1) {
            int modelRow = bookingHistoryTable.convertRowIndexToModel(selectedRow);
            List<String> reservations = ReservationManager.loadReservations();
            String selected = reservations.get(modelRow);
            String[] parts = selected.split(",");
            if (parts[5].equals("Confirmed")) {
                int confirm = JOptionPane.showConfirmDialog(this,
                    "Are you sure you want to cancel this booking?", "Confirm Cancellation",
                    JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                if (confirm == JOptionPane.YES_OPTION) {
                    String newReservation = parts[0] + "," + parts[1] + "," + parts[2] + "," + parts[3] + "," + parts[4] + ",Cancelled," + parts[6];
                    reservations.set(modelRow, newReservation);
                    ReservationManager.saveReservations(reservations);
                    refreshBookingHistory();
                    JOptionPane.showMessageDialog(this, "Booking cancelled successfully", "Success", JOptionPane.INFORMATION_MESSAGE);
                }
            } else {
                JOptionPane.showMessageDialog(this, "Only Confirmed bookings can be cancelled.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        } else {
            JOptionPane.showMessageDialog(this, "Please select a booking to cancel.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void rateAndReviewBooking() {
        int selectedRow = bookingHistoryTable.getSelectedRow();
        if (selectedRow != -1) {
            int modelRow = bookingHistoryTable.convertRowIndexToModel(selectedRow);
            String providerName = (String) ((DefaultTableModel) bookingHistoryTable.getModel()).getValueAt(modelRow, 1);
            String service = (String) ((DefaultTableModel) bookingHistoryTable.getModel()).getValueAt(modelRow, 0);
            String date = (String) ((DefaultTableModel) bookingHistoryTable.getModel()).getValueAt(modelRow, 2);

            // Feedback Form
            JTextField ratingField = new JTextField(5);
            ratingField.setBackground(Color.WHITE);
            JTextArea reviewField = new JTextArea(4, 20);
            reviewField.setLineWrap(true);
            reviewField.setBackground(Color.WHITE);
            JScrollPane reviewScrollPane = new JScrollPane(reviewField);
            Object[] message = {
                "Rating (1-5):", ratingField,
                "Review:", reviewScrollPane
            };

            int option = JOptionPane.showConfirmDialog(this, message, "Rate & Review", JOptionPane.OK_CANCEL_OPTION);
            if (option == JOptionPane.OK_OPTION) {
                try {
                    int rating = Integer.parseInt(ratingField.getText());
                    if (rating < 1 || rating > 5) {
                        JOptionPane.showMessageDialog(this, "Rating must be between 1 and 5.", "Error", JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                    String review = reviewField.getText().trim();
                    if (review.isEmpty()) {
                        JOptionPane.showMessageDialog(this, "Review cannot be empty.", "Error", JOptionPane.ERROR_MESSAGE);
                        return;
                    }

                    // Save rating and review
                    String reviewText = rating + ":" + review + " (by " + user.getName() + " on " + date + " for " + service + ")";
                    ProviderManager.updateProviderRating(providerName, rating, reviewText);

                    // Confirmation
                    JOptionPane.showMessageDialog(this, "Thank you for your feedback! Rating and review submitted successfully.", "Confirmation", JOptionPane.INFORMATION_MESSAGE);

                    // Refresh to reflect updated rating
                    refreshBookingHistory();
                } catch (NumberFormatException e) {
                    JOptionPane.showMessageDialog(this, "Please enter a valid number for rating.", "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        } else {
            JOptionPane.showMessageDialog(this, "Please select a booking to rate and review.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void updateAvailableDateTimes(String service) {
        dateTimeCombo.removeAllItems();
        String photographer = (String) photographerCombo.getSelectedItem();

        if (photographer == null) {
            dateTimeCombo.addItem("Select a photographer first");
            return;
        }

        List<String> availableSlots = getAvailableDateTimeSlots(photographer, service);
        if (availableSlots.isEmpty()) {
            dateTimeCombo.addItem("No available slots");
        } else {
            for (String slot : availableSlots) {
                dateTimeCombo.addItem(slot);
            }
        }
    }

    private List<String> getAvailableDateTimeSlots(String photographer, String service) {
        List<String> availableSlots = new ArrayList<>();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        sdf.setTimeZone(TimeZone.getTimeZone("GMT+08:00"));
        Calendar cal = Calendar.getInstance();
        cal.setTime(new Date()); // 2025-09-14 08:57 PM +08
        cal.add(Calendar.DAY_OF_YEAR, 1); // Start from tomorrow, 2025-09-15

        // Define working hours (e.g., 9:00 AM to 5:00 PM)
        int startHour = 9;
        int endHour = 17;
        int maxDaysAhead = 7; // Look 7 days ahead

        for (int i = 0; i < maxDaysAhead; i++) {
            Date date = cal.getTime();
            for (int hour = startHour; hour < endHour; hour++) {
                String timeSlot = sdf.format(date) + " " + String.format("%02d:00", hour);
                boolean isAvailable = isSlotAvailable(photographer, timeSlot, service);
                if (isAvailable) {
                    availableSlots.add(timeSlot);
                }
            }
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }

        return availableSlots;
    }
    
    private boolean isSlotAvailable(String photographer, String timeSlot, String service) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        sdf.setTimeZone(TimeZone.getTimeZone("GMT+08:00"));
        List<String> reservations = ReservationManager.loadReservations();
        List<Provider> providers = ProviderManager.loadProviders();

        // Check if photographer is available
        Provider provider = providers.stream()
            .filter(p -> p.getName().equals(photographer) && "Available".equalsIgnoreCase(p.getAvailability()))
            .findFirst()
            .orElse(null);
        if (provider == null) return false;

        try {
            Date slotDate = sdf.parse(timeSlot);
            for (String res : reservations) {
                String[] parts = res.split(",");
                if (parts.length >= 7 && parts[2].equals(photographer) && parts[3].equals(service)) {
                    Date resDate = sdf.parse(parts[4] + " " + timeSlot.split(" ")[1]); // Assume time from slot
                    if (Math.abs(slotDate.getTime() - resDate.getTime()) < 3600000) { // 1-hour buffer
                        return false;
                    }
                }
            }
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private void bookAppointment() {
        String photographer = (String) photographerCombo.getSelectedItem();
        String service = (String) serviceCombo.getSelectedItem(); // Ensure serviceCombo is defined and populated
        String dateTime = (String) dateTimeCombo.getSelectedItem();

        if (photographer == null || service == null || dateTime == null ||
            dateTime.equals("Select photographer and service first") || dateTime.equals("No available slots")) {
            JOptionPane.showMessageDialog(this, "Please select a valid photographer, service, and available date/time", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        // Prompt for payment method
        String[] paymentOptions = {"Credit/Debit Card", "Online Banking", "GrabPay", "Touch’n Go"};
        JComboBox<String> paymentCombo = new JComboBox<>(paymentOptions);
        paymentCombo.setBackground(new Color(100, 149, 237));
        paymentCombo.setForeground(Color.WHITE);
        Object[] message = {"Select Payment Method:", paymentCombo};
        int option = JOptionPane.showConfirmDialog(this, message, "Payment Method", JOptionPane.OK_CANCEL_OPTION);
        if (option != JOptionPane.OK_OPTION) {
            JOptionPane.showMessageDialog(this, "Booking cancelled due to no payment method selected.", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String paymentMethod = (String) paymentCombo.getSelectedItem();

        // Extract date only for reservation (time is informational)
        String date = dateTime.split(" ")[0];
        String reservation = user.getName() + "," + user.getContact() + "," + photographer + "," +
                            service + "," + date + ",Pending," + paymentMethod;
        List<String> reservations = ReservationManager.loadReservations();
        reservations.add(reservation);
        ReservationManager.saveReservations(reservations);
        refreshAppointments();
        JOptionPane.showMessageDialog(this, "Appointment booked successfully for " + dateTime + ". Payment method: " + paymentMethod, "Success", JOptionPane.INFORMATION_MESSAGE);
        checkNotifications();
        updateAvailableDateTimes(service); // Pass the service parameter
    }
}