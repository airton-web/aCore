package com.acore;

import com.acore.command.CommandManager;
import com.acore.essentials.EssentialsCommand;
import com.acore.listener.CoreListener;
import com.acore.listener.PlayerListener;
import com.acore.manager.*;
import com.acore.placeholders.ACorePlaceholders;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.sql.SQLException;

public class ACore extends JavaPlugin {

    private static ACore instance;

    private ConfigManager configManager;
    private DatabaseManager databaseManager;
    private HomeManager homeManager;
    private TpaManager tpaManager;
    private WarpManager warpManager;
    private CommandManager commandManager;
    private NametagManager nametagManager;
    private AutoMessageManager autoMessageManager;
    private VanishManager vanishManager;
    private KitManager kitManager;
    private KitMenu kitMenu;
    private GlobalBoosterManager globalBoosterManager;

    @Override
    public void onLoad() {
        instance = this;
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        configManager = new ConfigManager(this);

        try {
            databaseManager = new DatabaseManager(this);
            databaseManager.initialize();
        } catch (SQLException e) {
            getLogger().severe("Falha ao inicializar banco de dados: " + e.getMessage());
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        homeManager = new HomeManager(this, databaseManager);
        tpaManager = new TpaManager(this, databaseManager);
        warpManager = new WarpManager(this, databaseManager);
        commandManager = new CommandManager(this);
        nametagManager = new NametagManager(this);
        autoMessageManager = new AutoMessageManager(this);
        vanishManager = new VanishManager(this);
        kitManager = new KitManager(this, databaseManager);
        kitMenu = new KitMenu(this, kitManager);
        globalBoosterManager = new GlobalBoosterManager(this);

        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        getServer().getPluginManager().registerEvents(new CoreListener(this), this);
        getServer().getPluginManager().registerEvents(kitMenu, this);
        getServer().getPluginManager().registerEvents(globalBoosterManager, this);
        new EssentialsCommand(this);

        var boosterCmd = getCommand("booster");
        if (boosterCmd != null) {
            boosterCmd.setExecutor(globalBoosterManager);
            boosterCmd.setTabCompleter(globalBoosterManager);
        }

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new ACorePlaceholders(this).register();
            getLogger().info("Integração com PlaceholderAPI ativada.");
        } else {
            getLogger().warning("PlaceholderAPI não encontrado! Placeholders não funcionarão.");
        }

        getLogger().info("aCore habilitado com sucesso!");
    }

    @Override
    public void onDisable() {
        if (globalBoosterManager != null) globalBoosterManager.stop(false);
        if (autoMessageManager != null) autoMessageManager.stop();
        if (nametagManager != null) nametagManager.clear();
        if (homeManager != null) homeManager.saveAll();
        if (warpManager != null) warpManager.saveAll();
        if (databaseManager != null) databaseManager.close();
        getLogger().info("aCore desabilitado.");
    }

    public static ACore getInstance() { return instance; }
    public ConfigManager getConfigManager() { return configManager; }
    public DatabaseManager getDatabaseManager() { return databaseManager; }
    public HomeManager getHomeManager() { return homeManager; }
    public TpaManager getTpaManager() { return tpaManager; }
    public WarpManager getWarpManager() { return warpManager; }
    public CommandManager getCommandManager() { return commandManager; }
    public NametagManager getNametagManager() { return nametagManager; }
    public AutoMessageManager getAutoMessageManager() { return autoMessageManager; }
    public VanishManager getVanishManager() { return vanishManager; }
    public KitManager getKitManager() { return kitManager; }
    public KitMenu getKitMenu() { return kitMenu; }
    public GlobalBoosterManager getGlobalBoosterManager() { return globalBoosterManager; }
}
