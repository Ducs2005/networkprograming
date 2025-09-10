package Client;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.*;
import java.net.Socket;
import java.text.SimpleDateFormat;
import java.util.Date;

public class StudentClient extends JFrame {
    private static final long serialVersionUID = 1L;
    private JTable table;
    private DefaultTableModel model;
    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");

    public StudentClient() {
        setTitle("Student Manager - TCP Client");
        setSize(900, 500);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        // Set Look & Feel (system style)
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignore) {}

        // Table setup
        model = new DefaultTableModel(
                new String[]{"ID", "Name", "Gender", "Email", "Phone", "Address", "Enrollment Date"}, 0
        );
        table = new JTable(model);
        JScrollPane scrollPane = new JScrollPane(table);

        // Buttons
        JButton btnAdd = new JButton("➕ Add");
        JButton btnEdit = new JButton("✏️ Edit");
        JButton btnDelete = new JButton("🗑 Delete");
        JPanel panel = new JPanel();
        panel.add(btnAdd);
        panel.add(btnEdit);
        panel.add(btnDelete);

        add(scrollPane, BorderLayout.CENTER);
        add(panel, BorderLayout.SOUTH);

        // Button events
        btnAdd.addActionListener(e -> addStudent());
        btnEdit.addActionListener(e -> editStudent());
        btnDelete.addActionListener(e -> deleteStudent());

        // Connect server + load data
        connectServer("localhost", 1234);
        loadStudentList();
        startListening();
    }

    private void connectServer(String host, int port) {
        try {
            socket = new Socket(host, port);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            out = new PrintWriter(socket.getOutputStream(), true);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Cannot connect to server!");
            System.exit(1);
        }
    }

    private void loadStudentList() {
        try {
            out.println("LIST");
            model.setRowCount(0);
            String line;
            while (!(line = in.readLine()).equals("END")) {
                String[] parts = line.split("\\|");
                model.addRow(parts);
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Error loading student list!");
        }
    }

    private void addStudent() {
        JTextField nameField = new JTextField();
        JComboBox<String> genderBox = new JComboBox<>(new String[]{"Male", "Female", "Other"});
        JTextField emailField = new JTextField();
        JTextField phoneField = new JTextField();
        JTextField addressField = new JTextField();
        JSpinner dateSpinner = new JSpinner(new SpinnerDateModel(new Date(), null, null, java.util.Calendar.DAY_OF_MONTH));
        dateSpinner.setEditor(new JSpinner.DateEditor(dateSpinner, "yyyy-MM-dd"));

        Object[] form = {
                "Name:", nameField,
                "Gender:", genderBox,
                "Email:", emailField,
                "Phone:", phoneField,
                "Address:", addressField,
                "Enrollment Date:", dateSpinner
        };

        int ok = JOptionPane.showConfirmDialog(this, form, "Add Student", JOptionPane.OK_CANCEL_OPTION);
        if (ok == JOptionPane.OK_OPTION) {
            String dateStr = sdf.format((Date) dateSpinner.getValue());
            out.println("ADD|" + nameField.getText() + "|" + genderBox.getSelectedItem() + "|" +
                    emailField.getText() + "|" + phoneField.getText() + "|" +
                    addressField.getText() + "|" + dateStr);
        }
    }

    private void editStudent() {
        int row = table.getSelectedRow();
        if (row == -1) return;

        String id = (String) model.getValueAt(row, 0);

        JTextField nameField = new JTextField((String) model.getValueAt(row, 1));
        JComboBox<String> genderBox = new JComboBox<>(new String[]{"Male", "Female", "Other"});
        genderBox.setSelectedItem(model.getValueAt(row, 2));
        JTextField emailField = new JTextField((String) model.getValueAt(row, 3));
        JTextField phoneField = new JTextField((String) model.getValueAt(row, 4));
        JTextField addressField = new JTextField((String) model.getValueAt(row, 5));

        Date initDate;
        try {
            initDate = sdf.parse((String) model.getValueAt(row, 6));
        } catch (Exception ex) {
            initDate = new Date();
        }
        JSpinner dateSpinner = new JSpinner(new SpinnerDateModel(initDate, null, null, java.util.Calendar.DAY_OF_MONTH));
        dateSpinner.setEditor(new JSpinner.DateEditor(dateSpinner, "yyyy-MM-dd"));

        Object[] form = {
                "Name:", nameField,
                "Gender:", genderBox,
                "Email:", emailField,
                "Phone:", phoneField,
                "Address:", addressField,
                "Enrollment Date:", dateSpinner
        };

        int ok = JOptionPane.showConfirmDialog(this, form, "Edit Student", JOptionPane.OK_CANCEL_OPTION);
        if (ok == JOptionPane.OK_OPTION) {
            String dateStr = sdf.format((Date) dateSpinner.getValue());
            out.println("EDIT|" + id + "|" + nameField.getText() + "|" + genderBox.getSelectedItem() + "|" +
                    emailField.getText() + "|" + phoneField.getText() + "|" +
                    addressField.getText() + "|" + dateStr);
        }
    }

    private void deleteStudent() {
        int row = table.getSelectedRow();
        if (row == -1) return;

        String id = (String) model.getValueAt(row, 0);
        int ok = JOptionPane.showConfirmDialog(this, "Delete student ID " + id + "?", "Confirm", JOptionPane.YES_NO_OPTION);
        if (ok == JOptionPane.YES_OPTION) {
            out.println("DELETE|" + id);
        }
    }
    private void startListening() {
        new Thread(() -> {
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    if (line.startsWith("ADDED|")) {
                        String[] parts = line.substring(6).split("\\|");
                        SwingUtilities.invokeLater(() -> model.addRow(parts));
                    } else if (line.startsWith("EDITED|")) {
                        String[] parts = line.substring(7).split("\\|");
                        String id = parts[0];
                        for (int i = 0; i < model.getRowCount(); i++) {
                            if (model.getValueAt(i, 0).equals(id)) {
                                for (int j = 0; j < parts.length; j++) {
                                    model.setValueAt(parts[j], i, j);
                                }
                                break;
                            }
                        }
                    } else if (line.startsWith("DELETED|")) {
                        String id = line.substring(8);
                        for (int i = 0; i < model.getRowCount(); i++) {
                            if (model.getValueAt(i, 0).equals(id)) {
                                model.removeRow(i);
                                break;
                            }
                        }
                    }
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }).start();
    }


    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new StudentClient().setVisible(true));
    }
}
