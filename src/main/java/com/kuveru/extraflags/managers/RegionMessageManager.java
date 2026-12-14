
package com.kuveru.extraflags.managers;

import com.kuveru.extraflags.ExtraFlagsKuveru;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.ApplicableRegionSet;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class RegionMessageManager {

    private final ExtraFlagsKuveru plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    private final Map<UUID, String> lastRegion = new HashMap<>();

    private BukkitTask task;

    public RegionMessageManager(ExtraFlagsKuveru plugin) {
        this.plugin = plugin;
    }

    public void start() {
        if (!Bukkit.getPluginManager().isPluginEnabled("WorldGuard")) {
            plugin.getLogger().warning(
                    "WorldGuard no está instalado. Mensajes de regiones desactivados."
            );
            return;
        }

        if (task != null) {
            task.cancel();
        }

        task = Bukkit.getScheduler().runTaskTimer(
                plugin,
                this::checkPlayers,
                10L,
                10L
        );
    }

    public void reload() {
        lastRegion.clear();
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }

        lastRegion.clear();
    }

    private void checkPlayers() {
        if (!plugin.getConfig().getBoolean(
                "region-messages.enabled", true
        )) {
            return;
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            String region = getConfiguredRegion(player.getLocation());

            String previous = lastRegion.get(player.getUniqueId());

            if (region == null) {
                lastRegion.remove(player.getUniqueId());
                continue;
            }

            if (!region.equals(previous)) {
                lastRegion.put(player.getUniqueId(), region);
                sendRegionMessage(player, region);
            }
        }
    }

    private String getConfiguredRegion(Location location) {
        if (location.getWorld() == null) {
            return null;
        }

        RegionManager manager = WorldGuard.getInstance()
                .getPlatform()
                .getRegionContainer()
                .get(BukkitAdapter.adapt(location.getWorld()));

        if (manager == null) {
            return null;
        }

        ApplicableRegionSet regions = manager.getApplicableRegions(
                BukkitAdapter.asBlockVector(location)
        );

        ConfigurationSection configured =
                plugin.getConfig().getConfigurationSection(
                        "region-messages.regions"
                );

        if (configured == null) {
            return null;
        }

        for (ProtectedRegion region : regions) {
            String id = region.getId();

            if (configured.isConfigurationSection(id)) {
                return id;
            }
        }

        return null;
    }

    private void sendRegionMessage(Player player, String region) {
        String path = "region-messages.regions." + region;

        String title = plugin.getConfig().getString(
                path + ".title", ""
        );

        String subtitle = plugin.getConfig().getString(
                path + ".subtitle", ""
        );

        if (title.isEmpty() && subtitle.isEmpty()) {
            return;
        }

        Component titleComponent = miniMessage.deserialize(title);
        Component subtitleComponent = miniMessage.deserialize(subtitle);

        player.showTitle(
                net.kyori.adventure.title.Title.title(
                        titleComponent,
                        subtitleComponent
                )
        );
    }

    public void removePlayer(Player player) {
        lastRegion.remove(player.getUniqueId());
    }
}
