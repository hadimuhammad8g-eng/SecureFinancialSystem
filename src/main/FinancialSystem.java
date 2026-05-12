package main;

import services.*;
import model.*;
import utils.*;
import security.*;
import java.util.*;
import java.text.SimpleDateFormat;

public class FinancialSystem {
    private static Scanner scanner = new Scanner(System.in);
    private static AccountService accountService = new AccountService();
    private static TransactionService transService = new TransactionService();
    private static LoanService loanService = new LoanService();

    // User storage for RBAC and Lockout
    private static Map<String, User> users = new HashMap<>();
    private static User currentUser = null;

    public static void main(String[] args) {
        // Initialize DB tables first
        DatabaseHandler.initializeDatabase();

        setupInitialData(); // Load files and set up admin

        System.out.println("=== VIBE VERSE SECURE BANKING SYSTEM ===");

        if (!loginProcess()) return;

        boolean running = true;
        while (running) {
            if (currentUser.getRole().equals("ADMIN")) {
                running = adminMenu();
            } else {
                running = customerMenu();
            }
        }
    }

    // ─────────────────────────────────────────────
//  LOGIN
// ─────────────────────────────────────────────
private static boolean loginProcess() {
    while (true) {
        System.out.println("\n1. Login");
        System.out.println("2. Register");
        System.out.println("3. Exit");
        int opt = getSafeInt("Choice: ");

        if (opt == 3) return false;

        if (opt == 2) {
            System.out.print("New Username: ");
            String nu = scanner.nextLine();
            if (users.containsKey(nu)) {
                System.out.println("[ERROR] Username already exists.");
                continue;
            }
            System.out.print("Full Name: ");
            String fn = scanner.nextLine();
            System.out.print("Password: ");
            String np = scanner.nextLine();
            String hashed = PasswordHasher.hashPassword(np);
            users.put(nu, new User(nu, hashed, fn, "CUSTOMER"));
            FileHandler.saveUser(nu, hashed, fn, "CUSTOMER");
            System.out.println("[OK] Registered successfully! You can now login.");
            continue;
        }

        // option 1 - normal login
        System.out.print("Username: ");
        String username = scanner.nextLine();
        User user = users.get(username);

        if (user != null && user.isLocked()) {
            System.out.println("[ERROR] Account Locked! Too many failed attempts.");
            return false;
        }

        System.out.print("Password: ");
        String pass = scanner.nextLine();
        String hashedInput = PasswordHasher.hashPassword(pass);

        if (user != null && user.getPassword().equals(hashedInput)) {
            currentUser = user;
            user.resetAttempts();
            System.out.println("[OK] Login Successful. Welcome, " + user.getFullName());
            FileHandler.saveActivity("LOGIN:" + username);
            return true;
        } else {
            if (user != null) user.incrementFailedAttempts();
            System.out.println("[ERROR] Invalid credentials. (Attempt " +
                    (user != null ? "tracked" : "invalid") + ")");
            System.out.print("Try again? (y/n): ");
            if (!scanner.nextLine().equalsIgnoreCase("y")) return false;
        }
    }
}

