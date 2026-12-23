package com.adminonlyloginip;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.logging.Level;

public class AdminStore {

    private final AdminOnlyLoginIP plugin;
    private volatile Map<UUID, StoredEntry> byUuid = Map.of();
    private volatile Map<String, UUID> byNickname = Map.of();
    private File dataFile;
    private FileConfiguration dataConfig;

    public record StoredEntry(UUID uuid, String nickname, String ip) {}

    public AdminStore(AdminOnlyLoginIP plugin) {
        this.plugin = plugin;
        reloadDataFile();
        load();
    }

    public synchronized void reloadDataFile() {
        dataFile = new File(plugin.getDataFolder(), "data.yml");
        if (!dataFile.exists()) {
            plugin.saveResource("data.yml", false);
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
    }

    public synchronized void load() {
        Map<UUID, StoredEntry> newByUuid = new LinkedHashMap<>();
        Map<String, UUID> newByNickname = new HashMap<>();
        ConfigurationSection sec = dataConfig.getConfigurationSection("entries");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                ConfigurationSection e = sec.getConfigurationSection(key);
                if (e == null) continue;
                String uuidStr = e.getString("uuid", "").trim();
                if (uuidStr.isEmpty()) continue;
                UUID uuid;
                try {
                    uuid = UUID.fromString(uuidStr);
                } catch (IllegalArgumentException ex) {
                    plugin.getLogger().log(Level.WARNING, "Invalid UUID in data.yml entry {0}: {1}", new Object[]{key, uuidStr});
                    continue;
                }
                String nick = e.getString("nickname", "").trim();
                String ip = e.getString("ip", "").trim();
                if (nick.isEmpty() || ip.isEmpty()) continue;
                StoredEntry entry = new StoredEntry(uuid, nick, ip);
                newByUuid.put(uuid, entry);
                newByNickname.put(nick.toLowerCase(Locale.ROOT), uuid);
            }
        }
        // Atomic snapshot swap so async logins never see an empty map during reload
        byUuid = Collections.unmodifiableMap(newByUuid);
        byNickname = Collections.unmodifiableMap(newByNickname);
    }

    public synchronized void save() {
        dataConfig.set("entries", null);
        int i = 0;
        for (StoredEntry entry : byUuid.values()) {
            String path = "entries." + i;
            dataConfig.set(path + ".uuid", entry.uuid().toString());
            dataConfig.set(path + ".nickname", entry.nickname());
            dataConfig.set(path + ".ip", entry.ip());
            i++;
        }
        saveAtomically(dataConfig, dataFile, plugin);
    }

    static void saveAtomically(FileConfiguration config, File target, AdminOnlyLoginIP plugin) {
        File tmp = new File(target.getParentFile(), target.getName() + ".tmp");
        try {
            config.save(tmp);
            try {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            tmp.delete();
            plugin.getLogger().severe("Failed to save " + target.getName() + ": " + e.getMessage());
        }
    }

    public synchronized boolean add(UUID uuid, String nickname, String ip) {
        String cleanNick = nickname.trim();
        String cleanIp = ip.trim();
        String key = cleanNick.toLowerCase(Locale.ROOT);

        Map<UUID, StoredEntry> newByUuid = new LinkedHashMap<>(byUuid);
        Map<String, UUID> newByNickname = new HashMap<>(byNickname);

        UUID oldUuid = newByNickname.get(key);
        if (oldUuid != null && !oldUuid.equals(uuid)) {
            newByUuid.remove(oldUuid);
        }

        StoredEntry old = newByUuid.get(uuid);
        if (old != null && !old.nickname().equalsIgnoreCase(cleanNick)) {
            newByNickname.remove(old.nickname().toLowerCase(Locale.ROOT));
        }

        StoredEntry entry = new StoredEntry(uuid, cleanNick, cleanIp);
        newByUuid.put(uuid, entry);
        newByNickname.put(key, uuid);
        byUuid = Collections.unmodifiableMap(newByUuid);
        byNickname = Collections.unmodifiableMap(newByNickname);
        save();
        return true;
    }

    public synchronized boolean delete(String nickname) {
        String key = nickname.trim().toLowerCase(Locale.ROOT);
        UUID uuid = byNickname.get(key);
        if (uuid == null) return false;
        Map<UUID, StoredEntry> newByUuid = new LinkedHashMap<>(byUuid);
        Map<String, UUID> newByNickname = new HashMap<>(byNickname);
        newByNickname.remove(key);
        newByUuid.remove(uuid);
        byUuid = Collections.unmodifiableMap(newByUuid);
        byNickname = Collections.unmodifiableMap(newByNickname);
        save();
        return true;
    }

    public StoredEntry getByUuid(UUID uuid) {
        return byUuid.get(uuid);
    }

    public StoredEntry getByNickname(String nickname) {
        if (nickname == null) return null;
        UUID uuid = byNickname.get(nickname.toLowerCase(Locale.ROOT));
        return uuid != null ? byUuid.get(uuid) : null;
    }

    public Collection<StoredEntry> getAll() {
        return byUuid.values();
    }
}
