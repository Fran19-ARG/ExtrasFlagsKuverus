
package com.kuveru.extraflags.listeners;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import com.kuveru.extraflags.managers.RollbackManager;
import com.kuveru.extraflags.managers.RollbackMenu;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class RollbackListener implements Listener {

    private final ExtraFlagsKuveru plugin;
    private final RollbackManager rollback;
    private final RollbackMenu menu;

    private final Map<UUID, UUID> selectedPlayers = new HashMap<>();
    private final Map<UUID, Long> selectedBackups = new HashMap<>();
    private final Map<UUID, Integer> playerPages = new HashMap<>();

    public RollbackListener(ExtraFlagsKuveru plugin,
                            RollbackManager rollback,
                            RollbackMenu menu) {
        this.plugin = plugin;
        this.rollback = rollback;
        this.menu = menu;

        long minutes = Math.max(1,
                plugin.getConfig().getLong(
                        "rollback.backups.interval-minutes", 15));

        long interval = minutes * 60L * 20L;

        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!plugin.getConfig().getBoolean("rollback.enabled", true)) {
                return;
            }

            if (!plugin.getConfig().getBoolean(
                    "rollback.backups.on-join", true)) {
                return;
            }

            for (Player player : Bukkit.getOnlinePlayers()) {
                save(player, "PERIODIC");
            }
        }, interval, interval);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!plugin.getConfig().getBoolean("rollback.enabled", true)) return;
        if (!plugin.getConfig().getBoolean(
                "rollback.backups.on-join", true)) return;

        Bukkit.getScheduler().runTaskLater(plugin,
                () -> save(event.getPlayer(), "JOIN"), 40L);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent event) {
        if (!plugin.getConfig().getBoolean("rollback.enabled", true)) return;
        if (!plugin.getConfig().getBoolean(
                "rollback.backups.on-death", true)) return;

        Player player = event.getEntity();
        Player attacker = plugin.combat().getValidAttacker(player);

        try {
            long backupId = rollback.saveBackup(player, "DEATH");
            String cause = player.getLastDamageCause() == null
                    ? "UNKNOWN"
                    : player.getLastDamageCause().getCause().name();

            rollback.saveDeath(player, cause, attacker, backupId);
        } catch (Exception exception) {
            plugin.getLogger().severe(
                    "No se pudo guardar el backup de muerte de "
                            + player.getName() + ": "
                            + exception.getMessage());
        }
    }

    private void save(Player player, String reason) {
        try {
            rollback.saveBackup(player, reason);
        } catch (Exception exception) {
            plugin.getLogger().warning(
                    "No se pudo guardar backup de " + player.getName()
                            + ": " + exception.getMessage());
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        String title = PlainTextComponentSerializer.plainText()
                .serialize(event.getView().title());

        if (!title.toUpperCase().contains("ROLLBACK")) return;

        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player viewer)) return;
        if (event.getClickedInventory() == null) return;
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;

        int slot = event.getRawSlot();
        UUID viewerId = viewer.getUniqueId();

        if (title.contains("CONFIRMAR")) {
            handleConfirmation(viewer, slot);
            return;
        }

        if (title.contains("JUGADORES")) {
            handlePlayers(viewer, slot);
            return;
        }

        if (title.contains("PERFIL")) {
            handleProfile(viewer, slot);
            return;
        }

        if (title.contains("BACKUPS")) {
            handleBackups(viewer, slot);
            return;
        }

        if (title.contains("MUERTES")) {
            if (slot == 49) {
                UUID target = selectedPlayers.get(viewerId);
                if (target != null) menu.openProfile(viewer, target);
            }
        }
    }

    private void handlePlayers(Player viewer, int slot) {
        int page = playerPages.getOrDefault(viewer.getUniqueId(), 0);

        if (slot == 49) {
            viewer.closeInventory();
            return;
        }

        if (slot == 45) {
            page = Math.max(0, page - 1);
            playerPages.put(viewer.getUniqueId(), page);
            menu.openPlayers(viewer, page);
            return;
        }

        if (slot == 53) {
            playerPages.put(viewer.getUniqueId(), page + 1);
            menu.openPlayers(viewer, page + 1);
            return;
        }

        if (slot < 0 || slot >= 45) return;

        try {
            List<RollbackManager.PlayerInfo> players =
                    rollback.getRegisteredPlayers();

            int index = page * 45 + slot;
            if (index >= players.size()) return;

            UUID target = players.get(index).uuid();
            selectedPlayers.put(viewer.getUniqueId(), target);
            menu.openProfile(viewer, target);

        } catch (Exception exception) {
            viewer.sendMessage("§cNo se pudo cargar el jugador.");
            plugin.getLogger().warning(exception.getMessage());
        }
    }

    private void handleProfile(Player viewer, int slot) {
        UUID target = selectedPlayers.get(viewer.getUniqueId());
        if (target == null) return;

        if (slot == 49) {
            menu.openPlayers(viewer,
                    playerPages.getOrDefault(viewer.getUniqueId(), 0));
        } else if (slot == 20) {
            menu.openBackups(viewer, target, 0);
        } else if (slot == 24) {
            menu.openDeaths(viewer, target);
        }
    }

    private void handleBackups(Player viewer, int slot) {
        UUID target = selectedPlayers.get(viewer.getUniqueId());
        if (target == null) return;

        if (slot == 49) {
            menu.openProfile(viewer, target);
            return;
        }

        if (slot < 0 || slot >= 45) return;

        try {
            List<RollbackManager.BackupInfo> backups =
                    rollback.getBackups(target);

            if (slot >= backups.size()) return;

            RollbackManager.BackupInfo backup = backups.get(slot);
            selectedBackups.put(viewer.getUniqueId(), backup.id());

            openConfirmation(viewer, backup);

        } catch (Exception exception) {
            viewer.sendMessage("§cNo se pudo seleccionar el backup.");
            plugin.getLogger().warning(exception.getMessage());
        }
    }

    private void openConfirmation(Player viewer,
                                  RollbackManager.BackupInfo backup) {
        Inventory inventory = Bukkit.createInventory(
                null, 27, "§5KUVERU ROLLBACK §8- §dCONFIRMAR");

        inventory.setItem(11, makeItem(
                Material.LIME_CONCRETE,
                "§aCONFIRMAR RESTAURACIÓN",
                "§7Backup: §f#" + backup.id(),
                "§7Jugador: §f" + backup.playerName(),
                "",
                "§cSe reemplazará el inventario actual."
        ));

        inventory.setItem(15, makeItem(
                Material.RED_CONCRETE,
                "§cCANCELAR",
                "§7Volver al historial."
        ));

        viewer.openInventory(inventory);
    }

    private void handleConfirmation(Player viewer, int slot) {
        UUID viewerId = viewer.getUniqueId();
        Long backupId = selectedBackups.get(viewerId);
        UUID targetId = selectedPlayers.get(viewerId);

        if (slot == 15) {
            if (targetId != null) menu.openBackups(viewer, targetId, 0);
            return;
        }

        if (slot != 11 || backupId == null || targetId == null) return;

        Player target = Bukkit.getPlayer(targetId);

        if (target == null || !target.isOnline()) {
            viewer.sendMessage(
                    "§cEl jugador debe estar conectado para restaurar.");
            return;
        }

        if (!viewer.hasPermission("extraflagskuveru.rollback")) {
            viewer.sendMessage("§cNo tenés permiso para restaurar.");
            viewer.closeInventory();
            return;
        }

        try {
            boolean restored = rollback.restore(viewer, target, backupId);

            if (!restored) {
                viewer.sendMessage("§cNo se encontró ese backup.");
            }

            viewer.closeInventory();
            selectedBackups.remove(viewerId);

        } catch (Exception exception) {
            viewer.sendMessage("§cError al restaurar el inventario.");
            plugin.getLogger().severe(exception.getMessage());
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        String title = PlainTextComponentSerializer.plainText()
                .serialize(event.getView().title());

        if (title.toUpperCase().contains("ROLLBACK")) {
            event.setCancelled(true);
        }
    }

    private ItemStack makeItem(Material material, String name,
                               String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(List.of(lore));
        item.setItemMeta(meta);
        return item;
    }
}