    // ─────────────────────────────────────────────
    //  CUSTOMER MENU
    // ─────────────────────────────────────────────
    private static boolean customerMenu() {
        showCustomerMenu();
        int choice = getSafeInt("Selection: ");
        Account acc = accountService.getAccount(currentUser.getUsername());

        switch (choice) {
            case 1: // Open Account
                if (acc == null) {
                    String accNum = AccountNumberGenerator.generate();
                    accountService.createAccount(currentUser.getUsername(), accNum, currentUser.getFullName(), "n/a");

                    // FILE I/O — save account creation to text file
                    FileHandler.saveActivity("NEW_ACC:" + currentUser.getUsername() + ":" + accNum + ":" + currentUser.getFullName());

                    // JDBC — save account to database
                    DatabaseHandler.saveAccount(currentUser.getUsername(), accNum, currentUser.getFullName());

                    System.out.println(" Account opened successfully AND your account number is : " + accNum);
                } else {
                    System.out.println(" You already have an account.");
                }
                break;

            case 2: // Balance Report
                if (acc != null) printReport(currentUser.getUsername(), acc);
                else System.out.println(" No account found.");
                break;

            case 3: // Deposit
                if (acc != null) {
                    double amt = getSafeDouble("Amount: ");
                    transService.deposit(acc, amt);
                    acc.addTransaction("DEPOSIT", amt);

                    // FILE I/O — log deposit to text file
                    FileHandler.saveActivity("TRANS:" + currentUser.getUsername() + ":DEP:" + amt);

                    // JDBC — save transaction to database
                    DatabaseHandler.saveTransaction(currentUser.getUsername(), "DEPOSIT", amt);

                    System.out.println(" Deposit successful. New Balance: $" + acc.getBalance());
                } else {
                    System.out.println(" No account found.");
                }
                break;

            case 4: // Fund Transfer
                if (acc != null) {
                    System.out.print("Target Username: ");
                    String target = scanner.nextLine();
                    Account toAcc = accountService.getAccount(target);
                    double tAmt = getSafeDouble("Transfer Amount: ");
                    if (toAcc != null && acc.getBalance() >= tAmt) {
                        acc.setBalance(acc.getBalance() - tAmt);
                        toAcc.setBalance(toAcc.getBalance() + tAmt);
                        acc.addTransaction("TRF TO " + target, tAmt);
                        toAcc.addTransaction("TRF FROM " + currentUser.getUsername(), tAmt);

                        // FILE I/O — log transfer to text file
                        FileHandler.saveActivity("TRANS:" + currentUser.getUsername() + ":TRF_OUT:" + tAmt);
                        FileHandler.saveActivity("TRANS:" + target + ":TRF_IN:" + tAmt);

                        // JDBC — save both sides of transfer to database
                        DatabaseHandler.saveTransaction(currentUser.getUsername(), "TRANSFER OUT to " + target, tAmt);
                        DatabaseHandler.saveTransaction(target, "TRANSFER IN from " + currentUser.getUsername(), tAmt);

                        System.out.println("✔ Transfer Complete.");
                    } else {
                        System.out.println("❌ Transfer Failed. Insufficient balance or invalid target.");
                    }
                }
                break;

            case 5: // Loan EMI Calculator
                if (acc != null) {
                    double p = getSafeDouble("Loan Amount: ");
                    double r = 10.5; // Annual Rate
                    int t = getSafeInt("Duration (Months): ");
                    double emi = loanService.calculateEMI(p, r, t);
                    System.out.printf("Calculated Monthly EMI: $%.2f%n", emi);
                }
                break;

            case 6: // Mini Statement
                if (acc != null) {
                    showMiniStatement(acc);
                    // JDBC — also show last 5 from database
                    System.out.println("\n--- DB TRANSACTION HISTORY ---");
                    DatabaseHandler.printTransactions(currentUser.getUsername());
                }
                break;

            case 7: // Logout
                FileHandler.saveActivity("LOGOUT:" + currentUser.getUsername());
                return false;
        }
        return true;
    }

    // ─────────────────────────────────────────────
    //  ADMIN MENU
    // ─────────────────────────────────────────────
    private static boolean adminMenu() {
        System.out.println("\n--- ADMIN DASHBOARD ---");
        System.out.println("1. View All Transactions (DB)");
        System.out.println("2. System Summary");
        System.out.println("3. View Activity Log (File)");
        System.out.println("4. Logout");
        int choice = getSafeInt("Selection: ");

        switch (choice) {
            case 1:
                // JDBC — admin views all transactions from database
                System.out.println("\n--- ALL TRANSACTIONS FROM DATABASE ---");
                DatabaseHandler.printAllTransactions();
                break;
            case 2:
                System.out.println("Total Registered Users: " + users.size());
                break;
            case 3:
                // FILE I/O — admin reads raw activity log
                System.out.println("\n--- ACTIVITY LOG (bank_data.txt) ---");
                List<String> logs = FileHandler.loadAllActivities();
                for (String log : logs) System.out.println(log);
                break;
            case 4:
                return false;
        }
        return true;
    }

