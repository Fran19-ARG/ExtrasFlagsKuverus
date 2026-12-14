
package com.kuveru.extraflags.commands;

import com.kuveru.extraflags.ExtraFlagsKuveru;
import com.kuveru.extraflags.util.Text;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

public final class EfkCommand implements CommandExecutor {

    private final ExtraFlagsKuveru plugin;

    public EfkCommand(ExtraFlagsKuveru plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(
            CommandSender s,
            Command c,
            String l,
            String[] a
    ) {

        if (!s.hasPermission("extraflagskuveru.admin")) {
            Text.send(plugin, s, "no-permission");
            return true;
        }

        if (a.length == 1 && a[0].equalsIgnoreCase("reload")) {
            plugin.reloadPlugin();
            Text.send(plugin, s, "reloaded");
            return true;
        }

        Text.sendRaw(
                s,
                "<gradient:#AC2AC8:#D200FF><bold>ExtraFlagsKuveru</bold></gradient> <gray>» /efk reload"
        );

        return true;
    }
}
