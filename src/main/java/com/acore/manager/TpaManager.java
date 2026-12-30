package com.acore.manager;

import com.acore.ACore;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class TpaManager {

    private static final long REQUEST_TIMEOUT_MS = 60_000L;
    private static final long COOLDOWN_MS = 5_000L;

    private final ACore plugin;
    private final DatabaseManager db;
    // Mapeia destinatário -> último pedido recebido (lookup O(1) em /tpaccept e /tpdeny)
    private final Map<UUID, TpaRequest> incoming = new ConcurrentHashMap<>();
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();

    public TpaManager(ACore plugin, DatabaseManager db) {
        this.plugin = plugin;
        this.db = db;
        db.purgeExpiredTpaRequests(REQUEST_TIMEOUT_MS);
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, UUID> entry : db.getAllTpaRequests().entrySet()) {
            incoming.put(entry.getValue(), new TpaRequest(entry.getKey(), now));
        }
    }

    public long getRemainingCooldownSeconds(UUID from) {
        Long last = cooldowns.get(from);
        if (last == null) return 0;
        long elapsed = System.currentTimeMillis() - last;
        if (elapsed >= COOLDOWN_MS) return 0;
        return (COOLDOWN_MS - elapsed + 999) / 1000;
    }

    public void sendRequest(UUID from, UUID to) {
        long now = System.currentTimeMillis();
        incoming.put(to, new TpaRequest(from, now));
        cooldowns.put(from, now);
        db.saveTpaRequestAsync(from, to);
    }

    public UUID getRequest(UUID target) {
        TpaRequest req = incoming.get(target);
        if (req == null) return null;
        if (System.currentTimeMillis() - req.timestamp() > REQUEST_TIMEOUT_MS) {
            incoming.remove(target, req);
            db.removeTpaRequestsForAsync(target);
            return null;
        }
        return req.from();
    }

    public UUID consumeRequest(UUID target) {
        TpaRequest req = incoming.remove(target);
        if (req == null) return null;
        db.runAsync(() -> db.removeTpaRequest(req.from()));
        if (System.currentTimeMillis() - req.timestamp() > REQUEST_TIMEOUT_MS) {
            return null;
        }
        return req.from();
    }

    public void removeRequest(UUID uuid) {
        incoming.remove(uuid);
        incoming.entrySet().removeIf(entry -> entry.getValue().from().equals(uuid));
        cooldowns.remove(uuid);
        db.removeTpaRequestsForAsync(uuid);
    }

    private record TpaRequest(UUID from, long timestamp) {}
}
