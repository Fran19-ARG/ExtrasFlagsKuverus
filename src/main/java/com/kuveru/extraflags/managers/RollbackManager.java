
package com.kuveru.extraflags.managers;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import com.kuveru.extraflags.database.DatabaseManager;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.sql.*;
import java.util.*;

public final class RollbackManager {

    private final ExtraFlagsKuveru plugin;
    private final DatabaseManager database;

    public RollbackManager(ExtraFlagsKuveru plugin, DatabaseManager database)
            throws SQLException {
        this.plugin = plugin;
        this.database = database;
        createTables();
    }

    // =====================================================
    // BASE DE DATOS Y MIGRACIONES
    // =====================================================

    private void createTables() throws SQLException {
        try (Connection connection = database.connection();
             Statement statement = connection.createStatement()) {

            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS rollback_backups (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    player_uuid TEXT NOT NULL,
                    player_name TEXT NOT NULL,
                    reason TEXT NOT NULL,
                    world TEXT,
                    x DOUBLE,
                    y DOUBLE,
                    z DOUBLE,
                    yaw FLOAT,
                    pitch FLOAT,
                    created_at INTEGER NOT NULL,
                    inventory BLOB,
                    armor BLOB,
                    offhand BLOB,
                    level INTEGER DEFAULT 0,
                    exp FLOAT DEFAULT 0,
                    total_exp INTEGER DEFAULT 0
                )
            """);

            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS rollback_deaths (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    player_uuid TEXT NOT NULL,
                    player_name TEXT NOT NULL,
                    world TEXT,
                    x DOUBLE,
                    y DOUBLE,
                    z DOUBLE,
                    yaw FLOAT,
                    pitch FLOAT,
                    cause TEXT,
                    attacker_uuid TEXT,
                    attacker_name TEXT,
                    backup_id INTEGER,
                    created_at INTEGER NOT NULL
                )
            """);

            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS rollback_restore_log (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    player_uuid TEXT NOT NULL,
                    player_name TEXT NOT NULL,
                    admin_uuid TEXT NOT NULL,
                    admin_name TEXT NOT NULL,
                    backup_id INTEGER NOT NULL,
                    created_at INTEGER NOT NULL
                )
            """);

            statement.executeUpdate("""
                CREATE INDEX IF NOT EXISTS idx_rollback_player
                ON rollback_backups(player_uuid)
            """);

            statement.executeUpdate("""
                CREATE INDEX IF NOT EXISTS idx_rollback_deaths
                ON rollback_deaths(player_uuid)
            """);
        }

        addColumn("rollback_backups", "x", "DOUBLE");
        addColumn("rollback_backups", "y", "DOUBLE");
        addColumn("rollback_backups", "z", "DOUBLE");
        addColumn("rollback_backups", "yaw", "FLOAT");
        addColumn("rollback_backups", "pitch", "FLOAT");

        addColumn("rollback_deaths", "x", "DOUBLE");
        addColumn("rollback_deaths", "y", "DOUBLE");
        addColumn("rollback_deaths", "z", "DOUBLE");
        addColumn("rollback_deaths", "yaw", "FLOAT");
        addColumn("rollback_deaths", "pitch", "FLOAT");
    }

    private void addColumn(String table, String column, String type)
            throws SQLException {

        try (Connection connection = database.connection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "PRAGMA table_info(" + table + ")")) {

            while (result.next()) {
                if (column.equalsIgnoreCase(result.getString("name"))) {
                    return;
                }
            }
        }

        try (Connection connection = database.connection();
             Statement statement = connection.createStatement()) {

            statement.executeUpdate(
                    "ALTER TABLE " + table + " ADD COLUMN " + column + " " + type
            );
        }
    }

    // =====================================================
    // GUARDAR BACKUP
    // =====================================================

    public long saveBackup(Player player, String reason) throws Exception {

        if (!plugin.getConfig().getBoolean("rollback.enabled", true)) {
            return -1;
        }

        Location location = player.getLocation();

        String sql = """
            INSERT INTO rollback_backups (
                player_uuid, player_name, reason,
                world, x, y, z, yaw, pitch,
                created_at, inventory, armor, offhand,
                level, exp, total_exp
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """;

        try (Connection connection = database.connection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            statement.setString(1, player.getUniqueId().toString());
            statement.setString(2, player.getName());
            statement.setString(3, reason);
            statement.setString(4, location.getWorld().getName());
            statement.setDouble(5, location.getX());
            statement.setDouble(6, location.getY());
            statement.setDouble(7, location.getZ());
            statement.setFloat(8, location.getYaw());
            statement.setFloat(9, location.getPitch());
            statement.setLong(10, System.currentTimeMillis());

            statement.setBytes(11, serialize(
                    player.getInventory().getStorageContents()));

            statement.setBytes(12, serialize(
                    player.getInventory().getArmorContents()));

            statement.setBytes(13, serialize(
                    new ItemStack[]{
                            player.getInventory().getItemInOffHand()
                    }));

            statement.setInt(14, player.getLevel());
            statement.setFloat(15, player.getExp());
            statement.setInt(16, player.getTotalExperience());

            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }

        throw new SQLException("No se pudo obtener el ID del backup.");
    }

    // =====================================================
    // REGISTRAR MUERTE
    // =====================================================

    public void saveDeath(
            Player player,
            String cause,
            Player attacker,
            long backupId
    ) throws SQLException {

        Location location = player.getLocation();

        String sql = """
            INSERT INTO rollback_deaths (
                player_uuid, player_name,
                world, x, y, z, yaw, pitch,
                cause, attacker_uuid, attacker_name,
                backup_id, created_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """;

        try (Connection connection = database.connection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, player.getUniqueId().toString());
            statement.setString(2, player.getName());
            statement.setString(3, location.getWorld().getName());
            statement.setDouble(4, location.getX());
            statement.setDouble(5, location.getY());
            statement.setDouble(6, location.getZ());
            statement.setFloat(7, location.getYaw());
            statement.setFloat(8, location.getPitch());
            statement.setString(9, normalizeCause(cause));

            if (attacker != null) {
                statement.setString(10, attacker.getUniqueId().toString());
                statement.setString(11, attacker.getName());
            } else {
                statement.setNull(10, Types.VARCHAR);
                statement.setNull(11, Types.VARCHAR);
            }

            if (backupId > 0) {
                statement.setLong(12, backupId);
            } else {
                statement.setNull(12, Types.INTEGER);
            }

            statement.setLong(13, System.currentTimeMillis());
            statement.executeUpdate();
        }
    }

    private String normalizeCause(String cause) {
        if (cause == null || cause.isBlank()) {
            return "MAGIC";
        }

        return cause;
    }

    // =====================================================
    // HISTORIAL DE BACKUPS
    // =====================================================

    public List<BackupInfo> getBackups(UUID uuid) throws SQLException {

        List<BackupInfo> backups = new ArrayList<>();

        String sql = """
            SELECT id, player_name, reason, world, created_at
            FROM rollback_backups
            WHERE player_uuid = ?
            ORDER BY created_at DESC
        """;

        try (Connection connection = database.connection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, uuid.toString());

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    backups.add(new BackupInfo(
                            result.getLong("id"),
                            result.getString("player_name"),
                            result.getString("reason"),
                            result.getString("world"),
                            result.getLong("created_at")
                    ));
                }
            }
        }

        return backups;
    }

    // =====================================================
    // HISTORIAL DE MUERTES
    // =====================================================

    public List<DeathInfo> getDeaths(UUID uuid) throws SQLException {

        List<DeathInfo> deaths = new ArrayList<>();

        String sql = """
            SELECT *
            FROM rollback_deaths
            WHERE player_uuid = ?
            ORDER BY created_at DESC
        """;

        try (Connection connection = database.connection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, uuid.toString());

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    deaths.add(new DeathInfo(
                            result.getLong("id"),
                            result.getString("player_name"),
                            result.getString("world"),
                            result.getString("cause"),
                            result.getString("attacker_name"),
                            result.getLong("backup_id"),
                            result.getLong("created_at"),
                            result.getDouble("x"),
                            result.getDouble("y"),
                            result.getDouble("z"),
                            result.getFloat("yaw"),
                            result.getFloat("pitch")
                    ));
                }
            }
        }

        return deaths;
    }

    public int getDeathCount(UUID uuid) throws SQLException {

        try (Connection connection = database.connection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM rollback_deaths WHERE player_uuid = ?")) {

            statement.setString(1, uuid.toString());

            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getInt(1) : 0;
            }
        }
    }

    // =====================================================
    // JUGADORES REGISTRADOS
    // =====================================================

    public List<PlayerInfo> getRegisteredPlayers() throws SQLException {

        List<PlayerInfo> players = new ArrayList<>();

        String sql = """
            SELECT player_uuid, player_name, MAX(created_at) AS last_backup
            FROM rollback_backups
            GROUP BY player_uuid
            ORDER BY last_backup DESC
        """;

        try (Connection connection = database.connection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {
                players.add(new PlayerInfo(
                        UUID.fromString(result.getString("player_uuid")),
                        result.getString("player_name"),
                        result.getLong("last_backup")
                ));
            }
        }

        return players;
    }

    // =====================================================
    // CONTENIDO DE UN BACKUP
    // =====================================================

    public InventorySnapshot getBackupContents(long backupId)
            throws Exception {

        String sql = """
            SELECT inventory, armor, offhand, level, exp, total_exp
            FROM rollback_backups
            WHERE id = ?
        """;

        try (Connection connection = database.connection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, backupId);

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }

                return new InventorySnapshot(
                        deserialize(result.getBytes("inventory")),
                        deserialize(result.getBytes("armor")),
                        deserialize(result.getBytes("offhand")),
                        result.getInt("level"),
                        result.getFloat("exp"),
                        result.getInt("total_exp")
                );
            }
        }
    }

    // =====================================================
    // RESTAURAR BACKUP
    // =====================================================

    public boolean restore(
            Player admin,
            Player target,
            long backupId
    ) throws Exception {

        if (!plugin.getConfig().getBoolean(
                "rollback.restore.replace-inventory", true)) {
            return false;
        }

        InventorySnapshot snapshot = getBackupContents(backupId);

        if (snapshot == null) {
            return false;
        }

        target.getInventory().clear();
        target.getInventory().setStorageContents(snapshot.inventory());
        target.getInventory().setArmorContents(snapshot.armor());

        ItemStack[] offhand = snapshot.offhand();

        target.getInventory().setItemInOffHand(
                offhand != null && offhand.length > 0 ? offhand[0] : null
        );

        target.setLevel(snapshot.level());
        target.setExp(snapshot.exp());
        target.setTotalExperience(snapshot.totalExp());

        target.updateInventory();

        if (plugin.getConfig().getBoolean(
                "rollback.restore.log-admin", true)) {
            logRestore(admin, target, backupId);
        }

        return true;
    }

    private void logRestore(Player admin, Player target, long backupId)
            throws SQLException {

        String sql = """
            INSERT INTO rollback_restore_log (
                player_uuid, player_name,
                admin_uuid, admin_name,
                backup_id, created_at
            ) VALUES (?, ?, ?, ?, ?, ?)
        """;

        try (Connection connection = database.connection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, target.getUniqueId().toString());
            statement.setString(2, target.getName());
            statement.setString(3, admin.getUniqueId().toString());
            statement.setString(4, admin.getName());
            statement.setLong(5, backupId);
            statement.setLong(6, System.currentTimeMillis());

            statement.executeUpdate();
        }
    }

    // =====================================================
    // TELETRANSPORTE A UNA MUERTE
    // =====================================================

    public boolean teleportToDeath(Player player, DeathInfo death) {

        if (player == null || death == null) {
            return false;
        }

        if (!plugin.getConfig().getBoolean(
                "rollback.teleport.enabled", true)) {
            return false;
        }

        if (plugin.getConfig().getBoolean(
                "rollback.teleport.require-permission", true)
                && !player.hasPermission(
                        "extraflagskuveru.rollback.teleport")) {
            return false;
        }

        if (death.world() == null || death.world().isBlank()) {
            return false;
        }

        World world = plugin.getServer().getWorld(death.world());

        if (world == null) {
            return false;
        }

        Location location = new Location(
                world,
                death.x(),
                death.y(),
                death.z(),
                death.yaw(),
                death.pitch()
        );

        return player.teleport(location);
    }

    // =====================================================
    // SERIALIZACIÓN DE OBJETOS
    // =====================================================

    private byte[] serialize(ItemStack[] items) throws Exception {

        ByteArrayOutputStream output = new ByteArrayOutputStream();

        try (BukkitObjectOutputStream data =
                     new BukkitObjectOutputStream(output)) {
            data.writeObject(items);
        }

        return output.toByteArray();
    }

    private ItemStack[] deserialize(byte[] bytes) throws Exception {

        if (bytes == null || bytes.length == 0) {
            return new ItemStack[0];
        }

        try (BukkitObjectInputStream input =
                     new BukkitObjectInputStream(
                             new ByteArrayInputStream(bytes))) {

            Object object = input.readObject();

            if (object instanceof ItemStack[] items) {
                return items;
            }
        }

        return new ItemStack[0];
    }

    // =====================================================
    // MODELOS
    // =====================================================

    public record BackupInfo(
            long id,
            String playerName,
            String reason,
            String world,
            long createdAt
    ) {}

    public record DeathInfo(
            long id,
            String playerName,
            String world,
            String cause,
            String attackerName,
            long backupId,
            long createdAt,
            double x,
            double y,
            double z,
            float yaw,
            float pitch
    ) {}

    public record PlayerInfo(
            UUID uuid,
            String name,
            long lastBackup
    ) {}

    public record InventorySnapshot(
            ItemStack[] inventory,
            ItemStack[] armor,
            ItemStack[] offhand,
            int level,
            float exp,
            int totalExp
    ) {}
}