    // ─────────────────────────────────────────────
    //  HELPERS
    // ─────────────────────────────────────────────
    private static void showCustomerMenu() {
        System.out.println("\n--- BANKING MENU ---");
        System.out.println("1. Open Account");
        System.out.println("2. Official Statement");
        System.out.println("3. Deposit");
        System.out.println("4. Fund Transfer");
        System.out.println("5. Loan EMI Calculator");
        System.out.println("6. Mini Statement (Last 5)");
        System.out.println("7. Logout");
    }

    private static void showMiniStatement(Account acc) {
        List<Transaction> list = acc.getTransactions();
        int start = Math.max(0, list.size() - 5);
        System.out.println("\n--- MINI STATEMENT (In-Memory) ---");
        for (int i = start; i < list.size(); i++) {
            System.out.println(list.get(i));
        }
    }

    private static void setupInitialData() {
        // ── Fixed Admin credentials ──────────────────────────
        // USERNAME : admin
        // PASSWORD : admin123
        // To change password, edit "admin123" below only.
        users.put("admin", new User("admin", PasswordHasher.hashPassword("admin123"), "System Admin", "ADMIN"));

        // Default test customer
        users.put("hadi", new User("hadi", PasswordHasher.hashPassword("hadi234"), "Hafsa", "CUSTOMER"));

        // FILE I/O — load saved users from users.txt
        List<String> savedUsers = FileHandler.loadAllUsers();
        for (String u : savedUsers) {
            String[] parts = u.split(":");
            if (parts.length == 4 && !users.containsKey(parts[0])) {
                users.put(parts[0], new User(parts[0], parts[1], parts[2], parts[3]));
            }
        }

        loadSystemData();
    }

    private static void loadSystemData() {
        // FILE I/O — replay activity log to rebuild in-memory state
        List<String> logs = FileHandler.loadAllActivities();
        for (String log : logs) {
            String[] p = log.split(":");
            try {
                if (p[0].equals("NEW_ACC")) {
                    accountService.createAccount(p[1], p[2], p[3], "n/a");
                } else if (p[0].equals("TRANS")) {
                    Account a = accountService.getAccount(p[1]);
                    if (a != null) {
                        double val = Double.parseDouble(p[3]);
                        if (p[2].equals("DEP"))     a.setBalance(a.getBalance() + val);
                        if (p[2].equals("WITH"))    a.setBalance(a.getBalance() - val);
                        if (p[2].equals("TRF_OUT")) a.setBalance(a.getBalance() - val);
                        if (p[2].equals("TRF_IN"))  a.setBalance(a.getBalance() + val);
                        a.addTransaction(p[2], val);
                    }
                }
            } catch (Exception e) { /* skip malformed lines */ }
        }
    }

    private static void printReport(String user, Account acc) {
        String date = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
        System.out.println("\n====================================================");
        System.out.println("             OFFICIAL BANK STATEMENT                ");
        System.out.println("====================================================");
        System.out.printf(" DATE: %-20s | STATUS: %s%n", date, acc.getStatus());
        System.out.println("----------------------------------------------------");
        System.out.printf(" HOLDER: %-20s | USER ID: %s%n", acc.getFullName().toUpperCase(), user.toUpperCase());
        System.out.printf(" ACC #:  %-20s | TYPE:    SAVINGS%n", acc.getMaskedAccountNumber());
        System.out.println("----------------------------------------------------");
        System.out.printf(" CURRENT BALANCE:    $%-15.2f%n", acc.getBalance());
        System.out.println("====================================================\n");
    }

    private static int getSafeInt(String prompt) {
        while (true) {
            try {
                System.out.print(prompt);
                int val = scanner.nextInt();
                scanner.nextLine();
                return val;
            } catch (Exception e) {
                System.out.println("Invalid input.");
                scanner.nextLine();
            }
        }
    }

    private static double getSafeDouble(String prompt) {
        while (true) {
            try {
                System.out.print(prompt);
                double val = scanner.nextDouble();
                scanner.nextLine();
                if (val <= 0) throw new Exception();
                return val;
            } catch (Exception e) {
                System.out.println("Invalid amount.");
                scanner.nextLine();
            }
        }
    }
}