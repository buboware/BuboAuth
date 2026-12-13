<div align="center">
  <img src="web/src/main/resources/web/buboauth-logo.svg" alt="BuboAuth Logo" width="88" height="88" />
  <h1>BuboAuth</h1>
  <p><strong>正版与离线玩家无损互通的 Minecraft 混合登录认证引擎</strong></p>
  <p>由 <strong>BuboWare</strong> 开源开发维护</p>

  <p>
    <a href="README.md">English</a> | 简体中文
  </p>

  <p>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-0EA5E9?style=flat-square" alt="License: MIT"></a>
    <img src="https://img.shields.io/badge/Minecraft-1.13%20~%2026.2-14B8A6?style=flat-square" alt="Minecraft">
    <img src="https://img.shields.io/badge/支持平台-Paper%20%7C%20Folia%20%7C%20Velocity%20%7C%20Bungee%20%7C%20Fabric-2563EB?style=flat-square" alt="Platforms">
    <img src="https://img.shields.io/badge/Java-8%20~%2025-F59E0B?style=flat-square" alt="Java">
  </p>
</div>

---

## 为什么选择 BuboAuth？

在开一个 **正版 + 离线（盗版）+ 基岩版** 混合互通服时，服主最常遇到三大“有损”痛点：

1. **离线玩家撞名被无限踢出**：新离线玩家刚好取了一个没人玩过、但被海外正版注册过的 ID，传统配置下每次进服都提示 `无效的会话` 根本进不去。
2. **离线老玩家买正版后资产清零**：原本用离线 UUID 玩了几个月的玩家，购买正版并绑定后如果启用正版 UUID，背包、末影箱、经验、成就、统计数据瞬间重置！
3. **服主配环境排错痛苦**：`online-mode`、`enforce-secure-profile`、ProtocolLib、AuthMe 6.0、SkinsRestorer 参数稍微写错一个就会进不去或皮肤丢失。

**BuboAuth** 围绕 **「正版与离线双端无损进入」** 打造开箱即用方案：

| 核心能力 | 传统混合登录方案 | **BuboAuth** |
| :--- | :--- | :--- |
| **正版玩家体验** | 仍需手动输入密码或被登录弹窗卡住 | Mojang 会话加密握手验证 -> **0 密码自动注册/免密直进**，完整保留正版 UUID 与皮肤 |
| **离线玩家体验（含撞名容错）** | 撞到冷门正版 ID 时永久卡死在 `Invalid session` | 内置友好的**重名离线回退**（`secondAttemptCracked: true`）-> 重连即自动进入 AuthMe 注册/密码登录通道 |
| **账号防盗安全锁** | 担心正版玩家改名顶替服内离线老账号 | **归属强校验**（`LoginMethodDecider`）：已有密码账号必须经原玩家输入密码并执行 `/buboauth premium` 二次确认，正版名本身不能抢号 |
| **离线转正版资产无损迁移** | 换 UUID 后背包、末影箱、成就与统计丢失 | **无损数据迁移引擎**（`LosslessDataMigrator`）在玩家数据加载前自动迁移 `playerdata`、`advancements`、`stats` 并保留 `.bak` 备份 |
| **服主配置排错** | 对照控制台堆栈逐行盲猜 | **内置环境体检 `/buboauth doctor`**：开服自动检查 `server.properties`、协议层、登录插件与无损策略并给出修复建议 |
| **可视化运维面板** | 只能进后台查数据库 | **内置 Web 管理面板**（Java 17+）：支持在线列表、玩家数据库检索、一键切换正版/离线、反机器人 IP 封禁与审计 |

---

## 核心功能详解

### 1. 双端无损进服机制
- **Java 正版玩家**：通过协议层拦截完成 Mojang 会话校验后，直接分配正版 UUID、转发正版皮肤并跳过密码流程；在 Paper 1.21.7+ + AuthMe 6.x 环境下自动在 Configuration 阶段预创建记录，彻底消除登录对话框卡顿。
- **Java 离线玩家**：自动接入 AuthMe（或 CrazyLogin、LoginSecurity 等 9 款主流登录插件），通过 `/register <密码> <确认密码>` 与 `/login <密码>` 保护账号安全；支持 `SkinsRestorer` 自定义皮肤不覆盖。
- **基岩版玩家（Geyser / Floodgate）**：完整支持 Floodgate 玩家校验、已关联 Java 账号归属检查与冲突拦截策略。

### 2. 离线转正版：原版存档无损自动迁移 (`lossless.migrate-playerdata`)
当服内原有的离线玩家购买了正版账号，使用原密码登录后执行 `/buboauth premium` 完成确认，下次以正版身份进入时，BuboAuth 会在服务端读取存档前（`AsyncPlayerPreLoginEvent`）自动执行**原子级非破坏性迁移**：
- `playerdata/<离线UUID>.dat` 与 `.dat_old` -> `<正版UUID>.dat`
- `advancements/<离线UUID>.json` -> `<正版UUID>.json`
- `stats/<离线UUID>.json` -> `<正版UUID>.json`
- **绝对安全**：若目标 `<正版UUID>` 文件已存在，绝不覆盖；迁移前自动保留 `.bak` 原文件备份。

