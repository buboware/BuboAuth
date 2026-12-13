/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2026 games647 and contributors
 * Copyright (c) 2026 Hayston1001
 * Copyright (c) 2026 BuboWare
 */
package com.github.games647.fastlogin.core.lossless;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

/**
 * Pure diagnostic engine for BuboAuth mixed-mode environments.
 * Checks {@code server.properties}, packet interception, auth backend,
 * lossless UUID migration, name-collision fallback, and web panel status.
 */
public final class LosslessDoctor {

    private LosslessDoctor() {
        // utility class
    }

    /** Severity level for a diagnostic check item. */
    public enum Severity {
        OK,
        WARN,
        FAIL
    }

    /** Single diagnostic finding with actionable guidance. */
    public static final class CheckResult {

        private final Severity severity;
        private final String area;
        private final String message;
        private final String recommendation;

        public CheckResult(Severity severity, String area, String message, String recommendation) {
            this.severity = severity;
            this.area = area;
            this.message = message;
            this.recommendation = recommendation;
        }

        public Severity getSeverity() {
            return severity;
        }

        public String getArea() {
            return area;
        }

        public String getMessage() {
            return message;
        }

        public String getRecommendation() {
            return recommendation;
        }
    }

    /** Snapshot of relevant keys from {@code server.properties}. */
    public static final class ServerPropertiesSnapshot {

        private final boolean filePresent;
        private final boolean onlineMode;
        private final boolean enforceSecureProfile;
        private final String levelName;

        public ServerPropertiesSnapshot(boolean filePresent, boolean onlineMode,
                                        boolean enforceSecureProfile, String levelName) {
            this.filePresent = filePresent;
            this.onlineMode = onlineMode;
            this.enforceSecureProfile = enforceSecureProfile;
            this.levelName = levelName;
        }

        public boolean isFilePresent() {
            return filePresent;
        }

        public boolean isOnlineMode() {
            return onlineMode;
        }

        public boolean isEnforceSecureProfile() {
            return enforceSecureProfile;
        }

        public String getLevelName() {
            return levelName;
        }
    }

    /** Input environment snapshot evaluated by {@link #diagnose(EnvironmentInput)}. */
    public static final class EnvironmentInput {

        private final ServerPropertiesSnapshot serverProperties;
        private final boolean proxyMode;
        private final boolean signedForwarding;
        private final String packetBridgeName;
        private final String authBackendName;
        private final boolean authTakeoverActive;
        private final boolean autoRegister;
        private final boolean autoLogin;
        private final boolean premiumUuid;
        private final boolean secondAttemptCracked;
        private final boolean migratePlayerdata;
        private final boolean forwardSkin;
        private final boolean webEnabled;
        private final String webHost;
        private final int webPort;
        private final boolean webJavaSupported;

        private EnvironmentInput(Builder builder) {
            this.serverProperties = builder.serverProperties;
            this.proxyMode = builder.proxyMode;
            this.signedForwarding = builder.signedForwarding;
            this.packetBridgeName = builder.packetBridgeName;
            this.authBackendName = builder.authBackendName;
            this.authTakeoverActive = builder.authTakeoverActive;
            this.autoRegister = builder.autoRegister;
            this.autoLogin = builder.autoLogin;
            this.premiumUuid = builder.premiumUuid;
            this.secondAttemptCracked = builder.secondAttemptCracked;
            this.migratePlayerdata = builder.migratePlayerdata;
            this.forwardSkin = builder.forwardSkin;
            this.webEnabled = builder.webEnabled;
            this.webHost = builder.webHost;
            this.webPort = builder.webPort;
            this.webJavaSupported = builder.webJavaSupported;
        }

        public static Builder builder() {
            return new Builder();
        }

        /** Builder for {@link EnvironmentInput}. */
        public static final class Builder {

            private ServerPropertiesSnapshot serverProperties =
                    new ServerPropertiesSnapshot(false, false, false, "world");
            private boolean proxyMode;
            private boolean signedForwarding;
            private String packetBridgeName;
            private String authBackendName;
            private boolean authTakeoverActive;
            private boolean autoRegister = true;
            private boolean autoLogin = true;
            private boolean premiumUuid = true;
            private boolean secondAttemptCracked = true;
            private boolean migratePlayerdata = true;
            private boolean forwardSkin = true;
            private boolean webEnabled;
            private String webHost = "127.0.0.1";
            private int webPort = 8080;
            private boolean webJavaSupported = true;

