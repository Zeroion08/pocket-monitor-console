# Redmi G Pro 27U 手机控制台 (Pocket Monitor Console)

> **基于 [YiHoooong/Mimonitor_Toolbox](https://github.com/YiHoooong/Mimonitor_Toolbox) 二次开发**

用手机 ADB 无线控制红米 G Pro 27U 显示器 —— 亮度、对比度、图像模式、信号源、刷新率、准星、电源、HDR/SDR 记忆，还有 ADB 保活守护，重启显示器再也不用手动开 ADB。

**当前版本：v2.15** · 下一节下载

## 下载

| 文件 | 说明 |
|---|---|
| **[`redmiGPRO27U.PocketMonitorConsole.v2.15.apk`](../../releases/download/2.15/redmiGPRO27U.PocketMonitorConsole.v2.15.apk)** | 手机 App，**最新版**（推荐） |
| [`PocketMonitorConsole-Release-v2.5.zip`](./PocketMonitorConsole-Release-v2.5.zip) | 完整发布包：源码 + 构建脚本 + Windows 电脑端 + ADB 保活教程 + 修复脚本 |

> 想找 ADB 保活教程、电脑端工具、源码，都在那个 zip 的 `release/` 目录里。
> **升级**：v2.5 → v2.15 用同一把签名证书，**直接覆盖安装即可**，不用卸载。

## 版本记录

### v2.15（2026-12-02）

比 v2.5 增加约 40% 代码量，主要新增：

- **多显示器**：局域网自动搜索，多台时手动选择并记住；「未找到 / 设备不匹配」有明确提示
- **准星辅助**：准星、动态准星、狙击镜、狙击镜夜视，可设为「仅游戏模式自动开启」
- **电源控制**：关机 / 息屏 / 重启、远程唤起语音助手（息屏可用遥控唤醒）
- **画面增强**：刷新率 / FreeSync 设置、运动补偿（插帧，观影建议开、竞技建议关）
- **游戏模式**：可自动切换（受显示器固件限制）
- **模式记忆**：替代原来的「精密控光记忆」，按 HDR / SDR 信号分别记住图像模式并自动应用
- **界面换色**：白色主题 / 深色模式
- **启动页**：可指定每次打开进入哪个页面
- **定时器 / 秒表 / 计数器**
- **向显示器安装应用**：选 APK 直接装到显示器，失败会提示是否签名冲突
- 触感反馈（新增 `VIBRATE` 权限）

### v2.5（2026-11-16）

首个公开版本：手机端控制台、自动重连、HDR/SDR 分档、精密控光记忆、ADB 保活一键部署。

## 快速开始

### 1. 安装 APK

到 [Releases](../../releases) 下最新的 `.apk`，传到手机安装。

### 2. 连接显示器

- 手机和显示器连**同一个 WiFi**（不要用访客网络）
- 打开 App → 点「自动搜索显示器」（v2.15 起支持自动发现；也可以手填 IP）
- 显示器 IP 在：遥控器 → 设置 → 网络

### 3. 部署 ADB 保活（推荐，一次性）

- 点底部「设置」→「ADB 保活守护」→「**一键部署 / 修复**」
- 之后重启显示器，ADB 自动恢复，不用再手动开

详细步骤见 zip 里的 `release/dist/ADB保活部署教程.txt`

## 功能

| 页面 | 功能 |
|---|---|
| **主控台** | 图像模式（标准/游戏/电影）、亮度、精密控光、快捷控制 |
| **画面** | 亮度、对比度、色温、动态对比度、HDR 色调映射、动态清晰度、暗部增强 |
| **游戏** | 准星 / 动态准星 / 狙击镜 / 狙击镜夜视、运动补偿、游戏模式、刷新率 |
| **信号源** | HDMI 1 / HDMI 2 / DP / USB-C 一键切换 |
| **电源** | 关机 / 息屏 / 重启 / 语音助手 |
| **设置** | 设备地址与多设备管理、ADB 保活部署、HDR/SDR 模式记忆、自动重连、界面换色、启动页 |

### HDR/SDR 分档

| 按钮 | SDR 信号 | HDR 信号 |
|---|---|---|
| 标准 | 14 | 22 |
| 游戏 | 10 | 15 |
| 电影 | 9 | 17 |

### 模式记忆（v2.15 起）

开启后按当前信号（HDR / SDR）分别记住图像模式；切换信号源时自动应用对应档位，也能设成「切回之前的画面模式」。

## 电脑端工具

如果需要电脑控制台：

- **Windows**：`RedmiMonitorConsole.exe`（完整桌面版，在 zip 的 `release/minimal_ui/`）
- **ADB 修复脚本**：`Fix-ADB-Connect.bat`（解决 adb daemon 冷启动慢导致的连接超时）

## 技术细节

- **纯 Java 实现**，无 Gradle，无 Android Studio，无第三方依赖
- **ADB 协议层**：TCP 直连 adbd（端口 5555），含 AUTH SHA1 签名、shell/sync 通道
- **构建**：`bash build_apk.sh`（aapt2 → javac → d8 → zipalign → apksigner）
- **min SDK 24**（Android 7.0+），target SDK 34

## 仓库结构

```
PocketMonitorConsole-Release-v2.5.zip     # 完整发布包（源码 + 构建 + 电脑端 + 教程）
README.md
```

解压 zip 后：

```
release/
├── android_app/              # 手机 App 源码 + 构建脚本
│   ├── src/com/pocket/mimonitor/
│   ├── assets/               # 内置 ADB 密钥 + 守护 APK
│   └── build_apk.sh          # 构建脚本
├── dist/                     # 发布文件（APK + 教程 + 修复脚本）
├── minimal_ui/               # Windows 桌面版源码（极简控制台）
└── adb-fix-share/            # ADB 连接修复脚本
```

> 说明：仓库里的 zip 是 **v2.5 时代的快照**，v2.15 的源码还在整理中。
> 后续会把源码展开成可直接浏览的目录结构（现在 GitHub 上只能看到压缩包）。

## 致谢与声明

**本项目的命令层、参数映射、ADB 协议实现、ADB 保活守护均源自原作者的工作。**

| | |
|---|---|
| **原作者** | [@YiHoooong](https://github.com/YiHoooong) |
| **原仓库** | [YiHoooong/Mimonitor_Toolbox](https://github.com/YiHoooong/Mimonitor_Toolbox) |
| **原项目描述** | Redmi G Pro 27U 2026 显示器 ADB 控制工具（第三方桌面控制台） |

> ⚠️ 原仓库当前**未声明开源许可证**，版权归 @YiHoooong 所有。本仓库是基于其研究与实现的**移动端移植 + 功能扩展**，仅供学习交流使用。如需商用或二次分发，请先联系原作者获取授权。

### 本项目额外做的事情

- 📱 **手机 App**（Android）：完整的手机端控制器，不再需要电脑
- 🔄 **自动重连**：后台挂久了自动恢复连接，不再报 Broken pipe
- 🎯 **HDR/SDR 分档**：图像模式按信号源自动切换 HDR/SDR 枚举
- 🧠 **模式记忆**：SDR/HDR 各存一个档位，切换自动应用
- 🛡️ **ADB 保活一键部署**：内置守护 APK，全新显示器一键安装
- 🎨 **UI**：深色 / 白色主题，排版适配手机
- 🖥️ **多显示器**：局域网自动搜索，多台设备可选（v2.15）
- 🎯 **准星辅助 / 电源控制 / 运动补偿**（v2.15）

## 免责声明

- 本工具通过 ADB 调试接口控制显示器，属非官方用法
- 小米可能在后续系统更新中限制此行为，请谨慎使用
- 使用本工具造成的任何后果自负
- **请尊重原作者的劳动成果，保留本声明与致谢**

## License

原仓库 [YiHoooong/Mimonitor_Toolbox](https://github.com/YiHoooong/Mimonitor_Toolbox) 未声明许可证。

本仓库的**手机端移植代码**以 [MIT License](./LICENSE) 发布；原作者的命令层/协议实现/守护 APK 仍归原作者所有。
