<div align="center">

<img src="docs/logo.png" alt="BuboAuth 雕鸮吉祥物" width="84" height="84">

# BuboAuth

面向 Minecraft 的正版与离线玩家无损互通认证插件 —— 原生支持 **Paper**、**Folia**、**Velocity**、**BungeeCord** 与 **Fabric**。

[![Release](https://img.shields.io/github/v/release/buboware/BuboAuth?style=flat-square)](https://github.com/buboware/BuboAuth/releases)
[![CI](https://img.shields.io/github/actions/workflow/status/buboware/BuboAuth/ci.yml?branch=main&style=flat-square&label=CI)](https://github.com/buboware/BuboAuth/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-MIT-blue.svg?style=flat-square)](LICENSE)
[![Minecraft](https://img.shields.io/badge/Minecraft-1.13%20~%2026.2-14B8A6.svg?style=flat-square)](#支持平台)
[![Java](https://img.shields.io/badge/Java-8%20~%2025-ed8b00.svg?style=flat-square)](#支持平台)

[项目主页](https://buboware.github.io/BuboAuth/) · [SpigotMC](https://www.spigotmc.org/resources/buboauth.141430/) · [版本下载](https://github.com/buboware/BuboAuth/releases) · [实机预览](#预览) · [支持平台](#支持平台) · [快速部署](#快速部署) · [命令与权限](#命令与权限) · [系统架构](#系统架构) · [已知限制](#已知限制) · [English](README.md)

</div>

---

## 预览

<p align="center">
  <img src="docs/preview-demo.gif" alt="BuboAuth Web 管理面板实时界面切换：在线玩家、数据库检索、反机器人封禁与深浅主题切换" width="100%">
</p>

正版玩家通过 Mojang 会话加密校验后免密直接进服并保留皮肤；离线及基岩版玩家安全接入 AuthMe 或 Floodgate；原本在服里玩过一段时间的离线玩家后续买了正版并绑定时，背包、末影箱、成就与统计会在服务端加载存档前无损迁移到正版 UUID。

| 混合握手分流机制 | 离线转正版无损存档迁移 |
|:---:|:---:|
| ![混合登录分流：正版免密、冷门撞名回退以及已有密码账号防顶号锁定](docs/entry-flow.png) | ![离线 UUID 到正版 UUID 的无损迁移目录对照与后台日志](docs/lossless-migration.png) |
| 正版直进；撞名未绑定账号重连自动走密码注册，已有密码账号须先登录后绑定 `/buboauth premium`。 | 在 `AsyncPlayerPreLoginEvent` 阶段原子迁移 `playerdata`、`advancements` 与 `stats`，默认保留 `.bak` 备份且绝不覆盖已有目标文件。 |

| 开服环境自检 (`/buboauth doctor`) | 内置 Web 管理面板 |
|:---:|:---:|
| ![控制台执行 buboauth doctor 与 buboauth status 的真实诊断输出](docs/doctor-console.png) | ![BuboAuth Web 面板在线列表，同时管理 Java 正版、离线与基岩版玩家](docs/web-panel.png) |
| 启动时或执行命令自动检查 `server.properties`、协议桥、AuthMe 接管与无损策略是否就绪。 | 基于 JDK 自带 HTTP 服务的零外部依赖面板（Java 17+），支持在线总览、玩家改绑与 IP 封禁管理。 |

## 概述

混服（正版 + 离线 + Geyser 基岩版互通）最容易出问题的通常不是正常进服，而是几个边界情况：离线玩家偶然用了冷门正版 ID 每次进服都被 `Invalid session` 拦死、正版玩家改名误顶掉服里原本的离线账号，或者离线老玩家转正版后因 UUID 改变直接丢掉全套背包与存档。

**BuboAuth** 在底层统一复用了同一套认证判定与无损迁移核心：`JoinManagement` 与 `LoginMethodDecider` 将已认证的 Mojang 握手与本地密码账号严格隔离；`secondAttemptCracked` 允许未认领正版名的离线玩家在重连时自动切入离线密码流程；`LosslessDataMigrator` 则会在加载存档前安全完成跨 UUID 存档迁移。

## 支持平台

| 平台 | 运行依赖 / 转发方式 | 对应构建产物 | Java 要求 | 文档 |
|---|---|---|---|---|
| **Paper / Spigot / Purpur** | `ProtocolLib` 或 `ProtocolSupport` + 登录插件 | `BuboAuth-<ver>-bukkit.jar` | 8+ | [`bukkit/`](bukkit/) |
| **Folia** | 区域化调度器 + `ProtocolLib` | `BuboAuth-<ver>-folia.jar` | 21+ | [`folia/`](folia/) |
| **Velocity** | 签名转发 + 代理端集中数据库 | `BuboAuth-<ver>-velocity.jar` | 17+ | [`velocity/`](velocity/) |
| **BungeeCord / Waterfall** | 传统代理转发 + `proxyId.txt` 校验 | `BuboAuth-<ver>-bungee.jar` | 8+ | [`bungee/`](bungee/) |
| **Fabric 26.2** | Velocity 桥接 + `EasyAuth 3.4.x` | `BuboAuth-<ver>-fabric-26.2.jar` | 25+ | [`fabric/mc26_2/`](fabric/mc26_2/) |

更完整的部署说明可参考 [`docs/zh/`](docs/zh/README.md) 与 [`docs/en/`](docs/en/README.md)。

## 快速部署

### 单服部署（Paper / Spigot / Folia）

将 `BuboAuth-<ver>-bukkit.jar`（Folia 用 `-folia.jar`）、[ProtocolLib](https://github.com/dmulloy2/ProtocolLib/releases) 以及后端密码登录插件（推荐 [AuthMeReloaded](https://modrinth.com/plugin/authmereloaded) `6.0.1-Paper` 或 `5.6.x`）放入 `plugins/` 目录，并确认服务端根目录 `server.properties` 包含：

```properties
online-mode=false
enforce-secure-profile=false
```

启动服务器后在后台执行 `buboauth doctor`，全部条目显示 `[OK]` 即可让正版与离线玩家无损进入。

### 群组服部署（Velocity / BungeeCord）

代理端放入 `BuboAuth-<ver>-velocity.jar`（或 `-bungee.jar`），各子服放入对应的服务端产物：

```sh
# 1. 启动一次代理端，自动生成 plugins/BuboAuth/proxyId.txt
# 2. 将该 UUID 写入各后端子服的 plugins/BuboAuth/allowed-proxies.txt
# 3. 子服配置开启代理模式（如 bungee: true），Web 管理面板仅需在代理端启用
```

### 核心配置参考（`config.yml`）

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
  lang: 'zh'
```

仓库内已附带开箱即用的中文提示与 AuthMe 推荐配置预设：[`config/BuboAuth/settings.yml`](config/BuboAuth/settings.yml) 与 [`config/AuthMe/settings.yml`](config/AuthMe/settings.yml)。

### 从源码编译

完整构建全平台产物（含 Fabric 26.2 Loom）需要 **Java 25**，经典端模块会通过 Gradle Toolchain 自动编译为 Java 8 / 17 / 21 兼容字节码：

```sh
git clone https://github.com/buboware/BuboAuth.git
cd BuboAuth
./gradlew check release --no-daemon
```

全部 5 个校验后的平台 JAR 会输出至 `build/release/`。

## 命令与权限

主命令为 `/buboauth`（兼容别名：`/ba`、`/flp`）。权限系统同时兼容新版 `buboauth.<platform>.command.*` 与旧版 `fastloginplus.<platform>.command.*` 节点。

| 命令 | 说明 | 权限节点（`<platform>` 为 `bukkit` \| `folia`） | 默认 |
|---|---|---|---|
| `/buboauth premium` | 已登录玩家将当前账号绑定为正版免密进入 | `buboauth.<platform>.command.premium` | 所有人 |
| `/buboauth premium <玩家>` | 管理员为指定玩家开启正版模式 | `buboauth.<platform>.command.premium.other` | OP |
| `/buboauth cracked` | 将当前账号切回离线密码登录 | `buboauth.<platform>.command.cracked` | OP |
| `/buboauth cracked <玩家>` | 管理员将指定玩家切回离线模式 | `buboauth.<platform>.command.cracked.other` | OP |
| `/buboauth delete <玩家>` | 删除数据库中的离线玩家记录 | `buboauth.<platform>.command.delete` | OP |
| `/buboauth doctor` | 实时运行无损配置与环境诊断 | `buboauth.<platform>.command.doctor` | OP |
| `/buboauth status` | 查看版本、后端挂钩状态与无损迁移统计 | `buboauth.<platform>.command.status` | OP |

## 系统架构

<p align="center">
  <img src="docs/architecture.png" alt="BuboAuth 系统架构图：统一决策核心、多平台适配层与登录生态集成" width="92%">
</p>

- [`core/`](core/) — 混合进服决策、`LoginMethodDecider`、`LosslessDataMigrator`、`LosslessDoctor`、SQL 存储与反机器人模块
- [`shared/`](shared/) — 同时服务经典服务端与 Fabric 的配置读取、语言加载与消息工具
- [`protocol/`](protocol/) — 代理身份声明与命令通信协议编解码
- [`bukkit/`](bukkit/) 与 [`folia/`](folia/) — Paper / Spigot / Folia 监听、AuthMe 6.x 接管及 9 款后端登录插件适配
- [`velocity/`](velocity/) 与 [`bungee/`](bungee/) — 代理端会话校验、`proxyId` 签名转发与集中数据库
- [`fabric/mc26_2/`](fabric/mc26_2/) — Minecraft 26.2 Fabric 端适配（对接 Velocity + EasyAuth 3.4.x）
- [`web/`](web/) — 零外部依赖的嵌入式 Web 管理面板（Java 17+）

## 已知限制

- 单服部署必须配合协议拦截插件（`ProtocolLib` 或 `ProtocolSupport`）与后端密码插件（如 `AuthMeReloaded`），否则无法在不开启正版强制验证的前提下识别离线连接。
- `LosslessDataMigrator` 仅迁移原版世界目录下的玩家存档（`playerdata`、`advancements`、`stats`）；经济、领地、家坐标等按 UUID 索引的第三方插件数据需依赖对应插件自身的迁移能力（如不需要换 UUID，也可关闭 `premiumUuid`）。
- 内置 Web 管理面板需要 **Java 17+**，支持 Bukkit/Spigot/Paper、BungeeCord 与 Velocity；Folia 与 Fabric 端默认不启用面板。
- 1.19+ 单服混合模式必须在 `server.properties` 中设置 `enforce-secure-profile=false`，否则未携带正版签名公钥的离线或第三方客户端会被原版踢出。

## 参与贡献

请参阅 [CONTRIBUTING_zh.md](CONTRIBUTING_zh.md)（英文版见 [CONTRIBUTING.md](CONTRIBUTING.md)）。

## 开源协议

本项目由 **BuboWare** 基于 [MIT 协议](LICENSE) 开源发布，在 [FastLoginPlus](https://github.com/Hayston1001/FastLoginPlus)（`Hayston1001`）与 [FastLogin](https://github.com/TuxCoding/FastLogin)（`games647`）基础上持续演进，并在源码头部及 [UPSTREAM.md](UPSTREAM.md) 完整保留上游版权与协议声明。