            public Builder serverProperties(ServerPropertiesSnapshot value) {
                this.serverProperties = value;
                return this;
            }

            public Builder proxyMode(boolean value) {
                this.proxyMode = value;
                return this;
            }

            public Builder signedForwarding(boolean value) {
                this.signedForwarding = value;
                return this;
            }

            public Builder packetBridgeName(String value) {
                this.packetBridgeName = value;
                return this;
            }

            public Builder authBackendName(String value) {
                this.authBackendName = value;
                return this;
            }

            public Builder authTakeoverActive(boolean value) {
                this.authTakeoverActive = value;
                return this;
            }

            public Builder autoRegister(boolean value) {
                this.autoRegister = value;
                return this;
            }

            public Builder autoLogin(boolean value) {
                this.autoLogin = value;
                return this;
            }

            public Builder premiumUuid(boolean value) {
                this.premiumUuid = value;
                return this;
            }

            public Builder secondAttemptCracked(boolean value) {
                this.secondAttemptCracked = value;
                return this;
            }

            public Builder migratePlayerdata(boolean value) {
                this.migratePlayerdata = value;
                return this;
            }

            public Builder forwardSkin(boolean value) {
                this.forwardSkin = value;
                return this;
            }

            public Builder webEnabled(boolean value) {
                this.webEnabled = value;
                return this;
            }

            public Builder webHost(String value) {
                this.webHost = value;
                return this;
            }

            public Builder webPort(int value) {
                this.webPort = value;
                return this;
            }

            public Builder webJavaSupported(boolean value) {
                this.webJavaSupported = value;
                return this;
            }

            public EnvironmentInput build() {
                return new EnvironmentInput(this);
            }
        }
    }

