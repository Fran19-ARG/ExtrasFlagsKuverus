
package com.kuveru.extraflags.listeners;

import com.kuveru.extraflags.ExtraFlagsKuveru;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

public final class MenuListener implements Listener {

    private final ExtraFlagsKuveru plugin;

    public MenuListener(ExtraFlagsKuveru plugin) {
        this.plugin = plugin;
    }

    // =====================================================
    // INVENTORY CLICK
    // =====================================================

    @EventHandler
    public void click(InventoryClickEvent event) {

        String title = PlainTextComponentSerializer.plainText()
                .serialize(event.getView().title());

        // El rollback tiene su propio listener.
        if (title.toUpperCase().contains("ROLLBACK")) {
            return;
        }

        // Mantener el funcionamiento del menú Kuveru.
        if (!title.toUpperCase().contains("KUVERU")) {
            return;
        }

        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        // Evitar procesar clics fuera del inventario superior.
        if (event.getClickedInventory() == null
                || event.getClickedInventory()
                != event.getView().getTopInventory()) {
            return;
        }

        int slot = event.getRawSlot();

        // Reclamar todas las recompensas.
        if (slot == 20) {

            plugin.rewards().claimAll(player);

            player.closeInventory();

        }

        // Cerrar menú.
        else if (slot == 24) {

            player.closeInventory();

        }
    }

    // =====================================================
    // INVENTORY DRAG
    // =====================================================

    @EventHandler
    public void drag(InventoryDragEvent event) {

        String title = PlainTextComponentSerializer.plainText()
                .serialize(event.getView().title());

        // El rollback se gestiona independientemente.
        if (title.toUpperCase().contains("ROLLBACK")) {
            return;
        }

        if (title.toUpperCase().contains("KUVERU")) {
            event.setCancelled(true);
        }
    }
}

