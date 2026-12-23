package com.adminonlyloginip;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class AdminCommand implements CommandExecutor, TabCompleter {

    private static final String PERMISSION = "adminonlyloginip.admin";
    private static final Pattern IPV4_PATTERN = Pattern.compile(
            "^((25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\.){3}(25[0-5]|2[0-4]\\d|[01]?\\d\\d?)$"
    );
    private static final Pattern IPV6_PATTERN = Pattern.compile("^[0-9a-fA-F:]+$");

    private final AdminOnlyLoginIP plugin;

    public AdminCommand(AdminOnlyLoginIP plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(Component.text("No permission.", NamedTextColor.RED));
            return true;
        }

        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);

        if (sub.equals("add")) {
            return handleAdd(sender, args);
        }

        if (sub.equals("del")) {
            if (args.length < 2) {
                sender.sendMessage(Component.text("Usage: /aoli del <nickname>", NamedTextColor.RED));
                return true;
            }
            String targetNick = args[1];
            if (plugin.getStore().delete(targetNick)) {
                sender.sendMessage(Component.text("Deleted entry for: " + targetNick, NamedTextColor.GREEN));
            } else {
                sender.sendMessage(Component.text("No entry found for: " + targetNick, NamedTextColor.RED));
            }
            return true;
        }

        if (sub.equals("on")) {
            plugin.setData("enabled", true);
            sender.sendMessage(Component.text("AdminOnlyLoginIP enabled.", NamedTextColor.GREEN));
            return true;
        }

        if (sub.equals("off")) {
            plugin.setData("enabled", false);
            sender.sendMessage(Component.text("AdminOnlyLoginIP disabled.", NamedTextColor.YELLOW));
            return true;
        }

        if (sub.equals("reload")) {
            plugin.reloadData();
            sender.sendMessage(Component.text("Config reloaded. " + plugin.getStore().getAll().size() + " entries loaded.", NamedTextColor.GREEN));
            return true;
        }

        if (sub.equals("list")) {
            var entries = plugin.getStore().getAll();
            if (entries.isEmpty()) {
                sender.sendMessage(Component.text("No entries.", NamedTextColor.GRAY));
            } else {
                for (AdminStore.StoredEntry e : entries) {
                    sender.sendMessage(Component.text(e.nickname(), NamedTextColor.YELLOW)
                            .append(Component.text(" | UUID: " + e.uuid() + " | IP: " + e.ip(), NamedTextColor.GRAY)));
                }
            }
            return true;
        }

        sendUsage(sender);
        return true;
    }

    private boolean handleAdd(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage: /aoli add <nickname> [ip]", NamedTextColor.RED));
            return true;
        }

        String targetNick = args[1];
        Player onlineTarget = Bukkit.getPlayerExact(targetNick);

        if (args.length >= 3) {
            String rawIp = args[2].trim();
            if (!isValidIpList(rawIp)) {
                sender.sendMessage(Component.text("Invalid IP address: " + rawIp, NamedTextColor.RED));
                return true;
            }
            UUID uuid = resolveUuid(onlineTarget, targetNick);
            if (uuid == null) {
                sender.sendMessage(Component.text("Player '" + targetNick + "' has never joined (cannot resolve UUID in online mode).", NamedTextColor.RED));
                return true;
            }
            String storedNick = onlineTarget != null ? onlineTarget.getName() : targetNick;
            plugin.getStore().add(uuid, storedNick, rawIp);
            sender.sendMessage(Component.text("Saved: " + storedNick + " | " + uuid + " | " + rawIp, NamedTextColor.GREEN));
            return true;
        }

        if (onlineTarget == null) {
            sender.sendMessage(Component.text("Player '" + targetNick + "' is offline. Wait until they join or use: /aoli add " + targetNick + " <ip>", NamedTextColor.RED));
            return true;
        }

        InetSocketAddress address = onlineTarget.getAddress();
        if (address == null || address.getAddress() == null) {
            sender.sendMessage(Component.text("Could not determine IP for player: " + onlineTarget.getName(), NamedTextColor.RED));
            return true;
        }

        String ip = address.getAddress().getHostAddress();
        plugin.getStore().add(onlineTarget.getUniqueId(), onlineTarget.getName(), ip);
        sender.sendMessage(Component.text("Saved: " + onlineTarget.getName() + " | " + onlineTarget.getUniqueId() + " | " + ip, NamedTextColor.GREEN));
        return true;
    }

    private UUID resolveUuid(Player onlineTarget, String targetNick) {
        if (onlineTarget != null) {
            return onlineTarget.getUniqueId();
        }
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(targetNick);
        if (cached != null) {
            return cached.getUniqueId();
        }
        if (!Bukkit.getServer().getOnlineMode()) {
            return UUID.nameUUIDFromBytes(("OfflinePlayer:" + targetNick).getBytes(StandardCharsets.UTF_8));
        }
        return null;
    }

    private boolean isValidIpList(String raw) {
        String[] parts = raw.split("[,;\\s]+");
        boolean found = false;
        for (String part : parts) {
            String p = part.trim();
            if (p.isEmpty()) continue;
            found = true;
            if (!IPV4_PATTERN.matcher(p).matches() && !(p.contains(":") && IPV6_PATTERN.matcher(p).matches())) {
                return false;
            }
        }
        return found;
    }

    private void sendUsage(CommandSender sender) {
        sender.sendMessage(Component.text("AdminOnlyLoginIP v" + plugin.getPluginMeta().getVersion(), NamedTextColor.GRAY));
        sender.sendMessage(Component.text("Copyright 2026 byMr712 | Apache-2.0 | https://github.com/byMr712/AdminOnlyLoginIP-MinecraftPlugin", NamedTextColor.DARK_GRAY));
        sender.sendMessage(Component.text("/aoli add <nick> [ip]", NamedTextColor.YELLOW)
                .append(Component.text(" - save UUID+IP (works from console)", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/aoli del <nick>", NamedTextColor.YELLOW)
                .append(Component.text(" - remove by nickname", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/aoli on", NamedTextColor.YELLOW)
                .append(Component.text(" - enable IP check", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/aoli off", NamedTextColor.YELLOW)
                .append(Component.text(" - disable IP check", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/aoli reload", NamedTextColor.YELLOW)
                .append(Component.text(" - reload config", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/aoli list", NamedTextColor.YELLOW)
                .append(Component.text(" - show all entries", NamedTextColor.GRAY)));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            return List.of();
        }
        if (args.length == 1) {
            Set<String> completions = new LinkedHashSet<>();
            String prefix = args[0].toLowerCase(Locale.ROOT);
            for (String s : List.of("add", "del", "on", "off", "reload", "list")) {
                if (s.startsWith(prefix)) completions.add(s);
            }
            return new ArrayList<>(completions);
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            String nickPrefix = args[1].toLowerCase(Locale.ROOT);
            if (sub.equals("add")) {
                return Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(nickPrefix))
                        .collect(Collectors.toList());
            }
            if (sub.equals("del")) {
                return plugin.getStore().getAll().stream()
                        .map(AdminStore.StoredEntry::nickname)
                        .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(nickPrefix))
                        .collect(Collectors.toList());
            }
        }
        return List.of();
    }
}
