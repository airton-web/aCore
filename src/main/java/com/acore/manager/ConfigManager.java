package com.acore.manager;

import com.acore.ACore;
import com.acore.utils.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class ConfigManager {

    private static final String DEFAULT_PREFIX = "";

    private final ACore plugin;
    private FileConfiguration config;
    private FileConfiguration messages;
    private File messagesFile;
    private File spawnFile;
    private FileConfiguration spawnConfig;
    private String rawPrefix;
    private String prefix;
    private boolean smallCaps;

    public ConfigManager(ACore plugin) {
        this.plugin = plugin;
        loadValues();
        loadMessages();
        loadSpawn();
    }

    public void reload() {
        plugin.reloadConfig();
        loadValues();
        loadMessages();
        loadSpawn();
    }

    private void loadValues() {
        config = plugin.getConfig();
        smallCaps = config.getBoolean("small-caps.enabled", true);
        rawPrefix = config.getString("prefix", DEFAULT_PREFIX);
        prefix = translate(rawPrefix);
    }

    private void loadMessages() {
        messagesFile = new File(plugin.getDataFolder(), "messages.yml");
        if (!messagesFile.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        messages = YamlConfiguration.loadConfiguration(messagesFile);
        try (InputStream stream = plugin.getResource("messages.yml")) {
            if (stream != null) {
                YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                        new InputStreamReader(stream, StandardCharsets.UTF_8));
                messages.setDefaults(defaults);
                messages.options().copyDefaults(true);
                messages.save(messagesFile);
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Falha ao mesclar defaults de messages.yml: " + e.getMessage());
        }
    }

    private void loadSpawn() {
        spawnFile = new File(plugin.getDataFolder(), "spawn.yml");
        spawnConfig = spawnFile.exists()
                ? YamlConfiguration.loadConfiguration(spawnFile)
                : new YamlConfiguration();
    }

    public void setSpawnLocation(Location loc) {
        if (loc == null || loc.getWorld() == null) return;
        loc.getWorld().setSpawnLocation(loc);
        spawnConfig.set("spawn.world", loc.getWorld().getName());
        spawnConfig.set("spawn.x", loc.getX());
        spawnConfig.set("spawn.y", loc.getY());
        spawnConfig.set("spawn.z", loc.getZ());
        spawnConfig.set("spawn.yaw", loc.getYaw());
        spawnConfig.set("spawn.pitch", loc.getPitch());
        try {
            spawnConfig.save(spawnFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Falha ao salvar spawn.yml: " + e.getMessage());
        }
    }

    public Location getSpawnLocation() {
        String worldName = spawnConfig.getString("spawn.world");
        if (worldName == null || worldName.isEmpty()) return null;
        World world = Bukkit.getWorld(worldName);
        if (world == null) return null;
        double x = spawnConfig.getDouble("spawn.x");
        double y = spawnConfig.getDouble("spawn.y");
        double z = spawnConfig.getDouble("spawn.z");
        float yaw = (float) spawnConfig.getDouble("spawn.yaw");
        float pitch = (float) spawnConfig.getDouble("spawn.pitch");
        return new Location(world, x, y, z, yaw, pitch);
    }

    public boolean isSmallCaps() { return smallCaps; }
    public String getRawPrefix() { return rawPrefix; }
    public String getPrefix() { return prefix; }

    public String getRawMessage(String path) {
        return messages.getString(path, "&cMensagem não encontrada: &f" + path)
                .replace("%prefix%", rawPrefix);
    }

    public String getMessage(String path) {
        return translate(getRawMessage(path));
    }

    public Component getComponent(String path, String... placeholders) {
        String msg = getRawMessage(path);
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            msg = msg.replace("%" + placeholders[i] + "%", placeholders[i + 1]);
        }
        return toComponent(msg);
    }

    public Component toComponent(String text) {
        return TextUtil.toComponent(text, smallCaps);
    }

    public void msg(CommandSender sender, String path) {
        sender.sendMessage(getComponent(path));
    }

    public void msg(CommandSender sender, String path, String... placeholders) {
        sender.sendMessage(getComponent(path, placeholders));
    }

    public String translate(String text) {
        return TextUtil.toLegacy(text, smallCaps);
    }
}
