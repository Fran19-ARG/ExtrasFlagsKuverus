
package com.kuveru.extraflags.listeners;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import com.kuveru.extraflags.managers.RollbackManager;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;

public final class RollbackListener implements Listener {

    private final ExtraFlagsKuveru plugin;
    private final RollbackManager rollback;

    public RollbackListener(
            ExtraFlagsKuveru plugin,
            RollbackManager rollback
    ) {
        this.plugin = plugin;
        this.rollback = rollback;

        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            rollback.saveBackup(player, "JOIN");
        }, 20L);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();

        // Capturar antes de que Minecraft procese la muerte.
        RollbackManager.BackupSnapshot snapshot =
                rollback.captureSnapshot(player);

        Player attacker = player.getKiller();
        String cause = getDeathCause(player);

        // Se usa el snapshot capturado, nunca el inventario posterior.
        long deathId = rollback.saveDeath(
                snapshot,
                cause,
                attacker
        );

        if (deathId <= 0) {
            plugin.getLogger().warning(
                    "No se pudo guardar el historial de muerte de "
                            + player.getName()
            );
        }
    }

    private String getDeathCause(Player player) {
        if (player.getLastDamageCause() == null) {
            return "Desconocida";
        }

        return switch (player.getLastDamageCause().getCause()) {
            case ENTITY_ATTACK -> "Ataque de criatura o jugador";
            case ENTITY_SWEEP_ATTACK -> "Ataque en área";
            case PROJECTILE -> "Proyectil";
            case FALL -> "Caída";
            case VOID -> "Vacío";
            case FIRE -> "Fuego";
            case FIRE_TICK -> "Quemaduras";
            case LAVA -> "Lava";
            case DROWNING -> "Ahogamiento";
            case BLOCK_EXPLOSION, ENTITY_EXPLOSION -> "Explosión";
            case MAGIC -> "Magia";
            case POISON -> "Veneno";
            case WITHER -> "Wither";
            case STARVATION -> "Hambre";
            case LIGHTNING -> "Rayo";
            case HOT_FLOOR -> "Suelo ardiente";
            case FREEZE -> "Congelamiento";
            case CONTACT -> "Contacto";
            case SUFFOCATION -> "Asfixia";
            case CRAMMING -> "Aplastamiento";
            case FALLING_BLOCK -> "Bloque";
            case DRAGON_BREATH -> "Aliento de dragón";
            case FLY_INTO_WALL -> "Impacto";
            case THORNS -> "Espinas";
            case SONIC_BOOM -> "Onda sónica";
            case CAMPFIRE -> "Fogata";
            case DRYOUT -> "Deshidratación";
            default -> "Desconocida";
        };
    }
}
