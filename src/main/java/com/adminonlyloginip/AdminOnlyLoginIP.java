package com.adminonlyloginip;

import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;

public class AdminOnlyLoginIP extends JavaPlugin {

    private AdminStore store;
    private File dataFile;
    private YamlConfiguration dataConfig;
    // Cached settings read safely from AsyncPlayerPreLoginEvent thread
    private volatile boolean checkEnabled = true;
    private volatile boolean allowLocalhost = true;
    private volatile String kickMessage = "§cAccess denied.";

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadConfig();
        cacheConfig();
        store = new AdminStore(this);
        loadDataFile();
        PluginCommand cmd = getCommand("aoli");
        if (cmd != null) {
            AdminCommand executor = new AdminCommand(this);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        } else {
            getLogger().severe("Command 'aoli' is not defined in plugin.yml!");
        }
        getServer().getPluginManager().registerEvents(new LoginListener(this), this);
        getLogger().info("AdminOnlyLoginIP enabled - " + store.getAll().size() + " entries loaded");
    }

    @Override
    public void onDisable() {
        if (store != null) store.save();
    }

    private void cacheConfig() {
        allowLocalhost = getConfig().getBoolean("allow-localhost", true);
        kickMessage = getConfig().getString("kick-message", "§cAccess denied.");
        checkEnabled = (dataConfig != null && dataConfig.contains("enabled"))
                ? dataConfig.getBoolean("enabled", true)
                : getConfig().getBoolean("enabled", true);
    }

    private synchronized void loadDataFile() {
        dataFile = new File(getDataFolder(), "data.yml");
        if (!dataFile.exists()) {
            saveResource("data.yml", false);
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
        cacheConfig();
    }

    public boolean isCheckEnabled() {
        return checkEnabled;
    }

    public boolean isAllowLocalhost() {
        return allowLocalhost;
    }

    public String getKickMessage() {
        return kickMessage;
    }

    public synchronized void setData(String key, Object value) {
        if (dataConfig == null) loadDataFile();
        dataConfig.set(key, value);
        if ("enabled".equals(key) && value instanceof Boolean b) {
            checkEnabled = b;
        }
        AdminStore.saveAtomically(dataConfig, dataFile, this);
    }

    public void reloadData() {
        reloadConfig();
        loadDataFile();
        store.reloadDataFile();
        store.load();
    }

    public AdminStore getStore() {
        return store;
    }
}
