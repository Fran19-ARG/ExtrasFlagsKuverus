
package com.kuveru.extraflags.managers;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import com.kuveru.extraflags.database.DatabaseManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class RollbackManager {

    private final ExtraFlagsKuveru plugin;
    private final DatabaseManager database;

    public RollbackManager(ExtraFlagsKuveru plugin, DatabaseManager database)
            throws Exception {
        this.plugin = plugin;
        this.database = database;
        createTables();
    }

    private void createTables() throws Exception {
        try (Connection connection = database.connection();
             Statement statement = connection.createStatement()) {

            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS rollback_backups (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    player_uuid TEXT NOT NULL,
                    player_name TEXT NOT NULL,
                    reason TEXT NOT NULL,
                    world TEXT NOT NULL,
                    created_at INTEGER NOT NULL,
                    inventory BLOB NOT NULL,
                    armor BLOB NOT NULL,
                    offhand BLOB,
                    level INTEGER NOT NULL,
                    exp REAL NOT NULL,
                    total_exp INTEGER NOT NULL
                )
            """);

            statement.executeUpdate("""
                CREATE INDEX IF NOT EXISTS idx_rollback_player
                ON rollback_backups(player_uuid, created_at DESC)
            """);

            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS rollback_deaths (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    player_uuid TEXT NOT NULL,
                    player_name TEXT NOT NULL,
                    world TEXT NOT NULL,
                    cause TEXT NOT NULL,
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
        }
    }

    public long saveBackup(Player player, String reason) throws Exception {
        ItemStack[] inventory = cloneItems(player.getInventory().getStorageContents());
        ItemStack[] armor = cloneItems(player.getInventory().getArmorContents());
        ItemStack[] offhand = new ItemStack[]{
            cloneItem(player.getInventory().getItemInOffHand())
        };

        String sql = """
            INSERT INTO rollback_backups
            (player_uuid, player_name, reason, world, created_at,
             inventory, armor, offhand, level, exp, total_exp)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """;

        try (Connection connection = database.connection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            statement.setString(1, player.getUniqueId().toString());
            statement.setString(2, player.getName());
            statement.setString(3, reason);
            statement.setString(4, player.getWorld().getName());
            statement.setLong(5, System.currentTimeMillis());
            statement.setBytes(6, serialize(inventory));
            statement.setBytes(7, serialize(armor));
            statement.setBytes(8, serialize(offhand));
            statement.setInt(9, player.getLevel());
            statement.setFloat(10, player.getExp());
            statement.setInt(11, player.getTotalExperience());

            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) return keys.getLong(1);
            }
        }

        return -1;
    }

    public void saveDeath(Player player, String cause, Player attacker,
                          long backupId) throws Exception {
        String sql = """
            INSERT INTO rollback_deaths
            (player_uuid, player_name, world, cause,
             attacker_uuid, attacker_name, backup_id, created_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
        """;

        try (Connection connection = database.connection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, player.getUniqueId().toString());
            statement.setString(2, player.getName());
            statement.setString(3, player.getWorld().getName());
            statement.setString(4, cause);

            statement.setString(5,
                    attacker == null ? null : attacker.getUniqueId().toString());
            statement.setString(6,
                    attacker == null ? null : attacker.getName());

            if (backupId > 0) statement.setLong(7, backupId);
            else statement.setNull(7, java.sql.Types.INTEGER);

            statement.setLong(8, System.currentTimeMillis());
            statement.executeUpdate();
        }
    }

    public List<BackupInfo> getBackups(UUID playerId) throws Exception {
        List<BackupInfo> result = new ArrayList<>();

        try (Connection connection = database.connection();
             PreparedStatement statement = connection.prepareStatement("""
                SELECT id, player_name, reason, world, created_at
                FROM rollback_backups
                WHERE player_uuid = ?
                ORDER BY created_at DESC
             """)) {

            statement.setString(1, playerId.toString());

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    result.add(new BackupInfo(
                        rs.getLong("id"),
                        rs.getString("player_name"),
                        rs.getString("reason"),
                        rs.getString("world"),
                        rs.getLong("created_at")
                    ));
                }
            }
        }

        return result;
    }

    public List<DeathInfo> getDeaths(UUID playerId) throws Exception {
        List<DeathInfo> result = new ArrayList<>();

        try (Connection connection = database.connection();
             PreparedStatement statement = connection.prepareStatement("""
                SELECT id, player_name, world, cause,
                       attacker_name, backup_id, created_at
                FROM rollback_deaths
                WHERE player_uuid = ?
                ORDER BY created_at DESC
             """)) {

            statement.setString(1, playerId.toString());

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    result.add(new DeathInfo(
                        rs.getLong("id"),
                        rs.getString("player_name"),
                        rs.getString("world"),
                        rs.getString("cause"),
                        rs.getString("attacker_name"),
                        rs.getLong("backup_id"),
                        rs.getLong("created_at")
                    ));
                }
            }
        }

        return result;
    }

    public boolean restore(Player admin, Player target, long backupId)
            throws Exception {

        try (Connection connection = database.connection();
             PreparedStatement statement = connection.prepareStatement("""
                SELECT * FROM rollback_backups
                WHERE id = ? AND player_uuid = ?
             """)) {

            statement.setLong(1, backupId);
            statement.setString(2, target.getUniqueId().toString());

            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) return false;

                ItemStack[] inventory = deserialize(rs.getBytes("inventory"));
                ItemStack[] armor = deserialize(rs.getBytes("armor"));
                ItemStack[] offhand = deserialize(rs.getBytes("offhand"));

                target.getInventory().setStorageContents(inventory);
                target.getInventory().setArmorContents(armor);

                target.getInventory().setItemInOffHand(
                    offhand.length > 0 && offhand[0] != null
                        ? offhand[0] : null
                );

                target.setLevel(rs.getInt("level"));
                target.setExp(rs.getFloat("exp"));
                target.setTotalExperience(rs.getInt("total_exp"));

                try (PreparedStatement log = connection.prepareStatement("""
                    INSERT INTO rollback_restore_log
                    (player_uuid, player_name, admin_uuid,
                     admin_name, backup_id, created_at)
                    VALUES (?, ?, ?, ?, ?, ?)
                """)) {
                    log.setString(1, target.getUniqueId().toString());
                    log.setString(2, target.getName());
                    log.setString(3, admin.getUniqueId().toString());
                    log.setString(4, admin.getName());
                    log.setLong(5, backupId);
                    log.setLong(6, System.currentTimeMillis());
                    log.executeUpdate();
                }

                target.updateInventory();
                admin.sendMessage("§dRollback §8» §aBackup restaurado correctamente.");
                target.sendMessage("§dKuveru §8» §eUn administrador restauró tu inventario.");

                return true;
            }
        }
    }

    public List<PlayerInfo> getRegisteredPlayers() throws Exception {
        List<PlayerInfo> result = new ArrayList<>();

        try (Connection connection = database.connection();
             PreparedStatement statement = connection.prepareStatement("""
                SELECT player_uuid, MAX(player_name) AS player_name,
                       MAX(created_at) AS last_backup
                FROM rollback_backups
                GROUP BY player_uuid
                ORDER BY player_name COLLATE NOCASE
             """);
             ResultSet rs = statement.executeQuery()) {

            while (rs.next()) {
                result.add(new PlayerInfo(
                    UUID.fromString(rs.getString("player_uuid")),
                    rs.getString("player_name"),
                    rs.getLong("last_backup")
                ));
            }
        }

        return result;
    }

    private byte[] serialize(ItemStack[] items) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        try (BukkitObjectOutputStream output =
                     new BukkitObjectOutputStream(bytes)) {
            output.writeObject(items);
        }

        return bytes.toByteArray();
    }

    private ItemStack[] deserialize(byte[] data) throws Exception {
        if (data == null) return new ItemStack[0];

        try (BukkitObjectInputStream input =
                     new BukkitObjectInputStream(new ByteArrayInputStream(data))) {
            Object object = input.readObject();
            return object instanceof ItemStack[] items
                    ? items : new ItemStack[0];
        }
    }

    private ItemStack[] cloneItems(ItemStack[] items) {
        ItemStack[] copy = new ItemStack[items.length];

        for (int i = 0; i < items.length; i++) {
            copy[i] = cloneItem(items[i]);
        }

        return copy;
    }

    private ItemStack cloneItem(ItemStack item) {
        return item == null ? null : item.clone();
    }

    public record BackupInfo(
        long id, String playerName, String reason,
        String world, long createdAt
    ) {}

    public record DeathInfo(
        long id, String playerName, String world,
        String cause, String attackerName,
        long backupId, long createdAt
    ) {}

    public record PlayerInfo(
        UUID uuid, String name, long lastBackup
    ) {}
}
