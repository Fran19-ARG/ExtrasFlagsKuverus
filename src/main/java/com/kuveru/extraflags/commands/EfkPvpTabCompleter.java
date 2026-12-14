
package com.kuveru.extraflags.commands;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import com.kuveru.extraflags.managers.RollbackManager;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class EfkPvpTabCompleter implements TabCompleter {

    private final ExtraFlagsKuveru plugin;

    public EfkPvpTabCompleter(ExtraFlagsKuveru plugin) {
        this.plugin = plugin;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {

        List<String> suggestions = new ArrayList<>();

        // ==========================================
        // SUBCOMANDOS
        // ==========================================

        if (args.length == 1) {

            add(suggestions, args[0],
                    "preview",
                    "info",
                    "claim",
                    "clear",
                    "devolver",
                    "rollback"
            );
        }

        // ==========================================
        // JUGADORES
        // ==========================================

        else if (args.length == 2) {

            String sub = args[0].toLowerCase(Locale.ROOT);

            if (sub.equals("info")
                    || sub.equals("clear")
                    || sub.equals("rollback")
                    || sub.equals("devolver")) {

                if (sub.equals("rollback")
                        && !sender.hasPermission(
                                "extraflagskuveru.rollback")) {
                    return suggestions;
                }

                for (Player player : Bukkit.getOnlinePlayers()) {
                    add(suggestions, args[1], player.getName());
                }

                // Jugadores con backups registrados.
                if (sub.equals("rollback")) {

                    try {

                        for (RollbackManager.PlayerInfo info :
                                plugin.rollback().getRegisteredPlayers()) {

                            if (info.name() != null) {
                                add(suggestions, args[1], info.name());
                            }
                        }

                    } catch (Exception ex) {

                        plugin.getLogger().warning(
                                "Error en autocompletado Rollback: "
                                        + ex.getMessage()
                        );
                    }
                }
            }
        }

        // ==========================================
        // SEGUNDO JUGADOR DE DEVOLVER
        // ==========================================

        else if (args.length == 3
                && args[0].equalsIgnoreCase("devolver")) {

            for (Player player : Bukkit.getOnlinePlayers()) {
                add(suggestions, args[2], player.getName());
            }
        }

        return suggestions;
    }

    // ==========================================
    // FILTRAR SUGERENCIAS
    // ==========================================

    private void add(
            List<String> list,
            String input,
            String... values
    ) {

        for (String value : values) {

            if (value != null
                    && value.toLowerCase(Locale.ROOT)
                    .startsWith(input.toLowerCase(Locale.ROOT))
                    && !list.contains(value)) {

                list.add(value);
            }
        }
    }
}
