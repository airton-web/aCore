package com.acore.manager;

import com.acore.ACore;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class HomeManager {

    private final ACore plugin;
    private final DatabaseManager db;
    private final Map<UUID, Map<String, Location>> cache = new ConcurrentHashMap<>();

    public HomeManager(ACore plugin, DatabaseManager db) {
        this.plugin = plugin;
        this.db = db;
        loadOnlinePlayers();
    }

    private void loadOnlinePlayers() {
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            loadPlayer(p.getUniqueId());
        }
    }

    public void loadPlayer(UUID uuid) {
        db.runAsync(() -> {
            Map<String, Location> loaded = db.getHomes(uuid);
            if (plugin.getServer().getPlayer(uuid) != null) {
                Map<String, Location> current = cache.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>());
                loaded.forEach(current::putIfAbsent);
            }
        });
    }

    public void unloadPlayer(UUID uuid) {
        cache.remove(uuid);
    }

    public boolean hasHome(UUID uuid, String name) {
        return getHomes(uuid).containsKey(normalize(name));
    }

    public Map<String, Location> getHomes(UUID uuid) {
        Map<String, Location> homes = cache.get(uuid);
        return homes != null ? homes : Collections.emptyMap();
    }

    public Location getHome(UUID uuid, String name) {
        Location loc = getHomes(uuid).get(normalize(name));
        return loc != null ? loc.clone() : null;
    }

    public void setHome(UUID uuid, String name, Location loc) {
        String key = normalize(name);
        Location copy = loc.clone();
        cache.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>()).put(key, copy);
        db.saveHomeAsync(uuid, key, copy);
    }

    public void removeHome(UUID uuid, String name) {
        String key = normalize(name);
        Map<String, Location> homes = cache.get(uuid);
        if (homes != null && homes.remove(key) != null) {
            db.removeHomeAsync(uuid, key);
        }
    }

    public Set<String> getHomeNames(UUID uuid) {
        return Collections.unmodifiableSet(getHomes(uuid).keySet());
    }

    public void saveAll() {
        // Persistência assíncrona é drenada por DatabaseManager.close()
    }

    private String normalize(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
