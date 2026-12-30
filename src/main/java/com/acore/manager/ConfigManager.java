package com.acore.manager;

import com.acore.ACore;
import com.acore.utils.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;

public class ConfigManager {

    private static final String DEFAULT_PREFIX = "<dark_gray>[<gradient:#00FF87:#60EFFF>aCore</gradient><dark_gray>]<white> ";

    private final ACore plugin;
    private FileConfiguration config;
    private FileConfiguration messages;
    private File messagesFile;
    private String rawPrefix;
    private String prefix;
    private boolean smallCaps;

    public ConfigManager(ACore plugin) {
        this.plugin = plugin;
        loadValues();
        loadMessages();
    }

    public void reload() {
        plugin.reloadConfig();
        loadValues();
        loadMessages();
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
