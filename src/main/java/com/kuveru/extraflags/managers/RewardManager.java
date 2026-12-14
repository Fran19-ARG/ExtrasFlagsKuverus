
package com.kuveru.extraflags.managers;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import com.kuveru.extraflags.database.DatabaseManager;
import com.kuveru.extraflags.database.ItemCodec;
import com.kuveru.extraflags.util.Text;

import net.kyori.adventure.text.Component;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.persistence.PersistentDataType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class RewardManager {

    private final ExtraFlagsKuveru plugin;
    private final DatabaseManager database;

    private final NamespacedKey winnerKey;
    private final NamespacedKey loserKey;
    private final NamespacedKey rewardKey;

    public RewardManager(ExtraFlagsKuveru plugin, DatabaseManager database) {
        this.plugin = plugin;
        this.database = database;

        this.winnerKey = new NamespacedKey(plugin, "winner");
        this.loserKey = new NamespacedKey(plugin, "loser");
        this.rewardKey = new NamespacedKey(plugin, "reward");
    }

    public NamespacedKey winnerKey() {
        return winnerKey;
    }

    public NamespacedKey loserKey() {
        return loserKey;
    }

    public NamespacedKey rewardKey() {
        return rewardKey;
    }

    public void createReward(
            Player winner,
            Player loser,
            ItemStack[] storage,
            ItemStack[] armor,
            ItemStack offhand
    ) {
        if (!plugin.getConfig().getBoolean("rewards.enabled", true)) {
            return;
        }

        List<ItemStack> items = new ArrayList<>();

        addItems(items, storage);
        addItems(items, armor);
        addItems(items, new ItemStack[]{offhand});

        items.removeIf(item ->
                item == null || item.getType().isAir()
        );

        if (items.isEmpty()) {
            return;
        }

        List<ItemStack> boxes = makeBoxes(winner, loser, items);

        try (Connection connection = database.connection()) {
            connection.setAutoCommit(false);

            try {
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO rewards(winner, loser, item, created_at) VALUES(?,?,?,?)"
                )) {
                    for (ItemStack box : boxes) {
                        statement.setString(1, winner.getUniqueId().toString());
                        statement.setString(2, loser.getName());
                        statement.setBytes(3, ItemCodec.encode(box));
                        statement.setLong(4, System.currentTimeMillis());
                        statement.addBatch();
                    }

                    statement.executeBatch();
                }

                try (PreparedStatement history = connection.prepareStatement(
                        "INSERT INTO history(winner, loser, created_at) VALUES(?,?,?)"
                )) {
                    history.setString(1, winner.getUniqueId().toString());
                    history.setString(2, loser.getName());
                    history.setLong(3, System.currentTimeMillis());
                    history.executeUpdate();
                }

                connection.commit();

            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }

            Text.send(plugin, winner, "reward-created");

        } catch (Exception exception) {
            plugin.getLogger().severe(
                    "No se pudo guardar el botín: " + exception.getMessage()
            );
            Text.send(plugin, winner, "database-error");
            return;
        }

        // Intenta entregar la primera caja automáticamente.
        // Si el inventario está lleno, la recompensa permanece pendiente.
        claimNext(winner);
    }

    private void addItems(List<ItemStack> destination, ItemStack[] source) {
        if (source == null) {
            return;
        }

        for (ItemStack item : source) {
            if (item != null && !item.getType().isAir()) {
                destination.add(item.clone());
            }
        }
    }

    private List<ItemStack> makeBoxes(
            Player winner,
            Player loser,
            List<ItemStack> items
    ) {
        List<ItemStack> boxes = new ArrayList<>();
        int index = 0;

        while (index < items.size()) {
            ItemStack box = new ItemStack(Material.PURPLE_SHULKER_BOX);

            if (!(box.getItemMeta() instanceof BlockStateMeta meta)) {
                throw new IllegalStateException(
                        "No se pudo crear la metadata de la shulker."
                );
            }

            if (!(meta.getBlockState() instanceof ShulkerBox shulker)) {
                throw new IllegalStateException(
                        "No se pudo obtener el contenido de la shulker."
                );
            }

            Inventory inventory = shulker.getInventory();
            int slot = 0;

            while (index < items.size() && slot < inventory.getSize()) {
                inventory.setItem(slot++, items.get(index++));
            }

            meta.setBlockState(shulker);

            String name = plugin.getConfig().getString(
                    "rewards.shulker-name",
                    "<light_purple>BOTÍN DE %loser%"
            ).replace("%loser%", loser.getName());

            meta.displayName(Text.component(name));

            List<Component> lore = new ArrayList<>();

            for (String line : plugin.getConfig().getStringList("rewards.lore")) {
                lore.add(Text.component(
                        line.replace("%loser%", loser.getName())
                                .replace("%winner%", winner.getName())
                ));
            }

            meta.lore(lore);

            meta.getPersistentDataContainer().set(
                    winnerKey,
                    PersistentDataType.STRING,
                    winner.getUniqueId().toString()
            );

            meta.getPersistentDataContainer().set(
                    loserKey,
                    PersistentDataType.STRING,
                    loser.getUniqueId().toString()
            );

            meta.getPersistentDataContainer().set(
                    rewardKey,
                    PersistentDataType.BYTE,
                    (byte) 1
            );

            box.setItemMeta(meta);
            boxes.add(box);
        }

        return boxes;
    }

    public int pending(UUID winner) {
        String sql = "SELECT COUNT(*) FROM rewards WHERE winner=?";

        try (Connection connection = database.connection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, winner.toString());

            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getInt(1) : 0;
            }

        } catch (Exception exception) {
            plugin.getLogger().warning(
                    "No se pudieron consultar las recompensas: "
                            + exception.getMessage()
            );
            return -1;
        }
    }

    public boolean claimNext(Player player) {
        try (Connection connection = database.connection()) {
            connection.setAutoCommit(false);

            try {
                long rewardId;
                ItemStack item;

                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT id, item FROM rewards WHERE winner=? ORDER BY id LIMIT 1"
                )) {
                    statement.setString(1, player.getUniqueId().toString());

                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next()) {
                            connection.rollback();
                            return false;
                        }

                        rewardId = result.getLong("id");
                        item = ItemCodec.decode(result.getBytes("item"));
                    }
                }

                if (item == null || item.getType().isAir()) {
                    plugin.getLogger().warning(
                            "Se encontró una recompensa inválida para "
                                    + player.getName()
                    );
                    connection.rollback();
                    return false;
                }

                if (!player.getInventory().addItem(item).isEmpty()) {
                    connection.rollback();
                    Text.send(plugin, player, "inventory-full");
                    return false;
                }

                try (PreparedStatement delete = connection.prepareStatement(
                        "DELETE FROM rewards WHERE id=? AND winner=?"
                )) {
                    delete.setLong(1, rewardId);
                    delete.setString(2, player.getUniqueId().toString());

                    if (delete.executeUpdate() != 1) {
                        connection.rollback();
                        return false;
                    }
                }

                connection.commit();
                Text.send(plugin, player, "claimed");
                return true;

            } catch (Exception exception) {
                connection.rollback();
                throw exception;

            } finally {
                connection.setAutoCommit(true);
            }

        } catch (Exception exception) {
            plugin.getLogger().warning(
                    "Error reclamando recompensa: " + exception.getMessage()
            );
            return false;
        }
    }

    public int claimAll(Player player) {
        int claimed = 0;

        while (claimNext(player)) {
            claimed++;
        }

        return claimed;
    }

    public boolean clear(UUID player) {
        String sql = "DELETE FROM rewards WHERE winner=?";

        try (Connection connection = database.connection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, player.toString());
            return statement.executeUpdate() > 0;

        } catch (Exception exception) {
            plugin.getLogger().warning(
                    "No se pudieron borrar las recompensas: "
                            + exception.getMessage()
            );
            return false;
        }
    }

    public boolean returnRewards(UUID winner, String loserName) {
        String sql = "DELETE FROM rewards WHERE winner=? AND loser=?";

        try (Connection connection = database.connection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, winner.toString());
            statement.setString(2, loserName);

            return statement.executeUpdate() > 0;

        } catch (Exception exception) {
            plugin.getLogger().warning(
                    "No se pudieron devolver las recompensas: "
                            + exception.getMessage()
            );
            return false;
        }
    }
}
