package com.acore.placeholders;

import com.acore.ACore;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Set;

public class ACorePlaceholders extends PlaceholderExpansion {

    private final ACore plugin;

    public ACorePlaceholders(ACore plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "acore";
    }

    @Override
    public @NotNull String getAuthor() {
        return String.join(", ", plugin.getDescription().getAuthors());
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public String onPlaceholderRequest(Player player, @NotNull String params) {
        return switch (params.toLowerCase()) {
            case "prefix" -> plugin.getConfigManager().getPrefix();
            case "warps_count" -> String.valueOf(plugin.getWarpManager().getWarpNames().size());
            case "tag" -> player != null
                ? plugin.getConfigManager().translate(plugin.getNametagManager().getRawPrefixFor(player))
                : "";
            case "tag_suffix" -> player != null
                ? plugin.getConfigManager().translate(plugin.getNametagManager().getRawSuffixFor(player))
                : "";
            case "tag_name" -> player != null ? plugin.getNametagManager().getGroupKeyFor(player) : "";
            case "tag_weight" -> player != null ? String.format("%02d", plugin.getNametagManager().getGroupWeightFor(player)) : "99";
            case "nick" -> player != null ? player.getDisplayName() : "";
            case "ping" -> player != null ? String.valueOf(player.getPing()) : "0";
            case "homes_count" -> player != null
                ? String.valueOf(plugin.getHomeManager().getHomeNames(player.getUniqueId()).size())
                : "0";
            case "homes" -> {
                if (player == null) yield "";
                Set<String> homes = plugin.getHomeManager().getHomeNames(player.getUniqueId());
                yield String.join(", ", homes);
            }
            default -> null;
        };
    }
}
