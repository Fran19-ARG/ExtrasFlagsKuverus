package com.kuveru.extraflags.listeners;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class CombatListener implements Listener {
    private final ExtraFlagsKuveru plugin;
    public CombatListener(ExtraFlagsKuveru plugin){this.plugin=plugin;}
    @EventHandler(ignoreCancelled=true)
    public void onDamage(EntityDamageByEntityEvent event){
        if(!(event.getEntity() instanceof Player victim)) return;
        Player attacker=null;
        if(event.getDamager() instanceof Player p) attacker=p;
        else if(event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player p) attacker=p;
        if(attacker!=null) plugin.combat().tag(victim,attacker);
    }
    @EventHandler
    public void onQuit(PlayerQuitEvent event){
        Player loser=event.getPlayer();
        if(!plugin.getConfig().getBoolean("combat.disconnect-is-defeat",true) || !plugin.combat().isTagged(loser)) return;
        Player winner=plugin.combat().getValidAttacker(loser);
        if(winner!=null && winner.isOnline()){
            var inv=loser.getInventory();
            plugin.rewards().createReward(winner,loser,inv.getStorageContents(),inv.getArmorContents(),inv.getItemInOffHand());
            inv.clear(); inv.setArmorContents(new org.bukkit.inventory.ItemStack[4]); inv.setItemInOffHand(null);
        }
        plugin.combat().clear(loser.getUniqueId());
    }
}
