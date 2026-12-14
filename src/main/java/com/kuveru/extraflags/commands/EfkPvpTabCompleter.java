
package com.kuveru.extraflags.commands;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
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

        else if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);

            if (sub.equals("info") || sub.equals("clear")
                    || sub.equals("rollback")) {

                if (sub.equals("rollback")
                        && !sender.hasPermission("extraflagskuveru.rollback")) {
                    return suggestions;
                }

                for (Player player : Bukkit.getOnlinePlayers()) {
                    add(suggestions, args[1], player.getName());
                }

                if (sub.equals("rollback")) {
                    for (OfflinePlayer player :
                            plugin.rollback().getRegisteredPlayers().stream()
                                    .map(info -> Bukkit.getOfflinePlayer(info.uuid()))
                                    .toList()) {

                        if (player.getName() != null) {
                            add(suggestions, args[1], player.getName());
                        }
                    }
                }
            }

            else if (sub.equals("devolver")) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    add(suggestions, args[1], player.getName());
                }
            }
        }

        else if (args.length == 3
                && args[0].equalsIgnoreCase("devolver")) {

            for (Player player : Bukkit.getOnlinePlayers()) {
                add(suggestions, args[2], player.getName());
            }
        }

        return suggestions;
    }

    private void add(List<String> list, String input, String value) {
        if (value != null
                && value.toLowerCase(Locale.ROOT)
                .startsWith(input.toLowerCase(Locale.ROOT))
                && !list.contains(value)) {
            list.add(value);
        }
    }
}
