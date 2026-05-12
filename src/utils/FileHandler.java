package utils;

import java.io.*;
import java.util.*;

public class FileHandler {

    // ── File names ───────────────────────────────────────
    private static final String ACTIVITY_FILE = "bank_data.txt";
    private static final String USERS_FILE    = "users.txt";

    // ════════════════════════════════════════════════════
    //  ACTIVITY LOG  (bank_data.txt)
    //  Saves every login, deposit, transfer, etc.
    // ════════════════════════════════════════════════════

    /** Appends one activity line to bank_data.txt */
    public static void saveActivity(String log) {
        try (PrintWriter out = new PrintWriter(new FileWriter(ACTIVITY_FILE, true))) {
            out.println(log);
        } catch (IOException e) {
            System.err.println("File Error (saveActivity): " + e.getMessage());
        }
    }

    /** Reads all lines from bank_data.txt and returns them as a list */
    public static List<String> loadAllActivities() {
        List<String> activities = new ArrayList<>();
        File file = new File(ACTIVITY_FILE);
        if (!file.exists()) return activities;

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                activities.add(line);
            }
        } catch (IOException e) {
            System.err.println("File Error (loadAllActivities): " + e.getMessage());
        }
        return activities;
    }

    // ════════════════════════════════════════════════════
    //  USER PERSISTENCE  (users.txt)
    //  Saves registered customers so they survive restart.
    //  Format per line:  username:hashedPassword:fullName:role
    // ════════════════════════════════════════════════════

    /** Saves a user record to users.txt (appends) */
    public static void saveUser(String username, String hashedPassword, String fullName, String role) {
        try (PrintWriter out = new PrintWriter(new FileWriter(USERS_FILE, true))) {
            out.println(username + ":" + hashedPassword + ":" + fullName + ":" + role);
        } catch (IOException e) {
            System.err.println("File Error (saveUser): " + e.getMessage());
        }
    }

    /** Reads all user records from users.txt */
    public static List<String> loadAllUsers() {
        List<String> users = new ArrayList<>();
        File file = new File(USERS_FILE);
        if (!file.exists()) return users;

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (!line.trim().isEmpty()) users.add(line);
            }
        } catch (IOException e) {
            System.err.println("File Error (loadAllUsers): " + e.getMessage());
        }
        return users;
    }
}