import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class DatabaseManager {
    private static final String URL = "jdbc:postgresql://localhost:5432/";
    private static final String USER = "postgres";
    private static final String PASSWORD = "password";
    private static final String DATABASE_NAME = "mydatabase";

    private static String currentUserRole = null;

    // Инициализация при запуске приложения
    static {
        try {
            initializeAllFunctions();
        } catch (SQLException e) {
            System.err.println("Ошибка инициализации функций: " + e.getMessage());
        }
    }

    public static void setUserRole(String role) {
        currentUserRole = role;
    }

    private static void checkAdminAccess() throws SQLException {
        if (!"admin".equals(currentUserRole)) {
            throw new SQLException("Доступ запрещен: требуется роль администратора.");
        }
    }

    // Инициализация всех хранимых функций
    private static void initializeAllFunctions() throws SQLException {
        try (Connection conn = DriverManager.getConnection(URL + DATABASE_NAME, USER, PASSWORD);
             Statement stmt = conn.createStatement()) {

            String createTableFunction = """
                CREATE OR REPLACE FUNCTION create_table(t_name TEXT) RETURNS TEXT AS $$
                        BEGIN
                            IF NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_name = t_name) THEN
                                EXECUTE format('CREATE TABLE %I (id SERIAL PRIMARY KEY, name_app VARCHAR(255) NOT NULL, date DATE NOT NULL, status BOOLEAN)', t_name);
                                RETURN 'Table created successfully.';
                            ELSE
                                RETURN 'Table already exists.';
                            END IF;
                        END;
                        $$ LANGUAGE plpgsql;
            """;

            String clearTableFunction = """
                CREATE OR REPLACE FUNCTION clear_table(table_name TEXT) RETURNS VOID AS $$
                BEGIN
                    EXECUTE format('DELETE FROM %I', table_name);
                END;
                $$ LANGUAGE plpgsql;
            """;

            String addDataFunction = """
                CREATE OR REPLACE FUNCTION add_new_data(table_name TEXT, p_id INTEGER, p_name_app VARCHAR, p_date DATE, p_status BOOLEAN) 
                RETURNS VOID AS $$
                BEGIN
                    EXECUTE format('INSERT INTO %I (id, name_app, date, status) VALUES ($1, $2, $3, $4) ON CONFLICT (id) DO NOTHING', table_name)
                    USING p_id, p_name_app, p_date, p_status;
                END;
                $$ LANGUAGE plpgsql;
            """;

            String searchFunction = """
                CREATE OR REPLACE FUNCTION search_name(table_name TEXT, s_name VARCHAR) 
                RETURNS TABLE (id INT, name_app VARCHAR, date DATE, status BOOLEAN) AS $$
                BEGIN
                    RETURN QUERY EXECUTE format('SELECT * FROM %I WHERE name_app = $1', table_name)
                    USING s_name;
                END;
                $$ LANGUAGE plpgsql;
            """;

            String updateFunction = """
                CREATE OR REPLACE FUNCTION update_data(table_name TEXT, p_id INTEGER, p_name_app VARCHAR, p_date DATE, p_status BOOLEAN) 
                RETURNS VOID AS $$
                BEGIN
                    EXECUTE format('UPDATE %I SET name_app = $2, date = $3, status = $4 WHERE id = $1', table_name)
                    USING p_id, p_name_app, p_date, p_status;
                END;
                $$ LANGUAGE plpgsql;
            """;

            String deleteFunction = """
                CREATE OR REPLACE FUNCTION delete_name(table_name TEXT, del_name VARCHAR) 
                RETURNS VOID AS $$
                BEGIN
                    EXECUTE format('DELETE FROM %I WHERE name_app = $1', table_name)
                    USING del_name;
                END;
                $$ LANGUAGE plpgsql;
            """;

            stmt.execute(createTableFunction);
            stmt.execute(clearTableFunction);
            stmt.execute(addDataFunction);
            stmt.execute(searchFunction);
            stmt.execute(updateFunction);
            stmt.execute(deleteFunction);
            System.out.println("Все хранимые функции инициализированы");
        }
    }

    public static void createDatabase() throws SQLException {
        checkAdminAccess();
        try (Connection conn = DriverManager.getConnection(URL + "postgres", USER, PASSWORD);
             Statement stmt = conn.createStatement()) {

            String checkDbSQL = "SELECT 1 FROM pg_database WHERE datname = 'mydatabase'";
            ResultSet rs = stmt.executeQuery(checkDbSQL);

            if (!rs.next()) {
                String createDbSQL = "CREATE DATABASE mydatabase";
                stmt.executeUpdate(createDbSQL);
                System.out.println("Database created successfully.");
                // Инициализируем функции после создания БД
                initializeAllFunctions();
            } else {
                System.out.println("Database already exists.");
            }
        }
    }

    public static void createTable() throws SQLException {
        checkAdminAccess();
        try (Connection conn = DriverManager.getConnection(URL + DATABASE_NAME, USER, PASSWORD);
             Statement stmt = conn.createStatement()) {

            String callFunctionSQL = "SELECT create_table('tasks')";
            try (ResultSet rs = stmt.executeQuery(callFunctionSQL)) {
                if (rs.next()) {
                    System.out.println(rs.getString(1));
                }
            }
        }
    }

    public static void deleteDatabase() throws SQLException {
        checkAdminAccess();
        try (Connection conn = DriverManager.getConnection(URL + "postgres", USER, PASSWORD);
             Statement stmt = conn.createStatement()) {

            // Завершаем все активные соединения с базой
            String terminateSQL = """
                SELECT pg_terminate_backend(pid) 
                FROM pg_stat_activity 
                WHERE datname = 'mydatabase' AND pid <> pg_backend_pid()
            """;
            stmt.execute(terminateSQL);

            String dropDbSQL = "DROP DATABASE IF EXISTS mydatabase";
            stmt.execute(dropDbSQL);
            System.out.println("База данных успешно удалена.");
        }
    }

    public static void clearTable() throws SQLException {
        checkAdminAccess();
        try (Connection conn = DriverManager.getConnection(URL + DATABASE_NAME, USER, PASSWORD);
             Statement stmt = conn.createStatement()) {

            String callFunctionSQL = "SELECT clear_table('tasks')";
            stmt.execute(callFunctionSQL);

            String checkSQL = "SELECT COUNT(*) FROM tasks";
            try (ResultSet rs = stmt.executeQuery(checkSQL)) {
                if (rs.next() && rs.getInt(1) == 0) {
                    System.out.println("Table cleared successfully.");
                } else {
                    System.out.println("Table not cleared.");
                }
            }
        }
    }

    public static void addNewData(int id, String nameApp, LocalDate date, boolean status) throws SQLException {
        checkAdminAccess();
        String sql = "SELECT add_new_data('tasks', ?, ?, ?, ?)";

        try (Connection conn = DriverManager.getConnection(URL + DATABASE_NAME, USER, PASSWORD);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, id);
            pstmt.setString(2, nameApp);
            pstmt.setDate(3, Date.valueOf(date));
            pstmt.setBoolean(4, status);
            pstmt.execute();
            System.out.println("Data added successfully");
        }
    }

    public static List<Object[]> searchByName(String name) {
        List<Object[]> result = new ArrayList<>();
        String sql = "SELECT * FROM search_name('tasks', ?)";

        try (Connection conn = DriverManager.getConnection(URL + DATABASE_NAME, USER, PASSWORD);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, name);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    Object[] row = {
                            rs.getInt("id"),
                            rs.getString("name_app"),
                            rs.getDate("date"),
                            rs.getBoolean("status")
                    };
                    result.add(row);
                }
            }
        } catch (SQLException e) {
            System.err.println("Ошибка при поиске: " + e.getMessage());
        }
        return result;
    }

    public static void updateData(int id, String nameApp, LocalDate date, boolean status) throws SQLException {
        checkAdminAccess();
        String sql = "SELECT update_data('tasks', ?, ?, ?, ?)";

        try (Connection conn = DriverManager.getConnection(URL + DATABASE_NAME, USER, PASSWORD);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, id);
            pstmt.setString(2, nameApp);
            pstmt.setDate(3, Date.valueOf(date));
            pstmt.setBoolean(4, status);
            pstmt.execute();
            System.out.println("Data updated successfully");
        }
    }

    public static void deleteByName(String name) throws SQLException {
        checkAdminAccess();
        String sql = "SELECT delete_name('tasks', ?)";

        try (Connection conn = DriverManager.getConnection(URL + DATABASE_NAME, USER, PASSWORD);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, name);
            pstmt.execute();
            System.out.println("Data deleted successfully");
        }
    }
}
