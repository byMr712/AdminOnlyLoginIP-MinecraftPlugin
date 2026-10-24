package com.adminonlyloginip;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;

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
        if (entry == null) return;

        java.net.InetAddress addr = event.getAddress();
        if (addr == null) {
            kick(event);
            return;
        }

        String playerIp = addr.getHostAddress();

        // Allow localhost / loopback connection if enabled (default: true)
        boolean allowLocalhost = plugin.getConfig().getBoolean("allow-localhost", true);
        if (allowLocalhost && (addr.isLoopbackAddress() || "127.0.0.1".equals(playerIp) || "0:0:0:0:0:0:0:1".equals(playerIp) || "::1".equals(playerIp))) {
            return;
        }

        // Support multiple IPs (comma, semicolon, or whitespace separated)
        boolean match = Arrays.stream(entry.ip().split("[,;\\s]+"))
                .anyMatch(allowed -> allowed.trim().equalsIgnoreCase(playerIp));

        if (!match) {
            plugin.getLogger().warning("KICKED " + event.getName() + " | stored IP: " + entry.ip() + " | connecting IP: " + playerIp);
            kick(event);
        }
    }

    private void kick(AsyncPlayerPreLoginEvent event) {
        String msg = plugin.getConfig().getString("kick-message", "§cAccess denied.");
        event.setLoginResult(AsyncPlayerPreLoginEvent.Result.KICK_OTHER);
        event.setKickMessage(msg);
    }
}
