import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Scanner;

public class Tracker {

    private static final String SERVER_URL = "jdbc:mysql://localhost:3306/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DB_URL = "jdbc:mysql://localhost:3306/finance_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DB_USER = "root";
    private static final String DB_PASS = "Prvprv2006"; // <-- Replace with your MySQL password

    public static void main(String[] args) {
        initializeDatabase();

        try (Scanner scanner = new Scanner(System.in)) {
            boolean running = true;

            while (running) {
                printMenu();
                int choice = readInt(scanner, "Enter choice: ");

                switch (choice) {
                    case 1 -> addTransaction(scanner, "INCOME");
                    case 2 -> addTransaction(scanner, "EXPENSE");
                    case 3 -> viewTransactions();
                    case 4 -> viewSummary();
                    case 5 -> deleteTransaction(scanner);
                    case 6 -> {
                        running = false;
                        System.out.println("Exiting. Goodbye!");
                    }
                    default -> System.out.println("Invalid choice. Try 1 to 6.");
                }
            }
        }
    }

    private static void loadDriver() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("MySQL JDBC driver not found. Add mysql-connector-j JAR to lib and Referenced Libraries.", e);
        }
    }

    private static Connection connectToServer() throws SQLException {
        loadDriver();
        return DriverManager.getConnection(SERVER_URL, DB_USER, DB_PASS);
    }

    private static Connection connect() throws SQLException {
        loadDriver();
        return DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
    }

    private static void initializeDatabase() {
        String createDbSQL = "CREATE DATABASE IF NOT EXISTS finance_db";
        String createTableSQL = """
                CREATE TABLE IF NOT EXISTS transactions (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    type ENUM('INCOME', 'EXPENSE') NOT NULL,
                    category VARCHAR(50) NOT NULL,
                    amount DECIMAL(12, 2) NOT NULL CHECK (amount > 0),
                    note VARCHAR(255),
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                );
                """;

        try (Connection serverConn = connectToServer();
             Statement serverStmt = serverConn.createStatement()) {
            serverStmt.executeUpdate(createDbSQL);
        } catch (SQLException e) {
            System.out.println("MySQL server connection error: " + e.getMessage());
            return;
        }

        try (Connection conn = connect();
             Statement stmt = conn.createStatement()) {
            stmt.execute(createTableSQL);
        } catch (SQLException e) {
            System.out.println("Table setup error: " + e.getMessage());
        }
    }

    private static void printMenu() {
        System.out.println("\n--- Personal Finance & Expense Tracker (MySQL) ---");
        System.out.println("1. Add Income");
        System.out.println("2. Add Expense");
        System.out.println("3. View All Transactions");
        System.out.println("4. View Balance Summary");
        System.out.println("5. Delete Transaction by ID");
        System.out.println("6. Exit");
    }

    private static void addTransaction(Scanner scanner, String type) {
        System.out.print("Category (e.g., Salary, Food, Travel, Bills): ");
        String category = scanner.nextLine().trim();
        if (category.isEmpty()) {
            category = "General";
        }

        double amount = readPositiveDouble(scanner, "Amount: ");

        System.out.print("Note (optional): ");
        String note = scanner.nextLine().trim();

        String insertSQL = "INSERT INTO transactions(type, category, amount, note) VALUES(?, ?, ?, ?)";

        try (Connection conn = connect();
             PreparedStatement pstmt = conn.prepareStatement(insertSQL)) {
            pstmt.setString(1, type);
            pstmt.setString(2, category);
            pstmt.setDouble(3, amount);
            pstmt.setString(4, note);
            pstmt.executeUpdate();
            System.out.println(type + " recorded successfully.");
        } catch (SQLException e) {
            System.out.println("Error saving transaction: " + e.getMessage());
        }
    }

    private static void viewTransactions() {
        String selectSQL = "SELECT id, type, category, amount, note, created_at FROM transactions ORDER BY id DESC";

        try (Connection conn = connect();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(selectSQL)) {

            System.out.println("\nID | Type    | Category   | Amount   | Date/Time           | Note");
            System.out.println("--------------------------------------------------------------------------");

            boolean hasRows = false;
            while (rs.next()) {
                hasRows = true;
                int id = rs.getInt("id");
                String type = rs.getString("type");
                String category = rs.getString("category");
                double amount = rs.getDouble("amount");
                String createdAt = rs.getString("created_at");
                String note = rs.getString("note");

                System.out.printf("%d  | %-7s | %-10s | %8.2f | %-19s | %s%n",
                        id, type, category, amount, createdAt, note);
            }

            if (!hasRows) {
                System.out.println("No transactions found.");
            }
        } catch (SQLException e) {
            System.out.println("Error reading transactions: " + e.getMessage());
        }
    }

    private static void viewSummary() {
        String summarySQL = """
                SELECT
                    COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amount ELSE 0 END), 0) AS total_income,
                    COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amount ELSE 0 END), 0) AS total_expense
                FROM transactions;
                """;

        try (Connection conn = connect();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(summarySQL)) {

            if (rs.next()) {
                double income = rs.getDouble("total_income");
                double expense = rs.getDouble("total_expense");
                double balance = income - expense;

                System.out.println("\n--- Summary ---");
                System.out.printf("Total Income : %.2f%n", income);
                System.out.printf("Total Expense: %.2f%n", expense);
                System.out.printf("Net Balance  : %.2f%n", balance);
            }
        } catch (SQLException e) {
            System.out.println("Error calculating summary: " + e.getMessage());
        }
    }

    private static void deleteTransaction(Scanner scanner) {
        int id = readInt(scanner, "Enter Transaction ID to delete: ");
        String deleteSQL = "DELETE FROM transactions WHERE id = ?";

        try (Connection conn = connect();
             PreparedStatement pstmt = conn.prepareStatement(deleteSQL)) {
            pstmt.setInt(1, id);
            int rowsAffected = pstmt.executeUpdate();
            if (rowsAffected > 0) {
                System.out.println("Transaction #" + id + " deleted.");
            } else {
                System.out.println("No transaction found with ID #" + id + ".");
            }
        } catch (SQLException e) {
            System.out.println("Error deleting transaction: " + e.getMessage());
        }
    }

    private static int readInt(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try {
                return Integer.parseInt(input);
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid whole number.");
            }
        }
    }

    private static double readPositiveDouble(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try {
                double value = Double.parseDouble(input);
                if (value > 0) {
                    return value;
                }
                System.out.println("Amount must be greater than 0.");
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid number.");
            }
        }
    }
}