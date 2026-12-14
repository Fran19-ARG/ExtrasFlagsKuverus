package com.kuveru.extraflags.commands;
import com.kuveru.extraflags.ExtraFlagsKuveru;
import com.kuveru.extraflags.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.command.*;
public final class KuveruMenuCommand implements CommandExecutor {
    private final ExtraFlagsKuveru plugin;
    public KuveruMenuCommand(ExtraFlagsKuveru plugin){this.plugin=plugin;}
    @Override public boolean onCommand(CommandSender s,Command c,String l,String[] a){
        if(!(s instanceof Player p)){Text.send(plugin,s,"player-only");return true;}
        if(!p.hasPermission("extraflagskuveru.menu")){Text.send(plugin,p,"no-permission");return true;}
        int size=plugin.getConfig().getInt("menu.size",45);
        Inventory inv=Bukkit.createInventory(null,size,Text.component(plugin.getConfig().getString("menu.title","<light_purple>KUVERU")));
        ItemStack filler=new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta fm=filler.getItemMeta();fm.displayName(Component.text(" "));filler.setItemMeta(fm);
        for(int i=0;i<size;i++)inv.setItem(i,filler);
        inv.setItem(20,item(Material.ENDER_CHEST,"<gradient:#B51BE3:#E45BFF><bold>TUS RECOMPENSAS</bold></gradient>","<gray>Click para reclamar botines pendientes."));
        inv.setItem(22,item(Material.AMETHYST_SHARD,"<light_purple><bold>INFORMACIÓN</bold>","<gray>Recompensas pendientes: <white>"+plugin.rewards().pending(p.getUniqueId())));
        inv.setItem(24,item(Material.BARRIER,"<red><bold>CERRAR</bold>","<gray>Cerrar menú."));
        p.openInventory(inv);return true;
    }
    private ItemStack item(Material mat,String name,String lore){
        ItemStack i=new ItemStack(mat);ItemMeta m=i.getItemMeta();m.displayName(Text.component(name));m.lore(java.util.List.of(Text.component(lore)));i.setItemMeta(m);return i;
    }
}
