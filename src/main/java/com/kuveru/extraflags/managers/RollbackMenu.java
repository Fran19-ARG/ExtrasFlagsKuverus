
package com.kuveru.extraflags.managers;

import com.kuveru.extraflags.ExtraFlagsKuveru;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.text.SimpleDateFormat;
import java.util.*;

public final class RollbackMenu implements Listener {

    private final ExtraFlagsKuveru plugin;
    private final RollbackManager rollback;
    private final MiniMessage mini = MiniMessage.miniMessage();

    public RollbackMenu(
            ExtraFlagsKuveru plugin,
            RollbackManager rollback
    ) {
        this.plugin = plugin;
        this.rollback = rollback;

        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    // =====================================================
    // TIPOS DE MENÚ
    // =====================================================

    private enum MenuType {
        PLAYERS,
        PROFILE,
        BACKUPS,
        DEATHS,
        DEATH_ACTIONS,
        PREVIEW,
        CONFIRM
    }

    private static final class MenuHolder implements InventoryHolder {

        private final MenuType type;
        private final UUID target;
        private final long objectId;
        private final int page;
        private Inventory inventory;

        private MenuHolder(
                MenuType type,
                UUID target,
                long objectId,
                int page
        ) {
            this.type = type;
            this.target = target;
            this.objectId = objectId;
            this.page = page;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    // =====================================================
    // ESTILO
    // =====================================================

    private Component title(String value) {
        return mini.deserialize(value);
    }

    private ItemStack item(
            Material material,
            String name,
            String... lore
    ) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();

        meta.displayName(title(name));

        List<Component> lines = new ArrayList<>();

        for (String line : lore) {
            lines.add(title(line));
        }

        meta.lore(lines);
        stack.setItemMeta(meta);

        return stack;
    }

    private ItemStack glass(Material material) {
        return item(
                material,
                "<dark_gray> ",
                "<dark_gray>Kuveru Network"
        );
    }

    private void decorate(Inventory inventory) {
        ItemStack black = glass(Material.BLACK_STAINED_GLASS_PANE);

        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, black);
        }

        int[] wave = {
                0, 1, 2, 3, 4, 5, 6, 7, 8,
                9, 17, 18, 26, 27, 35,
                36, 44, 45, 46, 47, 48, 49, 50, 51, 52, 53
        };

        Material[] colors = {
                Material.PURPLE_STAINED_GLASS_PANE,
                Material.MAGENTA_STAINED_GLASS_PANE,
                Material.BLACK_STAINED_GLASS_PANE,
                Material.PINK_STAINED_GLASS_PANE
        };

        for (int i = 0; i < wave.length; i++) {
            inventory.setItem(
                    wave[i],
                    glass(colors[i % colors.length])
            );
        }
    }

    private Inventory create(
            MenuType type,
            UUID target,
            long objectId,
            int page,
            int size,
            String name
    ) {
        MenuHolder holder = new MenuHolder(
                type, target, objectId, page
        );

        Inventory inventory = Bukkit.createInventory(
                holder,
                size,
                title(name)
        );

        holder.inventory = inventory;
        decorate(inventory);

        return inventory;
    }

    private void open(Player player, Inventory inventory) {
        player.openInventory(inventory);
    }

    private boolean isRollbackMenu(Inventory inventory) {
        return inventory.getHolder(false) instanceof MenuHolder;
    }

    // =====================================================
    // MENÚ PRINCIPAL: JUGADORES
    // =====================================================

