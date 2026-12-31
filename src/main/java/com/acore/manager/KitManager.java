package com.acore.manager;

import com.acore.ACore;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class KitManager {

    private final ACore plugin;
    private final DatabaseManager db;
    private final Map<String, KitData> kits = new LinkedHashMap<>();
    private final Map<UUID, Map<String, Long>> cooldownCache = new ConcurrentHashMap<>();

    public KitManager(ACore plugin, DatabaseManager db) {
        this.plugin = plugin;
        this.db = db;
        reload();
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            loadPlayer(p.getUniqueId());
        }
    }

    public void reload() {
        kits.clear();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("kits");
        if (section == null) return;

        for (String rawKey : section.getKeys(false)) {
            ConfigurationSection ks = section.getConfigurationSection(rawKey);
            if (ks == null) continue;

            String key = rawKey.toLowerCase(Locale.ROOT);
            String name = ks.getString("name", rawKey);
            Material icon = Material.matchMaterial(ks.getString("icon", "CHEST"));
            if (icon == null || !icon.isItem()) icon = Material.CHEST;
            String permission = ks.getString("permission", "");
            long cooldownSec = Math.max(0L, ks.getLong("cooldown-seconds", 3600L));

            List<ItemStack> items = new ArrayList<>();
            if (ks.contains("serialized-items")) {
                for (String encoded : ks.getStringList("serialized-items")) {
                    try {
                        byte[] bytes = Base64.getDecoder().decode(encoded);
                        ItemStack item = ItemStack.deserializeBytes(bytes);
                        if (item != null && !item.getType().isAir()) {
                            items.add(item);
                        }
                    } catch (Exception e) {
                        plugin.getLogger().warning("Falha ao carregar item salvo no kit " + rawKey + ": " + e.getMessage());
                    }
                }
            } else {
                for (String spec : ks.getStringList("items")) {
                    ItemStack parsed = parseItem(spec);
                    if (parsed != null) items.add(parsed);
                }
            }

            kits.put(key, new KitData(key, name, icon, permission, cooldownSec, List.copyOf(items)));
        }
    }

    public boolean createKit(String rawKey, Material icon, long cooldownSeconds) {
        String key = rawKey.toLowerCase(Locale.ROOT);
        if (kits.containsKey(key)) return false;

        Material safeIcon = (icon != null && icon.isItem() && !icon.isAir()) ? icon : Material.CHEST;
        String displayName = "<gradient:#00FF87:#60EFFF>Kit " + rawKey + "</gradient>";
        String permission = "acore.kit." + key;
        long cooldown = Math.max(0L, cooldownSeconds);

        String path = "kits." + key;
        plugin.getConfig().set(path + ".name", displayName);
        plugin.getConfig().set(path + ".icon", safeIcon.name());
        plugin.getConfig().set(path + ".permission", permission);
        plugin.getConfig().set(path + ".cooldown-seconds", cooldown);
        plugin.getConfig().set(path + ".serialized-items", new ArrayList<String>());
        plugin.saveConfig();

        kits.put(key, new KitData(key, displayName, safeIcon, permission, cooldown, List.of()));
        return true;
    }

    public boolean saveKit(String rawKey, List<ItemStack> newItems, Material newIcon) {
        String key = rawKey.toLowerCase(Locale.ROOT);
        KitData existing = kits.get(key);
        if (existing == null) return false;

        List<ItemStack> cleanItems = new ArrayList<>();
        List<String> encodedItems = new ArrayList<>();
        for (ItemStack item : newItems) {
            if (item == null || item.getType().isAir()) continue;
            ItemStack clone = item.clone();
            cleanItems.add(clone);
            encodedItems.add(Base64.getEncoder().encodeToString(clone.serializeAsBytes()));
        }

        Material finalIcon = (newIcon != null && newIcon.isItem() && !newIcon.isAir()) ? newIcon : existing.icon();

        String path = findConfigKeyPath(key);
        plugin.getConfig().set(path + ".icon", finalIcon.name());
        plugin.getConfig().set(path + ".items", null);
        plugin.getConfig().set(path + ".serialized-items", encodedItems);
        plugin.saveConfig();

        kits.put(key, new KitData(
                existing.key(),
                existing.name(),
                finalIcon,
                existing.permission(),
                existing.cooldownSeconds(),
                List.copyOf(cleanItems)
        ));
        return true;
    }

    public boolean deleteKit(String rawKey) {
        String key = rawKey.toLowerCase(Locale.ROOT);
        if (!kits.containsKey(key)) return false;

        String path = findConfigKeyPath(key);
        plugin.getConfig().set(path, null);
        plugin.saveConfig();
        kits.remove(key);
        return true;
    }

    private String findConfigKeyPath(String lowerKey) {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("kits");
        if (section != null) {
            for (String raw : section.getKeys(false)) {
                if (raw.equalsIgnoreCase(lowerKey)) {
                    return "kits." + raw;
                }
            }
        }
        return "kits." + lowerKey;
    }

    public void loadPlayer(UUID uuid) {
        db.runAsync(() -> {
            Map<String, Long> loaded = db.getKitCooldowns(uuid);
            if (plugin.getServer().getPlayer(uuid) != null) {
                Map<String, Long> current = cooldownCache.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>());
                loaded.forEach(current::putIfAbsent);
            }
        });
    }

    public void unloadPlayer(UUID uuid) {
        cooldownCache.remove(uuid);
    }

    public Collection<KitData> getKits() {
        return Collections.unmodifiableCollection(kits.values());
    }

    public Collection<String> getKitKeys() {
        return Collections.unmodifiableSet(kits.keySet());
    }

    public KitData getKit(String key) {
        return key == null ? null : kits.get(key.toLowerCase(Locale.ROOT));
    }

    public boolean hasPermission(Player player, KitData kit) {
        return kit.permission().isEmpty() || player.hasPermission(kit.permission());
    }

    public long getRemainingSeconds(Player player, KitData kit) {
        if (kit.cooldownSeconds() <= 0 || player.hasPermission("acore.kit.bypass")) return 0L;
        Map<String, Long> map = cooldownCache.get(player.getUniqueId());
        if (map == null) return 0L;
        Long last = map.get(kit.key());
        if (last == null) return 0L;
        long elapsed = (System.currentTimeMillis() - last) / 1000L;
        return Math.max(0L, kit.cooldownSeconds() - elapsed);
    }

    public boolean claim(Player player, String key) {
        ConfigManager cfg = plugin.getConfigManager();
        KitData kit = getKit(key);
        if (kit == null) {
            cfg.msg(player, "messages.kit-not-found", "kit", key);
            return false;
        }
        if (!hasPermission(player, kit)) {
            cfg.msg(player, "commands.no-permission");
            return false;
        }

        long remaining = getRemainingSeconds(player, kit);
        if (remaining > 0) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
            cfg.msg(player, "messages.kit-cooldown", "time", formatDuration(remaining));
            return false;
        }

        for (ItemStack template : kit.items()) {
            var overflow = player.getInventory().addItem(template.clone());
            for (ItemStack drop : overflow.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), drop);
            }
        }

        long now = System.currentTimeMillis();
        cooldownCache.computeIfAbsent(player.getUniqueId(), k -> new ConcurrentHashMap<>()).put(kit.key(), now);
        db.saveKitCooldownAsync(player.getUniqueId(), kit.key(), now);

        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.2f);
        cfg.msg(player, "messages.kit-claimed", "kit", kit.name());
        return true;
    }

    public static String formatDuration(long seconds) {
        long hours = seconds / 3600;
        long mins = (seconds % 3600) / 60;
        long secs = seconds % 60;
        if (hours > 0) return hours + "h " + mins + "m";
        if (mins > 0) return mins + "m " + secs + "s";
        return secs + "s";
    }

    // Formato: MATERIAL:QUANTIA ou MATERIAL:QUANTIA:ENCHANT:LVL (ex.: DIAMOND_SWORD:1:SHARPNESS:2)
    private ItemStack parseItem(String spec) {
        String[] parts = spec.split(":");
        if (parts.length == 0) return null;
        Material mat = Material.matchMaterial(parts[0].trim());
        if (mat == null || !mat.isItem()) {
            plugin.getLogger().warning("Material inválido em kit: " + spec);
            return null;
        }
        int amount = 1;
        if (parts.length >= 2) {
            try {
                amount = Math.max(1, Integer.parseInt(parts[1].trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        ItemStack item = new ItemStack(mat, amount);
        if (parts.length >= 4) {
            var meta = item.getItemMeta();
            for (int i = 2; i + 1 < parts.length; i += 2) {
                Enchantment ench = Enchantment.getByKey(NamespacedKey.minecraft(parts[i].trim().toLowerCase(Locale.ROOT)));
                if (ench != null) {
                    try {
                        int lvl = Math.max(1, Integer.parseInt(parts[i + 1].trim()));
                        meta.addEnchant(ench, lvl, true);
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public record KitData(
            String key,
            String name,
            Material icon,
            String permission,
            long cooldownSeconds,
            List<ItemStack> items
    ) {}
}
