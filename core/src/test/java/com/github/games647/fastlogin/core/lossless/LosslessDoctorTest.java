/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2026 BuboWare
 */
package com.github.games647.fastlogin.core.lossless;

import com.github.games647.fastlogin.core.lossless.LosslessDoctor.CheckResult;
import com.github.games647.fastlogin.core.lossless.LosslessDoctor.EnvironmentInput;
import com.github.games647.fastlogin.core.lossless.LosslessDoctor.ServerPropertiesSnapshot;
import com.github.games647.fastlogin.core.lossless.LosslessDoctor.Severity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LosslessDoctorTest {

    @TempDir
    Path tempDir;

    @Test
    void readsServerPropertiesGracefullyWhenPresentOrMissing() throws Exception {
        ServerPropertiesSnapshot missing = LosslessDoctor.readServerProperties(tempDir);
        assertFalse(missing.isFilePresent());

        Files.write(tempDir.resolve("server.properties"),
                ("online-mode=false\n"
                        + "enforce-secure-profile=false\n"
                        + "level-name=bubble_world\n").getBytes(StandardCharsets.UTF_8));

        ServerPropertiesSnapshot present = LosslessDoctor.readServerProperties(tempDir);
        assertTrue(present.isFilePresent());
        assertFalse(present.isOnlineMode());
        assertFalse(present.isEnforceSecureProfile());
        assertEquals("bubble_world", present.getLevelName());
    }

    @Test
    void reportsAllOkForHealthyLosslessStandaloneSetup() {
        EnvironmentInput input = EnvironmentInput.builder()
                .serverProperties(new ServerPropertiesSnapshot(true, false, false, "world"))
                .proxyMode(false)
                .packetBridgeName("ProtocolLib")
                .authBackendName("AuthMe")
                .authTakeoverActive(true)
                .autoRegister(true)
                .autoLogin(true)
                .premiumUuid(true)
                .secondAttemptCracked(true)
                .migratePlayerdata(true)
                .forwardSkin(true)
                .webEnabled(true)
                .webHost("127.0.0.1")
                .webPort(8080)
                .webJavaSupported(true)
                .build();

        List<CheckResult> results = LosslessDoctor.diagnose(input);
        assertTrue(results.stream().allMatch(item -> item.getSeverity() == Severity.OK));
    }

    @Test
    void flagsMisconfiguredOnlineModeMissingDependenciesAndSecureProfile() {
        EnvironmentInput input = EnvironmentInput.builder()
                .serverProperties(new ServerPropertiesSnapshot(true, true, true, "world"))
                .proxyMode(false)
                .packetBridgeName(null)
                .authBackendName(null)
                .premiumUuid(true)
                .migratePlayerdata(false)
                .secondAttemptCracked(false)
                .webEnabled(true)
                .webJavaSupported(false)
                .build();

        List<CheckResult> results = LosslessDoctor.diagnose(input);
        long failures = results.stream().filter(r -> r.getSeverity() == Severity.FAIL).count();
        long warnings = results.stream().filter(r -> r.getSeverity() == Severity.WARN).count();

        assertEquals(3L, failures);
        assertEquals(4L, warnings);
    }
}
