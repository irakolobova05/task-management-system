import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ActionListener;
import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Vector;

public class DatabaseGUI extends JFrame {
    private JTextField inputId, inputName, inputDate, inputStatus;
    private DefaultTableModel tableModel;
    private JTable table;
    private String currentRole;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                Class.forName("org.postgresql.Driver");
                new DatabaseGUI().setVisible(true);
            } catch (ClassNotFoundException e) {
                JOptionPane.showMessageDialog(null, "PostgreSQL driver not found: " + e.getMessage());
            }
        });
    }

    public DatabaseGUI() {
        setTitle("Database GUI");
        setBounds(100, 100, 1200, 700);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        showLoginDialog();
    }

    private void initializeGUI(String role) {
        this.currentRole = role;
        getContentPane().removeAll();

        // Основная панель
        JPanel mainPanel = new JPanel(new BorderLayout());
        getContentPane().add(mainPanel);

        // Панель с кнопками
        JPanel buttonPanel = new JPanel();
        buttonPanel.setLayout(new GridLayout(2, 4, 10, 10));
        mainPanel.add(buttonPanel, BorderLayout.NORTH);

        // Таблица
        String[] columnNames = {"ID", "Название", "Дата", "Статус"};
        tableModel = new DefaultTableModel(columnNames, 0);
        table = new JTable(tableModel);
        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setPreferredSize(new Dimension(700, 300));
        mainPanel.add(scrollPane, BorderLayout.CENTER);

        // Панель для ввода данных
        JPanel inputPanel = new JPanel();
        inputPanel.setLayout(new GridLayout(5, 2, 5, 5));
        mainPanel.add(inputPanel, BorderLayout.SOUTH);

        // Поля ввода
        inputPanel.add(new JLabel("ID:"));
        inputId = new JTextField();
        inputPanel.add(inputId);

        inputPanel.add(new JLabel("Название:"));
        inputName = new JTextField();
        inputPanel.add(inputName);

        inputPanel.add(new JLabel("Дата (dd.MM.yyyy):"));
        inputDate = new JTextField();
        inputPanel.add(inputDate);

        inputPanel.add(new JLabel("Статус (true/false):"));
        inputStatus = new JTextField();
        inputPanel.add(inputStatus);

        // Кнопки для администратора
        if ("admin".equals(role)) {
            addButton(buttonPanel, "Создать БД", e -> {
                try {
                    DatabaseManager.createDatabase();
                    JOptionPane.showMessageDialog(this, "База данных создана успешно");
                } catch (SQLException ex) {
                    JOptionPane.showMessageDialog(this, "Ошибка: " + ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
                }
            });

            addButton(buttonPanel, "Создать таблицу", e -> {
                try {
                    DatabaseManager.createTable();
                    loadDataFromDatabase();
                    JOptionPane.showMessageDialog(this, "Таблица создана успешно");
                } catch (SQLException ex) {
                    JOptionPane.showMessageDialog(this, "Ошибка: " + ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
                }
            });

            addButton(buttonPanel, "Удалить БД", e -> {
                try {
                    DatabaseManager.deleteDatabase();
                    tableModel.setRowCount(0); // Очищаем таблицу
                    JOptionPane.showMessageDialog(this, "База данных удалена успешно");
                } catch (SQLException ex) {
                    JOptionPane.showMessageDialog(this, "Ошибка: " + ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
                }
            });

            addButton(buttonPanel, "Очистить таблицу", e -> {
                try {
                    DatabaseManager.clearTable();
                    loadDataFromDatabase();
                    JOptionPane.showMessageDialog(this, "Таблица очищена успешно");
                } catch (SQLException ex) {
                    JOptionPane.showMessageDialog(this, "Ошибка: " + ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
                }
            });

            addButton(buttonPanel, "Удалить по имени", e -> {
                String userInput = JOptionPane.showInputDialog(
                        this,
                        "Введите название для удаления:",
                        "Удаление по имени",
                        JOptionPane.QUESTION_MESSAGE
                );

                if (userInput != null && !userInput.trim().isEmpty()) {
                    try {
                        DatabaseManager.deleteByName(userInput);
                        loadDataFromDatabase();
                        JOptionPane.showMessageDialog(this, "Данные удалены успешно");
                    } catch (SQLException ex) {
                        JOptionPane.showMessageDialog(this, "Ошибка: " + ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
                    }
                }
            });

            // Кнопка добавления записи
            JButton btnAddRecord = new JButton("Добавить запись");
            btnAddRecord.addActionListener(e -> addRecord());
            inputPanel.add(btnAddRecord);

            // Кнопка редактирования записи
            JButton btnUpdate = new JButton("Редактировать запись");
            btnUpdate.addActionListener(e -> updateRecord());
            inputPanel.add(btnUpdate);
        }

        // Кнопка поиска
        addButton(buttonPanel, "Поиск по имени", e -> {
            String userInput = JOptionPane.showInputDialog(
                    this,
                    "Введите название для поиска:",
                    "Поиск по имени",
                    JOptionPane.QUESTION_MESSAGE
            );

            if (userInput != null && !userInput.trim().isEmpty()) {
                List<Object[]> results = DatabaseManager.searchByName(userInput);
                if (results.isEmpty()) {
                    JOptionPane.showMessageDialog(this, "Записей не найдено");
                } else {
                    updateTable(results);
                }
            }
        });

        // Кнопка обновления данных
        addButton(buttonPanel, "Обновить данные", e -> loadDataFromDatabase());

        if (checkDatabaseExists()) {
            loadDataFromDatabase();
        }

        revalidate();
        repaint();
        pack();
    }

    private void addRecord() {
        try {
            if (!validateInput()) return;
            int id = Integer.parseInt(inputId.getText());
            String name = inputName.getText();
            LocalDate date = LocalDate.parse(inputDate.getText(), DateTimeFormatter.ofPattern("dd.MM.yyyy"));
            boolean status = Boolean.parseBoolean(inputStatus.getText());
            DatabaseManager.addNewData(id, name, date, status);
            loadDataFromDatabase();
            clearInputFields();
            JOptionPane.showMessageDialog(this, "Запись добавлена успешно");

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Ошибка: " + ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void updateRecord() {
        try {
            if (!validateInput()) return;
            int id = Integer.parseInt(inputId.getText());
            String name = inputName.getText();
            LocalDate date = LocalDate.parse(inputDate.getText(), DateTimeFormatter.ofPattern("dd.MM.yyyy"));
            boolean status = Boolean.parseBoolean(inputStatus.getText());
            DatabaseManager.updateData(id, name, date, status);
            loadDataFromDatabase();
            clearInputFields();
            JOptionPane.showMessageDialog(this, "Запись обновлена успешно");

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Ошибка: " + ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
        }
    }

    private boolean validateInput() {
        if (inputId.getText().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Поле ID не может быть пустым!", "Ошибка", JOptionPane.ERROR_MESSAGE);
            return false;
        }
        try {
            Integer.parseInt(inputId.getText());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "ID должен быть числом!", "Ошибка", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        if (inputName.getText().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Поле 'Название' не может быть пустым!", "Ошибка", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        try {
            LocalDate.parse(inputDate.getText(), DateTimeFormatter.ofPattern("dd.MM.yyyy"));
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Неверный формат даты! Используйте dd.MM.yyyy", "Ошибка", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        String statusText = inputStatus.getText();
        if (!statusText.equalsIgnoreCase("true") && !statusText.equalsIgnoreCase("false")) {
            JOptionPane.showMessageDialog(this, "Статус должен быть 'true' или 'false'!", "Ошибка", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        return true;
    }

    private void clearInputFields() {
        inputId.setText("");
        inputName.setText("");
        inputDate.setText("");
        inputStatus.setText("");
    }

    private void addButton(JPanel panel, String text, ActionListener actionListener) {
        JButton button = new JButton(text);
        button.addActionListener(actionListener);
        panel.add(button);
    }

    private void loadDataFromDatabase() {
        tableModel.setRowCount(0);

        if (!checkDatabaseExists()) {
            return;
        }

        try (Connection connection = DriverManager.getConnection(
                "jdbc:postgresql://localhost:5432/mydatabase",
                "postgres",
                "password")) {

            DatabaseMetaData meta = connection.getMetaData();
            ResultSet tables = meta.getTables(null, null, "tasks", new String[]{"TABLE"});
            if (!tables.next()) {
                return;
            }

            String query = "SELECT * FROM tasks ORDER BY id";
            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery(query)) {

                while (resultSet.next()) {
                    Vector<Object> row = new Vector<>();
                    row.add(resultSet.getInt("id"));
                    row.add(resultSet.getString("name_app"));
                    row.add(resultSet.getDate("date"));
                    row.add(resultSet.getBoolean("status"));
                    tableModel.addRow(row);
                }
            }

        } catch (SQLException e) {
            System.err.println("Ошибка при загрузке данных: " + e.getMessage());
        }
    }

    private void updateTable(List<Object[]> data) {
        tableModel.setRowCount(0);
        for (Object[] row : data) {
            tableModel.addRow(row);
        }
    }

    private void showLoginDialog() {
        JTextField usernameField = new JTextField();
        JPasswordField passwordField = new JPasswordField();

        Object[] message = {
                "Логин:", usernameField,
                "Пароль:", passwordField
        };

        int option = JOptionPane.showConfirmDialog(
                this,
                message,
                "Аутентификация",
                JOptionPane.OK_CANCEL_OPTION
        );

        if (option == JOptionPane.OK_OPTION) {
            String username = usernameField.getText();
            String password = new String(passwordField.getPassword());
            String role = Authentication.authenticate(username, password);

            if (role != null) {
                DatabaseManager.setUserRole(role);
                initializeGUI(role);
            } else {
                JOptionPane.showMessageDialog(this, "Неверные учетные данные!", "Ошибка", JOptionPane.ERROR_MESSAGE);
                showLoginDialog(); // Повторная попытка
            }
        } else {
            System.exit(0);
        }
    }

    private boolean checkDatabaseExists() {
        try (Connection connection = DriverManager.getConnection(
                "jdbc:postgresql://localhost:5432/mydatabase",
                "postgres",
                "password")) {
            return true;
        } catch (SQLException e) {
            return false;
        }
    }
}