    public void openPlayers(Player viewer, int page) {
        if (!viewer.hasPermission("extraflagskuveru.rollback")) {
            viewer.sendMessage(title(
                    "<#FF5B78>No tenés permiso para utilizar Rollback."
            ));
            return;
        }

        try {
            List<RollbackManager.PlayerInfo> players =
                    rollback.getRegisteredPlayers();

            Inventory inventory = create(
                    MenuType.PLAYERS,
                    null,
                    0,
                    page,
                    54,
                    "<#B44BFF><bold>KUVERU</bold> <dark_gray>● <#D39BFF>Rollback"
            );

            int start = Math.max(0, page) * 28;
            int end = Math.min(start + 28, players.size());

            int[] slots = contentSlots();

            int index = 0;

            for (int i = start; i < end; i++) {
                RollbackManager.PlayerInfo info = players.get(i);

                OfflinePlayer offline = Bukkit.getOfflinePlayer(
                        info.uuid()
                );

                ItemStack head = new ItemStack(Material.PLAYER_HEAD);
                SkullMeta meta = (SkullMeta) head.getItemMeta();

                meta.setOwningPlayer(offline);
                meta.displayName(title(
                        "<#D39BFF><bold>" + info.name()
                ));

                meta.lore(List.of(
                        title("<gray>Jugador registrado en Rollback"),
                        title("<dark_gray> "),
                        title("<#B44BFF>▶ <white>Último backup:"),
                        title("<gray>" + date(info.lastBackup())),
                        title("<dark_gray> "),
                        title("<#D39BFF>▶ <white>Click para consultar")
                ));

                head.setItemMeta(meta);

                inventory.setItem(slots[index++], head);
            }

            inventory.setItem(
                    48,
                    item(
                            Material.ARROW,
                            "<#D39BFF>Anterior",
                            "<gray>Volver a la página anterior."
                    )
            );

            inventory.setItem(
                    49,
                    item(
                            Material.BOOK,
                            "<#B44BFF>Jugadores registrados",
                            "<gray>Total: <white>" + players.size()
                    )
            );

            inventory.setItem(
                    50,
                    item(
                            Material.ARROW,
                            "<#D39BFF>Siguiente",
                            "<gray>Ver más jugadores."
                    )
            );

            inventory.setItem(
                    45,
                    item(
                            Material.BARRIER,
                            "<#FF5B78>Cerrar",
                            "<gray>Click para cerrar."
                    )
            );

            open(viewer, inventory);

        } catch (Exception exception) {
            error(viewer, "No se pudo cargar la lista de jugadores.");
            plugin.getLogger().severe(
                    "Rollback players: " + exception.getMessage()
            );
        }
    }

    // =====================================================
    // PERFIL DEL JUGADOR
    // =====================================================

    public void openProfile(Player viewer, UUID target) {
        OfflinePlayer offline = Bukkit.getOfflinePlayer(target);

        String name = offline.getName() != null
                ? offline.getName()
                : target.toString();

        Inventory inventory = create(
                MenuType.PROFILE,
                target,
                0,
                0,
                54,
                "<#B44BFF>Perfil <dark_gray>● <#D39BFF>" + name
        );

        try {
            int deaths = rollback.getDeathCount(target);
            int backups = rollback.getBackups(target).size();

            inventory.setItem(
                    20,
                    item(
                            Material.CHEST,
                            "<#D39BFF><bold>Historial de backups",
                            "<gray>Backups guardados: <white>" + backups,
                            "<dark_gray> ",
                            "<#B44BFF>▶ <white>Click para abrir"
                    )
            );

            inventory.setItem(
                    24,
                    item(
                            Material.SKELETON_SKULL,
                            "<#D39BFF><bold>Historial de muertes",
                            "<gray>Muertes registradas: <white>" + deaths,
                            "<dark_gray> ",
                            "<#B44BFF>▶ <white>Click para abrir"
                    )
            );

            inventory.setItem(
                    49,
                    item(
                            Material.ARROW,
                            "<#D39BFF>Volver",
                            "<gray>Regresar a los jugadores."
                    )
            );

            open(viewer, inventory);

        } catch (Exception exception) {
            error(viewer, "No se pudo cargar el perfil.");
        }
    }

    // =====================================================
    // HISTORIAL DE BACKUPS
    // =====================================================

    public void openBackups(Player viewer, UUID target, int page) {
        try {
            List<RollbackManager.BackupInfo> backups =
                    rollback.getBackups(target);

            Inventory inventory = create(
                    MenuType.BACKUPS,
                    target,
                    0,
                    page,
                    54,
                    "<#B44BFF>Historial <dark_gray>● <#D39BFF>Backups"
            );

            int start = Math.max(0, page) * 28;
            int end = Math.min(start + 28, backups.size());

            int[] slots = contentSlots();

            int index = 0;

            for (int i = start; i < end; i++) {
                RollbackManager.BackupInfo backup = backups.get(i);

                inventory.setItem(
                        slots[index++],
                        item(
                                Material.CHEST,
                                "<#D39BFF><bold>Backup #" + backup.id(),
                                "<gray>Motivo: <white>" + backup.reason(),
                                "<gray>Mundo: <white>" + backup.world(),
                                "<gray>Fecha: <white>" + date(backup.createdAt()),
                                "<dark_gray> ",
                                "<#B44BFF>▶ <white>Click para visualizar"
                        )
                );
            }

            inventory.setItem(
                    48,
                    item(
                            Material.ARROW,
                            "<#D39BFF>Anterior",
                            "<gray>Página anterior."
                    )
            );

            inventory.setItem(
                    49,
                    item(
                            Material.BOOK,
                            "<#B44BFF>Backups",
                            "<gray>Total: <white>" + backups.size()
                    )
            );

            inventory.setItem(
                    50,
                    item(
                            Material.ARROW,
                            "<#D39BFF>Siguiente",
                            "<gray>Página siguiente."
                    )
            );

            inventory.setItem(
                    45,
                    item(
                            Material.ARROW,
                            "<#D39BFF>Volver",
                            "<gray>Regresar al perfil."
                    )
            );

            open(viewer, inventory);

        } catch (Exception exception) {
            error(viewer, "No se pudo cargar el historial de backups.");
        }
    }

