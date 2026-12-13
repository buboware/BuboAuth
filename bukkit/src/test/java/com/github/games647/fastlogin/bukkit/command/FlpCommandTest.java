/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2026 Hayston1001
 */
package com.github.games647.fastlogin.bukkit.command;

import com.github.games647.fastlogin.bukkit.FastLoginBukkit;
import com.github.games647.fastlogin.bukkit.lossless.LosslessRuntimeSupport;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FlpCommandTest {

    private static final String PREFIX = "buboauth.bukkit.command.";
    private static final String LEGACY_PREFIX = "fastloginplus.bukkit.command.";

    @Test
    void deleteCompletionUsesTheDeletePermissionNode() {
        CommandSender sender = mock(CommandSender.class);
        when(sender.hasPermission(PREFIX + "delete")).thenReturn(true);
        Player alice = onlinePlayer("Alice");
        Player bob = onlinePlayer("Bob");
        FlpCommand command = new FlpCommand(mock(FastLoginBukkit.class));

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getOnlinePlayers).thenReturn(Arrays.asList(alice, bob));
            assertEquals(Collections.singletonList("Alice"),
                    command.onTabComplete(sender, mock(Command.class), "flp",
                            new String[]{"delete", "al"}));
            assertEquals(Arrays.asList("Alice", "Bob"),
                    command.onTabComplete(sender, mock(Command.class), "flp",
                            new String[]{"del", ""}));
        }
    }

    @Test
    void deleteWithoutPermissionCompletesNothing() {
        CommandSender sender = mock(CommandSender.class);
        FlpCommand command = new FlpCommand(mock(FastLoginBukkit.class));

        assertTrue(command.onTabComplete(sender, mock(Command.class), "flp",
                new String[]{"delete", ""}).isEmpty());
        assertTrue(command.onTabComplete(sender, mock(Command.class), "flp",
                new String[]{"del", ""}).isEmpty());
    }

    @Test
    void premiumAndCrackedStillRequireTheOtherPermission() {
        Player alice = onlinePlayer("Alice");
        FlpCommand command = new FlpCommand(mock(FastLoginBukkit.class));

        CommandSender other = mock(CommandSender.class);
        when(other.hasPermission(PREFIX + "premium.other")).thenReturn(true);
        CommandSender selfOnly = mock(CommandSender.class);
        when(selfOnly.hasPermission(PREFIX + "premium")).thenReturn(true);
        when(selfOnly.hasPermission(PREFIX + "cracked")).thenReturn(true);

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getOnlinePlayers).thenReturn(Collections.singletonList(alice));
            assertEquals(Collections.singletonList("Alice"),
                    command.onTabComplete(other, mock(Command.class), "flp",
                            new String[]{"premium", ""}));
            assertTrue(command.onTabComplete(selfOnly, mock(Command.class), "flp",
                    new String[]{"premium", ""}).isEmpty());
            assertTrue(command.onTabComplete(selfOnly, mock(Command.class), "flp",
                    new String[]{"cracked", ""}).isEmpty());
        }
    }

    @Test
    void legacyPermissionNodesAndNewDoctorStatusCompletionWork() {
        CommandSender legacyAdmin = mock(CommandSender.class);
        when(legacyAdmin.hasPermission(LEGACY_PREFIX + "doctor")).thenReturn(true);
        when(legacyAdmin.hasPermission(PREFIX + "status")).thenReturn(true);

        FastLoginBukkit plugin = mock(FastLoginBukkit.class);
        com.github.games647.fastlogin.core.shared.FastLoginCore core =
                mock(com.github.games647.fastlogin.core.shared.FastLoginCore.class);
        when(plugin.getCore()).thenReturn(core);
        LosslessRuntimeSupport support = mock(LosslessRuntimeSupport.class);
        when(plugin.getLosslessSupport()).thenReturn(support);
        when(support.diagnose(plugin)).thenReturn(Collections.emptyList());
        when(support.formatDoctorReport(anyList())).thenReturn(Arrays.asList("line1", "line2"));
        when(support.formatStatusReport(plugin, false)).thenReturn(Collections.singletonList("status1"));

        FlpCommand command = new FlpCommand(plugin);

        assertEquals(Collections.singletonList("doctor"),
                command.onTabComplete(legacyAdmin, mock(Command.class), "buboauth", new String[]{"doc"}));
        assertEquals(Collections.singletonList("status"),
                command.onTabComplete(legacyAdmin, mock(Command.class), "buboauth", new String[]{"sta"}));
        assertTrue(command.onTabComplete(legacyAdmin, mock(Command.class), "buboauth",
                new String[]{"doctor", ""}).isEmpty());

        assertTrue(command.onCommand(legacyAdmin, mock(Command.class), "buboauth", new String[]{"doctor"}));
        verify(legacyAdmin, atLeastOnce()).sendMessage(anyString());

        assertTrue(command.onCommand(legacyAdmin, mock(Command.class), "buboauth", new String[]{"status"}));
        verify(legacyAdmin).sendMessage("status1");
    }

    private static Player onlinePlayer(String name) {
        Player player = mock(Player.class);
        when(player.getName()).thenReturn(name);
        return player;
    }
}
