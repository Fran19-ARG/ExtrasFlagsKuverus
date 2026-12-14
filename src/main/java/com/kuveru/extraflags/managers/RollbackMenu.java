package com.kuveru.extraflags.managers;

import com.kuveru.extraflags.ExtraFlagsKuveru;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

public final class RollbackMenu implements Listener {

    private static final LegacyComponentSerializer LEGACY =
            LegacyComponentSerializer.legacyAmpersand();

    private static final int SIZE = 54;
    private static final int PAGE_SIZE = 28;

    private final ExtraFlagsKuveru plugin;
    private final RollbackManager rollback;

    public RollbackMenu(
            ExtraFlagsKuveru plugin,
            RollbackManager rollback
    ) {
        this.plugin = plugin;
        this.rollback = rollback;

        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    // =========================================================
    // JUGADORES
    // =========================================================

    public void openPlayers(Player viewer) {
        openPlayers(viewer, 0);
    }

    private void openPlayers(Player viewer, int page) {

        List<OfflinePlayer> players = new ArrayList<>();

        for (OfflinePlayer offline : Bukkit.getOfflinePlayers()) {
            if (offline.getUniqueId() != null && offline.getName() != null) {
                players.add(offline);
            }
        }

        players.sort((a, b) ->
                a.getName().compareToIgnoreCase(b.getName())
        );

        MenuHolder holder = new MenuHolder(
                MenuType.PLAYERS,
                null,
                page,
                -1
        );

        Inventory inventory = createInventory(
                holder,
                "&#9DFF67● &8Rollback &7| &fJugadores"
        );

        fillBackground(inventory);

        int start = page * PAGE_SIZE;
        int end = Math.min(start + PAGE_SIZE, players.size());

        int[] slots = contentSlots();

        int index = 0;

        for (int i = start; i < end; i++) {

            OfflinePlayer offline = players.get(i);

            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();

            if (meta != null) {
                meta.setOwningPlayer(offline);

                meta.displayName(color(
                        "&#D39BFF● &f" + offline.getName()
                ));

                List<Component> lore = new ArrayList<>();

                lore.add(color("&8Información del jugador"));
                lore.add(Component.empty());

                lore.add(color(
                        "&7Estado: "
                                + (offline.isOnline()
                                ? "&#96FF5DEn línea"
                                : "&cDesconectado")
                ));

                lore.add(Component.empty());
                lore.add(color("&#9DFF67▶ &fClick para abrir perfil"));

                meta.lore(lore);
                head.setItemMeta(meta);
            }

            inventory.setItem(slots[index++], head);
        }

        addNavigation(inventory, page, players.size());

        inventory.setItem(
                45,
                createItem(
                        Material.BARRIER,
                        "&c✘ Cerrar",
                        "&7Cerrar este menú."
                )
        );

        holder.setInventory(inventory);
        viewer.openInventory(inventory);
    }

    // =========================================================
    // PERFIL
    // =========================================================

    public void openProfile(Player viewer, OfflinePlayer target) {

        MenuHolder holder = new MenuHolder(
                MenuType.PROFILE,
                target.getUniqueId(),
                0,
                -1
        );

        Inventory inventory = createInventory(
                holder,
                "&#D39BFF● &8Perfil &7| &f" + target.getName()
        );

        fillBackground(inventory);

        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta skull = (SkullMeta) head.getItemMeta();

        if (skull != null) {
            skull.setOwningPlayer(target);

            skull.displayName(color(
                    "&#D39BFF● &f" + target.getName()
            ));

            skull.lore(List.of(
                    color("&8Información del jugador"),
                    Component.empty(),
                    color("&7UUID: &f" + target.getUniqueId()),
                    color("&7Estado: " + (
                            target.isOnline()
                                    ? "&#96FF5DEn línea"
                                    : "&cDesconectado"
                    ))
            ));

            head.setItemMeta(skull);
        }

        inventory.setItem(13, head);

        inventory.setItem(
                20,
                createItem(
                        Material.CHEST,
                        "&#39DAFFᴛᴜꜱ ʙᴀᴄᴋᴜᴘꜱ",
                        "&7Consultar las copias de seguridad.",
                        "",
                        "&#39DAFF▶ &fClick para abrir"
                )
        );

        inventory.setItem(
                24,
                createItem(
                        Material.PAPER,
                        "&#FF8A3Dʜɪꜱᴛᴏʀɪᴀʟ ᴅᴇ ᴍᴜᴇʀᴛᴇꜱ",
                        "&7Consultar las muertes registradas.",
                        "",
                        "&#FF8A3D▶ &fClick para abrir"
                )
        );

        inventory.setItem(
                49,
                createItem(
                        Material.ARROW,
                        "&7Volver",
                        "&8Volver a la lista de jugadores."
                )
        );

        holder.setInventory(inventory);
        viewer.openInventory(inventory);
    }

    // =========================================================
    // BACKUPS
    // =========================================================

    public void openBackups(
            Player viewer,
            OfflinePlayer target
    ) {
        openBackups(viewer, target, 0);
    }

    private void openBackups(
            Player viewer,
            OfflinePlayer target,
            int page
    ) {

        List<RollbackManager.BackupInfo> backups =
                rollback.getBackups(target.getUniqueId());

        MenuHolder holder = new MenuHolder(
                MenuType.BACKUPS,
                target.getUniqueId(),
                page,
                -1
        );

        Inventory inventory = createInventory(
                holder,
                "&#39DAFF● &8Backups &7| &f" + target.getName()
        );

        fillBackground(inventory);

        int start = page * PAGE_SIZE;
        int end = Math.min(start + PAGE_SIZE, backups.size());

        int[] slots = contentSlots();

        int index = 0;

        for (int i = start; i < end; i++) {

            RollbackManager.BackupInfo backup = backups.get(i);

            Material material = backup.returned()
                    ? Material.GRAY_SHULKER_BOX
                    : Material.CHEST;

            inventory.setItem(
                    slots[index++],
                    createItem(
                            material,
                            "&#39DAFF● &fBackup #" + backup.id(),
                            "&8Información del backup",
                            "",
                            "&7Jugador: &f" + backup.playerName(),
                            "&7Motivo: &f" + backup.reason(),
                            "&7Fecha: &f" + formatDate(backup.createdAt()),
                            "",
                            "&7Devuelto: " + (
                                    backup.returned()
                                            ? "&aSí"
                                            : "&cNo"
                            ),
                            "",
                            "&#39DAFF▶ &fClick para visualizar"
                    )
            );
        }

        addNavigation(inventory, page, backups.size());

        inventory.setItem(
                45,
                createItem(
                        Material.ARROW,
                        "&7Volver",
                        "&8Volver al perfil."
                )
        );

        holder.setInventory(inventory);
        viewer.openInventory(inventory);
    }

    // =========================================================
    // VISTA PREVIA DEL BACKUP
    // =========================================================

    private void openBackupPreview(
            Player viewer,
            UUID targetUuid,
            long backupId
    ) {

        RollbackManager.BackupData backup =
                rollback.getBackupContents(backupId);

        if (backup == null) {
            viewer.sendMessage("§cNo se pudo leer ese backup.");
            return;
        }

        MenuHolder holder = new MenuHolder(
                MenuType.BACKUP_PREVIEW,
                targetUuid,
                0,
                backupId
        );

        Inventory inventory = createInventory(
                holder,
                "&#39DAFF● &8Vista previa &7| &f#" + backupId
        );

        fillBackground(inventory);

        ItemStack[] storage = backup.getStorage();

        if (storage != null) {
            for (int i = 0; i < Math.min(storage.length, 36); i++) {

                ItemStack item = storage[i];

                if (item != null && !item.getType().isAir()) {
                    inventory.setItem(i, item.clone());
                }
            }
        }

        ItemStack[] armor = backup.getArmor();

        if (armor != null) {

            int[] armorSlots = {45, 46, 47, 48};

            for (int i = 0; i < Math.min(armor.length, 4); i++) {

                ItemStack item = armor[i];

                if (item != null && !item.getType().isAir()) {
                    inventory.setItem(
                            armorSlots[i],
                            item.clone()
                    );
                }
            }
        }

        ItemStack offhand = backup.getOffhand();

        if (offhand != null && !offhand.getType().isAir()) {
            inventory.setItem(49, offhand.clone());
        }

        inventory.setItem(
                50,
                createItem(
                        Material.LIME_DYE,
                        "&#96FF5Dᴅᴇᴠᴏʟᴠᴇʀ ᴏʙᴊᴇᴛᴏꜱ",
                        "&7Añadir los objetos al inventario actual.",
                        "&7No reemplaza el inventario actual.",
                        "",
                        "&#96FF5D▶ &fClick para devolver"
                )
        );

        inventory.setItem(
                53,
                createItem(
                        Material.ARROW,
                        "&7Volver",
                        "&8Volver a los backups."
                )
        );

        holder.setInventory(inventory);
        viewer.openInventory(inventory);
    }

    // =========================================================
    // HISTORIAL DE MUERTES
    // =========================================================

    public void openDeaths(
            Player viewer,
            OfflinePlayer target
    ) {
        openDeaths(viewer, target, 0);
    }

    private void openDeaths(
            Player viewer,
            OfflinePlayer target,
            int page
    ) {

        List<RollbackManager.DeathInfo> deaths =
                rollback.getDeaths(target.getUniqueId());

        MenuHolder holder = new MenuHolder(
                MenuType.DEATHS,
                target.getUniqueId(),
                page,
                -1
        );

        Inventory inventory = createInventory(
                holder,
                "&#FF8A3D● &8Muertes &7| &f" + target.getName()
        );

        fillBackground(inventory);

        int start = page * PAGE_SIZE;
        int end = Math.min(start + PAGE_SIZE, deaths.size());

        int[] slots = contentSlots();

        int index = 0;

        for (int i = start; i < end; i++) {

            RollbackManager.DeathInfo death = deaths.get(i);

            inventory.setItem(
                    slots[index++],
                    createItem(
                            Material.SKELETON_SKULL,
                            "&#FF6B6B● &fMuerte #" + death.id(),
                            "&8Información de la muerte",
                            "",
                            "&7Jugador: &f" + death.playerName(),
                            "&7Causa: &f" + death.cause(),
                            "&7Atacante: &f" + (
                                    death.attackerName() == null
                                            ? "Ninguno"
                                            : death.attackerName()
                            ),
                            "&7Mundo: &f" + death.world(),
                            "&7Fecha: &f" + formatDate(death.createdAt()),
                            "",
                            "&#FF8A3D▶ &fClick para ver acciones"
                    )
            );
        }

        addNavigation(inventory, page, deaths.size());

        inventory.setItem(
                45,
                createItem(
                        Material.ARROW,
                        "&7Volver",
                        "&8Volver al perfil."
                )
        );

        holder.setInventory(inventory);
        viewer.openInventory(inventory);
    }

    // =========================================================
    // ACCIONES DE MUERTE
    // =========================================================

    private void openDeathActions(
            Player viewer,
            UUID targetUuid,
            RollbackManager.DeathInfo death
    ) {

        MenuHolder holder = new MenuHolder(
                MenuType.DEATH_ACTIONS,
                targetUuid,
                0,
                death.backupId()
        );

        holder.death = death;

        Inventory inventory = createInventory(
                holder,
                "&#FF8A3D● &8Acciones de muerte"
        );

        fillBackground(inventory);

        inventory.setItem(
                11,
                createItem(
                        Material.ENDER_PEARL,
                        "&#39DAFFᴛᴇʟᴇᴛʀᴀɴꜱᴘᴏʀᴛᴀʀ",
                        "&7Ir a la ubicación exacta de la muerte.",
                        "",
                        "&#39DAFF▶ &fClick para teletransportarte"
                )
        );

        inventory.setItem(
                15,
                createItem(
                        Material.CHEST,
                        "&#96FF5Dᴅᴇᴠᴏʟᴠᴇʀ ᴏʙᴊᴇᴛᴏꜱ",
                        "&7Devolver los objetos del backup asociado.",
                        "&7No reemplaza el inventario actual.",
                        "",
                        "&#96FF5D▶ &fClick para devolver"
                )
        );

        inventory.setItem(
                22,
                createItem(
                        Material.ARROW,
                        "&7Volver",
                        "&8Volver al historial de muertes."
                )
        );

        holder.setInventory(inventory);
        viewer.openInventory(inventory);
    }

    // =========================================================
    // CONFIRMACIÓN DE RESTAURACIÓN COMPLETA
    // =========================================================

    private void openRestoreConfirmation(
            Player viewer,
            UUID targetUuid,
            long backupId
    ) {

        MenuHolder holder = new MenuHolder(
                MenuType.CONFIRM_RESTORE,
                targetUuid,
                0,
                backupId
        );

        Inventory inventory = createInventory(
                holder,
                "&#FF6B6B● &8Confirmar restauración"
        );

        fillBackground(inventory);

        inventory.setItem(
                11,
                createItem(
                        Material.LIME_CONCRETE,
                        "&#96FF5D✔ Confirmar",
                        "&7Reemplazar el inventario actual",
                        "&7con el contenido del backup.",
                        "",
                        "&#96FF5D▶ &fClick para confirmar"
                )
        );

        inventory.setItem(
                15,
                createItem(
                        Material.RED_CONCRETE,
                        "&c✘ Cancelar",
                        "&7No realizar la restauración."
                )
        );

        holder.setInventory(inventory);
        viewer.openInventory(inventory);
    }

    // =========================================================
    // EVENTOS
    // =========================================================

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {

        if (!(event.getWhoClicked() instanceof Player viewer)) return;

        Inventory top = event.getView().getTopInventory();

        if (!(top.getHolder(false) instanceof MenuHolder holder)) {
            return;
        }

        if (event.getClickedInventory() == null) return;

        event.setCancelled(true);

        if (event.getClickedInventory() != top) return;

        int slot = event.getRawSlot();

        switch (holder.type) {

            case PLAYERS -> handlePlayers(viewer, holder, slot);

            case PROFILE -> handleProfile(viewer, holder, slot);

            case BACKUPS -> handleBackups(viewer, holder, slot);

            case BACKUP_PREVIEW ->
                    handleBackupPreview(viewer, holder, slot);

            case DEATHS -> handleDeaths(viewer, holder, slot);

            case DEATH_ACTIONS ->
                    handleDeathActions(viewer, holder, slot);

            case CONFIRM_RESTORE ->
                    handleConfirm(viewer, holder, slot);
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {

        if (event.getView().getTopInventory()
                .getHolder(false) instanceof MenuHolder) {
            event.setCancelled(true);
        }
    }

    // =========================================================
    // HANDLERS
    // =========================================================

    private void handlePlayers(
            Player viewer,
            MenuHolder holder,
            int slot
    ) {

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

        ItemStack clicked = viewer.getOpenInventory()
                .getTopInventory()
                .getItem(slot);

        if (clicked == null || clicked.getType() != Material.PLAYER_HEAD) {
            return;
        }

        int index = getContentIndex(slot);

        if (index < 0) return;

        List<OfflinePlayer> players = new ArrayList<>();

        for (OfflinePlayer offline : Bukkit.getOfflinePlayers()) {
            if (offline.getName() != null) {
                players.add(offline);
            }
        }

        players.sort((a, b) ->
                a.getName().compareToIgnoreCase(b.getName())
        );

        int playerIndex = holder.page * PAGE_SIZE + index;

        if (playerIndex >= players.size()) return;

        openProfile(viewer, players.get(playerIndex));
    }

    private void handleProfile(
            Player viewer,
            MenuHolder holder,
            int slot
    ) {

        OfflinePlayer target = Bukkit.getOfflinePlayer(holder.targetUuid);

        if (slot == 20) {
            openBackups(viewer, target);
        }

        if (slot == 24) {
            openDeaths(viewer, target);
        }

        if (slot == 49) {
            openPlayers(viewer);
        }
    }

    private void handleBackups(
            Player viewer,
            MenuHolder holder,
            int slot
    ) {

        if (slot == 45) {
            openProfile(viewer, Bukkit.getOfflinePlayer(holder.targetUuid));
            return;
        }

        if (slot == 48) {
            openBackups(
                    viewer,
                    Bukkit.getOfflinePlayer(holder.targetUuid),
                    Math.max(0, holder.page - 1)
            );
            return;
        }

        if (slot == 50) {
            openBackups(
                    viewer,
                    Bukkit.getOfflinePlayer(holder.targetUuid),
                    holder.page + 1
            );
            return;
        }

        int index = getContentIndex(slot);

        if (index < 0) return;

        List<RollbackManager.BackupInfo> backups =
                rollback.getBackups(holder.targetUuid);

        int backupIndex = holder.page * PAGE_SIZE + index;

        if (backupIndex >= backups.size()) return;

        RollbackManager.BackupInfo backup = backups.get(backupIndex);

        openBackupPreview(
                viewer,
                holder.targetUuid,
                backup.id()
        );
    }

    private void handleBackupPreview(
            Player viewer,
            MenuHolder holder,
            int slot
    ) {

        if (slot == 53) {
            openBackups(
                    viewer,
                    Bukkit.getOfflinePlayer(holder.targetUuid)
            );
            return;
        }

        if (slot == 50) {

            Player target = Bukkit.getPlayer(holder.targetUuid);

            if (target == null) {
                viewer.sendMessage("§cEl jugador debe estar conectado.");
                return;
            }

            boolean success = rollback.returnObjects(
                    target,
                    holder.objectId
            );

            if (success) {
                viewer.sendMessage("§aDevolución realizada.");
                target.sendMessage("§aHas recibido los objetos de un backup.");
            }

            viewer.closeInventory();
        }
    }

    private void handleDeaths(
            Player viewer,
            MenuHolder holder,
            int slot
    ) {

        if (slot == 45) {
            openProfile(viewer, Bukkit.getOfflinePlayer(holder.targetUuid));
            return;
        }

        if (slot == 48) {
            openDeaths(
                    viewer,
                    Bukkit.getOfflinePlayer(holder.targetUuid),
                    Math.max(0, holder.page - 1)
            );
            return;
        }

        if (slot == 50) {
            openDeaths(
                    viewer,
                    Bukkit.getOfflinePlayer(holder.targetUuid),
                    holder.page + 1
            );
            return;
        }

        int index = getContentIndex(slot);

        if (index < 0) return;

        List<RollbackManager.DeathInfo> deaths =
                rollback.getDeaths(holder.targetUuid);

        int deathIndex = holder.page * PAGE_SIZE + index;

        if (deathIndex >= deaths.size()) return;

        openDeathActions(
                viewer,
                holder.targetUuid,
                deaths.get(deathIndex)
        );
    }

    private void handleDeathActions(
            Player viewer,
            MenuHolder holder,
            int slot
    ) {

        RollbackManager.DeathInfo death = holder.death;

        if (death == null) return;

        if (slot == 11) {

            if (!rollback.teleportToDeath(viewer, death)) {
                viewer.sendMessage("§cNo se pudo encontrar el mundo de esa muerte.");
            } else {
                viewer.sendMessage("§aTe has teletransportado al lugar de la muerte.");
            }

            viewer.closeInventory();
            return;
        }

        if (slot == 15) {

            Player target = Bukkit.getPlayer(holder.targetUuid);

            if (target == null) {
                viewer.sendMessage("§cEl jugador debe estar conectado.");
                return;
            }

            boolean success = rollback.returnObjects(
                    target,
                    death.backupId()
            );

            if (success) {
                viewer.sendMessage("§aObjetos devueltos correctamente.");
                target.sendMessage("§aHas recibido los objetos de tu muerte.");
            }

            viewer.closeInventory();
            return;
        }

        if (slot == 22) {
            openDeaths(
                    viewer,
                    Bukkit.getOfflinePlayer(holder.targetUuid)
            );
        }
    }

    private void handleConfirm(
            Player viewer,
            MenuHolder holder,
            int slot
    ) {

        if (slot == 15) {
            openBackups(
                    viewer,
                    Bukkit.getOfflinePlayer(holder.targetUuid)
            );
            return;
        }

        if (slot != 11) return;

        Player target = Bukkit.getPlayer(holder.targetUuid);

        if (target == null) {
            viewer.sendMessage("§cEl jugador debe estar conectado.");
            return;
        }

        boolean success = rollback.restore(
                viewer,
                target,
                holder.objectId
        );

        if (success) {
            viewer.sendMessage("§aRestauración completada.");
        }

        viewer.closeInventory();
    }

    // =========================================================
    // INVENTARIOS Y DECORACIÓN
    // =========================================================

    private Inventory createInventory(
            MenuHolder holder,
            String title
    ) {
        return Bukkit.createInventory(
                holder,
                SIZE,
                color(title)
        );
    }

    private void fillBackground(Inventory inventory) {

        ItemStack background = createItem(
                Material.BLACK_STAINED_GLASS_PANE,
                "&8 ",
                ""
        );

        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, background);
        }

        ItemStack separator = createItem(
                Material.PURPLE_STAINED_GLASS_PANE,
                "&#9DFF67 ",
                ""
        );

        for (int slot = 0; slot < 9; slot++) {
            inventory.setItem(slot, separator);
        }
    }

    private void addNavigation(
            Inventory inventory,
            int page,
            int total
    ) {

        inventory.setItem(
                48,
                createItem(
                        Material.ARROW,
                        "&#39DAFF◀ Anterior",
                        "&7Página anterior."
                )
        );

        inventory.setItem(
                49,
                createItem(
                        Material.PAPER,
                        "&#D39BFF● Página " + (page + 1),
                        "&7Registros: &f" + total
                )
        );

        inventory.setItem(
                50,
                createItem(
                        Material.ARROW,
                        "&#39DAFFSiguiente ▶",
                        "&7Página siguiente."
                )
        );
    }

    private ItemStack createItem(
            Material material,
            String name,
            String... lore
    ) {

        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        if (meta == null) return item;

        meta.displayName(color(name));

        List<Component> lines = new ArrayList<>();

        for (String line : lore) {
            lines.add(color(line));
        }

        meta.lore(lines);

        item.setItemMeta(meta);

        return item;
    }

    private Component color(String text) {
        return LEGACY.deserialize(text);
    }

    // =========================================================
    // UTILIDADES
    // =========================================================

    private String formatDate(long timestamp) {

        return new SimpleDateFormat("dd/MM/yyyy HH:mm:ss")
                .format(new Date(timestamp));
    }

    private int[] contentSlots() {

        return new int[]{
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34,
                37, 38, 39, 40, 41, 42, 43
        };
    }

    private int getContentIndex(int slot) {

        int[] slots = contentSlots();

        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == slot) return i;
        }

        return -1;
    }

    // =========================================================
    // HOLDER
    // =========================================================

    private enum MenuType {
        PLAYERS,
        PROFILE,
        BACKUPS,
        BACKUP_PREVIEW,
        DEATHS,
        DEATH_ACTIONS,
        CONFIRM_RESTORE
    }

    private static final class MenuHolder implements InventoryHolder {

        private final MenuType type;
        private final UUID targetUuid;
        private final int page;
        private final long objectId;

        private RollbackManager.DeathInfo death;

        private Inventory inventory;

        private MenuHolder(
                MenuType type,
                UUID targetUuid,
                int page,
                long objectId
        ) {
            this.type = type;
            this.targetUuid = targetUuid;
            this.page = page;
            this.objectId = objectId;
        }

        private void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
