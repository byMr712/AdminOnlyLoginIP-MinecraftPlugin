package com.adminonlyloginip;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;

import java.net.InetAddress;
import java.util.Arrays;

public class LoginListener implements Listener {

    private final AdminOnlyLoginIP plugin;

    public LoginListener(AdminOnlyLoginIP plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (!plugin.isCheckEnabled()) return;

        AdminStore.StoredEntry entry = plugin.getStore().getByUuid(event.getUniqueId());
        if (entry == null) {
            // Catch offline-mode nickname casing variants (e.g. "admin" vs "Admin")
            entry = plugin.getStore().getByNickname(event.getName());
        }
        if (entry == null) return;

        InetAddress addr = event.getAddress();
        if (addr == null) {
            kick(event);
            return;
        }

        String playerIp = addr.getHostAddress();

        // Allow localhost / loopback connection if enabled (default: true)
        if (plugin.isAllowLocalhost() && (addr.isLoopbackAddress() || "127.0.0.1".equals(playerIp) || "0:0:0:0:0:0:0:1".equals(playerIp) || "::1".equals(playerIp))) {
            return;
        }

        // Support multiple IPs (comma, semicolon, or whitespace separated)
        boolean match = Arrays.stream(entry.ip().split("[,;\\s]+"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .anyMatch(allowed -> allowed.equalsIgnoreCase(playerIp));

        if (!match) {
            plugin.getLogger().warning("KICKED " + event.getName() + " | stored IP: " + entry.ip() + " | connecting IP: " + playerIp);
            kick(event);
        }
    }

    private void kick(AsyncPlayerPreLoginEvent event) {
        String msg = plugin.getKickMessage();
        event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, LegacyComponentSerializer.legacySection().deserialize(msg));
    }
}
