package com.acore.listener;

import com.acore.ACore;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.UUID;

public class PlayerListener implements Listener {

    private final ACore plugin;

    public PlayerListener(ACore plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();

        plugin.getDatabaseManager().savePlayerAsync(uuid, player.getName());
        plugin.getHomeManager().loadPlayer(uuid);
        plugin.getNametagManager().apply(player);
        plugin.getDatabaseManager().runAsync(() -> {
            String nick = plugin.getDatabaseManager().getNick(uuid);
            if (nick != null && !nick.isEmpty()) {
                String colored = plugin.getConfigManager().translate(nick);
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    Player online = plugin.getServer().getPlayer(uuid);
                    if (online != null) online.setDisplayName(colored);
                });
            }
        });

        plugin.getConfigManager().msg(player, "messages.join", "player", player.getName());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();

        plugin.getDatabaseManager().savePlayerAsync(uuid, player.getName());
        plugin.getHomeManager().unloadPlayer(uuid);
        plugin.getTpaManager().removeRequest(uuid);
        plugin.getNametagManager().remove(player);
    }
}
