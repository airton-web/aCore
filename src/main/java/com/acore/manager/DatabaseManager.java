package com.acore.manager;

import com.acore.ACore;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.io.File;
import java.sql.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class DatabaseManager {

    private final ACore plugin;
    private final boolean isMySql;
    private final String url;
    private final String username;
    private final String password;
    private final ExecutorService executor;
    private Connection connection;

    public DatabaseManager(ACore plugin) {
        this.plugin = plugin;
        var config = plugin.getConfig();

        String type = config.getString("database.type", "sqlite");
        this.isMySql = "mysql".equalsIgnoreCase(type);

        if (isMySql) {
            String host = config.getString("database.host", "localhost");
            int port = config.getInt("database.port", 3306);
            String database = config.getString("database.database", "acore");
            this.username = config.getString("database.username", "root");
            this.password = config.getString("database.password", "");
            this.url = String.format(
                "jdbc:mysql://%s:%d/%s?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
                host, port, database
            );
        } else {
            File dataFolder = plugin.getDataFolder();
            if (!dataFolder.exists()) dataFolder.mkdirs();
            this.username = "";
            this.password = "";
            this.url = "jdbc:sqlite:" + new File(dataFolder, "database.db").getAbsolutePath();
        }

        // Single-thread serializa acesso ao SQLite e evita travar a main thread
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "aCore-DB");
            t.setDaemon(true);
            return t;
        });
    }

    public synchronized Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            connection = isMySql
                ? DriverManager.getConnection(url, username, password)
                : DriverManager.getConnection(url);
            if (!isMySql) {
                try (Statement pragma = connection.createStatement()) {
                    pragma.execute("PRAGMA journal_mode=WAL");
                    pragma.execute("PRAGMA busy_timeout=5000");
                }
            }
        }
        return connection;
    }

    public void runAsync(Runnable task) {
        if (executor.isShutdown()) {
            task.run();
            return;
        }
        executor.execute(task);
    }

    public synchronized void initialize() throws SQLException {
        String autoInc = isMySql ? "AUTO_INCREMENT" : "AUTOINCREMENT";
        try (Statement stmt = getConnection().createStatement()) {
            stmt.executeUpdate("""
                CREATE TABLE IF NOT EXISTS players (
                    uuid VARCHAR(36) PRIMARY KEY,
                    name VARCHAR(64),
                    nick VARCHAR(64),
                    last_login BIGINT
                )
                """);
            stmt.executeUpdate("""
                CREATE TABLE IF NOT EXISTS homes (
                    id INTEGER PRIMARY KEY %s,
                    uuid VARCHAR(36),
                    name VARCHAR(64),
                    world VARCHAR(64),
                    x DOUBLE,
                    y DOUBLE,
                    z DOUBLE,
                    yaw FLOAT,
                    pitch FLOAT,
                    UNIQUE(uuid, name)
                )
                """.formatted(autoInc));
            stmt.executeUpdate("""
                CREATE TABLE IF NOT EXISTS warps (
                    name VARCHAR(64) PRIMARY KEY,
                    world VARCHAR(64),
                    x DOUBLE,
                    y DOUBLE,
                    z DOUBLE,
                    yaw FLOAT,
                    pitch FLOAT
                )
                """);
            stmt.executeUpdate("""
                CREATE TABLE IF NOT EXISTS tpa_requests (
                    from_uuid VARCHAR(36),
                    to_uuid VARCHAR(36),
                    timestamp BIGINT,
                    PRIMARY KEY (from_uuid, to_uuid)
                )
                """);
            stmt.executeUpdate("""
                CREATE TABLE IF NOT EXISTS kit_cooldowns (
                    uuid VARCHAR(36),
                    kit VARCHAR(64),
                    last_claim BIGINT,
                    PRIMARY KEY (uuid, kit)
                )
                """);
        }
    }

    public void savePlayer(Player player) {
        savePlayer(player.getUniqueId(), player.getName());
    }

    public synchronized void savePlayer(UUID uuid, String name) {
        String sql = isMySql
            ? "INSERT INTO players (uuid, name, last_login) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE name = VALUES(name), last_login = VALUES(last_login)"
            : "INSERT INTO players (uuid, name, last_login) VALUES (?, ?, ?) ON CONFLICT(uuid) DO UPDATE SET name = excluded.name, last_login = excluded.last_login";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, name);
            ps.setLong(3, System.currentTimeMillis());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao salvar player: " + e.getMessage());
        }
    }

    public void savePlayerAsync(UUID uuid, String name) {
        runAsync(() -> savePlayer(uuid, name));
    }

    public synchronized String getNick(UUID uuid) {
        String sql = "SELECT nick FROM players WHERE uuid = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getString("nick");
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao buscar nick: " + e.getMessage());
        }
        return null;
    }

    public synchronized void setNick(UUID uuid, String nick) {
        String sql = isMySql
            ? "INSERT INTO players (uuid, name, nick, last_login) VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE nick = VALUES(nick), last_login = VALUES(last_login)"
            : "INSERT INTO players (uuid, name, nick, last_login) VALUES (?, ?, ?, ?) ON CONFLICT(uuid) DO UPDATE SET nick = excluded.nick, last_login = excluded.last_login";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, "");
            ps.setString(3, nick);
            ps.setLong(4, System.currentTimeMillis());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao salvar nick: " + e.getMessage());
        }
    }

    public void setNickAsync(UUID uuid, String nick) {
        runAsync(() -> setNick(uuid, nick));
    }

    public synchronized void saveHome(UUID uuid, String name, Location loc) {
        if (loc == null || loc.getWorld() == null) return;
        String sql = isMySql
            ? "INSERT INTO homes (uuid, name, world, x, y, z, yaw, pitch) VALUES (?, ?, ?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE world = VALUES(world), x = VALUES(x), y = VALUES(y), z = VALUES(z), yaw = VALUES(yaw), pitch = VALUES(pitch)"
            : "INSERT INTO homes (uuid, name, world, x, y, z, yaw, pitch) VALUES (?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT(uuid, name) DO UPDATE SET world = excluded.world, x = excluded.x, y = excluded.y, z = excluded.z, yaw = excluded.yaw, pitch = excluded.pitch";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, name);
            bindLocation(ps, 3, loc);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao salvar home: " + e.getMessage());
        }
    }

    public void saveHomeAsync(UUID uuid, String name, Location loc) {
        Location copy = loc.clone();
        runAsync(() -> saveHome(uuid, name, copy));
    }

    public synchronized void removeHome(UUID uuid, String name) {
        String sql = "DELETE FROM homes WHERE uuid = ? AND name = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, name);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao remover home: " + e.getMessage());
        }
    }

    public void removeHomeAsync(UUID uuid, String name) {
        runAsync(() -> removeHome(uuid, name));
    }

    public synchronized Location getHome(UUID uuid, String name) {
        String sql = "SELECT world, x, y, z, yaw, pitch FROM homes WHERE uuid = ? AND name = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, name);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return readLocation(rs);
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao buscar home: " + e.getMessage());
        }
        return null;
    }

    public synchronized Map<String, Location> getHomes(UUID uuid) {
        Map<String, Location> map = new HashMap<>();
        String sql = "SELECT name, world, x, y, z, yaw, pitch FROM homes WHERE uuid = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Location loc = readLocation(rs);
                    if (loc != null) map.put(rs.getString("name").toLowerCase(Locale.ROOT), loc);
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao listar homes: " + e.getMessage());
        }
        return map;
    }

    public synchronized void saveWarp(String name, Location loc) {
        if (loc == null || loc.getWorld() == null) return;
        String sql = isMySql
            ? "INSERT INTO warps (name, world, x, y, z, yaw, pitch) VALUES (?, ?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE world = VALUES(world), x = VALUES(x), y = VALUES(y), z = VALUES(z), yaw = VALUES(yaw), pitch = VALUES(pitch)"
            : "INSERT INTO warps (name, world, x, y, z, yaw, pitch) VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT(name) DO UPDATE SET world = excluded.world, x = excluded.x, y = excluded.y, z = excluded.z, yaw = excluded.yaw, pitch = excluded.pitch";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, name);
            bindLocation(ps, 2, loc);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao salvar warp: " + e.getMessage());
        }
    }

    public void saveWarpAsync(String name, Location loc) {
        Location copy = loc.clone();
        runAsync(() -> saveWarp(name, copy));
    }

    public synchronized void removeWarp(String name) {
        String sql = "DELETE FROM warps WHERE name = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, name);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao remover warp: " + e.getMessage());
        }
    }

    public void removeWarpAsync(String name) {
        runAsync(() -> removeWarp(name));
    }

    public synchronized Location getWarp(String name) {
        String sql = "SELECT world, x, y, z, yaw, pitch FROM warps WHERE name = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return readLocation(rs);
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao buscar warp: " + e.getMessage());
        }
        return null;
    }

    public synchronized Map<String, Location> getWarps() {
        Map<String, Location> map = new HashMap<>();
        String sql = "SELECT name, world, x, y, z, yaw, pitch FROM warps";
        try (Statement stmt = getConnection().createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                Location loc = readLocation(rs);
                if (loc != null) map.put(rs.getString("name").toLowerCase(Locale.ROOT), loc);
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao listar warps: " + e.getMessage());
        }
        return map;
    }

    public synchronized void saveTpaRequest(UUID from, UUID to) {
        String sql = isMySql
            ? "INSERT INTO tpa_requests (from_uuid, to_uuid, timestamp) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE timestamp = VALUES(timestamp)"
            : "INSERT INTO tpa_requests (from_uuid, to_uuid, timestamp) VALUES (?, ?, ?) ON CONFLICT(from_uuid, to_uuid) DO UPDATE SET timestamp = excluded.timestamp";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, from.toString());
            ps.setString(2, to.toString());
            ps.setLong(3, System.currentTimeMillis());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao salvar TPA: " + e.getMessage());
        }
    }

    public void saveTpaRequestAsync(UUID from, UUID to) {
        runAsync(() -> saveTpaRequest(from, to));
    }

    public synchronized void removeTpaRequest(UUID from) {
        String sql = "DELETE FROM tpa_requests WHERE from_uuid = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, from.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao remover TPA: " + e.getMessage());
        }
    }

    public synchronized void removeTpaRequestsFor(UUID uuid) {
        String sql = "DELETE FROM tpa_requests WHERE from_uuid = ? OR to_uuid = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao remover TPAs do jogador: " + e.getMessage());
        }
    }

    public void removeTpaRequestsForAsync(UUID uuid) {
        runAsync(() -> removeTpaRequestsFor(uuid));
    }

    public synchronized void purgeExpiredTpaRequests(long maxAgeMillis) {
        String sql = "DELETE FROM tpa_requests WHERE timestamp < ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setLong(1, System.currentTimeMillis() - maxAgeMillis);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao limpar TPAs expirados: " + e.getMessage());
        }
    }

    public synchronized UUID getTpaTarget(UUID from) {
        String sql = "SELECT to_uuid FROM tpa_requests WHERE from_uuid = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, from.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return parseUuid(rs.getString("to_uuid"));
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao buscar TPA: " + e.getMessage());
        }
        return null;
    }

    public synchronized Map<UUID, UUID> getAllTpaRequests() {
        Map<UUID, UUID> map = new HashMap<>();
        String sql = "SELECT from_uuid, to_uuid FROM tpa_requests ORDER BY timestamp ASC";
        try (Statement stmt = getConnection().createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                UUID from = parseUuid(rs.getString("from_uuid"));
                UUID to = parseUuid(rs.getString("to_uuid"));
                if (from != null && to != null) map.put(from, to);
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao listar TPAs: " + e.getMessage());
        }
        return map;
    }

    public synchronized Map<UUID, Long> getTpaTimestamps(UUID to) {
        Map<UUID, Long> map = new HashMap<>();
        String sql = "SELECT from_uuid, timestamp FROM tpa_requests WHERE to_uuid = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, to.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UUID from = parseUuid(rs.getString("from_uuid"));
                    if (from != null) map.put(from, rs.getLong("timestamp"));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao buscar timestamps de TPA: " + e.getMessage());
        }
        return map;
    }

    public synchronized Map<String, Long> getKitCooldowns(UUID uuid) {
        Map<String, Long> map = new HashMap<>();
        String sql = "SELECT kit, last_claim FROM kit_cooldowns WHERE uuid = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    map.put(rs.getString("kit").toLowerCase(Locale.ROOT), rs.getLong("last_claim"));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao buscar cooldowns de kit: " + e.getMessage());
        }
        return map;
    }

    public synchronized void saveKitCooldown(UUID uuid, String kit, long timestamp) {
        String sql = isMySql
            ? "INSERT INTO kit_cooldowns (uuid, kit, last_claim) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE last_claim = VALUES(last_claim)"
            : "INSERT INTO kit_cooldowns (uuid, kit, last_claim) VALUES (?, ?, ?) ON CONFLICT(uuid, kit) DO UPDATE SET last_claim = excluded.last_claim";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, kit.toLowerCase(Locale.ROOT));
            ps.setLong(3, timestamp);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao salvar cooldown de kit: " + e.getMessage());
        }
    }

    public void saveKitCooldownAsync(UUID uuid, String kit, long timestamp) {
        runAsync(() -> saveKitCooldown(uuid, kit, timestamp));
    }

    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        synchronized (this) {
            if (connection != null) {
                try {
                    connection.close();
                } catch (SQLException ignored) {
                }
                connection = null;
            }
        }
    }

    private void bindLocation(PreparedStatement ps, int startIndex, Location loc) throws SQLException {
        ps.setString(startIndex, loc.getWorld().getName());
        ps.setDouble(startIndex + 1, loc.getX());
        ps.setDouble(startIndex + 2, loc.getY());
        ps.setDouble(startIndex + 3, loc.getZ());
        ps.setFloat(startIndex + 4, loc.getYaw());
        ps.setFloat(startIndex + 5, loc.getPitch());
    }

    private Location readLocation(ResultSet rs) throws SQLException {
        World world = plugin.getServer().getWorld(rs.getString("world"));
        if (world == null) return null;
        return new Location(
            world,
            rs.getDouble("x"),
            rs.getDouble("y"),
            rs.getDouble("z"),
            rs.getFloat("yaw"),
            rs.getFloat("pitch")
        );
    }

    private UUID parseUuid(String value) {
        if (value == null) return null;
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
