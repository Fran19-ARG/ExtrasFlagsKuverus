package com.kuveru.extraflags.managers;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import com.kuveru.extraflags.database.*;
import com.kuveru.extraflags.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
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
    private final NamespacedKey winnerKey, loserKey, rewardKey;
    public RewardManager(ExtraFlagsKuveru plugin, DatabaseManager db){
        this.plugin=plugin; this.db=db;
        winnerKey=new NamespacedKey(plugin,"winner"); loserKey=new NamespacedKey(plugin,"loser"); rewardKey=new NamespacedKey(plugin,"reward");
    }
    public NamespacedKey winnerKey(){return winnerKey;} public NamespacedKey loserKey(){return loserKey;} public NamespacedKey rewardKey(){return rewardKey;}

    public void createReward(Player winner, Player loser, ItemStack[] storage, ItemStack[] armor, ItemStack offhand){
        if(!plugin.getConfig().getBoolean("rewards.enabled",true)) return;
        List<ItemStack> all=new ArrayList<>();
        add(all,storage); add(all,armor); add(all,new ItemStack[]{offhand});
        all.removeIf(i -> i==null || i.getType().isAir());
        if(all.isEmpty()) return;
        List<ItemStack> boxes=makeBoxes(winner,loser,all);
        try(Connection c=db.connection(); PreparedStatement p=c.prepareStatement("INSERT INTO rewards(winner,loser,item,created_at) VALUES(?,?,?,?)")){
            for(ItemStack box:boxes){ p.setString(1,winner.getUniqueId().toString()); p.setString(2,loser.getName()); p.setBytes(3,ItemCodec.encode(box)); p.setLong(4,System.currentTimeMillis()); p.addBatch(); }
            p.executeBatch();
            try(PreparedStatement h=c.prepareStatement("INSERT INTO history(winner,loser,created_at) VALUES(?,?,?)")){
                h.setString(1,winner.getUniqueId().toString()); h.setString(2,loser.getName()); h.setLong(3,System.currentTimeMillis()); h.executeUpdate();
            }
            claimNext(winner);
            Text.send(plugin,winner,"reward-created");
        }catch(Exception ex){ plugin.getLogger().severe("No se pudo guardar el botin: "+ex.getMessage()); Text.send(plugin,winner,"database-error"); }
    }
    private void add(List<ItemStack> list, ItemStack[] items){ if(items!=null) for(ItemStack i:items) if(i!=null&&!i.getType().isAir()) list.add(i.clone()); }
    private List<ItemStack> makeBoxes(Player winner, Player loser, List<ItemStack> items){
        List<ItemStack> result=new ArrayList<>();
        int index=0;
        while(index<items.size()){
            ItemStack box=new ItemStack(Material.PURPLE_SHULKER_BOX);
            BlockStateMeta meta=(BlockStateMeta)box.getItemMeta();
            ShulkerBox state=(ShulkerBox)meta.getBlockState();
            Inventory inv=state.getInventory();
            int slot=0;
            while(index<items.size() && slot<inv.getSize()) inv.setItem(slot++,items.get(index++));
            state.update();
            meta.setBlockState(state);
            String name=plugin.getConfig().getString("rewards.shulker-name","<light_purple>BOTÍN DE %loser%").replace("%loser%",loser.getName());
            meta.displayName(Text.component(name));
            List<Component> lore=new ArrayList<>();
            for(String line:plugin.getConfig().getStringList("rewards.lore"))
                lore.add(Text.component(line.replace("%loser%",loser.getName()).replace("%winner%",winner.getName())));
            meta.lore(lore);
            meta.getPersistentDataContainer().set(winnerKey,PersistentDataType.STRING,winner.getUniqueId().toString());
            meta.getPersistentDataContainer().set(loserKey,PersistentDataType.STRING,loser.getUniqueId().toString());
            meta.getPersistentDataContainer().set(rewardKey,PersistentDataType.BYTE,(byte)1);
            box.setItemMeta(meta);
            result.add(box);
        }
        return result;
    }
    public int pending(UUID winner){
        try(PreparedStatement p=db.connection().prepareStatement("SELECT COUNT(*) FROM rewards WHERE winner=?")){
            p.setString(1,winner.toString()); try(ResultSet r=p.executeQuery()){return r.next()?r.getInt(1):0;}
        }catch(SQLException e){return -1;}
    }
    public boolean claimNext(Player player){
        try(Connection c=db.connection()){
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement("SELECT id,item FROM rewards WHERE winner=? ORDER BY id LIMIT 1")){
                p.setString(1,player.getUniqueId().toString());
                try(ResultSet r=p.executeQuery()){
                    if(!r.next()){c.rollback();return false;}
                    long id=r.getLong("id"); ItemStack item=ItemCodec.decode(r.getBytes("item"));
                    if(!player.getInventory().addItem(item).isEmpty()){c.rollback();Text.send(plugin,player,"inventory-full");return false;}
                    try(PreparedStatement d=c.prepareStatement("DELETE FROM rewards WHERE id=? AND winner=?")){
                        d.setLong(1,id); d.setString(2,player.getUniqueId().toString()); d.executeUpdate();
                    }
                    c.commit(); Text.send(plugin,player,"claimed"); return true;
                }
            }catch(Exception e){c.rollback();throw e;}
            finally{c.setAutoCommit(true);}
        }catch(Exception e){plugin.getLogger().warning("Error reclamando recompensa: "+e.getMessage());return false;}
    }
    public int claimAll(Player player){int n=0; while(claimNext(player)) n++; return n;}
    public boolean clear(UUID player){
        try(PreparedStatement p=db.connection().prepareStatement("DELETE FROM rewards WHERE winner=?")){p.setString(1,player.toString());return p.executeUpdate()>0;}catch(SQLException e){return false;}
    }
    public boolean returnRewards(UUID winner, String loserName){
        try(PreparedStatement p=db.connection().prepareStatement("DELETE FROM rewards WHERE winner=? AND loser=?")){p.setString(1,winner.toString());p.setString(2,loserName);return p.executeUpdate()>0;}catch(SQLException e){return false;}
    }
}
