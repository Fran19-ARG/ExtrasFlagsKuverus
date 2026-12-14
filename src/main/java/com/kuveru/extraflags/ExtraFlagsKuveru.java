package com.kuveru.extraflags;

import com.kuveru.extraflags.commands.*;
import com.kuveru.extraflags.database.DatabaseManager;
import com.kuveru.extraflags.listeners.*;
import com.kuveru.extraflags.managers.*;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class ExtraFlagsKuveru extends JavaPlugin {
    private DatabaseManager database;
    private CombatManager combat;
    private RewardManager rewards;
    private RegionMessageManager regions;
    private ProtectionManager protection;

    @Override public void onEnable() {
        saveDefaultConfig();
        saveResource("messages.yml", false);
        saveResource("menus.yml", false);
        saveResource("rewards.yml", false);
        try {
            database = new DatabaseManager(this);
            database.open();
        } catch (Exception ex) {
            getLogger().severe("No se pudo abrir SQLite: " + ex.getMessage());
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        combat = new CombatManager(this);
        rewards = new RewardManager(this, database);
        regions = new RegionMessageManager(this);
        protection = new ProtectionManager(this);

        getServer().getPluginManager().registerEvents(new CombatListener(this), this);
        getServer().getPluginManager().registerEvents(new RewardListener(this), this);
        getServer().getPluginManager().registerEvents(new ProtectionListener(this), this);
        getServer().getPluginManager().registerEvents(new MenuListener(this), this);

        getCommand("efk").setExecutor(new EfkCommand(this));
        getCommand("efkpvp").setExecutor(new EfkPvpCommand(this));
        getCommand("kuverumenu").setExecutor(new KuveruMenuCommand(this));
        regions.start();
        getLogger().info("ExtraFlagsKuveru habilitado.");
    }

    @Override public void onDisable() {
        if (regions != null) regions.stop();
        if (database != null) database.close();
    }
    public void reloadPlugin() {
        reloadConfig();
        regions.reload();
        protection.reload();
    }
    public DatabaseManager database(){ return database; }
    public CombatManager combat(){ return combat; }
    public RewardManager rewards(){ return rewards; }
    public RegionMessageManager regions(){ return regions; }
    public ProtectionManager protection(){ return protection; }
}
