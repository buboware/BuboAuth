/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2026 BuboWare
 */
package com.github.games647.fastlogin.core.lossless;

import com.github.games647.fastlogin.core.lossless.LosslessDataMigrator.MigrationReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.Logger;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class LosslessDataMigratorTest {

    @TempDir
    Path tempDir;

    @Test
    void migratesOfflineSavesToPremiumUuidWithBackups() throws Exception {
        Path world = tempDir.resolve("world");
        UUID offlineUuid = UUID.nameUUIDFromBytes("OfflinePlayer:Alice".getBytes(StandardCharsets.UTF_8));
        UUID premiumUuid = UUID.randomUUID();

        byte[] datBytes = new byte[]{10, 0, 0, 42};
        byte[] oldBytes = new byte[]{10, 0, 0, 41};
        byte[] advBytes = "{\"adv\":true}".getBytes(StandardCharsets.UTF_8);
        byte[] statBytes = "{\"stats\":123}".getBytes(StandardCharsets.UTF_8);

        Files.createDirectories(world.resolve("playerdata"));
        Files.createDirectories(world.resolve("advancements"));
        Files.createDirectories(world.resolve("stats"));
        Files.write(world.resolve("playerdata/" + offlineUuid + ".dat"), datBytes);
        Files.write(world.resolve("playerdata/" + offlineUuid + ".dat_old"), oldBytes);
        Files.write(world.resolve("advancements/" + offlineUuid + ".json"), advBytes);
        Files.write(world.resolve("stats/" + offlineUuid + ".json"), statBytes);

        LosslessDataMigrator migrator = new LosslessDataMigrator();
        MigrationReport report = migrator.migratePlayerData(
                Collections.singletonList(world), offlineUuid, premiumUuid, "Alice", true, mock(Logger.class));

        assertEquals(4, report.getMigratedCount());
        assertEquals(0, report.getSkippedExistingCount());
        assertEquals(4, report.getBackupCount());

        assertArrayEquals(datBytes, Files.readAllBytes(world.resolve("playerdata/" + premiumUuid + ".dat")));
        assertArrayEquals(oldBytes, Files.readAllBytes(world.resolve("playerdata/" + premiumUuid + ".dat_old")));
        assertArrayEquals(advBytes, Files.readAllBytes(world.resolve("advancements/" + premiumUuid + ".json")));
        assertArrayEquals(statBytes, Files.readAllBytes(world.resolve("stats/" + premiumUuid + ".json")));
        assertArrayEquals(datBytes, Files.readAllBytes(world.resolve("playerdata/" + offlineUuid + ".dat.bak")));
        assertEquals(1L, migrator.getMigratedPlayersCount());
        assertEquals(4L, migrator.getMigratedFilesCount());
        assertEquals(4L, migrator.getBackupsCreatedCount());
        assertEquals(1, migrator.getRecentMigrations().size());
    }

    @Test
    void neverOverwritesExistingPremiumSaveData() throws Exception {
        Path world = tempDir.resolve("world");
        UUID offlineUuid = UUID.nameUUIDFromBytes("OfflinePlayer:Bob".getBytes(StandardCharsets.UTF_8));
        UUID premiumUuid = UUID.randomUUID();

        byte[] offlineBytes = new byte[]{1, 2, 3};
        byte[] existingPremiumBytes = new byte[]{9, 8, 7};

        Files.createDirectories(world.resolve("playerdata"));
        Files.write(world.resolve("playerdata/" + offlineUuid + ".dat"), offlineBytes);
        Files.write(world.resolve("playerdata/" + premiumUuid + ".dat"), existingPremiumBytes);

        LosslessDataMigrator migrator = new LosslessDataMigrator();
        MigrationReport report = migrator.migratePlayerData(
                Collections.singletonList(world), offlineUuid, premiumUuid, "Bob", false, null);

        assertEquals(0, report.getMigratedCount());
        assertEquals(1, report.getSkippedExistingCount());
        assertArrayEquals(existingPremiumBytes, Files.readAllBytes(world.resolve("playerdata/" + premiumUuid + ".dat")));
        assertFalse(Files.exists(world.resolve("playerdata/" + offlineUuid + ".dat.bak")));
        assertEquals(0L, migrator.getMigratedPlayersCount());
    }

    @Test
    void resolvesWorldDirectoriesFromServerProperties() throws Exception {
        Files.write(tempDir.resolve("server.properties"),
                "level-name=survival_world\n".getBytes(StandardCharsets.UTF_8));
        Path mainWorld = tempDir.resolve("survival_world");
        Path nether = tempDir.resolve("survival_world_nether");
        Files.createDirectories(mainWorld.resolve("playerdata"));
        Files.createDirectories(nether.resolve("playerdata"));

        List<Path> resolved = LosslessDataMigrator.resolveWorldDirectories(tempDir, Collections.emptyList());

        assertEquals(2, resolved.size());
        assertTrue(resolved.contains(mainWorld.toAbsolutePath().normalize()));
        assertTrue(resolved.contains(nether.toAbsolutePath().normalize()));
    }
}