    // =====================================================
    // HISTORIAL DE MUERTES
    // =====================================================

    public void openDeaths(Player viewer, UUID target, int page) {
        try {
            List<RollbackManager.DeathInfo> deaths =
                    rollback.getDeaths(target);

            Inventory inventory = create(
                    MenuType.DEATHS,
                    target,
                    0,
                    page,
                    54,
                    "<#B44BFF>Historial <dark_gray>● <#D39BFF>Muertes"
            );

            int start = Math.max(0, page) * 28;
            int end = Math.min(start + 28, deaths.size());

            int[] slots = contentSlots();

            int index = 0;

            for (int i = start; i < end; i++) {
                RollbackManager.DeathInfo death = deaths.get(i);

                String killer = death.attackerName() == null
                        ? "Ninguno"
                        : death.attackerName();

                inventory.setItem(
                        slots[index++],
                        item(
                                Material.PAPER,
                                "<#D39BFF><bold>Muerte #" + death.id(),
                                "<gray>Causa: <white>" + cause(death.cause()),
                                "<gray>Asesino: <white>" + killer,
                                "<gray>Mundo: <white>" + death.world(),
                                "<gray>Ubicación: <white>"
                                        + coords(death.x(), death.y(), death.z()),
                                "<gray>Fecha: <white>" + date(death.createdAt()),
                                "<dark_gray> ",
                                "<#B44BFF>▶ <white>Click para consultar"
                        )
                );
            }

            inventory.setItem(
                    48,
                    item(
                            Material.ARROW,
                            "<#D39BFF>Anterior",
                            "<gray>Página anterior."
                    )
            );

            inventory.setItem(
                    49,
                    item(
                            Material.SKELETON_SKULL,
                            "<#B44BFF>Registro de muertes",
                            "<gray>Total: <white>" + deaths.size()
                    )
            );

            inventory.setItem(
                    50,
                    item(
                            Material.ARROW,
                            "<#D39BFF>Siguiente",
                            "<gray>Página siguiente."
                    )
            );

            inventory.setItem(
                    45,
                    item(
                            Material.ARROW,
                            "<#D39BFF>Volver",
                            "<gray>Regresar al perfil."
                    )
            );

            open(viewer, inventory);

        } catch (Exception exception) {
            error(viewer, "No se pudo cargar el historial de muertes.");
        }
    }

    // =====================================================
    // ACCIONES DE UNA MUERTE
    // =====================================================

    public void openDeathActions(
            Player viewer,
            UUID target,
            long deathId
    ) {
        try {
            RollbackManager.DeathInfo death = findDeath(target, deathId);

            if (death == null) {
                error(viewer, "No se encontró esa muerte.");
                return;
            }

            Inventory inventory = create(
                    MenuType.DEATH_ACTIONS,
                    target,
                    deathId,
                    0,
                    27,
                    "<#B44BFF>Muerte #" + deathId
            );

            inventory.setItem(
                    11,
                    item(
                            Material.ENDER_PEARL,
                            "<#D39BFF><bold>Teletransportarse",
                            "<gray>Ir al lugar donde ocurrió la muerte.",
                            "<dark_gray> ",
                            "<#B44BFF>▶ <white>Click para teletransportarse"
                    )
            );

            inventory.setItem(
                    15,
                    item(
                            Material.CHEST,
                            "<#D39BFF><bold>Devolver objetos",
                            "<gray>Restaurar los objetos del backup asociado.",
                            "<dark_gray> ",
                            "<#B44BFF>▶ <white>Click para continuar"
                    )
            );

            inventory.setItem(
                    22,
                    item(
                            Material.ARROW,
                            "<#D39BFF>Volver",
                            "<gray>Regresar al historial."
                    )
            );

            open(viewer, inventory);

        } catch (Exception exception) {
            error(viewer, "No se pudo abrir el detalle de la muerte.");
        }
    }

