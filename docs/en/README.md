# BuboAuth Wiki

**BuboAuth** provides lossless mixed-mode authentication for Minecraft servers—allowing verified **premium** Java players and **Floodgate** Bedrock players to join seamlessly without passwords, while **offline** players keep full password protection and automatically migrate saves when upgrading to premium.

## Quick Overview

1. **Official Java Players**: Verified through Mojang session encryption, auto-registered/logged in with real UUID and skin.
2. **Offline Players**: Protected via AuthMe (or 8 other supported auth plugins) with smart unclaimed-name fallback (`secondAttemptCracked: true`).
3. **Lossless Upgrade**: Offline players who buy official Minecraft and run `/buboauth premium` have their `playerdata`, `advancements`, and `stats` migrated automatically to their Mojang UUID with `.bak` backups.
4. **Environment Doctor**: Run `/buboauth doctor` anytime to validate `server.properties`, packet bridge, and auth backend health.

[Releases](https://github.com/BuboWare/BuboAuth/releases) | [Changelog](../../CHANGELOG.md) | [Issues](https://github.com/BuboWare/BuboAuth/issues) | [Source](https://github.com/BuboWare/BuboAuth)
