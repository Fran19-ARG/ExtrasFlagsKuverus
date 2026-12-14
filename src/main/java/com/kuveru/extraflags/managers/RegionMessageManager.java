package com.kuveru.extraflags.managers;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import com.kuveru.extraflags.util.Text;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.bukkit.BukkitAdapter;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import java.util.*;

public final class RegionMessageManager {
    private final ExtraFlagsKuveru plugin;
    private final Map<UUID,Set<String>> inside=new HashMap<>();
    private BukkitTask task;
    public RegionMessageManager(ExtraFlagsKuveru plugin){this.plugin=plugin;}
    public void start(){schedule();}
    public void stop(){if(task!=null)task.cancel();}
    public void reload(){inside.clear();schedule();}
    private void schedule(){
        stop();
        if(!plugin.getConfig().getBoolean("region-messages.enabled",true))return;
        long interval=Math.max(2,plugin.getConfig().getLong("region-messages.check-interval-ticks",10));
        task=Bukkit.getScheduler().runTaskTimer(plugin,this::tick,20,interval);
    }
    private void tick(){
        if(!Bukkit.getPluginManager().isPluginEnabled("WorldGuard"))return;
        for(Player p:Bukkit.getOnlinePlayers()){
            Set<String> now=new HashSet<>();
            try{
                var query=WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery();
                for(ProtectedRegion region:query.getApplicableRegions(BukkitAdapter.adapt(p.getLocation()))){
                    String id=region.getId().toLowerCase(Locale.ROOT);
                    var sec=plugin.getConfig().getConfigurationSection("region-messages.regions."+id);
                    if(sec==null)continue;
                    if(!p.getWorld().getName().equals(sec.getString("world",p.getWorld().getName())))continue;
                    String perm=sec.getString("permission","");
                    if(perm!=null&&!perm.isBlank()&&!p.hasPermission(perm))continue;
                    now.add(id);
                    if(!inside.getOrDefault(p.getUniqueId(),Set.of()).contains(id)){
                        p.showTitle(net.kyori.adventure.title.Title.title(
                            Text.component(sec.getString("title","")),
                            Text.component(sec.getString("subtitle",""))));
                        Text.sendRaw(p,plugin.getConfig().getString("settings.prefix","")+plugin.getConfig().getString("messages.region-enter","").replace("%region%",id));
                    }
                }
            }catch(Exception ex){plugin.getLogger().fine("WorldGuard region query: "+ex.getMessage());}
            inside.put(p.getUniqueId(),now);
        }
    }
}
