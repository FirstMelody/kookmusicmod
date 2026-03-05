# 🎮 KookMusicMod

Minecraft **NeoForge 1.21.1** 服务端 Mod，与 [KookMusicBot](https://github.com/FirstMelody/kookmusicbot) 配合使用。  
在游戏内搜索并点播网易云音乐歌曲，切歌、查看播放队列，并在 Action Bar 实时显示歌词。

---

## ✨ 功能特性

- **游戏内点歌**：输入关键词搜索，点击列表选曲，Bot 自动播放
- **切歌 & 队列查看**：一条命令切歌，随时查看当前播放状态与待播列表
- **实时歌词 & 翻译**：将歌词（含翻译）实时显示在 Action Bar（每位玩家可单独开关）
- **Tab 列表展示**：Tab 栏页眉/页脚实时显示当前曲目与接下来的队列
- **广播通知**：有玩家点歌或切歌时，全服广播提示
- **歌词偏移调整**：可以运行时动态调整歌词时间偏移，解决显示不同步问题

---

## 📋 前提条件

| 要求 | 说明 |
|---|---|
| Minecraft | 1.21.1 服务端（NeoForge 21.1.53） |
| Java | 21+ |
| KookMusicBot | 需要已启动并可访问的 Bot WebUI（默认 `http://localhost:5000`） |

> **本 Mod 为纯服务端 Mod**，客户端无需安装。

---

## 🚀 安装

### 1. 构建

```bash
./gradlew build
```

构建产物在 `build/libs/` 目录下。

### 2. 安装到服务器

将 `.jar` 文件复制到 Minecraft 服务器的 `mods/` 目录，启动服务器即可。

### 3. 配置

首次启动后，在 `config/kookmusic-common.toml` 中配置：

```toml
[general]
    # KookMusicBot WebUI 地址（不含末尾斜杠）
    # 支持 HTTP Basic Auth：https://user:pass@example.com
    apiBaseUrl = "http://localhost:5000"

    # 可选：API Token，将以 "Bearer <token>" 发送
    apiToken = ""

    # 歌词默认时间偏移（毫秒），正值表示歌词偏后显示
    lyricOffsetMs = 1500
```

---

## 🎮 游戏内命令

所有命令以 `/kook` 开头，**仅玩家可执行**（`/kook next` 除外，控制台也可用）。

### 搜索并点歌

```
/kook <关键词>
```

搜索网易云音乐，列出最多 10 条结果，每条结果附带可点击的 **[选择此项]** 按钮。

```
/kook select <序号>
```

从上次搜索结果中选择指定序号的歌曲并加入播放队列。Bot 会向全服广播点歌信息。

### 切歌

```
/kook next
```

跳过当前歌曲，全服广播切歌通知。

### 查看队列

```
/kook queue
```

显示当前正在播放的歌曲（含进度）以及接下来最多 10 首待播歌曲。

### 歌词控制

```
/kook lyric on    # 开启（默认）你的歌词显示
/kook lyric off   # 关闭你的歌词显示
```

```
/kook offset <毫秒>    # 调整当前曲目歌词时间偏移（范围 -10000 ~ 10000）
```

> 偏移设置仅影响当前歌曲，换曲后会重置为配置文件默认值。

---

## 🔌 与 KookMusicBot 通信

Mod 通过 HTTP 请求调用 Bot 的 REST API：

| API | 说明 |
|---|---|
| `POST /api/search` | 搜索歌曲 |
| `POST /api/minecraft/play` | 点歌（Bot 自动选择频道） |
| `POST /api/minecraft/skip` | 切歌 |
| `GET /api/minecraft/queue` | 获取当前播放状态、队列与歌词 |

Mod 每秒轮询一次 `/api/minecraft/queue`，获取状态后在服务器 Tick 中处理歌词与 Tab 列表更新。

---

## 🗂️ 项目结构

```
src/main/java/com/melody/kookmusic/
├── KookMusicMod.java        # Mod 主入口，加载配置
├── Config.java              # NeoForge 配置文件定义
├── MusicTicker.java         # 服务器 Tick 监听：歌词显示、Tab 列表更新
├── api/
│   └── BotApiClient.java    # 调用 KookMusicBot REST API 的 HTTP 客户端
└── command/
    └── KookCommand.java     # /kook 命令注册与处理
```

---

## 🔗 相关项目

- **[KookMusicBot](https://github.com/FirstMelody/kookmusicbot)** — Kook 音乐机器人本体，提供 WebUI 与游戏 API
- **[NeoForge](https://neoforged.net/)** — Minecraft 模组 Loader

---

## 📄 License

MIT
