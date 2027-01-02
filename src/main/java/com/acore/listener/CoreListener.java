package com.acore.listener;

import com.acore.ACore;
import com.acore.manager.ConfigManager;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.server.ServerListPingEvent;
import org.bukkit.event.weather.WeatherChangeEvent;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class CoreListener implements Listener {

    private final ACore plugin;

    public CoreListener(ACore plugin) {
        this.plugin = plugin;
    }

    // Chat local (padrão ao digitar no chat; raio configurável em chat.local-radius)
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        if (!plugin.getConfig().getBoolean("chat.enabled", true)) return;

        Player sender = event.getPlayer();
        String plainMsg = PlainTextComponentSerializer.plainText().serialize(event.message());
        double radius = plugin.getConfig().getDouble("chat.local-radius", 100.0);

        String format = plugin.getConfig().getString(
                "chat.local-format",
                "&8[&eL&8] %tag%%player% &8» &f%message%"
        );
        Component full = buildChatMessage(sender, format, plainMsg);

        if (radius <= 0) {
            event.renderer((source, displayName, message, viewer) -> full);
            return;
        }

        event.setCancelled(true);
        double radiusSq = radius * radius;

        Bukkit.getScheduler().runTask(plugin, () -> {
            int listeners = 0;
            for (Player target : Bukkit.getOnlinePlayers()) {
                if (target.equals(sender)) {
                    target.sendMessage(full);
                    continue;
                }
                if (!target.getWorld().equals(sender.getWorld())) continue;
                if (target.getLocation().distanceSquared(sender.getLocation()) <= radiusSq) {
                    target.sendMessage(full);
                    if (!plugin.getVanishManager().isVanished(target.getUniqueId())) {
                        listeners++;
                    }
                }
            }
            Bukkit.getConsoleSender().sendMessage(full);

            if (listeners == 0 && plugin.getConfig().getBoolean("chat.warn-no-one-nearby", true)) {
                plugin.getConfigManager().msg(sender, "messages.chat-local-empty");
            }
        });
    }

    @SuppressWarnings("deprecation")
    public static Component buildChatMessage(ACore plugin, Player player, String format, String plainMsg) {
        ConfigManager cfg = plugin.getConfigManager();
        String tag = plugin.getNametagManager().getRawPrefixFor(player);
        String rankTag = resolveRankChatTag(player);
        boolean canColor = player.hasPermission("acore.chat.color");

        String prefixPart = format.split("%message%", 2)[0]
                .replace("%rank%", rankTag)
                .replace("%tag%", tag)
                .replace("%player%", player.getDisplayName());

        Component prefixComp = cfg.toComponent(prefixPart);
        Component msgComp = canColor ? cfg.toComponent(plainMsg) : Component.text(plainMsg);
        return prefixComp.append(msgComp);
    }

    private static String resolveRankChatTag(Player player) {
        org.bukkit.plugin.Plugin aRank = Bukkit.getPluginManager().getPlugin("aRank");
        if (aRank == null || !aRank.isEnabled()) return "";
        try {
            Object mgr = aRank.getClass().getMethod("getRankManager").invoke(aRank);
            if (mgr == null) return "";
            int level = (int) mgr.getClass().getMethod("getLevel", java.util.UUID.class).invoke(mgr, player.getUniqueId());
            int prestige = (int) mgr.getClass().getMethod("getPrestige", java.util.UUID.class).invoke(mgr, player.getUniqueId());
            return "&8[&d✦" + prestige + " &e★" + level + "&8]";
        } catch (ReflectiveOperationException ignored) {
            return "";
        }
    }

    private Component buildChatMessage(Player player, String format, String plainMsg) {
        return buildChatMessage(plugin, player, format, plainMsg);
    }

    // MOTD na lista de servidores (centralizado, rotativo e com suporte a Booster Global)
    @EventHandler
    public void onPing(ServerListPingEvent event) {
        if (!plugin.getConfig().getBoolean("motd.enabled", true)) return;
        boolean center = plugin.getConfig().getBoolean("motd.center", true);

        String line1;
        String line2;
        if (plugin.getConfig().getBoolean("motd.maintenance.enabled", false)) {
            line1 = plugin.getConfig().getString("motd.maintenance.line-1",
                    "<gradient:#FF416C:#FF4B2B><bold>MAGMAMC</bold></gradient> &8• &cManutenção");
            line2 = plugin.getConfig().getString("motd.maintenance.line-2",
                    "&7Voltamos em breve com novidades!");
        } else {
            line1 = plugin.getConfig().getString("motd.line-1",
                    "<gradient:#FF4E00:#FFD700><bold>MAGMAMC</bold></gradient> &8• <gradient:#F7971E:#FFD200>RankUP</gradient> &8[&f1.21&8]");
            if (plugin.getGlobalBoosterManager() != null && plugin.getGlobalBoosterManager().isActive()) {
                double mult = plugin.getGlobalBoosterManager().getMultiplier();
                line2 = "<gradient:#B24592:#F15F79><bold>⚡ BOOSTER GLOBAL " + String.format("%.1fx", mult)
                        + " ATIVO!</bold></gradient> &8• &aEntre agora!";
            } else {
                List<String> lines2 = plugin.getConfig().getStringList("motd.lines-2");
                if (!lines2.isEmpty()) {
                    line2 = lines2.get(ThreadLocalRandom.current().nextInt(lines2.size()));
                } else {
                    line2 = plugin.getConfig().getString("motd.line-2",
                            "&7Floresta, Farm, Caixas e Terrenos &8• &aEntre agora!");
                }
            }
        }

        if (center) {
            line1 = centerMotdLine(line1);
            line2 = centerMotdLine(line2);
        }

        event.motd(plugin.getConfigManager().toComponent(line1 + "\n" + line2));
    }

    private String centerMotdLine(String raw) {
        String plain = raw.replaceAll("<[^>]+>", "").replaceAll("[&§][0-9a-fA-Fk-oK-OrR]", "");
        int px = 0;
        boolean bold = raw.contains("<bold>") || raw.contains("&l");
        for (int i = 0; i < plain.length(); i++) {
            char c = plain.charAt(i);
            int w = switch (c) {
                case 'i', '!', '.', ',', ':', ';', '|', '\'' -> 2;
                case 'l', '`' -> 3;
                case 't', 'I', '[', ']', ' ', '•' -> 4;
                case 'f', 'k', '<', '>', '(', ')', '{', '}' -> 5;
                default -> 6;
            };
            px += bold ? w + 1 : w;
        }
        int motdWidth = 270;
        int padPx = Math.max(0, (motdWidth - px) / 2);
        int spaces = padPx / 4;
        return " ".repeat(Math.min(spaces, 24)) + raw;
    }

    // Proteções de Spawn (PvP, dano, fome, clima)
    @EventHandler(ignoreCancelled = true)
    public void onPvp(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim) || !(event.getDamager() instanceof Player)) return;
        if (isProtectedWorld(victim.getWorld().getName())
                && plugin.getConfig().getBoolean("spawn-protection.disable-pvp", true)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (isProtectedWorld(player.getWorld().getName())
                && plugin.getConfig().getBoolean("spawn-protection.disable-damage", true)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (isProtectedWorld(player.getWorld().getName())
                && plugin.getConfig().getBoolean("spawn-protection.disable-hunger", true)) {
            event.setCancelled(true);
            player.setFoodLevel(20);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onWeather(WeatherChangeEvent event) {
        if (event.toWeatherState()
                && isProtectedWorld(event.getWorld().getName())
                && plugin.getConfig().getBoolean("spawn-protection.disable-weather", true)) {
            event.setCancelled(true);
        }
    }

    private boolean isProtectedWorld(String worldName) {
        if (!plugin.getConfig().getBoolean("spawn-protection.enabled", false)) return false;
        List<String> worlds = plugin.getConfig().getStringList("spawn-protection.worlds");
        for (String w : worlds) {
            if (w.equalsIgnoreCase(worldName)) return true;
        }
        return false;
    }
}
