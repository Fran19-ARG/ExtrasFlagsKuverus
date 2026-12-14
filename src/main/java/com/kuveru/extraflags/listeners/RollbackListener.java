
package com.kuveru.extraflags.listeners;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import com.kuveru.extraflags.managers.RollbackManager;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class RollbackListener implements Listener {

    private final ExtraFlagsKuveru plugin;
    private final RollbackManager rollback;

    private final Map<UUID, UUID> lastAttackers = new ConcurrentHashMap<>();

    public RollbackListener(
            ExtraFlagsKuveru plugin,
            RollbackManager rollback
    ) {
        this.plugin = plugin;
        this.rollback = rollback;

        startBackupTask();
    }

    // =====================================================
    // BACKUP AL ENTRAR
    // =====================================================

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!enabled()) return;

        if (!plugin.getConfig().getBoolean(
                "rollback.backups.on-join", true)) {
            return;
        }

        Player player = event.getPlayer();

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;

            saveBackup(player, "JOIN");
        }, 40L);
    }

    // =====================================================
    // REGISTRAR ATACANTES
    // =====================================================

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;

        Entity damager = event.getDamager();

        if (damager instanceof Player attacker) {
            lastAttackers.put(
                    victim.getUniqueId(),
                    attacker.getUniqueId()
            );
            return;
        }

        if (damager instanceof Projectile projectile
                && projectile.getShooter() instanceof Player attacker) {
            lastAttackers.put(
                    victim.getUniqueId(),
                    attacker.getUniqueId()
            );
        }
    }

    // =====================================================
    // REGISTRAR MUERTE
    // =====================================================

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent event) {
        if (!enabled()) return;

        Player player = event.getEntity();

        if (!plugin.getConfig().getBoolean(
                "rollback.backups.on-death", true)) {
            // El historial se sigue registrando aunque no se guarde backup.
        }

        UUID attackerId = lastAttackers.remove(player.getUniqueId());

        Player attacker = attackerId == null
                ? null
                : Bukkit.getPlayer(attackerId);

        String cause = getDeathCause(player, attacker);

        Bukkit.getScheduler().runTask(plugin, () -> {
            try {
                long backupId = -1;

                if (plugin.getConfig().getBoolean(
                        "rollback.backups.on-death", true)) {
                    backupId = rollback.saveBackup(player, "DEATH");
                }

                rollback.saveDeath(
                        player,
                        cause,
                        attacker,
                        backupId
                );

            } catch (Exception exception) {
                plugin.getLogger().severe(
                        "No se pudo registrar la muerte de "
                                + player.getName() + ": "
                                + exception.getMessage()
                );
            }
        });
    }

    // =====================================================
    // IDENTIFICAR CAUSA DE MUERTE
    // =====================================================

    private String getDeathCause(Player player, Player attacker) {
        if (attacker != null) {
            return "PLAYER";
        }

        EntityDamageEvent damage = player.getLastDamageCause();

        if (damage == null) {
            return "MAGIC";
        }

        return switch (damage.getCause()) {
            case ENTITY_ATTACK -> "ENTITY_ATTACK";
            case ENTITY_SWEEP_ATTACK -> "ENTITY_SWEEP_ATTACK";
            case PROJECTILE -> "PROJECTILE";
            case FALL -> "FALL";
            case VOID -> "VOID";
            case LAVA -> "LAVA";
            case FIRE -> "FIRE";
            case FIRE_TICK -> "FIRE";
            case DROWNING -> "DROWNING";
            case SUFFOCATION -> "SUFFOCATION";
            case CONTACT -> "CONTACT";
            case HOT_FLOOR -> "HOT_FLOOR";
            case BLOCK_EXPLOSION -> "EXPLOSION";
            case ENTITY_EXPLOSION -> "EXPLOSION";
            case LIGHTNING -> "LIGHTNING";
            case POISON -> "POISON";
            case WITHER -> "WITHER";
            case STARVATION -> "STARVATION";
            case FREEZE -> "FREEZE";
            case MAGIC -> "MAGIC";
            case DRAGON_BREATH -> "DRAGON_BREATH";
            case SONIC_BOOM -> "SONIC_BOOM";
            case THORNS -> "THORNS";
            case CRAMMING -> "CRAMMING";
            case WORLD_BORDER -> "WORLD_BORDER";
            default -> "MAGIC";
        };
    }

    // =====================================================
    // BACKUPS AUTOMÁTICOS
    // =====================================================

    private void startBackupTask() {
        long minutes = plugin.getConfig().getLong(
                "rollback.backups.interval-minutes", 15
        );

        if (minutes <= 0) return;

        long ticks = minutes * 60L * 20L;

        Bukkit.getScheduler().runTaskTimer(
                plugin,
                () -> {
                    if (!enabled()) return;

                    for (Player player : Bukkit.getOnlinePlayers()) {
                        saveBackup(player, "AUTOMATIC");
                    }
                },
                ticks,
                ticks
        );
    }

    // =====================================================
    // GUARDAR BACKUP
    // =====================================================

    private void saveBackup(Player player, String reason) {
        try {
            rollback.saveBackup(player, reason);
        } catch (Exception exception) {
            plugin.getLogger().severe(
                    "Error guardando backup de "
                            + player.getName() + ": "
                            + exception.getMessage()
            );
        }
    }

    // =====================================================
    // LIMPIAR ATACANTES AL DESCONECTARSE
    // =====================================================

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();

        lastAttackers.remove(uuid);
        lastAttackers.values().removeIf(uuid::equals);
    }

    private boolean enabled() {
        return plugin.getConfig().getBoolean(
                "rollback.enabled", true
        );
    }
}
