<div align="center">
  <img src="web/src/main/resources/web/buboauth-logo.svg" alt="BuboAuth Logo" width="88" height="88" />
  <h1>BuboAuth</h1>
  <p><strong>Lossless Mixed-Mode Authentication for Minecraft — Seamless entry for both Official (Premium) and Offline (Cracked) players.</strong></p>
  <p>Developed &amp; maintained by <strong>BuboWare</strong></p>

  <p>
    English | <a href="README_zh.md">简体中文</a>
  </p>

  <p>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-0EA5E9?style=flat-square" alt="License: MIT"></a>
    <img src="https://img.shields.io/badge/Minecraft-1.13%20~%2026.2-14B8A6?style=flat-square" alt="Minecraft">
    <img src="https://img.shields.io/badge/Platforms-Paper%20%7C%20Folia%20%7C%20Velocity%20%7C%20Bungee%20%7C%20Fabric-2563EB?style=flat-square" alt="Platforms">
    <img src="https://img.shields.io/badge/Java-8%20~%2025-F59E0B?style=flat-square" alt="Java">
  </p>
</div>

---

## Why BuboAuth?

Running a mixed Minecraft server where **official (Mojang/Microsoft) players**, **offline/cracked players**, and **Bedrock (Geyser/Floodgate) players** play together usually breaks in one of three ways:

1. **Offline players get locked out** when their nickname happens to match an unclaimed Mojang username (`Invalid session`).
2. **Offline players who buy official Minecraft lose their inventory, EnderChest, coordinates, and advancements** when switching to a Mojang UUID.
3. **Server owners waste hours debugging** mismatched `online-mode`, `enforce-secure-profile`, `ProtocolLib`, and `AuthMe` configs.

**BuboAuth** solves all three out of the box—letting **both premium and offline players join losslessly** while keeping every account strictly protected against impersonation.

| Capability | Traditional Mixed Auth | **BuboAuth** |
| :--- | :--- | :--- |
| **Official (Premium) Players** | Often forced to type `/login` or blocked behind dialogs | Mojang session encryption handshake -> **0-password auto-login & auto-register**, real skin & Mojang UUID |
| **Offline Players (incl. colliding names)** | Stuck on `Invalid session` if username exists on Mojang | Smart unclaimed-name fallback (`secondAttemptCracked: true`) -> **auto-routes to AuthMe password flow on reconnect** |
| **Account Security** | Risk of premium player stealing offline player's account | Ownership-locked (`LoginMethodDecider`): a Mojang name **never** unlocks an existing password account without explicit `/buboauth premium` consent |
| **Offline -> Premium Upgrade** | Inventory, EnderChest, XP, advancements & stats wiped | **Lossless Save Migration** (`LosslessDataMigrator`) atomically migrates `playerdata`, `advancements`, and `stats` with `.bak` backups |
| **Server Setup Troubleshooting** | Trial-and-error across logs | **Built-in `/buboauth doctor`** inspects `server.properties`, Packet bridge, Auth backend & lossless policies at startup |
| **Admin Operations** | Console-only SQL queries | **Embedded Web Management Panel** (Java 17+), live online list, DB search, mode toggle & anti-bot IP ban manager |

---

## How Lossless Entry Works

```mermaid
flowchart TD
    A[Player Connects] --> B{Bedrock via Floodgate?}
    B -- Yes --> C[Signed Bedrock Verification / Linked Check]
    B -- No --> D{Record in BuboAuth DB?}
    D -- "Confirmed Premium" --> E[Mojang Encryption Verification]
    E -- Valid --> F[Lossless Migration Check -> Auto-Login & Skin]
    E -- Invalid --> G[Reject Impostor: Ownership Conflict]
    D -- "Unknown / New Name" --> H[Mojang Profile Lookup]
    H -- "Not Premium" --> I[Offline Password Flow: /register or /login]
    H -- "Mojang Name Exists" --> J[Request Mojang Encryption]
    J -- Valid --> K{Local Password Account Exists?}
    K -- No --> F
    K -- "Yes (Unconsented)" --> L[Keep Password Lock + Suggest /buboauth premium]
    J -- "Unclaimed & Failed" --> M[Friendly Guidance -> Reconnect Enters Offline Flow]
```

### Core Feature Highlights

- **Lossless UUID Save Migration (`lossless.migrate-playerdata`)**
  When an offline player upgrades to a verified Mojang account (e.g., via `/buboauth premium`), BuboAuth intercepts `AsyncPlayerPreLoginEvent` *before* Minecraft loads player saves and safely migrates:
  - `world/playerdata/<offline-uuid>.dat` & `.dat_old` -> `<mojang-uuid>.dat`
  - `world/advancements/<offline-uuid>.json` -> `<mojang-uuid>.json`
  - `world/stats/<offline-uuid>.json` -> `<mojang-uuid>.json`
  Never overwrites existing target `.dat` files, uses atomic temp-file moves, and stores `.bak` backups by default (`lossless.keep-backup: true`).
- **Environment Self-Check (`LosslessDoctor` & `/buboauth doctor`)**
  Automatically checks `server.properties` (`online-mode=false`, `enforce-secure-profile=false`), `ProtocolLib` / `ProtocolSupport`, `AuthMe` 6.0 takeover, lossless migration, fallback settings, and Web Panel readiness.
- **AuthMe 6.x & Multi-Auth Ecosystem**
  Seamless integration with `AuthMeReloaded` 6.0+ (Paper configuration-phase pre-creation, `/premium` & `/freemium` command guard, reload takeover persistence), plus `CrazyLogin`, `LoginSecurity`, `LogIt`, `UltraAuth`, `xAuth`, `Passky`, `UserLogin`, `MyLogin`, and `EasyAuth` (Fabric).