### 3. 一键开服体检 (`LosslessDoctor` & `/buboauth doctor`)
开服完成或管理员执行 `/buboauth doctor` 时，自动诊断并输出 `[OK]` / `[WARN]` / `[FAIL]` 报告：
- 检查 `server.properties` 中 `online-mode=false` 与 `enforce-secure-profile=false`（避免 1.19+ 离线玩家因缺少签名公钥被踢）。
- 检查 `ProtocolLib` / `ProtocolSupport` / 代理转发状态。
- 检查 `AuthMe` 6.0 接管与密码登录后端状态。
- 检查无损迁移、重名回退、皮肤转发和 Web 面板运行状态。

---

## 五分钟快速部署（单服 Paper / Purpur / Spigot）

1. **下载所需插件**放入服务端 `plugins/` 目录：
   - `BuboAuth-1.5.0-bukkit.jar`（Folia 端请使用 `-folia.jar`）
   - [AuthMeReloaded](https://modrinth.com/plugin/authmereloaded)（推荐 `6.0.1-Paper` 或 `5.6.x`）
   - [ProtocolLib](https://github.com/dmulloy2/ProtocolLib/releases)（选择对应 MC 版本的最新构建）
   - *（可选）* [SkinsRestorer](https://modrinth.com/plugin/skinsrestorer)（为离线玩家提供皮肤）、[Floodgate](https://geysermc.org/)（基岩版互通）
2. **修改服务端根目录 `server.properties`**：
   ```properties
   online-mode=false
   enforce-secure-profile=false
   ```
3. **启动并查看体检报告**：
   开服后查看后台 `[BuboAuth Doctor]` 日志（或在控制台输入 `buboauth doctor`），确认全项 `[OK]` 即可开放正版与离线玩家无损进入！
4. **（可选）切换中文语言**：
   在 `plugins/BuboAuth/config.yml` 中将 `language: en` 改为 `language: zh`（以及 `web.lang: 'zh'`），也可直接参考 [`config/BuboAuth/settings.yml`](config/BuboAuth/settings.yml) 与 [`config/AuthMe/settings.yml`](config/AuthMe/settings.yml)。

> **群组服（Velocity / BungeeCord）部署**：在代理端放入 `BuboAuth-1.5.0-velocity.jar`（或 `-bungee.jar`），后端放入对应的 Bukkit/Folia/Fabric 产物，将代理生成的 `proxyId.txt` UUID 填入后端 `plugins/BuboAuth/allowed-proxies.txt`，并在代理端开启 `web.enabled: true` 即可集中管理全网玩家。

---

## 命令与权限

主命令：`/buboauth`（别名：`/ba`、`/flp`）

| 命令 | 说明 | 权限节点（`<platform>` 为 `bukkit` 或 `folia`） | 默认权限 |
| :--- | :--- | :--- | :--- |
| `/buboauth premium` | 玩家自己将当前账号绑定为正版免密登录 | `buboauth.<platform>.command.premium` | 所有人 (`true`) |
| `/buboauth premium <玩家>` | 管理员为指定玩家开启正版模式 | `buboauth.<platform>.command.premium.other` | OP |
| `/buboauth cracked` | 玩家自己切回离线密码登录 | `buboauth.<platform>.command.cracked` | OP |
| `/buboauth cracked <玩家>` | 管理员将指定玩家切回离线模式 | `buboauth.<platform>.command.cracked.other` | OP |
| `/buboauth delete <玩家>` | 删除数据库中的离线玩家记录 | `buboauth.<platform>.command.delete` | OP |
| `/buboauth doctor` | 运行环境无损配置自检诊断 | `buboauth.<platform>.command.doctor` | OP |
| `/buboauth status` | 查看运行模式、后端插件与无损迁移计数 | `buboauth.<platform>.command.status` | OP |

> 为方便从 FastLoginPlus / BuboAuth 平滑迁移，旧权限节点 `fastloginplus.<platform>.command.*` 同样自动兼容生效。

---

## 从源码构建

需要 **Java 25**（经典模块会通过 Gradle Toolchain 自动编译为 Java 8 / 17 / 21 兼容字节码）：

```sh
git clone https://github.com/BuboWare/BuboAuth.git
cd BuboAuth
./gradlew release --no-daemon
```

构建产物将生成在 `build/release/`（包含 Paper/Bukkit、Folia、Velocity、BungeeCord、Fabric 26.2 共 5 个平台 JAR），完整检查与单元测试命令：

```sh
./gradlew check --no-daemon
```

---

## 上游致谢与开源协议

**BuboAuth** 由 **BuboWare** 基于 [MIT 许可证](LICENSE) 开源发布。

本项目基于 [Hayston1001/FastLoginPlus](https://github.com/Hayston1001/FastLoginPlus) 与 [games647 的 FastLogin](https://github.com/TuxCoding/FastLogin) 构建，完整保留上游版权与 MIT 归属声明，并在此基础上新增离线转正版原版存档无损迁移（`LosslessDataMigrator`）、一键环境体检（`LosslessDoctor`）、友好重名回退默认策略及全新 BuboAuth 多端统一体系。详情见 [UPSTREAM.md](UPSTREAM.md)。
