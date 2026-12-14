package com.kuveru.extraflags.database;

import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
import java.sql.*;

public final class DatabaseManager {
    private final JavaPlugin plugin;
    private Connection connection;
    public DatabaseManager(JavaPlugin plugin){ this.plugin = plugin; }
    public synchronized void open() throws SQLException {
        File file = new File(plugin.getDataFolder(), "data.db");
        plugin.getDataFolder().mkdirs();
        connection = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
        try (Statement st = connection.createStatement()) {
            st.executeUpdate("PRAGMA journal_mode=WAL");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS rewards (id INTEGER PRIMARY KEY AUTOINCREMENT, winner TEXT NOT NULL, loser TEXT NOT NULL, item BLOB NOT NULL, created_at INTEGER NOT NULL)");
            st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_rewards_winner ON rewards(winner)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS history (id INTEGER PRIMARY KEY AUTOINCREMENT, winner TEXT NOT NULL, loser TEXT NOT NULL, created_at INTEGER NOT NULL)");
        }
    }
    public synchronized Connection connection(){ return connection; }
    public synchronized void close(){ try { if(connection != null) connection.close(); } catch(SQLException ignored){} }
}
