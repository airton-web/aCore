package com.acore.manager;

import com.acore.ACore;
import com.acore.utils.TextUtil;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.List;

public class NametagManager {

    private static final String TEAM_PREFIX = "ac_";

    private final ACore plugin;
    private final List<NametagGroup> groups = new ArrayList<>();
    private boolean enabled;
    private boolean usePapi;
    private BukkitTask updateTask;

    public NametagManager(ACore plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        stopTask();
        clearTeams();
        groups.clear();

        var config = plugin.getConfig();
        this.enabled = config.getBoolean("nametags.enabled", true);
        this.usePapi = Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null;

        if (!enabled) return;

        ConfigurationSection section = config.getConfigurationSection("nametags.groups");
        if (section != null) {
            int order = 0;
            for (String key : section.getKeys(false)) {
                ConfigurationSection g = section.getConfigurationSection(key);
                if (g == null) continue;
                String permission = g.getString("permission", "");
                String prefix = g.getString("prefix", "");
                String suffix = g.getString("suffix", "");
                String teamName = String.format("%s%02d_%s", TEAM_PREFIX, order, key);
                if (teamName.length() > 16) teamName = teamName.substring(0, 16);
                boolean perPlayer = prefix.contains("%") || suffix.contains("%");
                groups.add(new NametagGroup(order++, teamName, permission, prefix, suffix, perPlayer));
            }
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            apply(player);
        }

        long interval = config.getLong("nametags.update-interval-ticks", 100L);
        if (interval > 0) {
            updateTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    apply(player);
                }
            }, interval, interval);
        }
    }

    public void apply(Player player) {
        if (!enabled) return;

        NametagGroup group = findGroup(player);
        if (group == null) return;

        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        String teamName = group.perPlayer()
                ? String.format("%s%02d_%s", TEAM_PREFIX, group.order(), player.getUniqueId().toString().replace("-", "").substring(0, 10))
                : group.teamName();
        Team target = scoreboard.getTeam(teamName);
        if (target == null) {
            target = scoreboard.registerNewTeam(teamName);
            boolean smallCaps = plugin.getConfigManager().isSmallCaps();
            target.prefix(formatTag(player, group.prefix(), smallCaps));
            target.suffix(formatTag(player, group.suffix(), smallCaps));
        } else if (group.perPlayer()) {
            boolean smallCaps = plugin.getConfigManager().isSmallCaps();
            target.prefix(formatTag(player, group.prefix(), smallCaps));
            target.suffix(formatTag(player, group.suffix(), smallCaps));
        }

        String entry = player.getName();
        Team current = scoreboard.getEntryTeam(entry);
        if (current != null && !current.equals(target) && current.getName().startsWith(TEAM_PREFIX)) {
            current.removeEntry(entry);
            if (current.getEntries().isEmpty()) current.unregister();
        }
        if (!target.hasEntry(entry)) {
            target.addEntry(entry);
        }
    }

    public void remove(Player player) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = scoreboard.getEntryTeam(player.getName());
        if (team != null && team.getName().startsWith(TEAM_PREFIX)) {
            team.removeEntry(player.getName());
            if (team.getEntries().isEmpty()) team.unregister();
        }
    }

    public void clear() {
        stopTask();
        clearTeams();
    }

    private NametagGroup findGroup(Player player) {
        for (NametagGroup group : groups) {
            if (group.permission().isEmpty() || player.hasPermission(group.permission())) {
                return group;
            }
        }
        return null;
    }

    private Component formatTag(Player player, String raw, boolean smallCaps) {
        if (raw == null || raw.isEmpty()) return Component.empty();
        String text = usePapi ? PlaceholderAPI.setPlaceholders(player, raw) : raw;
        return TextUtil.toComponent(text, smallCaps);
    }

    private void stopTask() {
        if (updateTask != null) {
            updateTask.cancel();
            updateTask = null;
        }
    }

    private void clearTeams() {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        List<Team> toRemove = new ArrayList<>();
        for (Team team : scoreboard.getTeams()) {
            if (team.getName().startsWith(TEAM_PREFIX)) {
                toRemove.add(team);
            }
        }
        for (Team team : toRemove) {
            team.unregister();
        }
    }

    private record NametagGroup(int order, String teamName, String permission, String prefix, String suffix, boolean perPlayer) {}
}
