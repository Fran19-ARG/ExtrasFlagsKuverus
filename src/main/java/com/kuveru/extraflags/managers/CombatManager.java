package com.kuveru.extraflags.managers;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import org.bukkit.entity.Player;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class CombatManager {
    private record Hit(UUID attacker, long at) {}
    private final ExtraFlagsKuveru plugin;
    private final Map<UUID, Hit> lastHit = new ConcurrentHashMap<>();
    public CombatManager(ExtraFlagsKuveru plugin){ this.plugin=plugin; }
    public void tag(Player victim, Player attacker){
        if(victim.equals(attacker) || !victim.getWorld().getName().equals(plugin.getConfig().getString("combat.world"))) return;
        lastHit.put(victim.getUniqueId(), new Hit(attacker.getUniqueId(), System.currentTimeMillis()));
    }
    public Player getValidAttacker(Player victim){
        Hit hit=lastHit.get(victim.getUniqueId());
        if(hit==null) return null;
        long max=plugin.getConfig().getLong("combat.valid-attacker-seconds",30)*1000L;
        if(System.currentTimeMillis()-hit.at()>max) return null;
        return plugin.getServer().getPlayer(hit.attacker());
    }
    public boolean isTagged(Player player){
        Hit hit=lastHit.get(player.getUniqueId());
        return hit!=null && System.currentTimeMillis()-hit.at() <= plugin.getConfig().getLong("combat.tag-seconds",15)*1000L;
    }
    public void clear(UUID id){ lastHit.remove(id); }
}
