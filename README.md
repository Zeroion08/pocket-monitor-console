# 红米 G Pro 27U 显示器 · 手机控制台

用手机通过 **ADB 无线控制**红米 G Pro 27U 显示器的控制台 App。
纯 TCP 实现 ADB 协议 —— **不依赖 root、不需要电脑、不需要第三方 App**。

`versionName 2.25` · `versionCode 45` · 包名 `com.pocket.mimonitor` · Android 7.0+（minSdk 24 / targetSdk 34）

<p>
<img src="docs/screenshots/remote-top.png" width="32%" alt="遥控页">
<img src="docs/screenshots/remote-bottom.png" width="32%" alt="遥控页下半">
</p>

> 截图：遥控页（上 / 下半）。v2.25 起界面整体重做为「清新界面 / 普通界面」双风格。

## 下载

到 [Releases](../../releases) 下载最新的 `.apk`，传到手机上安装。

- 与 v2.5 **同一签名证书**，覆盖安装即可升级，不用卸载。
- `osd-signed.apk` 已内置进主 App 的 assets，通常**不需要**手动安装；首次改参数时 App 会通过 ADB 静默推到显示器装上。

## 功能

六个页面（底部 tab）：

| 页面 | 内容 |
|---|---|
| **主控台** | 连接状态、亮度、图像模式、白平衡、色温等实时参数 |
| **画面** | HDR/SDR、局部调光、色域、色温、响应时间、MEMC 运动补偿滑杆与开关 |
| **游戏** | 320Hz 模式、FreeSync、准星 / 狙击镜，HDR/SDR 自动识别 |
| **遥控** | 电源（息屏/重启/唤醒）置顶 → 信号源 → 常用键 → 圆环方向盘；含语音助手 |
| **信号源** | HDMI / DP / 电视等信号源切换 |
| **设置** | 界面风格（清新界面 / 普通界面 × 深浅色）、默认启动页、ADB 保活、语言、关于 |

其它特性：

- **局域网自动扫描 + 自动连接**，也保留手动输入 IP（默认 `192.168.1.8:5555`）
- 扫描策略：网卡枚举选网段 → 64 并发 TCP 预筛 → 串行 ADB 验证 → 2s 重试 → 命中 MiTV 早退
- 全页面按键模拟振动（轻触 / 确认 / 电源分级）
- 顶部型号自动识别：`MiTV-MFFU1` → 红米 G Pro 27U，`MiBOX4` → 小米盒子 4S
- 遥控页「回到目标信号源」：点按切回、长按把当前信号设为目标

## 连接

1. 显示器开启 ADB 调试（端口 5555），手机与显示器处于**同一局域网**。
2. 打开 App，自动扫描网段并连接型号含 `mitv` / `mffu` 的设备。
3. 自动搜不到时，在设置里手动输入显示器 IP（`192.168.1.8:5555` 或直接 IP）。

实测该显示器 `ro.adb.secure=0`，**无需授权弹窗**，装 App 即可连。

排障顺序：

1. 显示器 5555 端口是否开放
2. 手机与显示器是否同网段
3. IP 是否因 DHCP 改变（历史曾从 `.8` 漂到 `.9`）
4. 显示器是否正被另一台设备连接 —— 老 adbd **只服务一个客户端**，需先断开对方

## 从源码构建

工具链：aapt2 → javac → d8 → zipalign → apksigner，**不使用 Gradle、不用 Android Studio**。

```bash
cd android_app
bash build_apk.sh
```

产物：`PocketMonitorConsole.apk` 与 `红米显示器-手机控制台.apk`。

OSD 助手单独构建（会自动嵌入主工程 assets）：

```bash
cd osd_apk
bash build_osd.sh
cd ../android_app && bash build_apk.sh
```

> ⚠️ 构建脚本头部写死了作者本机的 SDK 路径，**换机器要先改这几行**：
> `JDK` / `BT` / `AJ` / `PY`。
>
> ⚠️ 本仓库**不含签名密钥**（`app.keystore` / `osd.keystore` 已 gitignore）。
> 脚本在你没有密钥时会自动生成一把新的 —— 换密钥意味着**已安装的用户必须先卸载**才能覆盖安装，
> 所以正式发布请继续使用你自己保留的那把密钥。

### 版本同步规则（三处必须一致）

1. `android_app/AndroidManifest.xml` — `versionCode` +1、`versionName`
2. `android_app/src/com/pocket/mimonitor/MainActivity.java` — 设置页 About 文案里的版本号
3. `android_app/res/values/strings.xml` — `app_name` 里的版本号

新增 `.java` 文件**必须**加进 `build_apk.sh` 的 `SRCS` 显式清单，否则 javac 报「找不到符号」。

## 仓库结构