    /**
     * Reads {@code server.properties} from {@code serverRoot} if present.
     *
     * @param serverRoot the server root directory
     * @return parsed snapshot (safe defaults when file is absent or unreadable)
     */
    public static ServerPropertiesSnapshot readServerProperties(Path serverRoot) {
        if (serverRoot == null) {
            return new ServerPropertiesSnapshot(false, false, false, "world");
        }
        Path file = serverRoot.resolve("server.properties");
        if (!Files.isRegularFile(file)) {
            return new ServerPropertiesSnapshot(false, false, false, "world");
        }

        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            props.load(in);
            boolean onlineMode = Boolean.parseBoolean(props.getProperty("online-mode", "true").trim());
            boolean enforceSecure = Boolean.parseBoolean(props.getProperty("enforce-secure-profile", "false").trim());
            String level = props.getProperty("level-name", "world").trim();
            return new ServerPropertiesSnapshot(true, onlineMode, enforceSecure, level.isEmpty() ? "world" : level);
        } catch (IOException ignored) {
            return new ServerPropertiesSnapshot(false, false, false, "world");
        }
    }

    /**
     * Evaluates the supplied environment snapshot and produces ordered check items.
     *
     * @param input runtime configuration and environment snapshot
     * @return immutable list of diagnostic check results
     */
    public static List<CheckResult> diagnose(EnvironmentInput input) {
        List<CheckResult> results = new ArrayList<>();

        checkServerProperties(input, results);
        checkPacketBridge(input, results);
        checkAuthBackend(input, results);
        checkLosslessPolicy(input, results);
        checkWebPanel(input, results);

        return Collections.unmodifiableList(results);
    }

    private static void checkServerProperties(EnvironmentInput input, List<CheckResult> results) {
        ServerPropertiesSnapshot props = input.serverProperties;
        if (!props.isFilePresent()) {
            results.add(new CheckResult(Severity.WARN, "server.properties",
                    "server.properties not found in server root",
                    "Ensure online-mode=false and enforce-secure-profile=false"));
            return;
        }
        if (props.isOnlineMode()) {
            results.add(new CheckResult(Severity.FAIL, "online-mode",
                    "server.properties has online-mode=true",
                    "Set online-mode=false so BuboAuth can admit both premium and offline players"));
        } else {
            results.add(new CheckResult(Severity.OK, "online-mode",
                    "online-mode=false (mixed-mode handshake ready)", null));
        }

        if (!input.proxyMode && props.isEnforceSecureProfile()) {
            results.add(new CheckResult(Severity.WARN, "enforce-secure-profile",
                    "enforce-secure-profile=true may reject offline or custom clients on 1.19+",
                    "Set enforce-secure-profile=false in server.properties for lossless offline entry"));
        } else if (!input.proxyMode) {
            results.add(new CheckResult(Severity.OK, "enforce-secure-profile",
                    "enforce-secure-profile=false", null));
        }
    }

    private static void checkPacketBridge(EnvironmentInput input, List<CheckResult> results) {
        if (input.proxyMode) {
            String mode = input.signedForwarding ? "Velocity signed forwarding" : "Legacy BungeeCord forwarding";
            results.add(new CheckResult(Severity.OK, "Proxy Mode",
                    "Running behind proxy (" + mode + ")",
                    input.signedForwarding ? null : "Keep allowed-proxies.txt updated and firewall backend ports"));
        } else if (input.packetBridgeName != null && !input.packetBridgeName.isEmpty()) {
            results.add(new CheckResult(Severity.OK, "Packet Bridge",
                    "Active packet interceptor: " + input.packetBridgeName, null));
        } else {
            results.add(new CheckResult(Severity.FAIL, "Packet Bridge",
                    "No ProtocolLib or ProtocolSupport detected in standalone mode",
                    "Install ProtocolLib (recommended) or ProtocolSupport for standalone Mojang verification"));
        }
    }

    private static void checkAuthBackend(EnvironmentInput input, List<CheckResult> results) {
        if (input.authBackendName != null && !input.authBackendName.isEmpty()) {
            String detail = "Auth backend: " + input.authBackendName
                    + (input.authTakeoverActive ? " (AuthMe 6.0 takeover active)" : "");
            results.add(new CheckResult(Severity.OK, "Auth Backend", detail, null));
        } else if (input.proxyMode) {
            results.add(new CheckResult(Severity.WARN, "Auth Backend",
                    "No backend auth plugin active (proxy-only mode)",
                    "Install AuthMe if offline players should register/login with passwords on this backend"));
        } else {
            results.add(new CheckResult(Severity.FAIL, "Auth Backend",
                    "No supported password authentication plugin detected",
                    "Install AuthMeReloaded 6.0+ (or another supported auth plugin) to protect offline accounts"));
        }
    }

    private static void checkLosslessPolicy(EnvironmentInput input, List<CheckResult> results) {
        if (!input.autoLogin || !input.autoRegister) {
            results.add(new CheckResult(Severity.WARN, "Premium Fast-Entry",
                    "autoLogin=" + input.autoLogin + ", autoRegister=" + input.autoRegister,
                    "Enable both autoLogin and autoRegister for passwordless premium entry"));
        } else {
            results.add(new CheckResult(Severity.OK, "Premium Fast-Entry",
                    "Passwordless auto-login and auto-register enabled (forwardSkin=" + input.forwardSkin + ")",
                    null));
        }

        if (input.premiumUuid && !input.migratePlayerdata) {
            results.add(new CheckResult(Severity.WARN, "Lossless Migration",
                    "premiumUuid=true but lossless.migrate-playerdata=false",
                    "Set lossless.migrate-playerdata: true to preserve offline saves when upgrading to premium"));
        } else if (input.migratePlayerdata) {
            results.add(new CheckResult(Severity.OK, "Lossless Migration",
                    "Automatic offline -> premium playerdata/advancements/stats migration enabled", null));
        } else {
            results.add(new CheckResult(Severity.OK, "Lossless UUID",
                    "premiumUuid=false (keeping offline UUID saves across sessions)", null));
        }

        if (!input.secondAttemptCracked) {
            results.add(new CheckResult(Severity.WARN, "Name-Collision Fallback",
                    "secondAttemptCracked=false: new offline players using an unclaimed Mojang name are kicked",
                    "Set secondAttemptCracked: true to let offline players fall back to password auth on retry"));
        } else {
            results.add(new CheckResult(Severity.OK, "Name-Collision Fallback",
                    "secondAttemptCracked=true (unclaimed Mojang names fall back cleanly to offline auth)", null));
        }
    }

    private static void checkWebPanel(EnvironmentInput input, List<CheckResult> results) {
        if (!input.webEnabled) {
            results.add(new CheckResult(Severity.OK, "Web Panel",
                    "Disabled (set web.enabled: true in config.yml to enable)", null));
        } else if (!input.webJavaSupported) {
            results.add(new CheckResult(Severity.WARN, "Web Panel",
                    "web.enabled=true requires Java 17+ runtime",
                    "Upgrade server JVM to Java 17+ (Java 21/25 recommended) to start the web panel"));
        } else {
            results.add(new CheckResult(Severity.OK, "Web Panel",
                    "Enabled on " + input.webHost + ":" + input.webPort, null));
        }
    }
}
