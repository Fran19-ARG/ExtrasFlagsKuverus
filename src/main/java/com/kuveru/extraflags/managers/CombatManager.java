
package com.kuveru.extraflags.managers;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CombatManager {

    private record Hit(UUID attacker, long at) {}

    private final ExtraFlagsKuveru plugin;

    private final Map<UUID, Hit> lastHit =
            new ConcurrentHashMap<>();

    public CombatManager(ExtraFlagsKuveru plugin) {
        this.plugin = plugin;
    }

    public void tag(Player victim, Player attacker) {

        if (victim.equals(attacker)) return;

        if (!plugin.getConfig().getBoolean("combat.enabled", true)) {
            return;
        }

        String world = plugin.getConfig().getString(
                "combat.world", "netherpvp"
        );

        if (!victim.getWorld().getName().equalsIgnoreCase(world)) {
            return;
        }

        lastHit.put(
                victim.getUniqueId(),
                new Hit(
                        attacker.getUniqueId(),
                        System.currentTimeMillis()
                )
        );
    }

    public Player getValidAttacker(Player victim) {

        UUID attackerId = getValidAttackerUUID(victim);

        if (attackerId == null) return null;

        return plugin.getServer().getPlayer(attackerId);
    }

    public UUID getValidAttackerUUID(Player victim) {

        Hit hit = lastHit.get(victim.getUniqueId());

        if (hit == null) return null;

        long max = plugin.getConfig().getLong(
                "combat.valid-attacker-seconds", 30
        ) * 1000L;

        if (System.currentTimeMillis() - hit.at() > max) {
            return null;
        }

        return hit.attacker();
    }

    public boolean isTagged(Player player) {

        Hit hit = lastHit.get(player.getUniqueId());

        if (hit == null) return false;

        long max = plugin.getConfig().getLong(
                "combat.tag-seconds", 15
        ) * 1000L;

        return System.currentTimeMillis() - hit.at() <= max;
    }

    public void clear(UUID id) {
        lastHit.remove(id);
    }

    public void clear(Player player) {
        clear(player.getUniqueId());
    }
}
