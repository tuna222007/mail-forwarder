package db;

import java.nio.file.*;
import java.sql.*;

public class Database implements AutoCloseable {
    private final Connection connection;

    public Database(String file) throws Exception {
        Path p = Path.of(file);
        if (p.getParent() != null)
            Files.createDirectories(p.getParent());
        connection = DriverManager.getConnection("jdbc:sqlite:" + p.toAbsolutePath());
        try (Statement st = connection.createStatement()) {
            st.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS processed (message_id TEXT PRIMARY KEY, classification TEXT NOT NULL, processed_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
        }
    }

    public boolean isProcessed(String id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT 1 FROM processed WHERE message_id=?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void markProcessed(String id, String classification) throws SQLException {
        try (PreparedStatement ps = connection
                .prepareStatement("INSERT OR IGNORE INTO processed(message_id,classification) VALUES(?,?)")) {
            ps.setString(1, id);
            ps.setString(2, classification);
            ps.executeUpdate();
        }
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }
}