```
android_app/                  # 主工程（纯 Java，无 Gradle）
├── AndroidManifest.xml
├── build_apk.sh              # 一键构建 + 签名
├── gen_icon.py               # 图标生成
├── ADB保活部署教程.txt
├── res/                      # 图标与字符串
├── assets/                   # 内置 ADB 密钥 + 守护 APK + 工具 jar
│   ├── adbguardian-signed.apk
│   ├── ColorfulLedTool.jar
│   ├── MtkDirectTool.jar
│   └── adb_key.txt
└── src/com/pocket/mimonitor/
    ├── MainActivity.java     # UI 与 6 个页面（~80KB）
    ├── Monitor.java          # 参数命令层（含 OSD 挂钩）
    ├── AppState.java         # SharedPreferences 与扫描编排
    ├── AdbConnection.java    # ADB TCP 协议实现（含 AUTH SHA1 签名）
    ├── AuthKeys.java         # 密钥生成与签名
    ├── Ui.java               # 纯代码 UI 工具与双主题调色板
    ├── IconView.java         # Canvas 手绘 iOS 线性图标
    ├── CirclePad.java        # 圆环方向盘
    ├── Haptics.java          # 分级振动
    └── Dbg / ShellTest / ...  # 桌面验证工具，不进 APK

osd_apk/                      # 已归档（v2.23 起 OSD 功能移除，仅留作参考）
└── src/com/pocket/osd/OsdActivity.java

docs/screenshots/             # 截图
archive/                      # 历史发布包（v2.5）
```

## 版本记录

### v2.25（2026-12-02）

一次完整的界面重做。**控制逻辑零改动**——ADB 协议、参数写入、快照回读、乐观更新与回滚全部沿用 v2.24。

- **双风格**：
  - 清新界面：蓝白渐变底 + 磨砂半透明卡片 + 28dp 大圆角（Android 12+ 对背景色斑做真实高斯模糊，低版本为柔渐变）；
  - 普通界面：中性冷灰白底 + 纯白无边框卡片（深色保留极细描边）+ 低饱和多色强调；
  - 两种风格都支持深浅色，切换时旧画面淡出、新主题淡入（420ms）。
- **滑动胶囊选项组**：所有「切换同类配置」的选项改为分段胶囊控件，点击后选中胶囊带惯性滑到目标格；
  多行分组每行一条独立胶囊轨道；4 列以上自动缩小成单行（精密控光 / HDR 色调映射 / 动态清晰度等）。
- **滑杆**：
  - 点击滑杆大概位置 → 自动吸附到 20% / 50% / 75% / 100% 刻度；
  - 拖动时数值严格跟手、不在过程中改值（不会出现 19/21 抖动），松手一次性吸附；
  - 松手惯性回弹、经过刻度轻震、按下拇指放大；磨砂风格使用 10dp 圆角粗轨道。
- **翻页时钟数字**：主控台亮度改为 split-flap 风格大数字，翻的是数字字形（3D 折叠），多位数错峰翻动。
- **页面动画**：切页卡片从 1.06 倍收缩回弹（类似返回桌面图标）；连点底栏不再重播刷新动画；页面标题带图标渐显。
- **触感加强**：按键双脉冲（255 / 190 振幅）、刻度 200、确认键双段、危险操作预留 heavy。
- **修复**：缩放动画时圆角被裁切、点击选项后胶囊退回橙色方角、底栏透出内容且渐变层闪烁、
  刻度取值偏 1、滑杆拖动时数值抖动、主题切换 Bitmap 未回收、启动时误触发振动等。
- 版本号 `2.25` / `versionCode 45`

### v2.23（2026-12-02）

- **移除「显示器端 OSD 提示」功能**。原实现是在显示器自己的 Android 系统里用
  `am start` 拉起一个 Activity 来显示胶囊，但 **显示器内部系统与外接 HDMI/DP 是两个独立信号源**——
  拉起 Activity 会让显示器把画面切到内部系统界面（黑屏一下，提示弹在安卓 UI 上而不是画面上），
  物理上无法叠加在当前画面，实测完全不可用。相关代码与 `osd-signed.apk` 资源已全部删除。
- 版本号 `2.23` / `versionCode 43`

### v2.22（2026-12-02）

- 六个页面成型：主控台 / 画面 / 游戏 / 遥控 / 信号源 / 设置
- **遥控页**：电源置顶、圆环方向盘、常用键、信号源回切（点按切回 / 长按设为目标）
- **显示器端 OSD**：参数修改后显示器底部弹胶囊状态条，2.2 秒自动消失
- 游戏页：320Hz 模式、FreeSync、准星 / 狙击镜
- 画面页：MEMC 运动补偿、局部调光、色域、响应时间
- **双主题**：iOS 风格 / 经典，各含深浅色；可设默认启动页
- 分级振动反馈、型号自动识别（MiTV-MFFU1 / MiBOX4）
- 局域网扫描对齐桌面版策略（并发预筛 + 串行验证 + 早退）

