
package com.kuveru.extraflags.managers;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import com.kuveru.extraflags.database.*;
import com.kuveru.extraflags.util.Text;

import net.kyori.adventure.text.Component;

import org.bukkit.*;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.NamespacedKey;

import java.sql.*;
import java.util.*;

public final class RewardManager {

    private final ExtraFlagsKuveru plugin;
    private final DatabaseManager db;

    private final NamespacedKey winnerKey;
    private final NamespacedKey loserKey;
    private final NamespacedKey rewardKey;

    public RewardManager(ExtraFlagsKuveru plugin, DatabaseManager db) {
        this.plugin = plugin;
        this.db = db;

        winnerKey = new NamespacedKey(plugin, "winner");
        loserKey = new NamespacedKey(plugin, "loser");
        rewardKey = new NamespacedKey(plugin, "reward");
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

        List<ItemStack> all = new ArrayList<>();

        add(all, storage);
        add(all, armor);
        add(all, new ItemStack[]{offhand});

        all.removeIf(item ->
                item == null || item.getType().isAir()
        );

        if (all.isEmpty()) {
            return;
        }

        List<ItemStack> boxes = makeBoxes(winner, loser, all);

        try (Connection connection = db.connection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO rewards(winner,loser,item,created_at) VALUES(?,?,?,?)"
             )) {

            for (ItemStack box : boxes) {
                statement.setString(1, winner.getUniqueId().toString());
                statement.setString(2, loser.getName());
                statement.setBytes(3, ItemCodec.encode(box));
                statement.setLong(4, System.currentTimeMillis());
                statement.addBatch();
            }

            statement.executeBatch();

            try (PreparedStatement history = connection.prepareStatement(
                    "INSERT INTO history(winner,loser,created_at) VALUES(?,?,?)"
            )) {
                history.setString(1, winner.getUniqueId().toString());
                history.setString(2, loser.getName());
                history.setLong(3, System.currentTimeMillis());
                history.executeUpdate();
            }

            claimNext(winner);
            Text.send(plugin, winner, "reward-created");

        } catch (Exception ex) {
            plugin.getLogger().severe(
                    "No se pudo guardar el botin: " + ex.getMessage()
            );
            Text.send(plugin, winner, "database-error");
        }
    }

    private void add(List<ItemStack> list, ItemStack[] items) {
        if (items == null) {
            return;
        }

        for (ItemStack item : items) {
            if (item != null && !item.getType().isAir()) {
                list.add(item.clone());
            }
        }
    }

    private List<ItemStack> makeBoxes(
            Player winner,
            Player loser,
            List<ItemStack> items
    ) {
        List<ItemStack> result = new ArrayList<>();

        int index = 0;

        while (index < items.size()) {

            ItemStack box = new ItemStack(Material.PURPLE_SHULKER_BOX);

            if (!(box.getItemMeta() instanceof BlockStateMeta meta)) {
                throw new IllegalStateException(
                        "No se pudo obtener BlockStateMeta para la shulker."
                );
            }

            if (!(meta.getBlockState() instanceof ShulkerBox state)) {
                throw new IllegalStateException(
                        "No se pudo obtener el estado de la shulker."
                );
            }

            Inventory inventory = state.getInventory();

            int slot = 0;

            while (index < items.size() && slot < inventory.getSize()) {
                inventory.setItem(slot++, items.get(index++));
            }

            meta.setBlockState(state);

            String name = plugin.getConfig().getString(
                    "rewards.shulker-name",
                    "<light_purple>BOTÍN DE %loser%"
            ).replace("%loser%", loser.getName());

            meta.displayName(Text.component(name));

            List<Component> lore = new ArrayList<>();

            for (String line : plugin.getConfig().getStringList("rewards.lore")) {
                lore.add(
                        Text.component(
                                line.replace("%loser%", loser.getName())
                                        .replace("%winner%", winner.getName())
                        )
                );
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
            result.add(box);
        }

        return result;
    }

    public int pending(UUID winner) {
        try (Connection connection = db.connection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM rewards WHERE winner=?"
             )) {

            statement.setString(1, winner.toString());

            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getInt(1) : 0;
            }

        } catch (SQLException exception) {
            plugin.getLogger().warning(
                    "Error consultando recompensas pendientes: "
                            + exception.getMessage()
            );
            return -1;
        }
    }

    public boolean claimNext(Player player) {
        try (Connection connection = db.connection()) {

            connection.setAutoCommit(false);

            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT id,item FROM rewards WHERE winner=? ORDER BY id LIMIT 1"
            )) {

                statement.setString(1, player.getUniqueId().toString());

                try (ResultSet result = statement.executeQuery()) {

                    if (!result.next()) {
                        connection.rollback();
                        return false;
                    }

                    long id = result.getLong("id");

                    ItemStack item = ItemCodec.decode(
                            result.getBytes("item")
                    );

                    if (!player.getInventory().addItem(item).isEmpty()) {
                        connection.rollback();
                        Text.send(plugin, player, "inventory-full");
                        return false;
                    }

                    try (PreparedStatement delete = connection.prepareStatement(
                            "DELETE FROM rewards WHERE id=? AND winner=?"
                    )) {

                        delete.setLong(1, id);
                        delete.setString(
                                2,
                                player.getUniqueId().toString()
                        );

                        delete.executeUpdate();
                    }

                    connection.commit();

                    Text.send(plugin, player, "claimed");
                    return true;
                }

            } catch (Exception exception) {
                connection.rollback();
                throw exception;

            } finally {
                connection.setAutoCommit(true);
            }

        } catch (Exception exception) {
            plugin.getLogger().warning(
                    "Error reclamando recompensa: "
                            + exception.getMessage()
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
        try (Connection connection = db.connection();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM rewards WHERE winner=?"
             )) {

            statement.setString(1, player.toString());

            return statement.executeUpdate() > 0;

        } catch (SQLException exception) {
            plugin.getLogger().warning(
                    "Error limpiando recompensas: " + exception.getMessage()
            );
            return false;
        }
    }

    public boolean returnRewards(UUID winner, String loserName) {
        try (Connection connection = db.connection();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM rewards WHERE winner=? AND loser=?"
             )) {

            statement.setString(1, winner.toString());
            statement.setString(2, loserName);

            return statement.executeUpdate() > 0;

        } catch (SQLException exception) {
            plugin.getLogger().warning(
                    "Error devolviendo recompensas: " + exception.getMessage()
            );
            return false;
        }
    }
}
