<div align="center">

<img src="docs/logo.png" alt="BuboAuth Eagle-Owl Mascot" width="84" height="84">

# BuboAuth

Lossless mixed-mode authentication for Minecraft — seamless entry for official (Mojang), offline, and Bedrock players across **Paper**, **Folia**, **Velocity**, **BungeeCord**, and **Fabric**.

[![Release](https://img.shields.io/github/v/release/buboware/BuboAuth?style=flat-square)](https://github.com/buboware/BuboAuth/releases)
[![CI](https://img.shields.io/github/actions/workflow/status/buboware/BuboAuth/ci.yml?branch=main&style=flat-square&label=CI)](https://github.com/buboware/BuboAuth/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-MIT-blue.svg?style=flat-square)](LICENSE)
[![Minecraft](https://img.shields.io/badge/Minecraft-1.13%20~%2026.2-14B8A6.svg?style=flat-square)](#platforms)
[![Java](https://img.shields.io/badge/Java-8%20~%2025-ed8b00.svg?style=flat-square)](#platforms)

[Live Site](https://buboware.github.io/BuboAuth/) · [SpigotMC](https://www.spigotmc.org/resources/buboauth.141430/) · [Releases](https://github.com/buboware/BuboAuth/releases) · [Preview](#preview) · [Platforms](#platforms) · [Quick Start](#quick-start) · [Commands](#commands) · [Architecture](#architecture) · [Limitations](#limitations) · [简体中文](README_zh.md)

</div>

---

## Preview

<p align="center">
  <img src="docs/preview-demo.gif" alt="BuboAuth web dashboard switching between Online Players, Player Database, Anti-bot bans, and light/dark themes" width="100%">
</p>

Official Mojang accounts verify through session encryption and skip password prompts, offline connections route to `AuthMe` (or another backend hook) with collision fallback, and players upgrading from offline to Mojang keep their vanilla saves across UUID changes.

| Handshake routing | Atomic save migration |
|:---:|:---:|
| ![Mixed-mode handshake routing across Mojang, colliding offline names, and locked password accounts](docs/entry-flow.png) | ![Before and after pre-login save migration from offline UUID to Mojang UUID](docs/lossless-migration.png) |
| Mojang clients skip passwords; existing password accounts stay locked until `/buboauth premium`. | World `playerdata`, `advancements`, and `stats` move before world load, with `.bak` backups kept. |

| Environment doctor | Embedded web panel |
|:---:|:---:|
| ![Console output from buboauth doctor and buboauth status](docs/doctor-console.png) | ![Live web dashboard listing Java Premium, Java Cracked, and Bedrock players](docs/web-panel.png) |
| Startup and `/buboauth doctor` flag misconfigured `server.properties`, hooks, or bridge plugins. | Zero-dependency HTTP dashboard on Java 17+ for online players, database search, and anti-bot bans. |

## Overview

Running a server where official Mojang players, offline players, and Geyser/Floodgate Bedrock players share one world usually fails at edge cases: colliding usernames locking offline players behind `Invalid session`, password accounts getting overwritten by name changes, or players losing inventories when buying a Mojang account later.

BuboAuth shares a single decision and migration core across standalone and proxy targets. `JoinManagement` and `LoginMethodDecider` separate verified Mojang handshakes from password-locked accounts, `secondAttemptCracked` lets unverified colliding names fall back cleanly to password registration on reconnect, and `LosslessDataMigrator` moves vanilla saves atomically inside `AsyncPlayerPreLoginEvent` before the server loads player data.

## Platforms

| Platform | Runtime / Bridge | Artifact | Java | Docs |
|---|---|---|---|---|
| **Paper / Spigot / Purpur** | `ProtocolLib` or `ProtocolSupport` + auth hook | `BuboAuth-<ver>-bukkit.jar` | 8+ | [`bukkit/`](bukkit/) |
| **Folia** | Regionized schedulers + `ProtocolLib` | `BuboAuth-<ver>-folia.jar` | 21+ | [`folia/`](folia/) |
| **Velocity** | Signed proxy forwarding + shared SQL DB | `BuboAuth-<ver>-velocity.jar` | 17+ | [`velocity/`](velocity/) |
| **BungeeCord / Waterfall** | Legacy proxy forwarding + `proxyId.txt` | `BuboAuth-<ver>-bungee.jar` | 8+ | [`bungee/`](bungee/) |
| **Fabric 26.2** | Velocity bridge + `EasyAuth 3.4.x` | `BuboAuth-<ver>-fabric-26.2.jar` | 25+ | [`fabric/mc26_2/`](fabric/mc26_2/) |

For detailed configuration guides, see [`docs/en/`](docs/en/README.md) or [`docs/zh/`](docs/zh/README.md).

## Quick Start

### Standalone Paper / Spigot / Folia

Drop `BuboAuth-<ver>-bukkit.jar` (or `-folia.jar`), [ProtocolLib](https://github.com/dmulloy2/ProtocolLib/releases), and an auth plugin such as [AuthMeReloaded](https://modrinth.com/plugin/authmereloaded) (`6.0.1-Paper` or `5.6.x`) into `plugins/`, then configure `server.properties`:

```properties
online-mode=false
enforce-secure-profile=false
```

Start the server and run `buboauth doctor` in the console. Once all checks report `[OK]`, official, offline, and Floodgate clients can connect concurrently.

### Proxy Network (Velocity / BungeeCord)

Place `BuboAuth-<ver>-velocity.jar` (or `-bungee.jar`) on the proxy and the backend JAR on each game server:

```sh
# 1. Start the proxy once to generate plugins/BuboAuth/proxyId.txt
# 2. Copy that UUID into each backend's plugins/BuboAuth/allowed-proxies.txt
# 3. Enable bungee: true (or velocity forwarding) on backends and enable web.enabled on the proxy only
```

### Key Options (`config.yml`)

```yaml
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

Preset Chinese message and strict AuthMe configs are included in [`config/BuboAuth/settings.yml`](config/BuboAuth/settings.yml) and [`config/AuthMe/settings.yml`](config/AuthMe/settings.yml).

### Build from Source

Building all modules (including Fabric 26.2 via Loom) requires **Java 25**; classic modules compile down to Java 8 / 17 / 21 bytecode via Gradle toolchains:

```sh
git clone https://github.com/buboware/BuboAuth.git
cd BuboAuth
./gradlew check release --no-daemon
```

All five verified JARs are staged under `build/release/`.

## Commands

Primary command: `/buboauth` (aliases: `/ba`, `/flp`). Legacy `fastloginplus.<platform>.command.*` permission nodes are accepted alongside `buboauth.<platform>.command.*`.

| Command | Action | Permission (`<platform>` = `bukkit` \| `folia`) | Default |
|---|---|---|---|
| `/buboauth premium` | Bind your logged-in account to verified Mojang login | `buboauth.<platform>.command.premium` | Everyone |
| `/buboauth premium <player>` | Enable premium mode for another player | `buboauth.<platform>.command.premium.other` | OP |
| `/buboauth cracked` | Switch your account back to password login | `buboauth.<platform>.command.cracked` | OP |
| `/buboauth cracked <player>` | Switch another player back to offline mode | `buboauth.<platform>.command.cracked.other` | OP |
| `/buboauth delete <player>` | Remove an offline record from BuboAuth storage | `buboauth.<platform>.command.delete` | OP |
| `/buboauth doctor` | Run live mixed-mode environment diagnostics | `buboauth.<platform>.command.doctor` | OP |
| `/buboauth status` | Print runtime mode, auth hook, and migration counts | `buboauth.<platform>.command.status` | OP |

## Architecture

<p align="center">
  <img src="docs/architecture.png" alt="System architecture wireframe: shared core, platform modules, and auth integrations" width="92%">
</p>

- [`core/`](core/) — Shared join management, `LoginMethodDecider`, `LosslessDataMigrator`, `LosslessDoctor`, SQLite/MySQL storage, and anti-bot engine
- [`shared/`](shared/) — Shared config readers, language loaders, and color helpers compiled cleanly into both classic and Fabric jars
- [`protocol/`](protocol/) — Signed proxy identity claim and toggle wire codec
- [`bukkit/`](bukkit/) & [`folia/`](folia/) — Paper/Spigot/Folia listeners, AuthMe 6.x takeover, and 9 backend auth plugin hooks
- [`velocity/`](velocity/) & [`bungee/`](bungee/) — Edge session verification, `proxyId` forwarding, and proxy-wide profile storage
- [`fabric/mc26_2/`](fabric/mc26_2/) — Minecraft 26.2 Fabric bridge targeting Velocity + EasyAuth 3.4.x
- [`web/`](web/) — Embedded JDK `HttpServer` dashboard (Java 17+) with Bearer auth and rate limiting

## Limitations

- Standalone servers require a packet interceptor (`ProtocolLib` or `ProtocolSupport`) and a password auth plugin (such as `AuthMeReloaded`); without packet interception, offline clients cannot share a port with Mojang encryption handshakes.
- `LosslessDataMigrator` migrates vanilla world saves (`playerdata`, `advancements`, and `stats`). Third-party plugin data keyed by UUID (economy balances, land claims, homes) is not touched and must be migrated by those plugins if `premiumUuid: true` is used.
- The embedded Web Panel requires **Java 17+** and runs on Bukkit/Spigot/Paper, BungeeCord, and Velocity; it is intentionally disabled on Folia and Fabric.
- On 1.19+ standalone mixed-mode servers, `enforce-secure-profile=false` must be set in `server.properties` so offline and custom clients are not disconnected during chat key verification.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md).

## License

Released under the [MIT License](LICENSE) by **BuboWare**. Built upon [FastLoginPlus](https://github.com/Hayston1001/FastLoginPlus) (`Hayston1001`) and [FastLogin](https://github.com/TuxCoding/FastLogin) (`games647`); all upstream copyright notices and MIT attributions are preserved in source headers and [UPSTREAM.md](UPSTREAM.md).
