package com.acore.api;

import com.acore.ACore;
import org.bukkit.entity.Player;

public class ACoreAPI {

    public static ACore getCore() {
        return ACore.getInstance();
    }

    public static String getPrefix() {
        return ACore.getInstance().getConfigManager().getPrefix();
    }

    public static void sendMessage(Player player, String message) {
        player.sendMessage(getPrefix() + message);
    }

    public static boolean hasHome(Player player, String name) {
        return getCore().getHomeManager().hasHome(player.getUniqueId(), name);
    }
}
