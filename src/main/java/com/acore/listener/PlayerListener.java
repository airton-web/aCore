package com.acore.listener;

import com.acore.ACore;
import com.acore.manager.ConfigManager;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

import java.time.Duration;
import java.util.UUID;

public class PlayerListener implements Listener {

    private static final Title.Times WELCOME_TIMES = Title.Times.times(
            Duration.ofMillis(300), Duration.ofMillis(2500), Duration.ofMillis(500)
    );

    private final ACore plugin;

    public PlayerListener(ACore plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    @SuppressWarnings("deprecation")
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        ConfigManager cfg = plugin.getConfigManager();

        if (plugin.getConfig().getBoolean("spawn.teleport-on-join", true)) {
            Location spawn = cfg.getSpawnLocation();
            if (spawn != null) {
                player.teleport(spawn);
            }
        }

        plugin.getDatabaseManager().savePlayerAsync(uuid, player.getName());
        plugin.getHomeManager().loadPlayer(uuid);
        plugin.getKitManager().loadPlayer(uuid);
        plugin.getNametagManager().apply(player);
        plugin.getVanishManager().applyForJoiner(player);

        plugin.getDatabaseManager().runAsync(() -> {
            String nick = plugin.getDatabaseManager().getNick(uuid);
            if (nick != null && !nick.isEmpty()) {
                String colored = cfg.translate(nick);
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    Player online = plugin.getServer().getPlayer(uuid);
                    if (online != null) online.setDisplayName(colored);
                });
            }
        });

        var config = plugin.getConfig();
        if (config.getBoolean("welcome.custom-join-quit", true)) {
            if (config.getBoolean("welcome.broadcast-join", true)) {
                event.joinMessage(cfg.getComponent("messages.join-broadcast", "player", player.getName()));
            } else {
                event.joinMessage(null);
            }
        }

        if (config.getBoolean("welcome.title-enabled", true)) {
            player.showTitle(Title.title(
                    cfg.getComponent("messages.welcome-title", "player", player.getName()),
                    cfg.getComponent("messages.welcome-subtitle", "player", player.getName()),
                    WELCOME_TIMES
            ));
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.2f);
        }

        cfg.msg(player, "messages.join", "player", player.getName());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRespawn(PlayerRespawnEvent event) {
        if (!plugin.getConfig().getBoolean("spawn.teleport-on-respawn", true)) return;
        Location spawn = plugin.getConfigManager().getSpawnLocation();
        if (spawn != null) {
            event.setRespawnLocation(spawn);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        ConfigManager cfg = plugin.getConfigManager();

        var config = plugin.getConfig();
        if (config.getBoolean("welcome.custom-join-quit", true)) {
            if (config.getBoolean("welcome.broadcast-quit", true) && !plugin.getVanishManager().isVanished(uuid)) {
                event.quitMessage(cfg.getComponent("messages.quit-broadcast", "player", player.getName()));
            } else {
                event.quitMessage(null);
            }
        }

        plugin.getDatabaseManager().savePlayerAsync(uuid, player.getName());
        plugin.getHomeManager().unloadPlayer(uuid);
        plugin.getKitManager().unloadPlayer(uuid);
        plugin.getTpaManager().removeRequest(uuid);
        plugin.getNametagManager().remove(player);
        plugin.getVanishManager().remove(player);
    }
}