    // =====================================================
    // VISOR DE BACKUP
    // =====================================================

    public void openBackupPreview(
            Player viewer,
            UUID target,
            long backupId
    ) {
        try {
            RollbackManager.InventorySnapshot snapshot =
                    rollback.getBackupContents(backupId);

            if (snapshot == null) {
                error(viewer, "No se encontró ese backup.");
                return;
            }

            Inventory inventory = create(
                    MenuType.PREVIEW,
                    target,
                    backupId,
                    0,
                    54,
                    "<#B44BFF>Visor <dark_gray>● <#D39BFF>Backup #" + backupId
            );

            ItemStack[] contents = snapshot.inventory();

            for (int i = 0; i < Math.min(contents.length, 36); i++) {
                if (contents[i] != null
                        && contents[i].getType() != Material.AIR) {
                    inventory.setItem(i, contents[i].clone());
                }
            }

            ItemStack[] armor = snapshot.armor();

            // Orden de Bukkit: botas, pantalones, pechera, casco.
            // Presentación solicitada: casco, pechera, pantalones, botas.
            int[] armorSlots = {17, 26, 35, 44};
            int[] armorIndexes = {3, 2, 1, 0};

            for (int i = 0; i < armorSlots.length; i++) {
                int armorIndex = armorIndexes[i];

                if (armor != null && armor.length > armorIndex
                        && armor[armorIndex] != null
                        && armor[armorIndex].getType() != Material.AIR) {
                    inventory.setItem(
                            armorSlots[i],
                            armor[armorIndex].clone()
                    );
                }
            }

            ItemStack[] offhand = snapshot.offhand();

            if (offhand != null && offhand.length > 0
                    && offhand[0] != null
                    && offhand[0].getType() != Material.AIR) {
                inventory.setItem(40, offhand[0].clone());
            }

            inventory.setItem(
                    49,
                    item(
                            Material.EXPERIENCE_BOTTLE,
                            "<#D39BFF>Nivel y experiencia",
                            "<gray>Nivel: <white>" + snapshot.level(),
                            "<gray>Experiencia: <white>" + snapshot.totalExp()
                    )
            );

            inventory.setItem(
                    53,
                    item(
                            Material.ARROW,
                            "<#D39BFF>Volver",
                            "<gray>Regresar al historial."
                    )
            );

            open(viewer, inventory);

        } catch (Exception exception) {
            error(viewer, "No se pudo visualizar el backup.");
            plugin.getLogger().severe(
                    "Backup preview: " + exception.getMessage()
            );
        }
    }

    // =====================================================
    // CONFIRMAR RESTAURACIÓN
    // =====================================================

    public void openRestoreConfirmation(
            Player viewer,
            UUID target,
            long backupId
    ) {
        Inventory inventory = create(
                MenuType.CONFIRM,
                target,
                backupId,
                0,
                27,
                "<#B44BFF>Confirmar restauración"
        );

        inventory.setItem(
                11,
                item(
                        Material.LIME_CONCRETE,
                        "<#9DFF67><bold>Confirmar",
                        "<gray>Reemplazar el inventario del jugador.",
                        "<dark_gray> ",
                        "<#9DFF67>▶ <white>Click para restaurar"
                )
        );

        inventory.setItem(
                15,
                item(
                        Material.RED_CONCRETE,
                        "<#FF5B78><bold>Cancelar",
                        "<gray>No realizar ningún cambio."
                )
        );

        open(viewer, inventory);
    }

