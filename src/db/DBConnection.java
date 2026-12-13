package db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class DBConnection {
    private static final String HOST = System.getenv().getOrDefault("TYMPAY_DB_HOST", "localhost:3306");
    private static final String USER = System.getenv().getOrDefault("TYMPAY_DB_USER", "root");
    private static final String PASSWORD = System.getenv().getOrDefault("TYMPAY_DB_PASSWORD", "root");
    private static final String URL = "jdbc:mysql://" + HOST + "/tympay_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Manila";
    private DBConnection() { }
    public static String getServerUrl() {
        return "jdbc:mysql://" + HOST + "/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Manila";
    }
    public static String getDatabaseUser() { return USER; }
    public static String getDatabasePassword() { return PASSWORD; }
    public static Connection getConnection() throws SQLException { return DriverManager.getConnection(URL, USER, PASSWORD); }
    
    public static void main(String[] args) {
        try (Connection conn = getConnection()) {
            System.out.println("Connected to database!");
        } catch (SQLException e) {
            System.out.println("Connection failed: " + e.getMessage());
        }
    }
}