- **SkinsRestorer & Paper Cache Protection**
  Forwards official skins cleanly while respecting `SkinsRestorer` custom skins and preventing Paper's `filledProfileCache` from serving stale textures.
- **Anti-Bot Guard & Web Panel**
  Global and per-IP rate limiting, burst detection, temporary IP bans, trusted IP allowlists, and a zero-dependency embedded HTTP Web Dashboard (`web.enabled: true`, Java 17+).

---

## Supported Platforms

| Platform | Module Artifact | Java Floor | Notes |
| :--- | :--- | :--- | :--- |
| **Paper / Spigot / Purpur** | `BuboAuth-<ver>-bukkit.jar` | Java 8+ (Java 17+ for Web UI) | Requires `ProtocolLib` (or `ProtocolSupport`) + an auth plugin (e.g., `AuthMe`) in standalone mode |
| **Folia** | `BuboAuth-<ver>-folia.jar` | Java 21+ | Regionized Folia schedulers |
| **Velocity** | `BuboAuth-<ver>-velocity.jar` | Java 17+ | Signed forwarding, proxy SQLite/MySQL & Web UI |
| **BungeeCord / Waterfall** | `BuboAuth-<ver>-bungee.jar` | Java 8+ (Java 17+ for Web UI) | Legacy proxy forwarding with `proxyId` verification & Web UI |
| **Fabric 26.2** | `BuboAuth-<ver>-fabric-26.2.jar` | Java 25+ | Velocity + `EasyAuth 3.4.x` backend bridge |

---

## 5-Minute Quickstart (Standalone Paper / Spigot)

1. **Install dependencies** into `plugins/`:
   - `BuboAuth-<version>-bukkit.jar`
   - [AuthMeReloaded](https://modrinth.com/plugin/authmereloaded) (`6.0.1-Paper` or `5.6.x`)
   - [ProtocolLib](https://github.com/dmulloy2/ProtocolLib/releases) (matching your Minecraft version)
   - *(Optional)* [PacketEvents](https://github.com/retrooper/packetevents/releases) / [SkinsRestorer](https://modrinth.com/plugin/skinsrestorer) / [Floodgate](https://geysermc.org/)
2. **Configure `server.properties`**:
   ```properties
   online-mode=false
   enforce-secure-profile=false
   ```
3. **Start & Verify**:
   Start the server and check the `[BuboAuth Doctor]` startup report (or run `/buboauth doctor` in console). Everything green (`[OK]`) means both premium and offline players can join immediately!
4. *(Optional)* Merge presets from [`config/BuboAuth/settings.yml`](config/BuboAuth/settings.yml) and [`config/AuthMe/settings.yml`](config/AuthMe/settings.yml) if you want Chinese messages (`language: zh`) or strict AuthMe password confirmation.

For proxy networks (**Velocity** / **BungeeCord**), install `BuboAuth-<version>-velocity.jar` (or `-bungee.jar`) on the proxy and `BuboAuth-<version>-bukkit.jar` on each backend, copy the proxy's `proxyId.txt` UUID into backend `plugins/BuboAuth/allowed-proxies.txt`, and enable `web.enabled: true` on the **proxy** only.

---

## Commands & Permissions

Primary command: `/buboauth` (aliases: `/ba`, `/flp`)

| Command | Description | Permission (`bukkit` / `folia`) | Default |
| :--- | :--- | :--- | :--- |
| `/buboauth premium` | Bind your own account to verified Mojang login | `buboauth.<platform>.command.premium` | Everyone (`true`) |
| `/buboauth premium <player>` | Enable premium mode for another player | `buboauth.<platform>.command.premium.other` | OP |
| `/buboauth cracked` | Switch your own account back to password mode | `buboauth.<platform>.command.cracked` | OP |
| `/buboauth cracked <player>` | Switch another player to offline/password mode | `buboauth.<platform>.command.cracked.other` | OP |
| `/buboauth delete <player>` | Delete an offline player record from BuboAuth DB | `buboauth.<platform>.command.delete` | OP |
| `/buboauth doctor` | Run live lossless environment diagnostics | `buboauth.<platform>.command.doctor` | OP |
| `/buboauth status` | Show runtime mode, auth hook & migration counters | `buboauth.<platform>.command.status` | OP |

> Legacy `fastloginplus.<platform>.command.*` permission nodes are also accepted automatically for zero-friction migration.

---

## Configuration Highlight (`config.yml`)

```yaml
# Mixed-mode defaults in BuboAuth
autoRegister: true
autoLogin: true
premiumUuid: true
nameChangeCheck: true
secondAttemptCracked: true
forwardSkin: true

lossless:
  migrate-playerdata: true
  keep-backup: true
  startup-doctor: true

web:
  enabled: false
  host: '127.0.0.1'
  port: 8080
  token: ''
  lang: 'en'
```

---

## Building from Source

Requires **Java 25** (classic modules target Java 8/17/21 bytecode automatically via Gradle toolchains):

```sh
git clone https://github.com/BuboWare/BuboAuth.git
cd BuboAuth
./gradlew release --no-daemon
```

All 5 installable platform JARs will be built and verified in `build/release/`, while full checks run via:

```sh
./gradlew check --no-daemon
```

---

## Upstream & License

**BuboAuth** is developed by **BuboWare** and distributed under the [MIT License](LICENSE).

It is built on top of [FastLoginPlus](https://github.com/Hayston1001/FastLoginPlus) (by Hayston1001) and the original [FastLogin](https://github.com/TuxCoding/FastLogin) (by games647), preserving upstream copyright notices and MIT attribution while adding lossless playerdata migration, smart unclaimed-name fallback defaults, environment diagnostics, and unified branding. See [UPSTREAM.md](UPSTREAM.md) for details.
