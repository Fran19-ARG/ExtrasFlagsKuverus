
package com.kuveru.extraflags.commands;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import com.kuveru.extraflags.util.Text;
import com.kuveru.extraflags.managers.RollbackManager;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Locale;

public final class EfkPvpCommand implements CommandExecutor {

    private final ExtraFlagsKuveru plugin;

    public EfkPvpCommand(ExtraFlagsKuveru plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(
            CommandSender s,
            Command c,
            String l,
            String[] a
    ) {

        if (a.length == 0) {
            Text.sendRaw(s,
                    "<light_purple>/efkpvp <white>preview|info|claim|clear|devolver|rollback");
            return true;
        }

        String sub = a[0].toLowerCase(Locale.ROOT);

        // ==========================================
        // ROLLBACK
        // ==========================================

        if (sub.equals("rollback")) {

            if (!s.hasPermission("extraflagskuveru.rollback")) {
                Text.send(plugin, s, "no-permission");
                return true;
            }

            if (!(s instanceof Player p)) {
                Text.send(plugin, s, "player-only");
                return true;
            }

            if (a.length == 1) {
                plugin.rollbackMenu().openPlayers(p, 0);
                return true;
            }

            String targetName = a[1];

            RollbackManager.PlayerInfo target;

            try {

                target = plugin.rollback()
                        .getRegisteredPlayers()
                        .stream()
                        .filter(info -> info.name() != null
                                && info.name().equalsIgnoreCase(targetName))
                        .findFirst()
                        .orElse(null);

            } catch (Exception ex) {

                plugin.getLogger().severe(
                        "Error buscando jugadores para Rollback: "
                                + ex.getMessage()
                );

                Text.sendRaw(p,
                        "<red>No se pudo consultar el historial de Rollback.");

                return true;
            }

            if (target == null) {
                Text.sendRaw(p,
                        "<red>No se encontraron backups registrados para <white>"
                                + targetName + "<red>.");
                return true;
            }

            plugin.rollbackMenu().openProfile(p, target.uuid());
            return true;
        }

        // ==========================================
        // PERMISOS DE RECOMPENSAS
        // ==========================================

        if (!s.hasPermission("extraflagskuveru.pvp")) {
            Text.send(plugin, s, "no-permission");
            return true;
        }

        // ==========================================
        // COMANDOS EXISTENTES
        // ==========================================

        switch (sub) {

            case "preview" -> {

                if (!(s instanceof Player p)) {
                    Text.send(plugin, s, "player-only");
                    return true;
                }

                Text.sendRaw(p,
                        "<light_purple>Tienes <white>"
                                + plugin.rewards().pending(p.getUniqueId())
                                + " <light_purple>shulkers pendientes.");
            }

            case "info" -> {

                if (a.length < 2) {
                    Text.sendRaw(s,
                            "<red>Uso: /efkpvp info <jugador>");
                    return true;
                }

                Player p = Bukkit.getPlayerExact(a[1]);

                if (p == null) {
                    Text.send(plugin, s, "invalid-player");
                    return true;
                }

                Text.sendRaw(s,
                        "<light_purple>Recompensas pendientes de <white>"
                                + p.getName()
                                + "<light_purple>: <white>"
                                + plugin.rewards().pending(p.getUniqueId()));
            }

            case "claim" -> {

                if (!(s instanceof Player p)) {
                    Text.send(plugin, s, "player-only");
                    return true;
                }

                int claimed = plugin.rewards().claimAll(p);

                Text.sendRaw(p,
                        "<green>Intento de reclamar completado. Entregadas: <white>"
                                + claimed);
            }

            case "clear" -> {

                if (a.length < 2) {
                    Text.sendRaw(s,
                            "<red>Uso: /efkpvp clear <jugador>");
                    return true;
                }

                Player p = Bukkit.getPlayerExact(a[1]);

                if (p == null) {
                    Text.send(plugin, s, "invalid-player");
                    return true;
                }

                Text.sendRaw(s,
                        plugin.rewards().clear(p.getUniqueId())
                                ? "<green>Recompensas pendientes eliminadas."
                                : "<yellow>No había recompensas pendientes.");
            }

            case "devolver" -> {

                if (a.length < 3) {
                    Text.sendRaw(s,
                            "<red>Uso: /efkpvp devolver <ganador> <derrotado>");
                    return true;
                }

                Player p = Bukkit.getPlayerExact(a[1]);

                if (p == null) {
                    Text.send(plugin, s, "invalid-player");
                    return true;
                }

                boolean ok = plugin.rewards().returnRewards(
                        p.getUniqueId(),
                        a[2]
                );

                Text.sendRaw(s,
                        ok
                                ? "<green>Registros pendientes eliminados para devolución."
                                : "<yellow>No se encontraron recompensas coincidentes.");
            }

            default -> Text.send(plugin, s, "unknown-command");
        }

        return true;
    }
}
