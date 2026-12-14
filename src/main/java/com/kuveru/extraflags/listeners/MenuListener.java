package com.kuveru.extraflags.listeners;
import com.kuveru.extraflags.ExtraFlagsKuveru;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.entity.Player;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
public final class MenuListener implements Listener {
    private final ExtraFlagsKuveru plugin;
    public MenuListener(ExtraFlagsKuveru plugin){this.plugin=plugin;}
    @EventHandler
    public void click(InventoryClickEvent e){
        String title=PlainTextComponentSerializer.plainText().serialize(e.getView().title());
        if(!title.toUpperCase().contains("KUVERU"))return;
        e.setCancelled(true);
        if(!(e.getWhoClicked() instanceof Player p))return;
        if(e.getRawSlot()==20){plugin.rewards().claimAll(p);p.closeInventory();}
        else if(e.getRawSlot()==24)p.closeInventory();
    }
    @EventHandler
    public void drag(InventoryDragEvent e){
        String title=PlainTextComponentSerializer.plainText().serialize(e.getView().title());
        if(title.toUpperCase().contains("KUVERU"))e.setCancelled(true);
    }
}
