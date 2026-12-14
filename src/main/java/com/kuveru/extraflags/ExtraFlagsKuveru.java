
package com.kuveru.extraflags;

import com.kuveru.extraflags.commands.*;
import com.kuveru.extraflags.database.DatabaseManager;
import com.kuveru.extraflags.listeners.*;
import com.kuveru.extraflags.managers.*;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class ExtraFlagsKuveru extends JavaPlugin {

    private DatabaseManager database;

    // Managers existentes
    private CombatManager combat;
    private RewardManager rewards;
    private RegionMessageManager regions;
    private ProtectionManager protection;

    // Sistema Rollback
    private RollbackManager rollback;
    private RollbackMenu rollbackMenu;

    @Override
    public void onEnable() {

        // ==========================================
        // CONFIGURACIONES
        // ==========================================

        saveDefaultConfig();

        saveResource("messages.yml", false);
        saveResource("menus.yml", false);
        saveResource("rewards.yml", false);

        // ==========================================
        // DATABASE
        // ==========================================

        try {
            database = new DatabaseManager(this);
            database.open();

        } catch (Exception ex) {

            getLogger().severe(
                    "No se pudo abrir SQLite: " + ex.getMessage()
            );

            ex.printStackTrace();

            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        // ==========================================
        // MANAGERS EXISTENTES
        // ==========================================

        combat = new CombatManager(this);

        rewards = new RewardManager(this, database);

        regions = new RegionMessageManager(this);

        protection = new ProtectionManager(this);

        // ==========================================
        // ROLLBACK
        // ==========================================

        try {

            rollback = new RollbackManager(this, database);

            // RollbackMenu se registra como listener
            // desde su propio constructor.
            rollbackMenu = new RollbackMenu(this, rollback);

        } catch (Exception ex) {

            getLogger().severe(
                    "No se pudo inicializar Rollback: " + ex.getMessage()
            );

            ex.printStackTrace();

            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        // ==========================================
        // LISTENERS EXISTENTES
        // ==========================================

        getServer().getPluginManager().registerEvents(
                new CombatListener(this), this
        );

        getServer().getPluginManager().registerEvents(
                new RewardListener(this), this
        );

        getServer().getPluginManager().registerEvents(
                new ProtectionListener(this), this
        );

        getServer().getPluginManager().registerEvents(
                new MenuListener(this), this
        );

        // ==========================================
        // ROLLBACK LISTENER
        // ==========================================

        getServer().getPluginManager().registerEvents(
                new RollbackListener(this, rollback), this
        );

        // ==========================================
        // COMMANDS
        // ==========================================

        if (getCommand("efk") != null) {
            getCommand("efk").setExecutor(
                    new EfkCommand(this)
            );
        }

        if (getCommand("efkpvp") != null) {

            getCommand("efkpvp").setExecutor(
                    new EfkPvpCommand(this)
            );

            getCommand("efkpvp").setTabCompleter(
                    new EfkPvpTabCompleter(this)
            );
        }

        if (getCommand("kuverumenu") != null) {
            getCommand("kuverumenu").setExecutor(
                    new KuveruMenuCommand(this)
            );
        }

        // ==========================================
        // START MANAGERS
        // ==========================================

        regions.start();

        // ==========================================
        // CONSOLA
        // ==========================================

        getLogger().info("--------------------------------");
        getLogger().info("ExtraFlagsKuveru habilitado.");
        getLogger().info("Database SQLite conectado.");
        getLogger().info("Sistema Rollback habilitado.");
        getLogger().info("Autocompletado PvP habilitado.");
        getLogger().info("--------------------------------");
    }

    // ==========================================
    // DISABLE
    // ==========================================

    @Override
    public void onDisable() {

        if (regions != null) {
            regions.stop();
        }

        if (database != null) {
            database.close();
        }

        getLogger().info("ExtraFlagsKuveru deshabilitado.");
    }

    // ==========================================
    // RELOAD
    // ==========================================

    public void reloadPlugin() {

        reloadConfig();

        if (regions != null) {
            regions.reload();
        }

        if (protection != null) {
            protection.reload();
        }
    }

    // ==========================================
    // GETTERS
    // ==========================================

    public DatabaseManager database() {
        return database;
    }

    public CombatManager combat() {
        return combat;
    }

    public RewardManager rewards() {
        return rewards;
    }

    public RegionMessageManager regions() {
        return regions;
    }

    public ProtectionManager protection() {
        return protection;
    }

    public RollbackManager rollback() {
        return rollback;
    }

    public RollbackMenu rollbackMenu() {
        return rollbackMenu;
    }
}
