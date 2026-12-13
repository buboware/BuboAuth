/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2026 games647 and contributors
 * Copyright (c) 2026 Hayston1001
 * Copyright (c) 2026 BuboWare
 */
package com.github.games647.fastlogin.bukkit.lossless;

import com.github.games647.craftapi.UUIDAdapter;
import com.github.games647.fastlogin.bukkit.BukkitLoginSession;
import com.github.games647.fastlogin.bukkit.BungeeManager;
import com.github.games647.fastlogin.bukkit.FastLoginBukkit;
import com.github.games647.fastlogin.core.hooks.AuthPlugin;
import com.github.games647.fastlogin.core.lossless.LosslessDataMigrator;
import com.github.games647.fastlogin.core.lossless.LosslessDoctor;
import com.github.games647.fastlogin.core.lossless.LosslessDoctor.CheckResult;
import com.github.games647.fastlogin.core.lossless.LosslessDoctor.EnvironmentInput;
import com.github.games647.fastlogin.core.lossless.LosslessDoctor.ServerPropertiesSnapshot;
import com.github.games647.fastlogin.core.lossless.LosslessDoctor.Severity;
import com.github.games647.fastlogin.core.shared.FastLoginCore;
import com.github.games647.fastlogin.core.shared.JavaVersions;
import com.github.games647.fastlogin.core.shared.LoginMethodDecider;
import com.github.games647.fastlogin.core.shared.LoginMethodDecider.AccountState;
import com.github.games647.fastlogin.core.storage.StoredProfile;
import com.github.games647.fastlogin.protocol.IdentityClaim;
import com.github.games647.fastlogin.protocol.IdentityClaim.Consent;
import com.github.games647.fastlogin.protocol.IdentityClaim.Decision;
import net.md_5.bungee.config.Configuration;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Runtime glue for BuboAuth lossless UUID migration, startup diagnostics,
 * and {@code /buboauth doctor|status} reporting on Bukkit and Folia backends.
 */
public final class LosslessRuntimeSupport {

    private final LosslessDataMigrator migrator = new LosslessDataMigrator();
    private volatile List<Path> worldDirectories = Collections.emptyList();
    private volatile Path serverRoot;

    public LosslessDataMigrator getMigrator() {
        return migrator;
    }

    /**
     * Captures the server root and world folders on the main server thread
     * so asynchronous pre-login handlers can inspect save directories safely.
     *
     * @param server the Bukkit/Folia server instance
     */
    public void captureWorlds(Server server) {
        if (server == null) {
            return;
        }
        Path root = server.getWorldContainer().toPath().toAbsolutePath().normalize();
        this.serverRoot = root;

        List<Path> loadedWorlds = new ArrayList<>();
        for (World world : server.getWorlds()) {
            if (world != null) {
                loadedWorlds.add(world.getWorldFolder().toPath());
            }
        }
        this.worldDirectories = Collections.unmodifiableList(
                LosslessDataMigrator.resolveWorldDirectories(root, loadedWorlds));
    }

    /**
     * Evaluates the runtime environment and logs startup diagnostics when enabled.
     *
     * @param plugin     the plugin instance
     * @param webRunning whether the embedded web panel is running
     */
    public void logStartupDoctor(FastLoginBukkit plugin, boolean webRunning) {
        Configuration config = plugin.getCore().getConfig();
        if (config != null && !config.getBoolean("lossless.startup-doctor", true)) {
            return;
        }
        List<CheckResult> results = diagnose(plugin);
        Logger log = plugin.getLog();
        log.info("[BuboAuth Doctor] Mixed-mode lossless environment check ({} items):", results.size());
        for (CheckResult item : results) {
            String line = "[BuboAuth Doctor] [" + item.getSeverity() + "] "
                    + item.getArea() + ": " + item.getMessage();
            if (item.getSeverity() == Severity.FAIL) {
                log.error(line);
                if (item.getRecommendation() != null) {
                    log.error("[BuboAuth Doctor]   -> Fix: {}", item.getRecommendation());
                }
            } else if (item.getSeverity() == Severity.WARN) {
                log.warn(line);
                if (item.getRecommendation() != null) {
                    log.warn("[BuboAuth Doctor]   -> Hint: {}", item.getRecommendation());
                }
            } else {
                log.info(line);
            }
        }
        if (webRunning && config != null) {
            log.info("[BuboAuth Doctor] Web management panel is active on {}:{}",
                    config.getString("web.host", "127.0.0.1"), config.getInt("web.port", 8080));
        }
    }

