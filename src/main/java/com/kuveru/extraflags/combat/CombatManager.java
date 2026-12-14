package com.kuveru.extraflags.combat;

import org.bukkit.entity.Player;
import java.util.*;

public final class CombatManager {
    public record Hit(UUID attacker, long time, double damage) {}
    private final Map<UUID, Map<UUID, Hit>> hits = new HashMap<>();
    private final long timeoutMillis;

    public CombatManager(long timeoutSeconds) { timeoutMillis = timeoutSeconds * 1000L; }

    public synchronized void record(Player victim, Player attacker, double damage) {
        if (victim.equals(attacker)) return;
        long now = System.currentTimeMillis();
        hits.computeIfAbsent(victim.getUniqueId(), k -> new HashMap<>())
            .put(attacker.getUniqueId(), new Hit(attacker.getUniqueId(), now, damage));
        hits.computeIfAbsent(attacker.getUniqueId(), k -> new HashMap<>())
            .put(victim.getUniqueId(), new Hit(victim.getUniqueId(), now, damage));
    }

    public synchronized UUID winner(UUID victim) {
        Map<UUID, Hit> entries = hits.get(victim);
        if (entries == null) return null;
        long now = System.currentTimeMillis();
        return entries.values().stream()
            .filter(h -> now - h.time() <= timeoutMillis)
            .max(Comparator.comparingLong(Hit::time))
            .map(Hit::attacker).orElse(null);
    }

    public synchronized boolean inCombat(UUID player) {
        Map<UUID, Hit> entries = hits.get(player);
        if (entries == null) return false;
        long now = System.currentTimeMillis();
        return entries.values().stream().anyMatch(h -> now - h.time() <= timeoutMillis);
    }

    public synchronized void clear(UUID player) {
        hits.remove(player);
        hits.values().forEach(map -> map.remove(player));
    }
}
