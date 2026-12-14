
package com.kuveru.extraflags.managers;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

public final class RollbackManager {

    private final ExtraFlagsKuveru plugin;
    private final String databaseUrl;

    public RollbackManager(ExtraFlagsKuveru plugin, Object database) throws SQLException {
        this.plugin = plugin;
        this.databaseUrl = "jdbc:sqlite:"
                + plugin.getDataFolder().toPath().resolve("data.db").toAbsolutePath();

        initializeDatabase();
    }

    // =========================================================
    // BASE DE DATOS
    // =========================================================

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(databaseUrl);
    }

    private void initializeDatabase() throws SQLException {
        try (Connection connection = getConnection();
             Statement statement = connection.createStatement()) {

            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS efk_rollback_backups (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    player_uuid TEXT NOT NULL,
                    player_name TEXT NOT NULL,
                    reason TEXT NOT NULL,
                    backup_data BLOB NOT NULL,
                    created_at INTEGER NOT NULL,
                    returned INTEGER NOT NULL DEFAULT 0
                )
            """);

            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS efk_rollback_deaths (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    player_uuid TEXT NOT NULL,
                    player_name TEXT NOT NULL,
                    world TEXT NOT NULL,
                    cause TEXT NOT NULL,
                    attacker_name TEXT,
                    backup_id INTEGER NOT NULL,
                    created_at INTEGER NOT NULL,
                    x REAL NOT NULL,
                    y REAL NOT NULL,
                    z REAL NOT NULL,
                    yaw REAL NOT NULL,
                    pitch REAL NOT NULL
                )
            """);

            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS efk_rollback_restore_log (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    admin_uuid TEXT NOT NULL,
                    admin_name TEXT NOT NULL,
                    target_uuid TEXT NOT NULL,
                    backup_id INTEGER NOT NULL,
                    action TEXT NOT NULL,
                    created_at INTEGER NOT NULL
                )
            """);
        }
    }

    // =========================================================
    // CAPTURA DEL INVENTARIO
    // =========================================================

    /**
     * Captura el inventario inmediatamente.
     * Debe llamarse antes de que Minecraft procese la muerte.
     */
    public BackupSnapshot captureSnapshot(Player player) {
        PlayerInventory inventory = player.getInventory();

        return new BackupSnapshot(
                player.getUniqueId(),
                player.getName(),
                cloneItems(inventory.getStorageContents()),
                cloneItems(inventory.getArmorContents()),
                cloneItem(inventory.getItemInOffHand()),
                player.getLevel(),
                player.getExp(),
                player.getTotalExperience(),
                player.getLocation().clone(),
                System.currentTimeMillis()
        );
    }

    public long saveBackup(Player player, String reason) {
        return saveBackup(captureSnapshot(player), reason);
    }

    public long saveBackup(BackupSnapshot snapshot, String reason) {
        if (snapshot == null) return -1;

        try {
            byte[] serialized = serialize(snapshot.toBackupData());

            try (Connection connection = getConnection();
                 PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO efk_rollback_backups
                    (player_uuid, player_name, reason, backup_data, created_at)
                    VALUES (?, ?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS)) {

                statement.setString(1, snapshot.playerUuid.toString());
                statement.setString(2, snapshot.playerName);
                statement.setString(3, reason);
                statement.setBytes(4, serialized);
                statement.setLong(5, snapshot.createdAt);

                statement.executeUpdate();

                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (keys.next()) return keys.getLong(1);
                }
            }
        } catch (Exception exception) {
            plugin.getLogger().severe(
                    "No se pudo guardar el backup de "
                            + snapshot.playerName + ": "
                            + exception.getMessage()
            );
        }

        return -1;
    }

    // =========================================================
    // HISTORIAL DE MUERTES
    // =========================================================

    /**
     * Guarda el backup y lo vincula con la muerte.
     * El snapshot debe haberse capturado antes de procesar la muerte.
     */
    public long saveDeath(
            BackupSnapshot snapshot,
            String cause,
            Player attacker
    ) {
        if (snapshot == null || snapshot.location == null) return -1;

        long backupId = saveBackup(snapshot, "DEATH");
        if (backupId <= 0) return -1;

        Location location = snapshot.location;

        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO efk_rollback_deaths
                (player_uuid, player_name, world, cause, attacker_name,
                 backup_id, created_at, x, y, z, yaw, pitch)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS)) {

            statement.setString(1, snapshot.playerUuid.toString());
            statement.setString(2, snapshot.playerName);
            statement.setString(3, location.getWorld().getName());
            statement.setString(4, cause);
            statement.setString(5, attacker == null ? null : attacker.getName());
            statement.setLong(6, backupId);
            statement.setLong(7, snapshot.createdAt);
            statement.setDouble(8, location.getX());
            statement.setDouble(9, location.getY());
            statement.setDouble(10, location.getZ());
            statement.setFloat(11, location.getYaw());
            statement.setFloat(12, location.getPitch());

            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) return keys.getLong(1);
            }

        } catch (SQLException exception) {
            plugin.getLogger().severe(
                    "No se pudo guardar la muerte de "
                            + snapshot.playerName + ": "
                            + exception.getMessage()
            );
        }

        return -1;
    }

    // =========================================================
    // CONSULTAR BACKUPS
    // =========================================================

    public List<BackupInfo> getBackups(UUID playerUuid) {
        List<BackupInfo> backups = new ArrayList<>();

        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                SELECT id, player_uuid, player_name, reason, created_at, returned
                FROM efk_rollback_backups
                WHERE player_uuid = ?
                ORDER BY created_at DESC
                """)) {

            statement.setString(1, playerUuid.toString());

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    backups.add(new BackupInfo(
                            result.getLong("id"),
                            UUID.fromString(result.getString("player_uuid")),
                            result.getString("player_name"),
                            result.getString("reason"),
                            result.getLong("created_at"),
                            result.getBoolean("returned")
                    ));
                }
            }

        } catch (SQLException exception) {
            plugin.getLogger().severe(
                    "Error consultando backups: " + exception.getMessage()
            );
        }

        return backups;
    }

    public List<DeathInfo> getDeaths(UUID playerUuid) {
        List<DeathInfo> deaths = new ArrayList<>();

        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                SELECT *
                FROM efk_rollback_deaths
                WHERE player_uuid = ?
                ORDER BY created_at DESC
                """)) {

            statement.setString(1, playerUuid.toString());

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

        } catch (SQLException exception) {
            plugin.getLogger().severe(
                    "Error consultando muertes: " + exception.getMessage()
            );
        }

        return deaths;
    }

    public BackupData getBackupContents(long backupId) {
        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                SELECT backup_data
                FROM efk_rollback_backups
                WHERE id = ?
                """)) {

            statement.setLong(1, backupId);

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;

                byte[] data = result.getBytes("backup_data");
                if (data == null || data.length == 0) return null;

                Object object = deserialize(data);
                if (!(object instanceof BackupData backup)) return null;

                return backup;
            }

        } catch (Exception exception) {
            plugin.getLogger().severe(
                    "No se pudo leer el backup " + backupId + ": "
                            + exception.getMessage()
            );
            return null;
        }
    }

    // =========================================================
    // DEVOLVER OBJETOS SIN REEMPLAZAR EL INVENTARIO
    // =========================================================

    /**
     * Añade los objetos del backup al inventario actual.
     * No limpia ni reemplaza el inventario del jugador.
     */
    public boolean returnObjects(Player target, long backupId) {
        BackupData backup = getBackupContents(backupId);

        if (backup == null || !backup.hasItems()) {
            target.sendMessage("§cNo se pudo devolver el inventario: el backup está vacío o dañado.");
            return false;
        }

        try (Connection connection = getConnection()) {
            connection.setAutoCommit(false);

            try {
                if (isAlreadyReturned(connection, backupId)) {
                    connection.rollback();
                    target.sendMessage("§cLos objetos de este backup ya fueron devueltos.");
                    return false;
                }

                // Se marca dentro de la transacción para impedir dos devoluciones simultáneas.
                try (PreparedStatement update = connection.prepareStatement("""
                    UPDATE efk_rollback_backups
                    SET returned = 1
                    WHERE id = ? AND returned = 0
                    """)) {

                    update.setLong(1, backupId);

                    if (update.executeUpdate() != 1) {
                        connection.rollback();
                        return false;
                    }
                }

                connection.commit();

            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }

        } catch (Exception exception) {
            plugin.getLogger().severe(
                    "No se pudo preparar la devolución: " + exception.getMessage()
            );
            return false;
        }

        // Nunca se vacía el inventario actual.
        for (ItemStack item : backup.storage) {
            giveOrDrop(target, item);
        }

        for (ItemStack item : backup.armor) {
            giveOrDrop(target, item);
        }

        giveOrDrop(target, backup.offhand);

        target.updateInventory();
        return true;
    }

    private boolean isAlreadyReturned(Connection connection, long backupId)
            throws SQLException {

        try (PreparedStatement statement = connection.prepareStatement("""
            SELECT returned
            FROM efk_rollback_backups
            WHERE id = ?
            """)) {

            statement.setLong(1, backupId);

            try (ResultSet result = statement.executeQuery()) {
                return !result.next() || result.getBoolean("returned");
            }
        }
    }

    private void giveOrDrop(Player player, ItemStack item) {
        if (item == null || item.getType().isAir()) return;

        ItemStack clone = item.clone();

        var leftovers = player.getInventory().addItem(clone);

        for (ItemStack leftover : leftovers.values()) {
            player.getWorld().dropItemNaturally(
                    player.getLocation(),
                    leftover
            );
        }
    }

    // =========================================================
    // RESTAURAR BACKUP COMPLETO
    // =========================================================

    /**
     * Restauración completa para administración.
     * A diferencia de returnObjects(), reemplaza el inventario.
     */
    public boolean restore(Player admin, Player target, long backupId) {
        BackupData backup = getBackupContents(backupId);

        // Validar ANTES de modificar el inventario.
        if (backup == null || !backup.hasItems()) {
            admin.sendMessage("§cRestauración cancelada: backup vacío o dañado.");
            return false;
        }

        ItemStack[] storage = cloneItems(backup.storage);
        ItemStack[] armor = cloneItems(backup.armor);
        ItemStack offhand = cloneItem(backup.offhand);

        if (storage == null || armor == null) {
            admin.sendMessage("§cRestauración cancelada: datos inválidos.");
            return false;
        }

        PlayerInventory inventory = target.getInventory();

        inventory.setStorageContents(storage);
        inventory.setArmorContents(armor);
        inventory.setItemInOffHand(offhand);

        target.setLevel(backup.level);
        target.setExp(backup.exp);
        target.setTotalExperience(backup.totalExperience);
        target.updateInventory();

        logRestore(admin, target, backupId, "RESTORE");
        admin.sendMessage("§aBackup restaurado correctamente.");
        return true;
    }

    private void logRestore(
            Player admin,
            Player target,
            long backupId,
            String action
    ) {
        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO efk_rollback_restore_log
                (admin_uuid, admin_name, target_uuid, backup_id, action, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """)) {

            statement.setString(1, admin.getUniqueId().toString());
            statement.setString(2, admin.getName());
            statement.setString(3, target.getUniqueId().toString());
            statement.setLong(4, backupId);
            statement.setString(5, action);
            statement.setLong(6, System.currentTimeMillis());

            statement.executeUpdate();

        } catch (SQLException exception) {
            plugin.getLogger().severe(
                    "No se pudo registrar la restauración: "
                            + exception.getMessage()
            );
        }
    }

    // =========================================================
    // TELETRANSPORTE A LA MUERTE
    // =========================================================

    public boolean teleportToDeath(Player player, DeathInfo death) {
        if (death == null) return false;

        World world = Bukkit.getWorld(death.world());
        if (world == null) return false;

        Location location = new Location(
                world,
                death.x(),
                death.y(),
                death.z(),
                death.yaw(),
                death.pitch()
        );

        player.teleport(location);
        return true;
    }

    // =========================================================
    // SERIALIZACIÓN
    // =========================================================

    private byte[] serialize(BackupData backup) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        try (BukkitObjectOutputStream stream =
                     new BukkitObjectOutputStream(output)) {
            stream.writeObject(backup);
        }

        return output.toByteArray();
    }

    private Object deserialize(byte[] data)
            throws IOException, ClassNotFoundException {

        try (BukkitObjectInputStream stream =
                     new BukkitObjectInputStream(
                             new ByteArrayInputStream(data))) {
            return stream.readObject();
        }
    }

    // =========================================================
    // UTILIDADES
    // =========================================================

    private ItemStack[] cloneItems(ItemStack[] items) {
        if (items == null) return null;

        ItemStack[] copy = new ItemStack[items.length];

        for (int i = 0; i < items.length; i++) {
            copy[i] = cloneItem(items[i]);
        }

        return copy;
    }

    private ItemStack cloneItem(ItemStack item) {
        return item == null ? null : item.clone();
    }

    // =========================================================
    // CLASES DE DATOS
    // =========================================================

    public static final class BackupSnapshot {

        private final UUID playerUuid;
        private final String playerName;
        private final ItemStack[] storage;
        private final ItemStack[] armor;
        private final ItemStack offhand;
        private final int level;
        private final float exp;
        private final int totalExperience;
        private final Location location;
        private final long createdAt;

        public BackupSnapshot(
                UUID playerUuid,
                String playerName,
                ItemStack[] storage,
                ItemStack[] armor,
                ItemStack offhand,
                int level,
                float exp,
                int totalExperience,
                Location location,
                long createdAt
        ) {
            this.playerUuid = playerUuid;
            this.playerName = playerName;
            this.storage = storage;
            this.armor = armor;
            this.offhand = offhand;
            this.level = level;
            this.exp = exp;
            this.totalExperience = totalExperience;
            this.location = location;
            this.createdAt = createdAt;
        }

        private BackupData toBackupData() {
            return new BackupData(
                    storage,
                    armor,
                    offhand,
                    level,
                    exp,
                    totalExperience
            );
        }
    }

    public static final class BackupData implements Serializable {

        private static final long serialVersionUID = 1L;

        private final ItemStack[] storage;
        private final ItemStack[] armor;
        private final ItemStack offhand;
        private final int level;
        private final float exp;
        private final int totalExperience;

        public BackupData(
                ItemStack[] storage,
                ItemStack[] armor,
                ItemStack offhand,
                int level,
                float exp,
                int totalExperience
        ) {
            this.storage = storage;
            this.armor = armor;
            this.offhand = offhand;
            this.level = level;
            this.exp = exp;
            this.totalExperience = totalExperience;
        }

        public boolean hasItems() {
            if (containsItems(storage)) return true;
            if (containsItems(armor)) return true;

            return offhand != null && !offhand.getType().isAir();
        }

        private boolean containsItems(ItemStack[] items) {
            if (items == null) return false;

            for (ItemStack item : items) {
                if (item != null && !item.getType().isAir()) return true;
            }

            return false;
        }

        public ItemStack[] getStorage() {
            return storage;
        }

        public ItemStack[] getArmor() {
            return armor;
        }

        public ItemStack getOffhand() {
            return offhand;
        }
    }

    public record BackupInfo(
            long id,
            UUID playerUuid,
            String playerName,
            String reason,
            long createdAt,
            boolean returned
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
}
