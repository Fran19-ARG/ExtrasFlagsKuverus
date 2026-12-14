
package com.kuveru.extraflags.managers;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.UUID;

public final class RollbackMenu {

    private final ExtraFlagsKuveru plugin;
    private final RollbackManager rollback;

    public RollbackMenu(ExtraFlagsKuveru plugin,
                        RollbackManager rollback) {
        this.plugin = plugin;
        this.rollback = rollback;
    }

    public void openPlayers(Player viewer, int page) {
        try {
            List<RollbackManager.PlayerInfo> players =
                    rollback.getRegisteredPlayers();

            int size = 54;
            Inventory inventory = Bukkit.createInventory(
                    null, size, "§5KUVERU ROLLBACK §8- §dJugadores"
            );

            int perPage = 45;
            int start = page * perPage;
            int end = Math.min(start + perPage, players.size());

            for (int i = start; i < end; i++) {
                RollbackManager.PlayerInfo info = players.get(i);

                OfflinePlayer offline = Bukkit.getOfflinePlayer(info.uuid());

                ItemStack head = new ItemStack(Material.PLAYER_HEAD);
                SkullMeta meta = (SkullMeta) head.getItemMeta();

                meta.setOwningPlayer(offline);
                meta.setDisplayName("§d" + info.name());

                meta.setLore(List.of(
                        "§7UUID: §f" + info.uuid(),
                        "§7Último backup:",
                        "§f" + formatDate(info.lastBackup()),
                        "",
                        "§aClic para abrir el perfil"
                ));

                head.setItemMeta(meta);
                inventory.setItem(i - start, head);
            }

            inventory.setItem(45, item(
                    Material.ARROW, "§cPágina anterior"
            ));

            inventory.setItem(49, item(
                    Material.BARRIER, "§cCerrar"
            ));

            inventory.setItem(53, item(
                    Material.ARROW, "§aPágina siguiente"
            ));

            viewer.openInventory(inventory);

        } catch (Exception exception) {
            plugin.getLogger().severe(
                    "Error abriendo rollback: " + exception.getMessage()
            );
            viewer.sendMessage("§cNo se pudo abrir el menú rollback.");
        }
    }

    public void openProfile(Player viewer, UUID targetId) {
        try {
            List<RollbackManager.BackupInfo> backups =
                    rollback.getBackups(targetId);

            List<RollbackManager.DeathInfo> deaths =
                    rollback.getDeaths(targetId);

            Inventory inventory = Bukkit.createInventory(
                    null, 54, "§5KUVERU ROLLBACK §8- §dPerfil"
            );

            OfflinePlayer target = Bukkit.getOfflinePlayer(targetId);

            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta skull = (SkullMeta) head.getItemMeta();

            skull.setOwningPlayer(target);
            skull.setDisplayName("§d" + target.getName());

            skull.setLore(List.of(
                    "§7UUID:",
                    "§f" + targetId,
                    "",
                    "§7Backups: §f" + backups.size(),
                    "§7Muertes: §f" + deaths.size()
            ));

            head.setItemMeta(skull);
            inventory.setItem(4, head);

            inventory.setItem(20, item(
                    Material.CHEST,
                    "§dHistorial de backups",
                    "§7Registros: §f" + backups.size(),
                    "",
                    "§eClic para consultar"
            ));

            inventory.setItem(24, item(
                    Material.BOOK,
                    "§cHistorial de muertes",
                    "§7Registros: §f" + deaths.size(),
                    "",
                    "§eClic para consultar"
            ));

            inventory.setItem(49, item(
                    Material.ARROW, "§cVolver"
            ));

            viewer.openInventory(inventory);

        } catch (Exception exception) {
            viewer.sendMessage("§cError cargando el perfil.");
            plugin.getLogger().warning(exception.getMessage());
        }
    }

    public void openBackups(Player viewer, UUID targetId, int page) {
        try {
            List<RollbackManager.BackupInfo> backups =
                    rollback.getBackups(targetId);

            Inventory inventory = Bukkit.createInventory(
                    null, 54, "§5KUVERU ROLLBACK §8- §dBackups"
            );

            int perPage = 45;
            int start = page * perPage;
            int end = Math.min(start + perPage, backups.size());

            for (int i = start; i < end; i++) {
                RollbackManager.BackupInfo backup = backups.get(i);

                ItemStack chest = item(
                        Material.CHEST,
                        "§dBackup #" + backup.id(),
                        "§7Jugador: §f" + backup.playerName(),
                        "§7Motivo: §f" + backup.reason(),
                        "§7Mundo: §f" + backup.world(),
                        "§7Fecha: §f" + formatDate(backup.createdAt()),
                        "",
                        "§eClic para restaurar"
                );

                inventory.setItem(i - start, chest);
            }

            inventory.setItem(49, item(
                    Material.ARROW, "§cVolver al perfil"
            ));

            viewer.openInventory(inventory);

        } catch (Exception exception) {
            viewer.sendMessage("§cNo se pudo cargar el historial.");
            plugin.getLogger().warning(exception.getMessage());
        }
    }

    public void openDeaths(Player viewer, UUID targetId) {
        try {
            List<RollbackManager.DeathInfo> deaths =
                    rollback.getDeaths(targetId);

            Inventory inventory = Bukkit.createInventory(
                    null, 54, "§5KUVERU ROLLBACK §8- §cMuertes"
            );

            int slot = 0;

            for (RollbackManager.DeathInfo death : deaths) {
                if (slot >= 45) break;

                inventory.setItem(slot++, item(
                        Material.SKELETON_SKULL,
                        "§cMuerte #" + death.id(),
                        "§7Jugador: §f" + death.playerName(),
                        "§7Mundo: §f" + death.world(),
                        "§7Causa: §f" + death.cause(),
                        "§7Atacante: §f" +
                                (death.attackerName() == null
                                        ? "Ninguno"
                                        : death.attackerName()),
                        "§7Fecha: §f" + formatDate(death.createdAt())
                ));
            }

            inventory.setItem(49, item(
                    Material.ARROW, "§cVolver al perfil"
            ));

            viewer.openInventory(inventory);

        } catch (Exception exception) {
            viewer.sendMessage("§cNo se pudo cargar el historial.");
            plugin.getLogger().warning(exception.getMessage());
        }
    }

    private ItemStack item(Material material, String name,
                           String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(name);
        meta.setLore(List.of(lore));

        item.setItemMeta(meta);
        return item;
    }

    private String formatDate(long timestamp) {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm:ss")
                .format(new Date(timestamp));
    }
}