### v2.5（2026-11-16）

首个公开版本：手机端控制台、自动重连、HDR/SDR 分档、精密控光记忆、ADB 保活一键部署。

## 动效

动画参数参考 [guanmo-ai/ui-moments](https://github.com/guanmo-ai/ui-moments)（MIT）的动效语言，
集中实现在 `android_app/src/com/pocket/mimonitor/Motion.java`，**不引入任何第三方依赖**
（图鉴是 Web 实现，但它的手感来自数学而不是框架，所以纯 Android API 就能复刻）。

| 令牌 | 值 | 用途 |
|---|---|---|
| `Motion.EASE_OUT` | `cubic-bezier(.16, 1, .3, 1)`（expo out） | 状态切换、开合、淡入 |
| `Motion.EASE_STANDARD` | `cubic-bezier(.4, 0, .2, 1)` | 位移类 |
| `Motion.FAST` | 200 ms | 按下反馈、开关、数值跳变 |
| `Motion.DIALOG` / `Motion.BACKDROP` | 380 / 300 ms | 弹窗与遮罩 |
| `Motion.SLOW` | 700 ms | 大范围位移 |
| `Motion.spring(from, to, v, …)` | ω=13 rad/s、ζ≈0.76、最长 480 ms、初速度 ≤1100 | 直接操作、松手回弹、甩动衔接 |
| `Motion.rubberBand(v, min, max)` | 越界压缩 0.35、软限位 28 | 拖过边界的软限位 |
| `Motion.enabled(ctx)` | 读系统「动画时长缩放」 | 尊重无障碍的「减少动态效果」 |

三条使用原则：

1. **动画只在交互时跑**，静止必须 `stop()`——常驻动画在手机上就是耗电和掉帧。
2. **统一用 `Motion` 的时长/曲线**，不要各处自己写 `postDelayed` 的魔法数字。
3. 参数写入走 **乐观更新**：先动 UI，再等 ADB 校验，失败回滚——否则几百毫秒的往返会把动效手感整个毁掉。

## 致谢与声明

**本项目的命令层、参数映射、ADB 协议实现、ADB 保活守护均源自原作者的工作。**

| | |
|---|---|
| **原作者** | [@YiHoooong](https://github.com/YiHoooong) |
| **原仓库** | [YiHoooong/Mimonitor_Toolbox](https://github.com/YiHoooong/Mimonitor_Toolbox) |
| **原项目描述** | Redmi G Pro 27U 显示器 ADB 控制工具（第三方桌面控制台） |

> ⚠️ 原仓库当前**未声明开源许可证**，版权归 @YiHoooong 所有。本仓库是基于其研究与实现的
> **移动端移植 + 功能扩展**（手机 App、OSD 浮层、双主题、遥控方向盘等），仅供学习交流使用。
> 如需商用或二次分发，请先联系原作者获取授权。

## 已知限制

- **显示器端 OSD 提示已移除**（v2.23）。原因见版本记录：内部系统与外接信号是不同信号源，无法叠加。
  如果你的显示器上此前被装过 `com.pocket.osd`，它不会再被唤起，可以忽略。

- 显示器端 ADB 为**单客户端**：手机 App、电脑工具、模拟器测试 App 不能同时连同一台显示器。
- OSD 弹出依赖显示器允许安装第三方 APK；部分固件可能拦截，此时参数仍生效，只是不弹提示。
- 语音助手走系统 Assist 通道 + `KEYCODE_ASSIST` 双保险，个别 MiTV 固件无响应属固件限制。
- 电视系统 4K UI 解锁仍在研究中，本版本未包含。

## 安全说明

- `android_app/assets/adb_key.txt` 是一把 **ADB 私钥**（DER/base64），用于 ADB 客户端鉴权。
  实测该显示器 `ro.adb.secure=0`，这把钥匙实际未启用；若你介意，可以自行替换该文件后重新构建。
- 除 ADB 之外，本 App 不申请任何敏感权限（仅网络、WiFi 状态、振动）。
- v2.23 起不再向显示器推送安装任何 APK（OSD 助手已移除），只保留 ADB 保活守护。

## 免责声明

- 本工具通过 ADB 调试接口控制显示器，属**非官方用法**
- 小米可能在后续系统更新中限制此行为，请谨慎使用
- 使用本工具造成的任何后果自负
- **请尊重原作者的劳动成果，保留本声明与致谢**

## License

原仓库 [YiHoooong/Mimonitor_Toolbox](https://github.com/YiHoooong/Mimonitor_Toolbox) 未声明许可证。

本仓库的**手机端移植代码**以 [MIT License](./LICENSE) 发布；原作者的命令层 / 协议实现 / 守护 APK 仍归原作者所有。
