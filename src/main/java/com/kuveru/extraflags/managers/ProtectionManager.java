package com.kuveru.extraflags.managers;
import com.kuveru.extraflags.ExtraFlagsKuveru;
import org.bukkit.event.entity.EntityDamageEvent;
import java.util.*;
public final class ProtectionManager {
    private final ExtraFlagsKuveru plugin;
    private Set<EntityDamageEvent.DamageCause> causes=EnumSet.noneOf(EntityDamageEvent.DamageCause.class);
    public ProtectionManager(ExtraFlagsKuveru plugin){this.plugin=plugin;reload();}
    public void reload(){
        causes.clear();
        for(String name:plugin.getConfig().getStringList("protection.cancel-damage-causes")){
            try{causes.add(EntityDamageEvent.DamageCause.valueOf(name.toUpperCase(Locale.ROOT));}catch(IllegalArgumentException ignored){}
        }
    }
    public boolean shouldCancel(String world, EntityDamageEvent.DamageCause cause){
        return plugin.getConfig().getBoolean("protection.enabled",true)
            && world.equals(plugin.getConfig().getString("protection.world","netherpvp")) && causes.contains(cause);
    }
}
