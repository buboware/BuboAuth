# Upstream Attribution & Provenance

**BuboAuth** is a downstream open-source project developed by **BuboWare**, built upon:

1. **[FastLoginPlus](https://github.com/Hayston1001/FastLoginPlus)** by Hayston1001 (MIT License, commit `7d4abdb` / v1.4.1)
2. **[FastLogin](https://github.com/TuxCoding/FastLogin)** by games647 and contributors (MIT License)

All original copyright notices, `SPDX-License-Identifier: MIT` headers, and [LICENSE](LICENSE) terms are preserved.

## What BuboAuth Adds

- **Lossless PlayerData Migration (`LosslessDataMigrator`)**: Atomically migrates `playerdata/<uuid>.dat`, `.dat_old`, `advancements/<uuid>.json`, and `stats/<uuid>.json` from offline UUIDs to verified Mojang UUIDs upon consent/upgrade, with `.bak` backup retention and strict no-overwrite protection.
- **Lossless Mixed-Mode Defaults**: Enables unclaimed-name offline fallback (`secondAttemptCracked: true`) out of the box with clear bilingual prompts so offline players with colliding Mojang usernames are never permanently stuck at `Invalid session`, while keeping confirmed premium and password accounts ownership-locked.
- **Environment Self-Check (`LosslessDoctor` & `/buboauth doctor|status`)**: Inspects `server.properties` (`online-mode`, `enforce-secure-profile`), packet bridges, auth hooks, and lossless configuration on startup and on demand.
- **Unified Multi-Platform Brand & Migration Support**: Consistent `BuboAuth` identity across Bukkit/Paper, Folia, Velocity, BungeeCord, Fabric 26.2, and the embedded Web Panel, while retaining backwards-compatible `/flp` alias, `provides: [FastLoginPlus]`, legacy permission nodes, and legacy proxy channel listeners.
