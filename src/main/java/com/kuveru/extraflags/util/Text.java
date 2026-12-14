package com.kuveru.extraflags.util;
import com.kuveru.extraflags.ExtraFlagsKuveru;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;

public final class Text {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private Text(){}
    public static Component component(String text){ return MM.deserialize(text == null ? "" : text); }
    public static void send(ExtraFlagsKuveru plugin, CommandSender sender, String key){
        String prefix = plugin.getConfig().getString("settings.prefix", "");
        String message = plugin.getConfig().getString("messages." + key);
        if (message == null) message = plugin.getConfig().getString("messages." + key, "");
        sender.sendMessage(component(prefix + message));
    }
    public static void sendRaw(CommandSender sender, String message){ sender.sendMessage(component(message)); }
}
