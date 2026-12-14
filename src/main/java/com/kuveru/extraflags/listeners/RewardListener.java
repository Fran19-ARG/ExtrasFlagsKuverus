package com.kuveru.extraflags.listeners;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.PlayerDeathEvent;

public final class RewardListener implements Listener {
    private final ExtraFlagsKuveru plugin;
    public RewardListener(ExtraFlagsKuveru plugin){this.plugin=plugin;}
    @EventHandler(priority=EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent event){
        Player loser=event.getEntity();
        if(!loser.getWorld().getName().equals(plugin.getConfig().getString("rewards.only-world","netherpvp"))) return;
        Player winner=plugin.combat().getValidAttacker(loser);
        if(winner==null || winner.equals(loser)) { plugin.combat().clear(loser.getUniqueId()); return; }
        var inv=loser.getInventory();
        plugin.rewards().createReward(winner,loser,inv.getStorageContents(),inv.getArmorContents(),inv.getItemInOffHand());
        inv.clear(); inv.setArmorContents(new org.bukkit.inventory.ItemStack[4]); inv.setItemInOffHand(null);
        if(plugin.getConfig().getBoolean("rewards.remove-drops-on-pvp-death",true)) event.getDrops().clear();
        if(plugin.getConfig().getBoolean("rewards.remove-exp-on-pvp-death",true)) event.setDroppedExp(0);
        plugin.combat().clear(loser.getUniqueId());
    }
}