    // =====================================================
    // EVENTOS DE CLICK
    // =====================================================

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!isRollbackMenu(event.getView().getTopInventory())) {
            return;
        }

        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player viewer)) {
            return;
        }

        if (event.getClickedInventory() == null
                || event.getClickedInventory()
                != event.getView().getTopInventory()) {
            return;
        }

        MenuHolder holder = (MenuHolder)
                event.getView().getTopInventory().getHolder(false);

        int slot = event.getRawSlot();

        if (slot < 0 || slot >= event.getView().getTopInventory().getSize()) {
            return;
        }

        switch (holder.type) {
            case PLAYERS -> handlePlayers(viewer, holder, slot);
            case PROFILE -> handleProfile(viewer, holder, slot);
            case BACKUPS -> handleBackups(viewer, holder, slot);
            case DEATHS -> handleDeaths(viewer, holder, slot);
            case DEATH_ACTIONS -> handleDeathActions(viewer, holder, slot);
            case CONFIRM -> handleConfirm(viewer, holder, slot);
            case PREVIEW -> handlePreview(viewer, holder, slot);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (isRollbackMenu(event.getView().getTopInventory())) {
            event.setCancelled(true);
        }
    }

    // =====================================================
    // NAVEGACIÓN
    // =====================================================

    private void handlePlayers(Player viewer, MenuHolder holder, int slot) {
        if (slot == 45) {
            viewer.closeInventory();
            return;
        }

        if (slot == 48) {
            openPlayers(viewer, Math.max(0, holder.page - 1));
            return;
        }

        if (slot == 50) {
            openPlayers(viewer, holder.page + 1);
            return;
        }

        int index = slotIndex(slot);

        if (index < 0) return;

        try {
            List<RollbackManager.PlayerInfo> players =
                    rollback.getRegisteredPlayers();

            int position = holder.page * 28 + index;

            if (position >= players.size()) return;

            openProfile(viewer, players.get(position).uuid());

        } catch (Exception exception) {
            error(viewer, "No se pudo abrir el perfil.");
        }
    }

    private void handleProfile(Player viewer, MenuHolder holder, int slot) {
        if (slot == 20) {
            openBackups(viewer, holder.target, 0);
        } else if (slot == 24) {
            openDeaths(viewer, holder.target, 0);
        } else if (slot == 49) {
            openPlayers(viewer, 0);
        }
    }

    private void handleBackups(Player viewer, MenuHolder holder, int slot) {
        if (slot == 45) {
            openProfile(viewer, holder.target);
            return;
        }

        if (slot == 48) {
            openBackups(viewer, holder.target, Math.max(0, holder.page - 1));
            return;
        }

        if (slot == 50) {
            openBackups(viewer, holder.target, holder.page + 1);
            return;
        }

        int index = slotIndex(slot);

        if (index < 0) return;

        try {
            List<RollbackManager.BackupInfo> backups =
                    rollback.getBackups(holder.target);

            int position = holder.page * 28 + index;

            if (position >= backups.size()) return;

            long backupId = backups.get(position).id();

            openBackupPreview(viewer, holder.target, backupId);

        } catch (Exception exception) {
            error(viewer, "No se pudo abrir el backup.");
        }
    }

    private void handleDeaths(Player viewer, MenuHolder holder, int slot) {
        if (slot == 45) {
            openProfile(viewer, holder.target);
            return;
        }

        if (slot == 48) {
            openDeaths(viewer, holder.target, Math.max(0, holder.page - 1));
            return;
        }

        if (slot == 50) {
            openDeaths(viewer, holder.target, holder.page + 1);
            return;
        }

        int index = slotIndex(slot);

        if (index < 0) return;

        try {
            List<RollbackManager.DeathInfo> deaths =
                    rollback.getDeaths(holder.target);

            int position = holder.page * 28 + index;

            if (position >= deaths.size()) return;

            openDeathActions(
                    viewer,
                    holder.target,
                    deaths.get(position).id()
            );

        } catch (Exception exception) {
            error(viewer, "No se pudo abrir la muerte.");
        }
    }

    private void handleDeathActions(
            Player viewer,
            MenuHolder holder,
            int slot
    ) {
        if (slot == 22) {
            openDeaths(viewer, holder.target, 0);
            return;
        }

        try {
            RollbackManager.DeathInfo death =
                    findDeath(holder.target, holder.objectId);

            if (death == null) {
                error(viewer, "No se encontró esa muerte.");
                return;
            }

            if (slot == 11) {
                if (!viewer.hasPermission(
                        "extraflagskuveru.rollback.teleport")) {
                    error(viewer, "No tenés permiso para teletransportarte.");
                    return;
                }

                if (rollback.teleportToDeath(viewer, death)) {
                    viewer.sendMessage(title(
                            "<#9DFF67>Te teletransportaste al lugar de la muerte."
                    ));
                    viewer.closeInventory();
                } else {
                    error(viewer, "El mundo de esa muerte no está disponible.");
                }

            } else if (slot == 15) {
                if (death.backupId() <= 0) {
                    error(viewer, "Esta muerte no tiene un backup asociado.");
                    return;
                }

                openRestoreConfirmation(
                        viewer,
                        holder.target,
                        death.backupId()
                );
            }

        } catch (Exception exception) {
            error(viewer, "No se pudo realizar la acción.");
        }
    }

    private void handleConfirm(
            Player viewer,
            MenuHolder holder,
            int slot
    ) {
        if (slot == 15) {
            openDeaths(viewer, holder.target, 0);
            return;
        }

        if (slot != 11) return;

        Player target = Bukkit.getPlayer(holder.target);

        if (target == null) {
            error(viewer, "El jugador debe estar conectado para recibir los objetos.");
            return;
        }

        if (!viewer.hasPermission("extraflagskuveru.rollback")) {
            error(viewer, "No tenés permiso para restaurar backups.");
            return;
        }

        try {
            boolean restored = rollback.restore(
                    viewer,
                    target,
                    holder.objectId
            );

            if (!restored) {
                error(viewer, "No se pudo restaurar el backup.");
                return;
            }

            viewer.sendMessage(title(
                    "<#9DFF67>Backup restaurado correctamente."
            ));

            target.sendMessage(title(
                    "<#D39BFF>Un administrador restauró un backup de tu inventario."
            ));

            viewer.closeInventory();

        } catch (Exception exception) {
            error(viewer, "Error al restaurar el backup.");
            plugin.getLogger().severe(
                    "Rollback restore: " + exception.getMessage()
            );
        }
    }

    private void handlePreview(
            Player viewer,
            MenuHolder holder,
            int slot
    ) {
        if (slot == 53) {
            openBackups(viewer, holder.target, 0);
        }
    }

    // =====================================================
    // UTILIDADES
    // =====================================================

    private int[] contentSlots() {
        return new int[]{
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34,
                37, 38, 39, 40, 41, 42, 43
        };
    }

    private int slotIndex(int slot) {
        int[] slots = contentSlots();

        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == slot) return i;
        }

        return -1;
    }

    private RollbackManager.DeathInfo findDeath(
            UUID target,
            long deathId
    ) throws Exception {
        for (RollbackManager.DeathInfo death : rollback.getDeaths(target)) {
            if (death.id() == deathId) {
                return death;
            }
        }

        return null;
    }

    private String cause(String cause) {
        if (cause == null) return "Muerte mágica";

        return switch (cause.toUpperCase(Locale.ROOT)) {
            case "PLAYER" -> "Asesinado por un jugador";
            case "ENTITY_ATTACK" -> "Ataque de una criatura";
            case "ENTITY_SWEEP_ATTACK" -> "Ataque de barrido";
            case "PROJECTILE" -> "Proyectil";
            case "FALL" -> "Caída";
            case "VOID" -> "Vacío";
            case "LAVA" -> "Lava";
            case "FIRE" -> "Fuego";
            case "DROWNING" -> "Ahogamiento";
            case "SUFFOCATION" -> "Asfixia";
            case "CONTACT" -> "Contacto";
            case "HOT_FLOOR" -> "Bloque caliente";
            case "EXPLOSION" -> "Explosión";
            case "LIGHTNING" -> "Rayo";
            case "POISON" -> "Veneno";
            case "WITHER" -> "Wither";
            case "STARVATION" -> "Hambre";
            case "FREEZE" -> "Congelamiento";
            case "DRAGON_BREATH" -> "Aliento de dragón";
            case "SONIC_BOOM" -> "Rayo sónico";
            case "THORNS" -> "Espinas";
            case "CRAMMING" -> "Aplastamiento";
            case "WORLD_BORDER" -> "Borde del mundo";
            default -> "Muerte mágica";
        };
    }

    private String coords(double x, double y, double z) {
        return String.format(
                Locale.US,
                "%.1f, %.1f, %.1f",
                x, y, z
        );
    }

    private String date(long timestamp) {
        return new SimpleDateFormat(
                "dd/MM/yyyy HH:mm:ss"
        ).format(new Date(timestamp));
    }

    private void error(Player player, String message) {
        player.sendMessage(title("<#FF5B78>" + message));
    }
}
