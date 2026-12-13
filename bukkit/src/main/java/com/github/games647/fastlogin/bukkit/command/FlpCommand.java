/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2026 games647 and contributors
 * Copyright (c) 2026 Hayston1001
 */
package com.github.games647.fastlogin.bukkit.command;

import com.github.games647.fastlogin.bukkit.FastLoginBukkit;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Umbrella command for /flp when AuthMe 6.0+ is present.
 * Routes /flp premium, /flp cracked, /flp delete to their handlers.
 */
public class FlpCommand implements CommandExecutor, TabCompleter {

    private static final String PERM_PREFIX = "buboauth.bukkit.command.";
    private static final String LEGACY_PERM_PREFIX = "fastloginplus.bukkit.command.";

    private final FastLoginBukkit plugin;
    private final PremiumCommand premiumCmd;
    private final CrackedCommand crackedCmd;
    private final DeleteCommand deleteCmd;

    public FlpCommand(FastLoginBukkit plugin) {
        this.plugin = plugin;
        this.premiumCmd = new PremiumCommand(plugin);
        this.crackedCmd = new CrackedCommand(plugin);
        this.deleteCmd = new DeleteCommand(plugin);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (plugin.getCore().isDebug()) {
            plugin.getLog().info("FlpCommand invoked by {} ({}) label={} args={}",
                    sender.getName(), sender.getClass().getSimpleName(), label,
                    Arrays.toString(args));
        }
        if (args.length == 0) {
            if (!sender.isOp()) {
                plugin.getCore().sendLocaleMessage("no-permission", sender);
                return true;
            }
            sender.sendMessage("§bBuboAuth §7v" + plugin.getDescription().getVersion());
            sender.sendMessage("§7Usage: /buboauth premium|cracked|delete|doctor|status [player]");
            return true;
        }

        String sub = args[0].toLowerCase();
        String[] subArgs = args.length > 1
            ? Arrays.copyOfRange(args, 1, args.length)
            : new String[0];

        switch (sub) {
            case "premium":
            case "prem":
                return premiumCmd.onCommand(sender, command, label + " premium", subArgs);
            case "cracked":
            case "unpremium":
                return crackedCmd.onCommand(sender, command, label + " cracked", subArgs);
            case "delete":
            case "del":
                return deleteCmd.onCommand(sender, command, label + " delete", subArgs);
            case "doctor":
            case "diag":
                return handleDoctor(sender);
            case "status":
            case "info":
                return handleStatus(sender);
            default:
                sender.sendMessage("§cUnknown subcommand: " + sub);
                sender.sendMessage("§7Usage: /buboauth premium|cracked|delete|doctor|status [player]");
                return true;
        }
    }

    private boolean handleDoctor(CommandSender sender) {
        if (!hasNode(sender, "doctor")) {
            plugin.getCore().sendLocaleMessage("no-permission", sender);
            return true;
        }
        List<String> report = plugin.getLosslessSupport().formatDoctorReport(
                plugin.getLosslessSupport().diagnose(plugin));
        for (String line : report) {
            sender.sendMessage(line);
        }
        return true;
    }

    private boolean handleStatus(CommandSender sender) {
        if (!hasNode(sender, "status")) {
            plugin.getCore().sendLocaleMessage("no-permission", sender);
            return true;
        }
        List<String> report = plugin.getLosslessSupport().formatStatusReport(
                plugin, plugin.isWebPanelRunning());
        for (String line : report) {
            sender.sendMessage(line);
        }
        return true;
    }

    private static boolean hasNode(CommandSender sender, String node) {
        return sender.hasPermission(PERM_PREFIX + node) || sender.hasPermission(LEGACY_PERM_PREFIX + node);
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String[] args) {
        if (args.length == 0 || args.length == 1) {
            String prefix = args.length == 0 ? "" : args[0].toLowerCase();
            return Arrays.stream(new String[]{"premium", "cracked", "delete", "doctor", "status"})
                    .filter(s -> s.startsWith(prefix))
                    .filter(s -> hasNode(sender, s))
                    .collect(Collectors.toList());
        }

        // Second argument: online player names. Resolve the alias first: a raw
        // "prem"/"unpremium" would test a node that does not exist. delete has no
        // .other node - the delete permission itself is the admin node.
        if (args.length == 2) {
            String subcommand = canonicalSubcommand(args[0]);
            if ("doctor".equals(subcommand) || "status".equals(subcommand)) {
                return Collections.emptyList();
            }
            String node = "delete".equals(subcommand)
                    ? subcommand
                    : subcommand + ".other";
            if (hasNode(sender, node)) {
                String prefix = args[1].toLowerCase();
                return Bukkit.getOnlinePlayers().stream()
                        .map(p -> p.getName())
                        .filter(name -> name.toLowerCase().startsWith(prefix))
                        .collect(Collectors.toList());
            }
        }

        return Collections.emptyList();
    }

    /**
     * Maps the command aliases to the subcommand name that owns the permission node.
     *
     * @param sub the raw first argument, in any case
     * @return the canonical subcommand name
     */
    private static String canonicalSubcommand(String sub) {
        switch (sub.toLowerCase()) {
            case "prem":
                return "premium";
            case "unpremium":
                return "cracked";
            case "del":
                return "delete";
            default:
                return sub.toLowerCase();
        }
    }
}
