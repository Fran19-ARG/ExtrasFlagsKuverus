
package com.kuveru.extraflags.database;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public final class DatabaseManager {

    private final JavaPlugin plugin;

    private File databaseFile;
    private boolean opened = false;

    public DatabaseManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Inicializa SQLite y crea las tablas necesarias.
     */
    public synchronized void open() throws SQLException {

        if (opened) {
            return;
        }

        if (!plugin.getDataFolder().exists()
                && !plugin.getDataFolder().mkdirs()) {
            throw new SQLException(
                    "No se pudo crear la carpeta de datos del plugin."
            );
        }

        databaseFile = new File(
                plugin.getDataFolder(),
                "data.db"
        );

        try (Connection connection = DriverManager.getConnection(
                "jdbc:sqlite:" + databaseFile.getAbsolutePath()
        )) {

            try (Statement statement = connection.createStatement()) {

                statement.execute("PRAGMA journal_mode=WAL");
                statement.execute("PRAGMA busy_timeout=5000");
                statement.execute("PRAGMA foreign_keys=ON");

                statement.executeUpdate(
                        "CREATE TABLE IF NOT EXISTS rewards (" +
                                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                                "winner TEXT NOT NULL, " +
                                "loser TEXT NOT NULL, " +
                                "item BLOB NOT NULL, " +
                                "created_at INTEGER NOT NULL" +
                                ")"
                );

                statement.executeUpdate(
                        "CREATE INDEX IF NOT EXISTS idx_rewards_winner " +
                                "ON rewards(winner)"
                );

                statement.executeUpdate(
                        "CREATE TABLE IF NOT EXISTS history (" +
                                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                                "winner TEXT NOT NULL, " +
                                "loser TEXT NOT NULL, " +
                                "created_at INTEGER NOT NULL" +
                                ")"
                );
            }
        }

        opened = true;

        plugin.getLogger().info(
                "Base de datos SQLite inicializada correctamente: "
                        + databaseFile.getName()
        );
    }


    public synchronized Connection connection() throws SQLException {

        if (!opened || databaseFile == null) {
            throw new SQLException(
                    "La base de datos no está inicializada."
            );
        }

        Connection connection = DriverManager.getConnection(
                "jdbc:sqlite:" + databaseFile.getAbsolutePath()
        );

        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA busy_timeout=5000");
            statement.execute("PRAGMA foreign_keys=ON");
        } catch (SQLException exception) {
            connection.close();
            throw exception;
        }

        return connection;
    }


    public synchronized void close() {

        opened = false;

        plugin.getLogger().info(
                "Acceso a SQLite cerrado correctamente."
        );
    }
}
