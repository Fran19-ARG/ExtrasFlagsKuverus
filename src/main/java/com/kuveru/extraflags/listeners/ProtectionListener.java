package com.kuveru.extraflags.listeners;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import com.kuveru.extraflags.util.Text;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.ShulkerBox;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.persistence.PersistentDataType;

public final class ProtectionListener implements Listener {
    private final ExtraFlagsKuveru plugin;
    public ProtectionListener(ExtraFlagsKuveru plugin){this.plugin=plugin;}
    @EventHandler(ignoreCancelled=true)
    public void damage(EntityDamageEvent e){
        if(e.getEntity() instanceof Player p && plugin.protection().shouldCancel(p.getWorld().getName(),e.getCause())) e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true)
    public void voidCheck(PlayerMoveEvent e){
        if(!plugin.getConfig().getBoolean("anti-void.enabled",true) || e.getTo()==null) return;
        if(!e.getTo().getWorld().getName().equals(plugin.getConfig().getString("anti-void.world","netherpvp"))) return;
        if(e.getTo().getY()>=plugin.getConfig().getDouble("anti-void.minimum-y",40)) return;
        var s=plugin.getConfig().getConfigurationSection("anti-void.safe-spawn");
        if(s==null)return;
        World w=Bukkit.getWorld(s.getString("world","netherpvp")); if(w==null)return;
        e.getPlayer().teleport(new Location(w,s.getDouble("x"),s.getDouble("y"),s.getDouble("z"),(float)s.getDouble("yaw"),(float)s.getDouble("pitch")));
        Text.send(plugin,e.getPlayer(),"teleported");
    }
    @EventHandler(ignoreCancelled=true)
    public void place(BlockPlaceEvent e){
        if(!plugin.getConfig().getBoolean("protection.protect-reward-shulkers",true))return;
        ItemStack item=e.getItemInHand();
        if(!(item.getItemMeta() instanceof BlockStateMeta meta))return;
        if(meta.getPersistentDataContainer().has(plugin.rewards().rewardKey(),PersistentDataType.BYTE)){
            // The block keeps its PDC when the BlockStateMeta is placed by Bukkit.
        }
    }
    @EventHandler(ignoreCancelled=true)
    public void open(InventoryOpenEvent e){
        if(!(e.getPlayer() instanceof Player p))return;
        if(!(e.getInventory().getHolder() instanceof ShulkerBox box))return;
        String owner=box.getPersistentDataContainer().get(plugin.rewards().winnerKey(),PersistentDataType.STRING);
        if(owner!=null && !owner.equals(p.getUniqueId().toString())){e.setCancelled(true);Text.send(plugin,p,"not-owner");}
    }
    @EventHandler(ignoreCancelled=true)
    public void breakBlock(BlockBreakEvent e){
        BlockState state=e.getBlock().getState();
        if(state instanceof ShulkerBox box && box.getPersistentDataContainer().has(plugin.rewards().winnerKey(),PersistentDataType.STRING)){
            String owner=box.getPersistentDataContainer().get(plugin.rewards().winnerKey(),PersistentDataType.STRING);
            if(!e.getPlayer().getUniqueId().toString().equals(owner)){e.setCancelled(true);Text.send(plugin,e.getPlayer(),"not-owner");}
        }
    }
}
