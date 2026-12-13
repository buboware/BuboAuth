/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2026 games647 and contributors
 * Copyright (c) 2026 Hayston1001
 * Copyright (c) 2026 BuboWare
 */
package com.github.games647.fastlogin.bukkit.lossless;

import com.github.games647.fastlogin.bukkit.FastLoginBukkit;
import com.github.games647.fastlogin.protocol.IdentityClaim;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent.Result;

/**
 * Triggers lossless offline-to-premium player save migration during
 * {@link AsyncPlayerPreLoginEvent}, after security admission checks and
 * before the server loads {@code playerdata/<uuid>.dat}.
 */
public final class LosslessMigrationListener implements Listener {

    private final FastLoginBukkit plugin;

    public LosslessMigrationListener(FastLoginBukkit plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAsyncPlayerPreLogin(AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() != Result.ALLOWED || !plugin.isServerFullyStarted()) {
            return;
        }
        IdentityClaim claim = peekProxyClaim(event);
        plugin.getLosslessSupport().handlePreLoginMigration(
                plugin, event.getName(), event.getUniqueId(), claim);
    }

    private IdentityClaim peekProxyClaim(AsyncPlayerPreLoginEvent event) {
        if (plugin.getBungeeManager() == null || !plugin.getBungeeManager().isEnabled()) {
            return null;
        }
        try {
            Object profile = event.getClass().getMethod("getPlayerProfile").invoke(event);
            if (profile == null) {
                return null;
            }
            return plugin.readIdentityDeclaration(profile, event.getName(), event.getUniqueId());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // Plain Spigot does not expose getPlayerProfile() on AsyncPlayerPreLoginEvent
            return null;
        }
    }
}