    /**
     * Runs {@link LosslessDoctor} against the live Bukkit/Folia server state.
     *
     * @param plugin the plugin instance
     * @return diagnostic check items
     */
    public List<CheckResult> diagnose(FastLoginBukkit plugin) {
        FastLoginCore<Player, CommandSender, FastLoginBukkit> core = plugin.getCore();
        Configuration config = core.getConfig();
        BungeeManager bungee = plugin.getBungeeManager();
        PluginManager pm = plugin.getServer().getPluginManager();

        Path root = this.serverRoot != null
                ? this.serverRoot
                : plugin.getServer().getWorldContainer().toPath().toAbsolutePath().normalize();
        ServerPropertiesSnapshot props = LosslessDoctor.readServerProperties(root);

        String packetBridge = null;
        if (pm.isPluginEnabled("ProtocolSupport")) {
            packetBridge = "ProtocolSupport";
        } else if (pm.isPluginEnabled("ProtocolLib")) {
            packetBridge = "ProtocolLib";
        }

        String authName = detectAuthBackendName(pm, core.getAuthPluginHook());

        EnvironmentInput.Builder builder = EnvironmentInput.builder()
                .serverProperties(props)
                .proxyMode(bungee != null && bungee.isEnabled())
                .signedForwarding(bungee != null && bungee.isSignedForwarding())
                .packetBridgeName(packetBridge)
                .authBackendName(authName)
                .authTakeoverActive(plugin.isPremiumTakeoverActive())
                .webJavaSupported(JavaVersions.isAtLeast(JavaVersions.MINIMUM_WEB_JAVA));

        if (config != null) {
            builder.autoRegister(config.getBoolean("autoRegister", true))
                    .autoLogin(config.getBoolean("autoLogin", true))
                    .premiumUuid(config.getBoolean("premiumUuid", true))
                    .secondAttemptCracked(config.getBoolean("secondAttemptCracked", true))
                    .migratePlayerdata(config.getBoolean("lossless.migrate-playerdata", true))
                    .forwardSkin(config.getBoolean("forwardSkin", true))
                    .webEnabled(config.getBoolean("web.enabled", false))
                    .webHost(config.getString("web.host", "127.0.0.1"))
                    .webPort(config.getInt("web.port", 8080));
        }

        return LosslessDoctor.diagnose(builder.build());
    }

    private static String detectAuthBackendName(PluginManager pm, AuthPlugin<Player> activeHook) {
        if (activeHook == null) {
            return null;
        }
        String[] known = {
            "AuthMe", "CrazyLogin", "LogIt", "LoginSecurity",
            "UltraAuth", "xAuth", "Passky", "UserLogin", "MyLogin"
        };
        for (String name : known) {
            if (pm.isPluginEnabled(name)) {
                return name;
            }
        }
        return activeHook.getClass().getSimpleName();
    }

    /**
     * Formats diagnostic results for chat or console output.
     *
     * @param results items produced by {@link #diagnose(FastLoginBukkit)}
     * @return formatted lines with legacy color codes
     */
    public List<String> formatDoctorReport(List<CheckResult> results) {
        List<String> lines = new ArrayList<>();
        lines.add("§b§l[BuboAuth Doctor] §7Mixed-Mode Lossless Diagnostics");
        for (CheckResult item : results) {
            String badge;
            if (item.getSeverity() == Severity.OK) {
                badge = "§a[OK]";
            } else if (item.getSeverity() == Severity.WARN) {
                badge = "§e[WARN]";
            } else {
                badge = "§c[FAIL]";
            }
            lines.add(badge + " §f" + item.getArea() + "§7: " + item.getMessage());
            if (item.getRecommendation() != null && !item.getRecommendation().isEmpty()) {
                lines.add("  §8-> §7" + item.getRecommendation());
            }
        }
        return lines;
    }

    /**
     * Formats a live runtime status overview for {@code /buboauth status}.
     *
     * @param plugin     the plugin instance
     * @param webRunning whether the embedded web panel is active
     * @return formatted lines with legacy color codes
     */
    public List<String> formatStatusReport(FastLoginBukkit plugin, boolean webRunning) {
        FastLoginCore<Player, CommandSender, FastLoginBukkit> core = plugin.getCore();
        Configuration config = core.getConfig();
        boolean proxyMode = plugin.getBungeeManager() != null && plugin.getBungeeManager().isEnabled();
        String authName = detectAuthBackendName(plugin.getServer().getPluginManager(), core.getAuthPluginHook());

        List<String> lines = new ArrayList<>();
        lines.add("§b§l[BuboAuth Status] §7v" + plugin.getDescription().getVersion());
        lines.add("§7Mode: §f" + (proxyMode ? "Proxy Backend" : "Standalone")
                + " §7| Auth: §f" + (authName != null ? authName : "None")
                + " §7| DB: §f" + (core.getStorage() != null ? core.getStorage().getDatabaseType() : "Proxy-managed"));
        if (config != null) {
            lines.add("§7Policy: §fautoLogin=" + config.getBoolean("autoLogin", true)
                    + ", premiumUuid=" + config.getBoolean("premiumUuid", true)
                    + ", secondAttemptCracked=" + config.getBoolean("secondAttemptCracked", true)
                    + ", migratePlayerdata=" + config.getBoolean("lossless.migrate-playerdata", true));
        }
        lines.add("§7Lossless Migrations: §a" + migrator.getMigratedPlayersCount()
                + " players §7/ §a" + migrator.getMigratedFilesCount()
                + " files §7(" + migrator.getBackupsCreatedCount() + " backups)");
        lines.add("§7World Save Dirs: §f" + worldDirectories.size()
                + " §7| Web Panel: §f" + (webRunning ? "Active" : "Inactive"));
        return lines;
    }

