/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2026 games647 and contributors
 * Copyright (c) 2026 Hayston1001
 * Copyright (c) 2026 BuboWare
 */
package com.github.games647.fastlogin.core.lossless;

import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Losslessly migrates vanilla Minecraft player saves (playerdata, advancements,
 * and stats) from an offline UUID to a verified Mojang UUID when an existing
 * offline player upgrades or connects in mixed-mode without losing progress.
 *
 * <p>Migration is strictly non-destructive: existing target files are never
 * overwritten, writes use a temporary file moved atomically into place, and
 * optional {@code .bak} copies preserve the original offline save.</p>
 */
public final class LosslessDataMigrator {

    private static final int LOCK_STRIPES = 32;
    private static final int MAX_RECENT_LOGS = 20;

    private final Object[] locks = new Object[LOCK_STRIPES];
    private final AtomicLong migratedPlayers = new AtomicLong();
    private final AtomicLong migratedFiles = new AtomicLong();
    private final AtomicLong backupsCreated = new AtomicLong();
    private final Deque<String> recentMigrations = new ArrayDeque<>(MAX_RECENT_LOGS);

    public LosslessDataMigrator() {
        for (int i = 0; i < locks.length; i++) {
            locks[i] = new Object();
        }
    }

    /**
     * Resolves candidate world directories that hold {@code playerdata},
     * {@code advancements}, and {@code stats} folders.
     *
     * @param serverRoot    the server root directory (containing {@code server.properties})
     * @param runtimeWorlds optional loaded world directories reported by the server platform
     * @return deduplicated world directories that exist on disk
     */
    public static List<Path> resolveWorldDirectories(Path serverRoot, Collection<Path> runtimeWorlds) {
        Set<Path> unique = new LinkedHashSet<>();
        if (runtimeWorlds != null) {
            for (Path world : runtimeWorlds) {
                if (world != null && Files.isDirectory(world)) {
                    unique.add(world.toAbsolutePath().normalize());
                }
            }
        }

        if (unique.isEmpty() && serverRoot != null) {
            String levelName = readLevelName(serverRoot);
            Path primary = serverRoot.resolve(levelName).toAbsolutePath().normalize();
            if (Files.isDirectory(primary)) {
                unique.add(primary);
            }
            for (String suffix : new String[]{"_nether", "_the_end"}) {
                Path dim = serverRoot.resolve(levelName + suffix).toAbsolutePath().normalize();
                if (Files.isDirectory(dim.resolve("playerdata"))) {
                    unique.add(dim);
                }
            }
        }
        return new ArrayList<>(unique);
    }

    private static String readLevelName(Path serverRoot) {
        Path propsPath = serverRoot.resolve("server.properties");
        if (!Files.isRegularFile(propsPath)) {
            return "world";
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(propsPath)) {
            props.load(in);
            String value = props.getProperty("level-name", "world").trim();
            return value.isEmpty() ? "world" : value;
        } catch (IOException ignored) {
            return "world";
        }
    }

