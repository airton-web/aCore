package com.acore.manager;

import com.acore.ACore;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class VanishManager {

    private final ACore plugin;
    private final Set<UUID> vanished = new HashSet<>();

    public VanishManager(ACore plugin) {
        this.plugin = plugin;
    }

    public boolean isVanished(UUID uuid) {
        return vanished.contains(uuid);
    }

    public boolean toggle(Player player) {
        UUID uuid = player.getUniqueId();
        if (vanished.remove(uuid)) {
            for (Player other : Bukkit.getOnlinePlayers()) {
                other.showPlayer(plugin, player);
            }
            return false;
        }
        vanished.add(uuid);
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.equals(player) && !other.hasPermission("essentials.vanish.see")) {
                other.hidePlayer(plugin, player);
            }
        }
        return true;
    }

    public void applyForJoiner(Player joiner) {
        if (joiner.hasPermission("essentials.vanish.see")) return;
        for (UUID uuid : vanished) {
            Player hidden = Bukkit.getPlayer(uuid);
            if (hidden != null && !hidden.equals(joiner)) {
                joiner.hidePlayer(plugin, hidden);
            }
        }
    }

    public void remove(Player player) {
        vanished.remove(player.getUniqueId());
    }
}
