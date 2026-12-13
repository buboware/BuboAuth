# BuboAuth 中文文档

**BuboAuth** 为混合模式 Minecraft 服务器提供**正版与离线双端无损互通**认证方案：已验证的 Java 正版玩家与 Floodgate 基岩版玩家免密直进，离线玩家继续使用密码登录保障安全，并在升级正版时自动完成原版存档数据无损迁移。

## 核心特性概览

1. **正版玩家无损直进**：通过 Mojang 加密会话校验后自动注册/自动登录，保留正版 UUID 与正版皮肤。
2. **离线玩家兼容保护**：支持 AuthMe 等 9 款主流登录插件；默认启用未认领正版名重连回退（`secondAttemptCracked: true`），避免离线玩家误撞冷门正版 ID 无法进服。
3. **离线转正版数据无损迁移**：离线老玩家登录原账号后执行 `/buboauth premium`，下次使用正版进入时自动将 `playerdata`、`advancements`、`stats` 从离线 UUID 无损迁移至正版 UUID 并保留 `.bak` 备份。
4. **开服自检诊断**：启动自动检查或随时执行 `/buboauth doctor` 检测 `server.properties`、协议拦截桥与登录插件状态。

[下载与发布](https://github.com/BuboWare/BuboAuth/releases) | [更新历史](../../CHANGELOG_zh.md) | [问题反馈](https://github.com/BuboWare/BuboAuth/issues) | [源码仓库](https://github.com/BuboWare/BuboAuth)