    /**
     * Migrates vanilla save files for a player from {@code fromUuid} to {@code toUuid}
     * across the provided world directories. Never overwrites existing target files.
     *
     * @param worldDirectories directories containing {@code playerdata}, {@code advancements}, {@code stats}
     * @param fromUuid         the source UUID (typically offline v3 UUID)
     * @param toUuid           the target UUID (verified Mojang v4 UUID)
     * @param playerName       player name for diagnostic logging
     * @param keepBackup       whether to keep a {@code .bak} copy of source files
     * @param logger           logger for audit messages (may be null)
     * @return report summarizing migrated, skipped, and backed-up files
     */
    public MigrationReport migratePlayerData(Collection<Path> worldDirectories, UUID fromUuid, UUID toUuid,
                                             String playerName, boolean keepBackup, Logger logger) {
        if (worldDirectories == null || worldDirectories.isEmpty()
                || fromUuid == null || toUuid == null || fromUuid.equals(toUuid)) {
            return MigrationReport.empty();
        }

        Object stripeLock = locks[toUuid.hashCode() & (LOCK_STRIPES - 1)];
        synchronized (stripeLock) {
            int migrated = 0;
            int skippedExisting = 0;
            int backups = 0;

            String fromStr = fromUuid.toString();
            String toStr = toUuid.toString();

            String[][] targets = {
                {"playerdata", fromStr + ".dat", toStr + ".dat"},
                {"playerdata", fromStr + ".dat_old", toStr + ".dat_old"},
                {"advancements", fromStr + ".json", toStr + ".json"},
                {"stats", fromStr + ".json", toStr + ".json"}
            };

            for (Path worldDir : worldDirectories) {
                if (worldDir == null || !Files.isDirectory(worldDir)) {
                    continue;
                }
                for (String[] spec : targets) {
                    Path folder = worldDir.resolve(spec[0]);
                    Path source = folder.resolve(spec[1]);
                    Path target = folder.resolve(spec[2]);

                    if (!Files.isRegularFile(source)) {
                        continue;
                    }
                    if (Files.exists(target)) {
                        skippedExisting++;
                        continue;
                    }

                    try {
                        if (keepBackup) {
                            Path backup = folder.resolve(spec[1] + ".bak");
                            if (!Files.exists(backup)) {
                                copyAtomically(source, backup);
                                backups++;
                            }
                        }
                        copyAtomically(source, target);
                        migrated++;
                    } catch (IOException ioEx) {
                        if (logger != null) {
                            logger.warn("[BuboAuth] Failed lossless file migration {} -> {} for {}",
                                    source.getFileName(), target.getFileName(), playerName, ioEx);
                        }
                    }
                }
            }

            if (migrated > 0) {
                migratedPlayers.incrementAndGet();
                migratedFiles.addAndGet(migrated);
                backupsCreated.addAndGet(backups);
                String summary = playerName + " (" + fromUuid + " -> " + toUuid + ", " + migrated + " files)";
                recordRecent(summary);
                if (logger != null) {
                    logger.info("[BuboAuth] Lossless migration succeeded for {}: {} file(s) copied ({} backup(s))",
                            playerName, migrated, backups);
                }
            }

            return new MigrationReport(migrated, skippedExisting, backups);
        }
    }

    private static void copyAtomically(Path source, Path target) throws IOException {
        Path parent = target.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path temp = Files.createTempFile(parent, ".buboauth-mig-", ".tmp");
        try {
            Files.copy(source, temp, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temp, target);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private void recordRecent(String entry) {
        synchronized (recentMigrations) {
            if (recentMigrations.size() >= MAX_RECENT_LOGS) {
                recentMigrations.removeFirst();
            }
            recentMigrations.addLast(entry);
        }
    }

    public long getMigratedPlayersCount() {
        return migratedPlayers.get();
    }

    public long getMigratedFilesCount() {
        return migratedFiles.get();
    }

    public long getBackupsCreatedCount() {
        return backupsCreated.get();
    }

    public List<String> getRecentMigrations() {
        synchronized (recentMigrations) {
            return Collections.unmodifiableList(new ArrayList<>(recentMigrations));
        }
    }

    /** Outcome summary of a single player migration attempt. */
    public static final class MigrationReport {

        private static final MigrationReport EMPTY = new MigrationReport(0, 0, 0);

        private final int migratedCount;
        private final int skippedExistingCount;
        private final int backupCount;

        public MigrationReport(int migratedCount, int skippedExistingCount, int backupCount) {
            this.migratedCount = migratedCount;
            this.skippedExistingCount = skippedExistingCount;
            this.backupCount = backupCount;
        }

        public static MigrationReport empty() {
            return EMPTY;
        }

        public int getMigratedCount() {
            return migratedCount;
        }

        public int getSkippedExistingCount() {
            return skippedExistingCount;
        }

        public int getBackupCount() {
            return backupCount;
        }
    }
}
