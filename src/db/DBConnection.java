package db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

//  For handling the connection to the MySQL database.

public class DBConnection {

    private static final String URL = "jdbc:mysql://127.0.0.1:3306/tympay_db";
    private static final String USER = "root";
    private static final String PASSWORD = "Jenniekim_1234";

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    public static void main(String[] args) {
        try (Connection conn = getConnection()) {
            System.out.println("Connected to database!");
        } catch (SQLException e) {
            System.out.println("Connection failed: " + e.getMessage());
        }
    }
}
