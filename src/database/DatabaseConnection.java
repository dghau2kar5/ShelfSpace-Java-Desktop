package database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class DatabaseConnection {
    private static final String DATABASE_NAME = "quanly_thuvien";

    private DatabaseConnection() {
    }

    public static Connection getConnection() throws SQLException {
        String host = valueOrDefault("QLTV_DB_HOST", "localhost");
        String port = valueOrDefault("QLTV_DB_PORT", "3306");
        String user = valueOrDefault("QLTV_DB_USER", "root");
        String password = System.getenv("QLTV_DB_PASSWORD");

        if (password == null) {
            password = "";
        }

        String url = "jdbc:mariadb://" + host + ":" + port + "/" + DATABASE_NAME;

        return DriverManager.getConnection(url, user, password);
    }

    private static String valueOrDefault(String variableName, String defaultValue) {
        String value = System.getenv(variableName);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}