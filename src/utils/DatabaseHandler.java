package utils;

import java.sql.*;

/**
 * DatabaseHandler — SQLite JDBC layer for the Secure Financial System.
 *
 * HOW TO SET UP (do this ONCE):
 * ──────────────────────────────────────────────────────
 * 1. Create a folder called  lib/  inside SecureFinancialSystem/
 * 2. Copy  sqlite-jdbc-3.50.3.0.jar  into that  lib/  folder
 * 3. In VS Code: Ctrl+Shift+P → "Java: Configure Classpath"
 *    → click "+" under Referenced Libraries → select the jar
 * 4. That's it. No MySQL, no Workbench, no server needed.
 *
 * The database file  bank.db  will be auto-created in your
 * project folder the first time you run the program.
 * ──────────────────────────────────────────────────────
 */
public class DatabaseHandler {

    // SQLite creates this file automatically in your project root
    private static final String DB_URL = "jdbc:sqlite:bank.db";

    // ════════════════════════════════════════════════════
    //  CONNECTION
    // ════════════════════════════════════════════════════

    private static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(DB_URL);
    }

    // ════════════════════════════════════════════════════
    //  SETUP — call once at startup in main()
    //  Creates tables if they don't exist yet
    // ════════════════════════════════════════════════════

    public static void initializeDatabase() {
        String createTransactions =
            "CREATE TABLE IF NOT EXISTS transactions (" +
            "  id       INTEGER PRIMARY KEY AUTOINCREMENT," +
            "  username TEXT    NOT NULL," +
            "  type     TEXT    NOT NULL," +
            "  amount   REAL    NOT NULL," +
            "  ts       DATETIME DEFAULT (datetime('now','localtime'))" +
            ")";

        String createAccounts =
            "CREATE TABLE IF NOT EXISTS accounts (" +
            "  username   TEXT PRIMARY KEY," +
            "  acc_number TEXT NOT NULL," +
            "  full_name  TEXT NOT NULL," +
            "  created_at DATETIME DEFAULT (datetime('now','localtime'))" +
            ")";

        try (Connection con = getConnection();
             Statement st = con.createStatement()) {
            st.executeUpdate(createTransactions);
            st.executeUpdate(createAccounts);
            System.out.println("✔ SQLite database ready (bank.db).");
        } catch (SQLException e) {
            System.err.println("⚠ DB Init Error: " + e.getMessage());
        }
    }

    // ════════════════════════════════════════════════════
    //  ACCOUNTS TABLE
    // ════════════════════════════════════════════════════

    /** Saves a new account to the database */
    public static void saveAccount(String username, String accNumber, String fullName) {
        String sql = "INSERT OR IGNORE INTO accounts (username, acc_number, full_name) VALUES (?, ?, ?)";
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, accNumber);
            ps.setString(3, fullName);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("DB Error (saveAccount): " + e.getMessage());
        }
    }

    // ════════════════════════════════════════════════════
    //  TRANSACTIONS TABLE
    // ════════════════════════════════════════════════════

    /** Saves one transaction (deposit, withdrawal, transfer) */
    public static void saveTransaction(String username, String type, double amount) {
        String sql = "INSERT INTO transactions (username, type, amount) VALUES (?, ?, ?)";
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, type);
            ps.setDouble(3, amount);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("DB Error (saveTransaction): " + e.getMessage());
        }
    }

    /** Prints last 10 transactions for a user (mini-statement) */
    public static void printTransactions(String username) {
        String sql = "SELECT ts, type, amount FROM transactions " +
                     "WHERE username = ? ORDER BY id DESC LIMIT 10";
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, username);
            ResultSet rs = ps.executeQuery();
            boolean found = false;
            while (rs.next()) {
                found = true;
                System.out.printf("%-22s | %-25s | $%.2f%n",
                    rs.getString("ts"),
                    rs.getString("type"),
                    rs.getDouble("amount"));
            }
            if (!found) System.out.println("No transactions found in database.");
        } catch (SQLException e) {
            System.err.println("DB Error (printTransactions): " + e.getMessage());
        }
    }

    /** Prints ALL transactions — for admin view */
    public static void printAllTransactions() {
        String sql = "SELECT ts, username, type, amount FROM transactions ORDER BY id DESC";
        try (Connection con = getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            boolean found = false;
            while (rs.next()) {
                found = true;
                System.out.printf("%-22s | %-15s | %-25s | $%.2f%n",
                    rs.getString("ts"),
                    rs.getString("username"),
                    rs.getString("type"),
                    rs.getDouble("amount"));
            }
            if (!found) System.out.println("No transactions in database yet.");
        } catch (SQLException e) {
            System.err.println("DB Error (printAllTransactions): " + e.getMessage());
        }
    }
}