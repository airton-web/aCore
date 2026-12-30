package com.acore.manager;

import com.acore.ACore;
import org.bukkit.Location;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class WarpManager {

    private final ACore plugin;
    private final DatabaseManager db;
    private final Map<String, Location> cache = new ConcurrentHashMap<>();

    public WarpManager(ACore plugin, DatabaseManager db) {
        this.plugin = plugin;
        this.db = db;
        loadAll();
    }

    public void loadAll() {
        cache.clear();
        cache.putAll(db.getWarps());
    }

    public boolean hasWarp(String name) {
        return cache.containsKey(normalize(name));
    }

    public Location getWarp(String name) {
        Location loc = cache.get(normalize(name));
        return loc != null ? loc.clone() : null;
    }

    public void setWarp(String name, Location loc) {
        String key = normalize(name);
        Location copy = loc.clone();
        cache.put(key, copy);
        db.saveWarpAsync(key, copy);
    }

    public void removeWarp(String name) {
        String key = normalize(name);
        if (cache.remove(key) != null) {
            db.removeWarpAsync(key);
        }
    }

    public Set<String> getWarpNames() {
        return Collections.unmodifiableSet(cache.keySet());
    }

    public void saveAll() {
        // Persistência assíncrona é drenada por DatabaseManager.close()
    }

    private String normalize(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