    /**
     * Performs safe offline-to-premium vanilla save migration at pre-login when
     * the incoming v4 UUID is verified and account ownership permits it.
     *
     * @param plugin         the plugin instance
     * @param playerName     the connecting player's name
     * @param connectionUuid the UUID carried by the incoming pre-login connection
     * @param proxyClaim     optional verified proxy claim from the pre-login profile
     */
    public void handlePreLoginMigration(FastLoginBukkit plugin, String playerName,
                                        UUID connectionUuid, IdentityClaim proxyClaim) {
        if (playerName == null || connectionUuid == null || connectionUuid.version() != 4) {
            return;
        }
        FastLoginCore<Player, CommandSender, FastLoginBukkit> core = plugin.getCore();
        Configuration config = core.getConfig();
        if (config == null || !config.getBoolean("lossless.migrate-playerdata", true)
                || !config.getBoolean("premiumUuid", true)) {
            return;
        }

        UUID offlineUuid = UUIDAdapter.generateOfflineId(playerName);
        if (offlineUuid.equals(connectionUuid)) {
            return;
        }

        boolean proxyMode = plugin.getBungeeManager() != null && plugin.getBungeeManager().isEnabled();
        boolean verified = false;
        boolean consented = false;

        if (proxyMode) {
            if (proxyClaim != null && proxyClaim.getDecision() == Decision.PREMIUM_VERIFIED
                    && connectionUuid.equals(proxyClaim.getVerifiedMojangUuid())) {
                verified = true;
                consented = proxyClaim.getFacts() != null && proxyClaim.getFacts().consent() == Consent.YES;
            } else if (plugin.getBungeeManager().isSignedForwarding()) {
                // Signed Velocity forwarding authenticates the Mojang v4 UUID.
                verified = true;
            }
        } else {
            BukkitLoginSession session = findVerifiedSession(plugin.getLoginSessions().values(),
                    playerName, connectionUuid);
            if (session != null) {
                verified = true;
                StoredProfile profile = session.getProfile();
                consented = profile != null && profile.isOnlinemodePreferred();
            }
        }

        if (!verified) {
            return;
        }

        if (!isAccountSafeForMigration(core.getAuthPluginHook(), playerName, connectionUuid, consented)) {
            return;
        }

        List<Path> worlds = this.worldDirectories;
        if (worlds.isEmpty()) {
            Path root = this.serverRoot != null
                    ? this.serverRoot
                    : plugin.getServer().getWorldContainer().toPath().toAbsolutePath().normalize();
            worlds = LosslessDataMigrator.resolveWorldDirectories(root, Collections.emptyList());
        }
        boolean keepBackup = config.getBoolean("lossless.keep-backup", true);
        migrator.migratePlayerData(worlds, offlineUuid, connectionUuid, playerName, keepBackup, plugin.getLog());
    }

    private static boolean isAccountSafeForMigration(AuthPlugin<Player> authHook, String playerName,
                                                     UUID verifiedUuid, boolean consented) {
        if (authHook == null) {
            return true;
        }
        try {
            AccountState state = LoginMethodDecider.inspectAccount(authHook, playerName, verifiedUuid);
            switch (state) {
                case NONE:
                case PREMIUM_OWNED:
                    return true;
                case PASSWORD_ACCOUNT:
                    return consented;
                case OWNER_MISMATCH:
                case READ_FAILURE:
                default:
                    return false;
            }
        } catch (Exception ex) {
            return false;
        }
    }

    private static BukkitLoginSession findVerifiedSession(Collection<BukkitLoginSession> sessions,
                                                          String name, UUID connectionUuid) {
        BukkitLoginSession match = null;
        for (BukkitLoginSession session : sessions) {
            if (!session.isVerifiedPremium() || !name.equals(session.getUsername())) {
                continue;
            }
            if (!Objects.equals(connectionUuid, session.getConnectionUuid())) {
                continue;
            }
            if (match == null) {
                match = session;
            } else if (!Objects.equals(match.getUuid(), session.getUuid())) {
                return null;
            }
        }
        return match;
    }
}
