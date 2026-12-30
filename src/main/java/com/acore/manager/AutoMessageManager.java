package com.acore.manager;

import com.acore.ACore;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class AutoMessageManager {

    private final ACore plugin;
    private BukkitTask task;
    private List<String> messages = List.of();
    private boolean random;
    private int index;

    public AutoMessageManager(ACore plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        stop();

        var config = plugin.getConfig();
        if (!config.getBoolean("auto-messages.enabled", false)) {
            return;
        }

        messages = config.getStringList("auto-messages.messages");
        if (messages.isEmpty()) {
            return;
        }

        random = config.getBoolean("auto-messages.random", false);
        index = 0;

        long intervalSeconds = Math.max(5L, config.getLong("auto-messages.interval-seconds", 120L));
        long intervalTicks = intervalSeconds * 20L;

        task = Bukkit.getScheduler().runTaskTimer(plugin, this::broadcastNext, intervalTicks, intervalTicks);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void broadcastNext() {
        if (messages.isEmpty() || Bukkit.getOnlinePlayers().isEmpty()) {
            return;
        }

        String raw;
        if (random) {
            raw = messages.get(ThreadLocalRandom.current().nextInt(messages.size()));
        } else {
            raw = messages.get(index % messages.size());
            index = (index + 1) % messages.size();
        }

        ConfigManager cfg = plugin.getConfigManager();
        for (String line : raw.split("\n")) {
            Component component = cfg.toComponent(line.replace("%prefix%", cfg.getRawPrefix()));
            Bukkit.broadcast(component);
        }
    }
}
