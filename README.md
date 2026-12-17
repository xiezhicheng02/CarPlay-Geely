# CarPlay-Geely

吉利 KX11 竖屏车机的 CarPlay **界面重构项目**。目标是把 DiPlay / xcertplay 里"界面 + 分层"这一部分单独做成一个干净的 App。CarPlay 协议栈已通过 git subtree 从 xcertplay 的 `:shared` 引入为 `:engine` 模块（源码在仓库内），车辆私有能力走 `vehicle-api` / `vehicle-bridge`；实时会话与 UI 的对接正在进行中（见路线图 D1）。

> 本文档是全项目**唯一**的架构文档：目录结构、包职责、依赖方向、数据模型与约定都写在这里。新增包或模块时只改这一份，不要在子目录再放 README。

---

## 当前状态

| 项 | 状态 |
|---|---|
| 工程状态 | 可编译：`:app:assembleDebug`、`:engine:assembleDebug`、`:vehicle-api:assembleDebug`、`:vehicle-bridge:assembleDebug`、`:app:lintDebug` 通过 |
| 已完成 | 工程骨架、依赖装配、`core/model` 数据模型、`core/data/store` 持久化、`core/data/system` 三个数据源（Android 系统源已实现，含屏幕/定位/媒体；车辆桥 FX11 已接通）、`core/view/design` 设计系统、`core/view/home` 首页（亮/暗双主题、未连接态三卡）、`core/vm/home` 首页 ViewModel、投屏页（`core/view/projection` + `core/vm/projection`，`CarPlayProjectionActivity` 仅宿主）、连接探测流程（USB 识别 / 热点探测·复用·自建·手动兜底 / 成功才保存 / 复用失败弹窗忘记设备）、设置页（`core/view/settings` + `core/vm/settings`，`SettingsActivity` 仅宿主：按新设计稿——当前连接 / 已配对设备（自动重连、删除、连接、添加新设备）/ 连接与热点配置 / 显示与音频（占位）/ 高级调试与硬件参数；高级页保留设备/热点编辑、当前热点探测、历史连接记录）、设备接入自动拉起（蓝牙 ACL / Apple USB 广播拉起首页；历史设备自动连接并进入 CarPlay 连接页，展示 loading/进度/步骤）、连接历史按设备去重并区分「用户手填 / 系统分配」 |
| 下一步 | 实车联调 CarPlay 投屏渲染/触控与车辆数据；界面设置（显示布局/主题联动/首页卡片）与旧页迁移按路线图补齐 |

首页按设计稿实现（`core/view/home`）：**顶部信息已并入车辆信息卡**（首行是大号时钟 + 星期·日期 + 真实位置/天气 + 亮暗切换），其下默认展示 **3 列 × 2 项** 车辆统计（车速/转速、剩余续航/平均油耗、总里程/车窗为第 1 页，左右滑动查看空调/灯光/胎压/车门），位置/天气来自 `LocationWeatherSource`（Geocoder + Open-Meteo，需定位权限）；CarPlay 卡与媒体卡各占剩余高度的一半。媒体卡的标题/歌手/歌词、进度与控制按钮居中；播放键为蓝色圆形按钮，上一首/下一首/音量用无底色图标（与设计稿一致）；音量默认收起，点击后在控制行内展开一条 2dp 细滑条（8dp 小圆点指示进度）；页面背景由 `drawBehind` 绘制竖向渐变与光晕，窗口 inset 交给 `safeDrawingPadding()`，避免遮挡系统状态栏。三张卡片均为自适应高度，不再使用固定 `heightIn(min=…)`。亮/暗效果见 `docs/screenshots/home-light.png`、`docs/screenshots/home-dark.png`。

> 适配说明：布局以 720×960dp 车机竖屏为设计基准，`HomeScreen` 按屏宽等比缩放 `LocalDensity`（≤1.0）；手机等窄屏会整体等比缩小并居中显示，避免固定 dp 造成错位。

> 联调提示：debug 包会通过 `core/data/demo/DemoCarData` 把缺失的车辆/天气字段补成样例值（真实字段优先），release 构建不注入；媒体卡片不再用演示歌曲占位——没有真实媒体时显示「暂无媒体」。

---

## 能力矩阵（当前）

| 能力 | 状态 | 说明 |
|---|---|---|
| 首页（车辆卡 + CarPlay 卡 + 媒体卡） | ✅ 已完成 | 亮/暗双主题（默认按当日日出/日落自动判定，手动切换仅本次运行生效）、3 列车辆统计分页、车机 720×960dp 基准等比缩放 |
| 主题昼夜判定 | ✅ 已完成 | 定位成功后取 Open-Meteo `daily.sunrise/sunset`（`timeformat=unixtime`）；日出前/日落后为夜间，数据未就绪回退 06:00–18:00；每次打开应用重新判定 |
| 车辆数据 | ✅ 已接通（FX11） | 经 `vehicle-bridge` AIDL；无数据时显示占位，debug 用演示数据 |
| 媒体信息 | ✅ 已完成 | 外部 App 的 MediaSession（需通知使用权）+ A2DP 兜底；连接 CarPlay 后优先绑定引擎的 CarPlay 媒体会话（`com.xiezhicheng.carplay` 自身包名），显示 iPhone 正在播放的歌曲/歌手/专辑/封面/进度，播放/暂停/上一首/下一首/拖动进度回传给 iPhone；无歌词时歌词区用「专辑 · xxx / iPhone · CarPlay 音频 / 正在播放」兜底；无媒体时显示「暂无媒体」 |
| 位置与天气 | ✅ 已完成 | Geocoder + Open-Meteo（需定位权限，失败显示 `--`） |
| 设置页 | ✅ 已完成（新设计稿） | 当前连接（设备/状态/断开）、已配对设备（上次连接/自动重连开关/删除/连接/上移下移排序/添加新设备）、连接与热点配置（连接方式/热点频段/自动启动 CarPlay）、显示与音频（占位，暂未生效）、高级调试与硬件参数（进入高级页：设备与热点编辑、当前热点探测、历史连接记录）；历史按设备只保留最后一次，并标识热点名称/密码为「用户手填」或「系统分配」；与首页同一套设计系统与会话主题 |
| 设备接入自动拉起 | ✅ 已完成 | `DeviceConnectionReceiver` 监听蓝牙 ACL 连接（手机）与 Apple USB 插入 → 拉起首页；新设备只展示首页；历史已连接设备自动开始连接并直接进入 CarPlay 页（连接页展示 loading 圆环 + 进度条 + 三步进度 + 当前阶段文案） |
| CarPlay 实时投屏 | ✅ 已接通（手机真机验证） | 无线/有线握手后全屏显示 iPhone 画面（SurfaceView 等比 letterbox）、音频输出、触摸回传（`CarPlayTouchMapper → AirPlaySession.sendTouch`）；连接页保留 loading/进度/步骤，连接后仅保留画面（BACK 回首页） |
| 无线 CarPlay | ✅ 已接通 | 离线 MFi 身份 + app 自建热点/复用热点 + iAP2/AirPlay 配对，iPhone 加入热点后自动进入投屏；方向盘媒体键与 Siri 走同一会话 |
| 方向盘按键 | ✅ 已接入（待实车按键验证） | Geely OneOS vendor 键（`200085/200087/200088/200231`）经车桥订阅：短按转发 CarPlay 播放/暂停、上一曲/下一曲，麦克风长按唤起 Siri；仅在 CarPlay 会话期间订阅；麦克风短按仍归车机语音，车机 HiCar 会抢长按（见已知限制） |
| 车机仪表投送 | ⏳ 未开始 | 复用 DiPlay 的实现，见路线图 P3–P6 |

### 已知限制

- **歌词**：`MediaSession` 与 CarPlay 都不提供歌词，QQ/网易等放在私有通道；当前无来源时：iPhone CarPlay 媒体用「专辑 · xxx / iPhone · CarPlay 音频 / 正在播放」三行兜底填充歌词区，其它播放器无歌词时隐藏歌词区。需要真实歌词须接开放平台歌词接口。
- **CarPlay 实时**：协议栈已作为 `:engine` 模块就位（xcertplay 1.4.2 的 `:shared`，git subtree 同步），尚未接入 UI/会话（见路线图 D1）。
- **车桥依赖**：`vehicle-bridge` 是独立 APK，需先安装并授权绑定，否则车辆卡显示“未连接”。
- **平台差异**：厂商锁后台/省电策略会导致通知使用权、定位、媒体回调失效，需在车机设置里加自启动/白名单。
- **方向盘按键（Geely）**：参考旧 DiPlay 在博越 L（`geely_fx11` / `CS11_A4`，DesaySV，Android 11）上的实测方式，订阅车机 `com.geely.inputservice` 的 vendor 键码（经车桥 `vehicle-bridge`）：短按 play/pause、上一曲/下一曲转发到当前 CarPlay 会话，麦克风键长按唤起 Siri；仅在 CarPlay 会话建立期间订阅，未装车桥/其它车机不生效。车机侧限制仍在：麦克风长按默认被车机 HiCar 抢答（`adb shell pm disable-user --user 0 com.geely.hicar` 可让 Siri 应答，系统更新后可能需重做），短按仍是车机语音、应用无法拦截；车机自带音乐同时播放时按键会同时到达它和 CarPlay（车机先按当前音源路由）。旧 DiPlay 在车机蓝牙音频（AVRCP 控制）开启时只注册麦克风键以避免双触发；本 App 无该选项，媒体键始终转发。
- **方向盘按键（非 Geely / 未授权）**：车桥 `VehicleSteeringClient` 每 2s 重试注册，桥缺失/未授权/非 OneOS 时只在 logcat 记录失败，不影响 CarPlay 与其它功能；实际按键转发需在目标车机上验证。

---

## 技术栈

| 项 | 取值 |
|---|---|
| 语言 | Kotlin 2.2.10 |
| UI | Jetpack Compose（BOM `2026.02.01`）+ Material3 |
| 构建 | AGP 9.5.3 / Gradle 9.6.0（wrapper 使用腾讯云镜像） |
| Java 版本 | 21（`sourceCompatibility` / `targetCompatibility`） |
| 仓库 | 阿里云镜像优先 + 官方兜底（见 `settings.gradle.kts`） |
| compileSdk / targetSdk | 37 / 37 |
| minSdk | 28 |
| 模块 | 多模块：`:app`（应用）+ `:engine`（CarPlay 协议栈，来自 xcertplay `:shared`）+ `:vehicle-api`（车辆契约库）+ `:vehicle-bridge`（独立车桥 APK） |
| 异步/状态 | Kotlin Coroutines + `StateFlow` / `Flow` |
| 持久化 | DataStore Preferences 1.3.0 |

`minSdk = 28` 与 xcertplay `:shared`（`minSdk 28 / compileSdk 37`、NDK 28.2.13676358、ndkBuild）一致，`engine` 模块接入时无需改构建参数。

---

## 目录结构

```
CarPlayGeely/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/xiezhicheng/carplay/
│       │   ├── app/                        装配层
│       │   │   ├── CarPlayGeelyApp.kt      Application：创建 AppContainer（设置/车机仓库）
│       │   │   ├── HomeActivity.kt         唯一 Activity（launcher），装配 ViewModel/主题并实现 HomeActions
│       │   │   └── AppContainer.kt           应用级容器：装配 Settings/CarSystem 仓库
│       │   │   └── AppContainer.kt          应用级容器，持有 Settings/CarSystem 仓库
│       │   │
│       │   ├── core/
│       │   │   ├── model/                  纯 Kotlin 数据模型（零 Android 依赖）
│       │   │   │   ├── CarPlayInfo.kt      CarPlay 会话运行时快照（手机/音频/连接状态）
│       │   │   │   ├── CarSystemInfo.kt    车机实时状态根对象（蓝牙媒体/车辆/屏幕/定位/CarPlay）
│       │   │   │   └── SettingInfo.kt      持久化用户配置（主题/WiFi/蓝牙/渲染区域）
│       │   │   ├── data/
│       │   │   │   ├── store/
│       │   │   │   │   └── SettingsRepository.kt  DataStore 持久化实现（唯一落盘点）
│       │   │   │   └── system/
│       │   │   │       ├── AndroidSystemSource.kt Android 标准 API 数据源（主屏+仪表屏尺寸/旋转/安全区、定位、MediaSession 媒体信息 + A2DP 兜底）
│       │   │   │       ├── MediaNotificationListenerService.kt 仅申请“通知使用权”，供 MediaSessionManager 读取车机音乐会话
│       │   │   │       ├── CarPlayProtocolSource.kt CarPlay iAP2 协议数据源（占位，供协议栈回调）
│       │   │   │       └── VehicleBridgeSource.kt  车辆私有桥接数据源（占位，CAN/AIDL）
│       │   │   └── view/design/            设计系统骨架
│       │   │       ├── Color.kt            色板（当前仍是 Material 模板色，待换品牌色）
│       │   │       ├── Type.kt             字体（当前仍是 Material 默认 bodyLarge）
│       │   │       └── Theme.kt            CarPlayGeelyTheme（亮/暗双主题；AUTO 按日出/日落自动判定）
│       │   │
│       │   └── ...                         feature/*、navigation/* 尚未创建
│       │
│       └── res/                            图标、主题、备份规则等资源
├── engine/                                 CarPlay 协议栈（xcertplay :shared，git subtree 同步；勿手改上游包结构）
│   ├── build.gradle                        Android library（namespace com.shilapi.xcertplay.shared，NDK/AIDL）
│   └── src/main/{java,jni,res,assets}/     airplay/iap2/mfi/network/transport/orchestration/media/vehicle/shared 等
├── vehicle-api/                            车辆契约库（AIDL + 客户端 + profile DTO）
│   ├── build.gradle.kts
│   └── src/main/{aidl,java}/               com.geely.desktop.vehicle.properties + VehicleBridgeClient
├── vehicle-bridge/                         独立车桥 APK（实现方，安装到车机）
│   ├── build.gradle.kts
│   └── src/main/{aidl,java,res}/           OneOS input AIDL、属性读取、4 套车型 profile
├── gradle/libs.versions.toml               Version Catalog
├── build.gradle.kts                        根构建脚本（插件声明）
└── settings.gradle.kts                     仓库配置 + include(":app", ":engine", ":vehicle-api", ":vehicle-bridge")
```

> 多模块：`:app` 是应用模块；`:engine` 是 CarPlay 协议栈（被 `:app` 依赖，来自 xcertplay `:shared` 的 subtree）；`:vehicle-api` 是车辆契约库（被 `:app` 依赖）；`:vehicle-bridge` 是要单独安装到车机的车桥 APK（实现 `:vehicle-api` 契约，不被 `:app` 依赖）。

---

## 模块划分（多模块）

| 模块 | 类型 | 职责 | 依赖 |
|---|---|---|---|
| `:app` | Android application | 应用壳：Application / Activity / Compose / AppContainer，后续 `feature/*` 页面。applicationId `com.xiezhicheng.carplay`。 | `:engine` + `:vehicle-api` + Compose / DataStore |
| `:engine` | Android library（xcertplay `:shared`） | CarPlay 协议栈：AirPlay/iAP2 会话与加密、MediaSession、VPN、音频（concentus）、车辆/音频适配等，由 git subtree 从 `shilapi/xcertplay` 同步；**保持上游包名 `com.shilapi.xcertplay.*` 与目录结构**，本地只允许改构建/适配层。 | `androidx-car-app`、media3、bouncycastle、concentus（见 catalog） |
| `:vehicle-api` | Android library（contracts-only） | 车辆桥公开契约：AIDL `com.geely.desktop.vehicle.properties`（`IVehicleProperties` / `IVehicleSteeringCallback`）、`VehicleBridgeClient`（绑定服务、status / presets / readProperties / saveProfile / scanReport）、profile DTO（`VehicleField`、`VehiclePropertyBinding`、`VehiclePropertyProfile`、`VehiclePropertyProfiles`、`ReportPropertyImporter`），以及 `VehicleSteeringClient` / `VehicleProjectionClient` / `VehicleAudioOutputMode`。**不放厂商地址表与实现**。 | `androidx-core-ktx` |
| `:vehicle-bridge` | Android application（独立安装） | 车桥实现 APK `com.geely.desktop.vehicle.bridge`：内部持有 ECARX / OneOS / VHAL 读取细节；AIDL 服务 `VehiclePropertiesService`、属性读取（adapt_api / ecarx_service / gd_vehicle_bridge）、4 套车型 profile JSON（博越 L FX11 / G636、星越 L KX11、银河 L6）、方向盘按键桥、仪表投屏租约、开机与授权辅助接收器。targetSdk 30（对齐 Android 11 车机）。 | `:vehicle-api` |

约定：

- `:app` 依赖 `:engine` 与 `:vehicle-api`，**不依赖** `:vehicle-bridge`（车桥是要装到车机的独立 APK，不是 classpath 依赖）。
- `:engine` 是外部同步源码：只允许在 `core/data/system/CarPlayProtocolSource` 一处 import engine，UI/ViewModel 不直接依赖 engine 类型；不要重命名 engine 内的包/目录。
- 厂商差异只允许出现在 `:vehicle-bridge`；`VehicleField` 等契约字段跨车型稳定。
- 新增车型：在 `vehicle-bridge/src/main/res/raw/` 增加 JSON profile，并在 `Profiles.kt` 注册；App 侧不改代码。
- 车桥读取必须在子线程；字段缺失返回 null（`READ_OK` 校验），App 侧不要用 0 兜底。
- `:vehicle-api` 保持“契约 + 客户端”单薄：不引入 Compose，不依赖 `:app`。

```powershell
# 构建四个模块
.\gradlew.bat :engine:assembleDebug :vehicle-api:assembleDebug :vehicle-bridge:assembleDebug :app:assembleDebug

# 车机安装顺序：先车桥，后 App
adb install -r vehicle-bridge\build\outputs\apk\debug\vehicle-bridge-debug.apk
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## 分层与依赖

依赖只允许沿箭头向下，反向依赖一律视为架构错误：

```
        ┌──────────────────────────────┐
        │ app（装配）                   │
        │  Application / Activity /     │
        │  AppContainer                 │
        └──────────────┬───────────────┘
                       │ 只能向下
        ┌──────────────▼───────────────┐
        │ core/vm（ViewModel）          │
        │ core/view/design（视觉）      │
        │ core/data/store（持久化）     │
        │ core/data/system（系统数据源）│
        └──────────────┬───────────────┘
                       │
        ┌──────────────▼───────────────┐
        │ core/model（纯数据形状）      │
        └──────────────────────────────┘
```

模块间 Gradle 依赖：

- `:app` → `:vehicle-api`（契约；App 不依赖车桥实现）
- `:vehicle-bridge` → `:vehicle-api`（实现契约）
- `:vehicle-bridge` 不是 `:app` 的 classpath 依赖，而是要单独安装到车机的 APK。

三条铁律：

1. `core/model` **不 import 任何 Android 类**（`android.*`、`androidx.*`、`R`）。
2. `core/data/store` **只依赖 `core/model` + DataStore**，不碰 `R`、`core/view`、`core/data/system`、`feature`。
3. `core/view/design` **不依赖 `core/data/*`、不依赖业务**；`core/view/home` **只读 UI 状态**（数据由 Activity 注入 Flow），`core/data/system` **不依赖 UI/持久化**。ViewModel 统一按屏放在 `core/vm/<屏>/`，**不写进 Activity**，Activity 只负责装配与实现 Actions。

`app` 只做三件事：启动装配、承载 Compose、持有单例。业务逻辑、系统调用、数据读写都不能写在 `app` 里。

---

## 包职责总表

| 包 | 一句话职责 | 允许依赖 | 严禁 |
|---|---|---|---|
| `app` | 装配：初始化、Activity、单例持有 | 全部 | 写业务/数据/系统代码 |
| `core/model` | 业务数据的形状（快照/配置/枚举） | 无 | Android 类、`R`、Compose |
| `core/data/store` | 需要跨重启记住的用户偏好 | `core/model`、DataStore | `R`、UI、`core/data/system` |
| `core/data/system` | 系统/协议/车辆数据的采集与回流 | Android SDK、`core/model` | `core/data/store`、UI |
| `core/view/design` | 颜色/字体/主题/通用组件 | Compose、Material3 | 数据层、业务概念 |
| `core/view/home` | 首页状态/文案/映射 + 首页 UI | `core/model`、`core/view/design`、Compose | `core/data/*`（由 Activity 注入 Flow）、协议实现 |
| `core/vm/<屏>` | 一屏的 ViewModel：聚合 Flow、动作、生命周期 | `core/model`、`core/view/<屏>`（UiState/Actions）、`core/data/*`、Lifecycle | Compose UI、`R`、Android UI 类 |
| `feature/<x>`（待建） | 一屏的完整实现（Screen + ViewModel + UiState） | 上面全部 + 自己 | 被别的 feature 直接引用 |
| `:vehicle-api` | 车辆桥公开契约：AIDL、`VehicleBridgeClient`、profile DTO | 仅 androidx-core-ktx | 厂商地址表、UI、`:app` |
| `:vehicle-bridge` | 车桥实现 APK：ECARX/OneOS 读取、按键、投屏租约、车型 profile | `:vehicle-api` | `:app`、Compose |

---

## 各包详细职责

### `app/` —— 装配层

| 内容 | 说明 |
|---|---|
| `CarPlayGeelyApp` | `Application.onCreate` 里创建 `AppContainer`，只跑一次 |
| `HomeActivity` | 唯一 launcher Activity（`launchMode=singleTop`，`enableEdgeToEdge()` + `hideSystemBars()` + `setContent { CarPlayGeelyTheme { ... } }`）；`onOpenSettings()` 启动 `SettingsActivity`（携带当前会话主题覆盖）；设备接入时由 `onNewIntent/onResume` 处理 `pendingConnectedDevice`：新设备只展示首页，历史设备自动 `beginConnect` 并直接打开 `CarPlayProjectionActivity`（连接页 loading） |
| `DeviceConnectionReceiver` | 设备接入广播接收器：蓝牙 `ACTION_ACL_CONNECTED`（仅手机类设备，需 `BLUETOOTH_CONNECT`）与 Apple USB `ACTION_USB_DEVICE_ATTACHED`（`vendorId=0x05AC`）→ 带设备信息拉起 `HomeActivity`；`DeviceConnectionContract` 定义 action/extras 与 `ConnectedDevice` 编解码 |
| `DeviceConnectionContract` | 设备接入 Intent 约定：`ACTION_DEVICE_CONNECTED` + transport/蓝牙地址/名称/USB VID/PID/名/序列号 extras；`actionIntent(context, device)` 构造拉起 Intent；`fromIntent(intent)` 还原 `ConnectedDevice?` |
| `SettingsActivity` | 设置页宿主：透明系统栏（图标颜色跟随明暗）+ `safeDrawing`/`imePadding` + 主题；UI 在 `core/view/settings/SettingsScreen.kt`，状态/保存/校验在 `core/vm/settings/SettingsViewModel.kt` |
| `CarPlayProjectionActivity` | 仅宿主：`KEEP_SCREEN_ON` + 透明系统栏 + 主题 + 生命周期；投屏 UI 在 `core/view/projection/ProjectionScreen.kt`，状态由 `core/vm/projection/ProjectionViewModel.kt` 聚合 |
| `AppContainer` | 应用级依赖容器：持有 `SettingsRepository`（启动即预热 DataStore）与 `CarSystemRepository` |

约定：将来新增 Activity 一律放 `app/`；`setContent` 里只做"主题 + 根导航"，不写界面细节。每屏沿用首页分层：`core/view/<屏>`（UiState / Actions / UI）+ `core/vm/<屏>`（ViewModel），Activity 只实现 Actions 与宿主职责。

#### CarPlay 投屏页（`CarPlayProjectionActivity`）

- 分层：页面与交互在 `core/view/projection/ProjectionScreen.kt`（`CarPlayProjectionScreen`、`ProjectionUiState`、`ProjectionActions`），状态由 `core/vm/projection/ProjectionViewModel.kt` 聚合 `carPlayStatus` + `carPlayScreenActive`；Activity 只做宿主（透明系统栏/常亮/主题/生命周期/实现 Actions）。
- 入口：首页已连接 CarPlay 后自动打开；或已连接卡片右上角「投屏」按钮；`adb shell am start -n com.xiezhicheng.carplay/.app.HomeActivity --ez openProjection true` 可在无 iPhone 时直接预览页面。
- 系统栏：`enableEdgeToEdge(statusBarStyle = dark(TRANSPARENT), navigationBarStyle = dark(TRANSPARENT))` + 根布局 `windowInsetsPadding(WindowInsets.safeDrawing)`，状态栏与手势/导航栏保持可见且内容不压到其下方。
- 画面：`BoxWithConstraints` 用 `CarPlayTouchMapper.contentRect(...)` 算等比居中矩形，`SurfaceView` 尺寸与之匹配；`surfaceCreated` → `CarSystemRepository.attachProjectionSurface(surface)`，`surfaceDestroyed` → `detachProjectionSurface`（只解绑 Surface，不断会话）。
- 触摸：`setOnTouchListener` 把 `MotionEvent` 经 `CarPlayTouchMapper.contacts(event, viewW, viewH, streamW, streamH)` 归一化后 `carSystem.sendCarPlayTouch(contacts)`；消费全部事件以保留多指手势。
- 布局：**无顶部栏**——不显示返回按钮、断开连接按钮与标题/状态文字；CarPlay 画面直接铺满 `safeDrawing` 安全区域（状态栏/导航栏仍可见且不遮挡画面）。系统返回键只离开页面、保留会话；断开连接在首页操作。
- 生命周期：首页与投屏页都在 `onStart/onStop` 调 `CarSystemRepository.start()/stop()`；仓库用引用计数合并可见页面，投屏页打开时不会停掉方向盘按键与数据源，全部页面离开后才释放；连接中重复进入投屏页由 `HomeActivity` 的 `projectionAutoOpened` 防抖（仅在既未连接也未连接中时复位）。
- 状态：`carPlayStatus`（已连接/正在连接/未连接/异常）+ `carPlayScreenActive`（起流前显示「正在等待 CarPlay 画面…」；超过 15s 仍未起流时追加提示，引导确认 iPhone 解锁并停留在 CarPlay 界面，或回首页断开重连）；进入已连接页时 `requestProjectionAudioFocus()`；`FLAG_KEEP_SCREEN_ON`。
- 连接中（loading）：`runStatus.connecting` 且未连接时整页展示连接页——旋转圆环 + 渐变进度条（`connectProgress`）+ 三步进度「连接手机 / 建立 CarPlay 会话 / 显示 CarPlay 画面」（`connectSteps`）+ 当前阶段文案（`connectStageLabel`，蓝牙/热点/等待 iPhone/建立会话等）；失败时展示错误原因与「返回首页」；连接成功后自动切换为投屏 Surface。
- 注意：`CarPlayMediaEngine` 的 `STREAM_TYPE_MAIN_SCREEN = 110` 在引擎里是 private 常量，app 侧以同值 `STREAM_MAIN_SCREEN = 110` 对齐。

#### 设置页（`SettingsActivity`）

- 分层：页面 `core/view/settings/`（`SettingsScreen.kt` 路由 + `SettingsMainScreen.kt` 主设置页 + `SettingsAdvancedScreen.kt` 高级页 + `SettingsIcons.kt` + `SettingsUi.kt` 状态/表单/映射），状态/校验/保存 `core/vm/settings/SettingsViewModel.kt`（`SettingsViewModelFactory`），`SettingsActivity` 仅宿主（`onCreate` 设置 `SystemBarStyle`、主题、`SettingsCallbacks`）。
- 入口：首页 CarPlay 卡片右上角「设置」→ `HomeActivity.onOpenSettings()`；同时把首页当前会话的手动主题覆盖（`ThemeMode.name`）放入 `EXTRA_THEME_OVERRIDE` 传给 `SettingsActivity`，保证同一会话内首页与设置页风格一致（覆盖不落盘）。
- 布局（按 2026-12-15 新设计稿，720dp 设计宽度等比缩放 + 渐变/光晕 + `safeDrawing`/`imePadding`）：
  1. **当前连接**：状态点 + 设备名 + 状态行（无线=「无线 CarPlay 已连接 · 5GHz 极速/2.4GHz 兼容」，USB=「USB 有线连接」，未连接=「未连接」，连接中=「正在连接…」）+「断开连接」按钮（`CarSystemRepository.disconnectCarPlay()`；未连接时禁用）。
  2. **已配对设备（N）**：历史按 `deviceKey` 去重，最新在前；每行显示设备名、`上次连接：今天 HH:mm / M月d日 · 自动重连`（显式 `autoReconnectKeys` 优先，否则最新设备默认开启）、自动重连开关（`SettingsRepository.setAutoReconnect`）、删除（`SettingsRepository.removeHistoryDevice`）、未自动重连的设备显示「连接」（`DeviceConnectionContract.actionIntent(force=true)` 拉起会话并自动连接）；底部「添加新设备」→ 首页连接向导（`openWizard=true`）。
  3. **连接与热点配置**：连接方式（无线 CarPlay / USB 有线连接）→ `carPlayEngine.transport`；车载热点频段（5GHz 流畅模式（推荐）/ 2.4GHz 兼容模式）→ `preferredHotspotBand`（`SettingsRepository.savePreferredHotspotBand`，下次连接生效）；自动启动 CarPlay → `SettingInfo.autoConnect`（`saveAutoConnect`，下次连接/开机自动重连）。
  4. **显示与音频（占位 · 暂未生效）**：屏幕显示模式（全屏沉浸模式 / 保留底部空调栏）、驾驶位设置（左舵驾驶（主驾在左）/ 右舵驾驶）、通话回声消除；仅为页面占位，不落盘、不影响现有显示/音频。
  5. **高级调试与硬件参数**：进入同 Activity 高级页（`SettingsAdvancedScreen`）：设备与热点（编辑设备名称/蓝牙 MAC/连接方式/USB 标识/热点模式与热点字段）、当前热点信息（`AppHotspotProbe` 探测 + 已保存热点 + 本次实际热点 + 刷新探测）、历史连接记录（每台设备最后一次，含「（用户手填）」/「（系统分配）」标识）、还原修改/保存修改。
- 保存语义：高级页只更新 `bluetoothDeviceInfo` / `usbDeviceInfo` / `carPlayEngine`（transport + 热点字段）；不碰主题、MFi 身份、配对记录、历史与服务端字段。自建热点模式不保存热点字段（保存时清空 SSID/密码/频段/信道/安全/网卡，也不校验）；复用本机热点模式校验 MAC 格式、USB ID 0..65535、SSID ≤32、非开放热点密码须为 8–63 位（开放热点可留空）、信道 0..165（2.4G 1–13、5G 36–165）；「还原修改」回到当前已保存值，保存成功后 `dirty` 复位并提示「已保存」。自动启动 CarPlay / 自动重连 / 车载热点频段即改即存（下次连接生效，不打断当前会话）。
- 历史记录：`HomeActivity.commitPendingConfig()` 成功连接时 `saveSettingInfo(saved)` 后 `appendConnectionHistory(saved.copy(carPlayEngine = engineWithActualHotspot(target.engine)).toConnectionHistoryEntry())`——自建热点不落盘热点信息，但历史快照保留本次系统实际分配的 SSID/密码/频段/信道/安全，并标 `hotspotNameUserFilled=false`（系统分配）；复用/手填历史为保存的配置，`hotspotNameUserFilled=true`（用户手填）。`mergeConnectionHistory` 按 `deviceKey` 去重（无线=蓝牙 MAC；有线=USB 序列号或 VID:PID+设备名），**同一台设备只保留最后一次**成功连接的信息（覆盖置顶，上限 20）；USB 记录不保存热点字段。`saveSettingInfo` 不写 `connection_history`，避免设置页旧快照覆盖历史；`forgetSavedDevice()` 清设备/热点/配对但保留历史。`ConnectionHistoryCodec` v1 增加 `hotspotNameUserFilled` 字段，旧 `v1` 记录可兼容解码。
- 调试入口：`--ez seedHistory true` 注入 3 条样例历史（无线+复用=用户手填 / 纯 USB / 无线+自建=系统分配）、`--ez clearHistory true` 清空，用于在没有真实连接记录时预览列表。

### `core/model/` —— 数据形状

纯 Kotlin，**零 Android 依赖**，可脱离设备单测，将来也可被 `:engine` 复用。

三类模型，边界很清楚：

| 类型 | 生命周期 | 说明 |
|---|---|---|
| `CarSystemInfo` | **仅内存**，随系统实时变化 | 车机运行时状态根对象：蓝牙媒体、车辆状态、主中控屏/仪表屏、定位天气、CarPlay 会话 |
| `CarPlayInfo`（含 `CarPlayPhoneInfo` / `CarPlayAudioInfo`） | **仅内存**，会话快照 | 连接状态、iPhone 信息、媒体元数据、播放状态、音量、音频路由 |
| `SettingInfo` | **持久化**（DataStore） | 主题模式、WiFi（SSID/密码/网卡/模式）、上次配对蓝牙、主中控/仪表渲染区域 |

关键约定：

- 枚举只存**稳定 key**（`"hud"`、`WIFI_P2P` 一类），不存中文文案、不存资源 id；
- 未知值用统一哨兵：整型 `-1`、可空类型 `null`、枚举 `UNKNOWN` / `Empty` 伴生对象；
- `SettingInfo` 里的 `connectState` 只是**磁盘快照**，实时状态看 `CarSystemInfo`。
- `ConnectionPlan`（`ConnectionPlan.kt`）：自建热点计划（每次重新创建、清空热点信息）、复用热点计划（上次 SSID/密码/频段/安全/网卡，SSID 与密码可用才复用）、手填计划（保存输入值，密码未改时保留原安全类型）、自动连接计划 `auto(engine, existingApName)`（有 AP 且保存为 MANUAL → 复用；否则自建）、成功落盘策略（自建清空热点字段、复用/手填保留）；单测 `ConnectionPlanTest`。
- `ConnectionHistoryEntry`（`ConnectionHistory.kt`）：一台设备最后一次成功连接的快照（设备名/蓝牙 MAC/USB 三项/热点模式·SSID·密码·频段·信道·安全·网卡名·编码/时间/`hotspotNameUserFilled`）+ `deviceKey`（无线按蓝牙 MAC；有线按 USB 序列号或 VID:PID+设备名兜底）+ `mergeConnectionHistory`（同设备覆盖置顶，上限 20，USB 记录不带热点字段）+ `ConnectionHistoryCodec`（首行 `v1`，URL-safe Base64 字段，兼容无 `hotspotNameUserFilled` 的旧记录，纯 Kotlin 可单测）；`SettingInfo.connectionHistory` 持久化，`forgetSavedDevice()` 保留历史。
- `ConnectedDevice` / `ConnectedDeviceHistory`（`ConnectedDevice.kt`）：设备接入事件（传输方式/蓝牙 MAC·名/USB VID·PID·名·序列号）+ `isHistorical(device, history, saved)`——无线按蓝牙 MAC 匹配历史或已保存 `bluetoothDeviceInfo`；有线按 USB VID/PID（序列号非空时需一致）匹配历史或已保存 `usbDeviceInfo`；单测 `ConnectedDeviceHistoryTest`。
- `CarPlayRunStatus`（`CarPlayRunStatus.kt`）：连接页所需运行状态（`connecting/connected/message/error/stage`）+ 连接阶段 `CarPlayConnectStage`（准备/等待蓝牙/创建热点/等待 iPhone/建立会话/已连接）+ `connectProgress`（0..1，按阶段推进；已连接未出画面 0.9，出画面 1.0）+ `connectSteps`（连接手机 / 建立 CarPlay 会话 / 显示 CarPlay 画面 三步状态）+ `connectStageLabel`（当前阶段中文文案）；单测 `CarPlayRunStatusTest`。

### `core/data/store/` —— 持久化边界

文件：`SettingsRepository.kt`

- DataStore 文件名：`carplay_app_settings`；
- 对外只暴露 `Flow<SettingInfo>` 与 `suspend` 写操作，不暴露 `Preferences`；
- 保存策略：**整对象写入**（`saveSettingInfo(info)`），恢复默认 = 写入 `SettingInfo.Empty`；
- key 全部扁平定义，见下表。

| 分组 | key |
|---|---|
| 主题 | `theme_mode` |
| WiFi | `wifi_ssid` / `wifi_password` / `wifi_interface` / `wifi_mode` |
| 蓝牙 | `bt_mac` / `bt_device_name` / `bt_connect_state` |
| 主中控渲染区 | `main_vp_left/top/width/height`、`main_vp_sync_night` |
| 仪表渲染区（预留） | `inst_vp_left/top/width/height`、`inst_vp_sync_night` |
| 连接历史 | `connection_history`（`ConnectionHistoryCodec` 编码；仅由 `appendConnectionHistory` / `saveConnectionHistory` 维护，`saveSettingInfo` 不写） |

约定：

- 全项目**只有这里允许碰磁盘**；换存储方案/加"导出配置"只改这个类；
- 不要持久化音量、亮度这类系统状态——系统本身就是唯一真相；
- 不超过 ~5 组业务 key，不引入 Room、不引入 DI 框架。

### `core/data/system/` —— 数据源

三个数据源都写同一个 `MutableStateFlow<CarSystemInfo>`，由上层（将来的 ViewModel / 数据聚合层）持有并 `startObserve()` / `stopObserve()`。

| 文件 | 数据来源 | 当前实现 |
|---|---|---|
| `AndroidSystemSource.kt` | Android 标准 API | **已实现**：主中控屏 + 仪表屏尺寸/旋转/DPI/安全区；定位经纬度/时间戳；媒体信息走 `MediaSessionManager`（`OnActiveSessionsChangedListener` + `MediaController.Callback`，读歌名/歌手/专辑/播放状态），无会话时用 A2DP Sink 广播兜底（只有播放状态） |
| `MediaNotificationListenerService.kt` | 系统通知监听 | 仅用于申请“通知使用权”，本身不读取/不保存通知内容；`MediaSessionManager.getActiveSessions` 依赖它 |
| `CarPlayProtocolSource.kt` | CarPlay iAP2 协议栈 | **已实现**：读取配置/离线 MFi 身份/配对记录，创建 `CarPlayController` 并驱动连接（无线/有线）、投屏 Surface/触摸/音频焦点；把 `CarPlayStatus` 映射为 `CarPlayRunStatus`（阶段/进度/错误）；保存 `activeSession` 供方向盘媒体键与 Siri 使用（`sendSteeringMedia` / `requestSiri`） |
| `VehicleBridgeSource.kt` | 车机私有 AIDL / CAN 桥 | **已实现**：绑定 `com.geely.desktop.vehicle.bridge` 的 `IVehicleProperties`，1s 轮询 `readProperties()`，经 `VehicleStateMapper` 写入 `CarSystemInfo.vehicle`；首次连接自动保存博越L FX11 profile；桥缺失/未授权时降级为 `VehicleState.Empty` 并只记一次日志 |
| `SteeringKeySource.kt` | 车桥 OneOS 输入服务（`:vehicle-api` 的 `VehicleSteeringClient`） | **已实现**：仅 CarPlay 会话建立期间订阅 `200085/200087/200088/200231`（`intercept=false`，不拦截原始按键）；短按媒体键 → CarPlay `sendMedia` 索引 `3/4/5`，麦克风长按 → Siri，原始 DOWN/UP、双击、语音短按忽略；未装车桥/非 OneOS 时客户端自动重试并记录失败，不抛异常 |

要点：

- 媒体会话选择按 CarPlay 连接状态分两条独立链路：**已连接 CarPlay** 时只绑定本 App 的 CarPlay 会话（`CarPlayMediaSessionService`，`com.xiezhicheng.carplay`），不绑定车机本机的第三方播放器——iPhone 空闲时显示可点的「iPhone 音乐 / 点按播放开始播放」卡（播放/上一首/下一首/音量可用），点播放键让 iPhone 开始播放；**未连接 CarPlay** 时只绑定车机本机第三方媒体：外部正在播放 → 当前外部会话（仍在列表里，避免多 App 切换时跳）→ 外部暂停 → 有元数据的外部会话，都没有则显示「暂无媒体」，不再回退到演示歌曲。CarPlay 连接/断开由 `AndroidSystemSource.observeCarPlayConnection()` 监听 `CarPlayInfo.isConnection` 变化并立即重选会话（`CarPlay connection changed: true/false` 日志）。播放状态映射为 `BluetoothPlayState`（`PLAYING/BUFFERING/CONNECTING → PLAYING`，`PAUSED/STOPPED/NONE → PAUSED`，其余 `STOPPED`）。
- **CarPlay 媒体控制**：首页播放/暂停、上一首/下一首、拖动进度都通过本 App 的 MediaSession transport 下发到引擎 `CarPlayRemotePlayer` → `CarPlayMediaSessionBridge` → iAP2 `PLAY/PAUSE/NEXT/PREVIOUS/SEEK`；手机播放状态/元数据/封面由引擎写回会话（`publish/publishArtwork`），App 只做绑定与展示，无需额外 iAP2 通道。点按前若尚未绑定会话会先 `refreshMediaSessions()` 再重试一次；`togglePlayPause/skip/prev` 会在 logcat 打印目标包名与状态（`togglePlayPause: package=… state=…`）。CarPlay 连接期间若车机另有第三方播放器正在播放，仍优先展示该播放器（避免抢占正在播放的音频），此时需先暂停它或在其上点暂停。
- **空元数据防抖**：导航语音、提示音、来电铃声会临时创建“有播放状态、没有标题/歌手”的会话；当新 metadata 的标题与歌手都为空（或 metadata 为 null）时，保留上一首的标题/歌手/专辑，只更新播放状态，避免界面闪 “--”。部分字段为空时也保留该字段旧值；真正的停止由 `onSessionDestroyed` + A2DP 断开负责清空。
- 读歌名需要**通知使用权**：`Settings.Secure("enabled_notification_listeners")` 含本 App 服务，或系统签名 `MEDIA_CONTENT_CONTROL`；未授权时会降级为 A2DP 播放状态，并只打一次日志，不 crash。授权入口：`AndroidSystemSource.openMediaSessionAccessSettings()`（跳系统“通知使用权”页）。
- 连上 CarPlay 后音乐卡片的音源只走 CarPlay 通道：媒体元数据来自引擎写回的本 App MediaSession（`CarPlayMediaSessionService`，`fromCarPlay=true`），车机本机第三方播放器不会占用音乐卡；未连接 CarPlay 时音乐卡只显示/控制车机本机媒体（第三方 App），CarPlay 会话不参与。两条链路互不混用。
- A2DP Sink 广播仅作为兜底：`android.bluetooth.a2dp-sink.profile.action.CONNECTION_STATE_CHANGED` 与 `...PLAYING_STATE_CHANGED`（`STATE_PLAYING=10`、`STATE_NOT_PLAYING=11`）；已有 MediaSession 时忽略这两路广播，避免状态互相覆盖。
- `AndroidSystemSource` 屏幕监听同时维护两块屏：`Display.DEFAULT_DISPLAY` → `mainHubDisplayState`（`DisplayId.MAIN_HU`）；另一块屏优先按名称关键字（`cluster`/`instrument`/`dashboard`/`gauge`/`仪表` 等）、再按 `FLAG_PRIVATE`、最后按首个有效非默认屏识别为仪表屏 → `instrumentDisplayState`（`DisplayId.INSTRUMENT`）。`onDisplayAdded/Removed` 会全量刷新；找不到仪表屏（手机/模拟器）时写回空状态。
- 旋转映射：`ROTATION_0/180 → PORTRAIT`、`ROTATION_90 → LANDSCAPE`、`ROTATION_270 → LANDSCAPE_REVERSE`（模型无"反向竖屏"，180° 归 PORTRAIT）。
- 定位/蓝牙权限均需在 Manifest 与运行时同时处理：Manifest 已声明 `ACCESS_COARSE/FINE_LOCATION`；未授予时数据源直接跳过，不 crash、不刷 lint。
- 数据源不持有 Activity，构造参数只有 `Context`（内部用 `applicationContext`）、`MutableStateFlow`、`CoroutineScope`。

### 车辆数据（`VehicleState` / 车辆数据桥）

`CarSystemInfo.vehicle` 由 `core/data/system/VehicleBridgeSource.kt` 填充，数据来自独立安装的**车辆数据桥** `com.geely.desktop.vehicle.bridge`（`vehicle-bridge/` 模块）：

- 桥通过 AIDL `IVehicleProperties.readProperties()` 返回 `values`/`units`/`states` 三个 Bundle；`states[field] != "READ_OK"` 的属性视为未知；
- **字段一律可空**（`null` = 未知/不可用），不用 -1 或 0 兜底；缺失字段 UI 显示 `--`；
- 首连若桥没有车型配置，App 会自动 `saveProfile(presets() 中 model 含 "FX11" 的预设)`（即 **博越 L · FX11**，34 个 bindings）；换车型时在桥里激活对应 profile 即可，App 不改代码；
- 读取在 `Dispatchers.IO` 轮询（1s），桥调用禁止主线程；失败/断开时写入 `VehicleState.Empty`，只打一次 warning；
- **权限与可见性**：
  - App Manifest 必须在 `targetSdk 37` 下声明 `<queries><package android:name="com.geely.desktop.vehicle.bridge" /></queries>`，否则 `getPackageInfo` 不可见，会误报“请先安装车辆数据桥”；
  - 桥的 `VehiclePropertiesService.assertCaller()` 采用证书白名单：允许**与桥同一签名**的客户端（本项目 app 与 bridge 一起签名即可），并保留旧 DiPlay 包白名单；
- 字段映射（`VehicleStateMapper.kt`）：`SPEED→speedKmh`、`RPM→rpm`（桥 scale 0.5）、`GEAR_STAGE→gear`、`DOOR_*→doors`、`WINDOW_*→windows`、`TIRE_*→tires`（桥已把 800..5000 kPa 归一化）、`RADAR_*→radars`、`AMBIENT/CABIN_TEMPERATURE→温度`、`LEFT/RIGHT_INDICATOR、HIGH/LOW_BEAM、POSITION_LIGHT、REAR_FOG_LIGHT→lights`、`MIRROR_FOLDED`、`ODOMETER`、`GEAR_STAGE` 等；`FLAG_*` 二进制值按 `>=0.5` 判真。

验证命令：`:app:testDebugUnitTest --tests com.xiezhicheng.carplay.core.data.system.VehicleStateMapperTest`；实车检查见文末清单。

### 方向盘按键（Geely / OneOS，参考旧 DiPlay）

- 旧 DiPlay 参考实现（`DiPlay-Geely/_src-0.2.22/DiPlay-0.2.22/common/.../`）：`GeelyWheelKeyCodes`（`200085` 播放/暂停、`200087` 下一曲、`200088` 上一曲、`200231` 语音）、`GeelyWheelKeys`（绑定 `com.geely.inputservice`，`onShortClick` → `CarPlayMediaKeys.onExternalMediaKey`，`onLongPressTriggered(200231)` → `onExternalSiriKey`）、`CarPlayMediaKeys`（`controller.sendMediaButton(index)` / `requestSiri()`）；该车机方向盘不产生标准 `KEYCODE_MEDIA_*`。
- 新实现四层：
  1. `core/model/SteeringKeyPolicy.kt`（纯逻辑，JVM 可测）：键码/动作常量 + `actionFor(keyCode, action)` → `Media(index)`（PLAY_PAUSE=3、NEXT=4、PREVIOUS=5，与 `AirPlayHid.mediaReport` 一致）/ `Siri` / `Ignored`；`registeredKeyCodes() = [200085, 200087, 200088, 200231]`；
  2. `core/data/system/SteeringKeySource.kt`：用 `VehicleSteeringClient` 向车桥注册（`intercept=false`，对齐旧 DiPlay 的 Geely 方案，保证 `onShortClick`/`onLongPressTriggered` 可用、不改变车机按键语义）；事件按 `SteeringKeyPolicy` 分发到 `onMediaIndex` / `onSiri`；`start()/stop()` 幂等；
  3. `CarPlayProtocolSource.kt`：仅此文件 import engine；会话建立时保存 `activeSession: AirPlaySession`（结束/传输错误/断开/清理时清空），`sendSteeringMedia(index)` → `AirPlaySession.sendMedia(index)`（发 HID media report index + 0），`requestSiri()` → `AirPlaySession.invokeSiri()`（`requestSiri` siriAction 2/3）；引擎 0 改动；
  4. `CarSystemRepository.kt`：`start()` 订阅 `carPlayStatus`，`connected=true` → `SteeringKeySource.start()`，否则 `stop()`（订阅只存在于 CarPlay 会话期间）；`stop()` 释放；对外 `sendSteeringMedia(index)` / `requestSiri()`。`HomeActivity.onSiri()` 调用 `requestSiri()`，无会话时 Toast「CarPlay 未连接，无法唤起 Siri」。
- 事件过滤：`action==2`（短按）且 `keyCode∈{200085,200087,200088}` → 媒体键；`action==3`（长按）且 `keyCode==200231` → Siri；原始 DOWN(0)/UP(1)、双击(4)、语音短按（`action==2` 且 `keyCode==200231`）全部忽略（麦克风短按仍是车机语音）。
- 验证：`:app:testDebugUnitTest --tests com.xiezhicheng.carplay.core.model.SteeringKeyPolicyTest`（键映射/Siri/忽略项/注册键）；实车按键检查见文末清单。无车桥/非 OneOS 时 `VehicleSteeringClient` 自动重试并记日志，不影响其它功能。

### `core/view/home/` —— 首页（状态/文案/映射 + UI）

| 文件 | 职责 |
| --- | --- |
| `HomeUiState.kt` | 页面只读状态：`StatusUi` / `VehicleOverviewUi` / `CarPlayCardUi` / `NavSyncUi` / `MusicUi` |
| `HomeTexts.kt` | 纯格式化（时间/日期/里程/空调/灯光/连接类型/时长），无 Android 依赖 |
| `HomeUiMapper.kt` | `CarSystemInfo + SettingInfo -> HomeUiState`；真实数据优先、缺失输出 `--`，可 JVM 单测 |
| `HomeActions.kt` | 交互接口（连接/设置/媒体控制/授权/电话/Siri），Activity 实现，Compose 只调用 |
| `HomeScreen.kt` | 页面骨架 + 亮/暗 Preview，负责布局与滚动，不持业务状态 |
| `HomeCards.kt` | 顶部状态、车辆概览、CarPlay 卡（未连接/已连接面板）、媒体卡等组合组件 |
| `ForgetDeviceDialog.kt` | 复用失败「忘记设备」确认弹窗：`ForgetDeviceUi` / `ForgetDeviceCallbacks` / `ForgetDeviceOverlay`（480dp 卡片，取消 / 红色「删除并重新连接」） |

### `core/vm/home/` —— 首页 ViewModel

| 文件 | 职责 |
| --- | --- |
| `HomeViewModel.kt` | `combine` 多路 Flow + 每秒 ticker，`stateIn(WhileSubscribed(5s))`；`toggleTheme()` 仅本次会话覆盖（不写 DataStore，`themeOverrideOrNull()` 供设置页透传） |
| `HomeViewModelFactory.kt` | 注入 `CarSystemRepository` 的 Flow、`SettingsRepository`、Actions、媒体授权 Flow |

### `core/view/projection/` —— 投屏页（状态/动作 + UI）

| 文件 | 职责 |
| --- | --- |
| `ProjectionScreen.kt` | `ProjectionUiState(runStatus, screenActive)`、`ProjectionActions`（返回/断开/请求音频焦点/Surface 挂载与销毁/触摸/主流尺寸）、`CarPlayProjectionScreen`（无顶部栏；SurfaceView 渲染 + 16:9 或竖屏等比 letterbox + 触摸归一化转发 + `safeDrawing` 避让）；连接中/失败/未连接面板与「取消连接/返回首页」按钮；已连接未起流 15s 后追加解锁提示 |

### `core/vm/projection/` —— 投屏页 ViewModel

| 文件 | 职责 |
| --- | --- |
| `ProjectionViewModel.kt` | `combine(carPlayStatus, carPlayScreenActive)` → `ProjectionUiState`，`stateIn(WhileSubscribed(5s))`；`ProjectionViewModelFactory` 注入 `CarSystemRepository` |

### `core/view/settings/` —— 设置页（状态/表单 + UI）

| 文件 | 职责 |
| --- | --- |
| `SettingsUi.kt` | `SettingsForm`（可编辑的设备/USB/热点字段）、`SettingsUiState`（加载态、主题/自动夜间、dirty、历史、探测 AP、实际热点、错误/提示、`current`/`pairedDevices`、显示与音频占位选择）、`SettingsCallbacks`（返回/表单变更/保存/还原/刷新探测/断开/连接设备/添加设备/自动重连开关/删除/连接方式/热点频段/自动启动/显示模式/驾驶位/回声消除）、`SettingInfo.toSettingsForm()/toSummary()`、`buildPairedDevices()`、`buildCurrentConnection()` 与文案标签 |
| `SettingsScreen.kt` | 设置页路由：主设置页 ↔ 高级页（`rememberSaveable` + `BackHandler`，同 Activity 内切换） |
| `SettingsMainScreen.kt` | 新设计主设置页：`SettingsHeader`、`CurrentConnectionCard`、`PairedDevicesCard`（设备行/自动重连开关/连接/删除/添加新设备）、`ConnectionHotspotCard`（`SettingsSegment`/`SettingsSwitchRow`）、`DisplayAudioCard`（占位）、`AdvancedEntryCard`、`FooterVersion`；与首页同一 720dp 缩放 + 渐变/光晕 |
| `SettingsAdvancedScreen.kt` | 高级页：设备与热点编辑（`FormField`/`ChipRow`）、当前热点信息、历史连接记录、`还原修改/保存修改` |
| `SettingsIcons.kt` | 设置页自定义矢量图标：`Trash` / `Lock` / `Plus` / `ChevronLeft` / `Unlink` / `Check` |

### `core/vm/settings/` —— 设置页 ViewModel

| 文件 | 职责 |
| --- | --- |
| `SettingsViewModel.kt` | 读取 `settingInfoFlow`（表单/原始值/历史/主题 + 探测 AP/实际热点）、`carSystemFlow`（autoNight）与 `carPlayStatusFlow`（当前连接）；`onFormChange` / `onReset` / `refreshProbe` / `save`（校验→只写设备/热点字段→提示）；`onTransportChange` / `onHotspotBandChange` / `onAutoStartChange` / `onToggleAutoReconnect` / `onRemoveDevice`；显示与音频占位选择仅内存态；`SettingsViewModelFactory` 支持会话主题覆盖 |

### `core/view/design/` —— 设计系统

文件 `Color.kt` / `Type.kt` / `Theme.kt` / `AppIcons.kt` / `HomeIcon.kt` + `components/`（`HomeCard`、`HomeButtons`、`StatItem`、`Badges`、`Progress`、`SettingsComponents`）。约定：

1. 强调色只有一个（日夜各一档）；其他颜色只做层级/描边；
2. 夜间模式是同一色相降明度，不换色相；
3. 白天用弥散阴影分层，夜间用 1px 描边 + 极淡冷光分层；
4. 关闭 `dynamicColor`（固定品牌视觉，不被壁纸染色）；
5. 组件不读 `R`，文案由调用方传入；图标为手写 `ImageVector`，不依赖图片资源。

### `res/` 与 Manifest

- 三个 Activity：`.app.HomeActivity`（launcher，`exported=true`）、`.app.SettingsActivity`（`exported=false`，`windowSoftInputMode=adjustResize`）、`.app.CarPlayProjectionActivity`（`exported=false`）；
- `Application` 指向 `.app.CarPlayGeelyApp`；
- 已声明的权限：`ACCESS_COARSE_LOCATION`、`ACCESS_FINE_LOCATION`；
- 已声明服务：`.core.data.system.MediaNotificationListenerService`（`BIND_NOTIFICATION_LISTENER_SERVICE`，仅用于申请通知使用权，`exported=true` 但受系统权限保护）；
- 主题 `Theme.CarPlayGeely` 继承 `android:Theme.Material.Light.NoActionBar`，Compose 内主题由 `CarPlayGeelyTheme` 决定。

---

## 数据流

```
             Android 系统 API            CarPlay 协议栈             车辆私有桥
                    │                         │                       │
        AndroidSystemSource        CarPlayProtocolSource      VehicleBridgeSource
                    └──────────────┬──────────┴───────────────────────┘
                                   ▼
                  MutableStateFlow<CarSystemInfo>（仅内存）
                                   │
                     ViewModel（待建）→ StateFlow<UiState>
                                   ▼
                        Compose Screen（collectAsStateWithLifecycle）

  用户配置（主题/WiFi/上次手机/渲染区域/连接历史）
        SettingsRepository（DataStore）──Flow<SettingInfo>──► ViewModel ──► Screen

  连接成功：HomeActivity.commitPendingConfig() ──► saveSettingInfo(saved) + appendConnectionHistory(saved.toConnectionHistoryEntry())
  设置页：读取 connectionHistory / AppHotspotProbe / AppCarPlayHotspot.lastCredentials；保存时只写设备与热点字段
```

单向数据流：`数据源 → Repository/ViewModel → StateFlow → Screen`。Screen 不直接读系统、不写磁盘；Compose 里不持有可变状态。

---

## 构建与运行

环境：JDK 21 + Android SDK 37 + Android Studio（或命令行）。

```powershell
# 编译
.\gradlew.bat :vehicle-api:assembleDebug :vehicle-bridge:assembleDebug :app:assembleDebug

# 静态检查
.\gradlew.bat :app:lintDebug

# 单元测试
.\gradlew.bat :app:testDebugUnitTest

# 安装到车机/模拟器（KX11 竖屏 1440x1920）
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.xiezhicheng.carplay/.app.HomeActivity
```

Release 构建已开启 R8（`optimization { enable = true }`，`packageScope = androidx/kotlin/kotlinx`）。

### 媒体信息（通知使用权）

车机上其他音乐 App 的歌名/歌手通过 MediaSession 读取，需要先授予“通知使用权”：

1. App 内点击“授予通知使用权”（`AndroidSystemSource.openMediaSessionAccessSettings()`）；或
2. 系统设置 → 通知与状态栏 → 通知使用权 → 勾选“CarPlay-Geely 媒体信息”；或
3. 调试时用命令：

```powershell
# 授予通知使用权（组件名可用 `adb shell dumpsys package com.xiezhicheng.carplay | findstr MediaNotificationListenerService` 确认）
adb shell cmd notification allow_listener com.xiezhicheng.carplay/com.xiezhicheng.carplay.core.data.system.MediaNotificationListenerService

# 确认车机上的活跃媒体会话（歌名/包名/播放状态都会打印）
adb shell dumpsys media_session | findstr /i "package= state="
```

未授权时 `AndroidSystemSource` 会降级为 A2DP Sink 广播（只有“播放中/未播放”，没有歌名），不会 crash。

读取到的字段（见 `BluetoothMediaInfo` / `MusicUi`）：

- 标题 / 歌手 / 专辑：`MediaMetadata.METADATA_KEY_DISPLAY_TITLE / DISPLAY_SUBTITLE / ALBUM`；
- 播放状态与可操作项：`PlaybackState.state`、`actions`（播放/暂停、上一首/下一首、拖动进度）；
- 进度 / 时长 / 倍速：`PlaybackState.position`、`METADATA_KEY_DURATION`、`PlaybackState.playbackSpeed`；
  两次状态回调之间 `HomeUiMapper` 按倍速插值，进度条不会卡住；
- 音量：`AudioManager.STREAM_MUSIC` 当前百分比，拖动音量条直接改系统媒体音量。

车机上常见播放器（QQ 音乐、小米音乐、网易云）都通过 MediaSession 暴露上述信息；小米 MIUI 还需在“应用信息 → 自启动/后台弹出界面”允许 CarPlay-Geely，否则进程被冻结后不再收到会话回调。

---

## 机检命令

架构边界不靠 review，靠命令（输出应为空）：

```powershell
# 1. core/model 必须零 Android 依赖
Select-String -Path "app\src\main\java\com\xiezhicheng\carplay\core\model\*.kt" `
  -Pattern "^import android|^import androidx|R\.string"

# 2. core/data/store 不许碰 R / view / system
Select-String -Path "app\src\main\java\com\xiezhicheng\carplay\core\data\store\*.kt" `
  -Pattern "R\.string|core\.view|core\.data\.system"

# 3. core/data/system 不许反向依赖 store / view
Select-String -Path "app\src\main\java\com\xiezhicheng\carplay\core\data\system\*.kt" `
  -Pattern "core\.data\.store|core\.view|R\.string"
```

---

## 跨包约定

- **文案与图标**：`core/model` 只存 key；key → 文案（`stringResource`）/图标（`ImageVector`）的映射放在 `feature/<x>/XText.kt`。数据层不 import `R`。
- **命名**：内存版实现叫 `Fake*`，不叫 `Mock*`（`Mock` 在测试语境里指交互桩）。
- **状态**：`StateFlow` 单向；Composable 用 `collectAsStateWithLifecycle()`；ViewModel 不持有 Composable。
- **不新增的包**：`core/common`、`core/util`、`core/extensions`（杂物间）；`domain/`（暂不需要独立业务规则层）；`di/`（不用 Hilt）；`data/local` + `data/remote`（只有一个数据源）。
- **不在 View 层写业务判断**：例如"连上了该显示什么"属于 ViewModel/UiState，不属于 `core/data/system`。

---

## CarPlay 接入（进行中，`2026-12-15` 起）

当前进度（2026-12-18）：首页 CarPlay 左侧导航卡片接入 iAP2 路线指引（0x5201 转向/距离/道路、0x5202 剩余距离/时间/ETA、0x5204 车道箭头），xcertplay 本地补丁 `c5a5575` 经 subtree 同步到 `engine/`（merge `15a763b`）。无线 CarPlay 的 mainBuffered（103）缓冲音频本地补丁 `75d0d61` 已在 `engine/`（merge `3529cd2`）；待 iPhone 重连后验证车机音频输出。

2026-12-15：`engine` 模块（xcertplay `shared` 的 subtree）已接入；**无线 CarPlay 已在 Redmi K40（Android 13）+ iPhone 上跑通到「投屏中」**——本地离线 MFi 身份通过 iAP2 MFi 认证，iPhone 加入车机热点并完成 AirPlay `/pair-setup`、`/pair-verify`，iAP2 隧道的 NowPlaying 正常推送。

- **离线 MFi 身份（无硬件路线，参考 DiPlay）**：`app/src/main/assets/offline-mfi/{identity.pk8,certificate.p7b}` 是本地测试凭据（`*.pk8`/`*.p7b`/`offline-mfi/` 已 gitignore，不入库）；`OfflineMfiIdentity.install(context)` 把它们复制到 `noBackupFilesDir/offline-mfi` 并经 `FileProvider`（`offline_mfi_paths.xml`）以 `content://` 暴露给引擎的 `MfiTarget.LOCAL_FILES`。证书/私钥 7 天过期，过期后需重新生成。
- **配置来源**：统一用 `SettingInfo.carPlayEngine` / `carPlayIdentity`（`core/model/SettingInfo.kt`）和 `SettingsRepository`（DataStore）。缺少配置时直接在 `SettingInfo`/`CarPlayEngineSettings` 加字段并补 `SettingsRepository` 的读写键即可。
  - 引擎参数：`transport`（WIRED/WIRELESS）、`mfiMode`（USB_CH341/I2C/REMOTE/LOCAL_FILES + 对应参数）、`hostMac`、`linkLocal`、`deviceName`、`label`、`fps`、`hevc`、`rightHandDrive`、无线热点（`hotspotMode`/`hotspotSsid`/`hotspotPassword`/`hotspotBand`/`hotspotChannel`/`hotspotSecurity`）等。
  - 身份与配对：`carPlayIdentity` 保存 Ed25519 身份（Base64）、pairings 映射与 Lockdown 配对记录；首次连接时自动生成并回写。
  - 映射：`core/data/system/CarPlayConfigMapper.kt`（纯函数 `build(...)` 便于测试）把设置转换为 `CarPlayRuntimeConfig` + `AirPlayConfig` + `AirPlayIdentity`；非法/缺省值回退默认（hostMac、linkLocal、MANUAL 热点参数、MFi 选项等）。无线模式必须选 `LOCAL_FILES` + 离线身份；系统 `LOCAL` 目标不存在于当前引擎。
  - 兼容迁移：旧默认（WIRED/USB_CH341/WIFI_P2P）在首次启动时由 `SettingsRepository.migrateToOfflineWirelessIfNeeded()` 一次性迁移为 `WIRELESS/LOCAL_FILES/LOCAL_ONLY_HOTSPOT`（标记 `cp_offline_wireless_migrated`）。
- **连接流程（2026-12-15 更新：USB 探测 → 热点探测/复用/自建 → 手动兜底）**：点「连接」：
  1. **探测 USB**：`UsbManager.deviceList` 中只认 Apple 设备（`vendorId == 0x05AC`），判定为有线并 `beginConnect(transport=WIRED)`；其他 USB（行车记录仪等）忽略，继续走无线流程。
  2. **探测本机热点**：`AppHotspotProbe.probe()` 查找处于开启状态的 AP 网卡（`ap*`/`softap*`/`wifiap*`，`isUp && !isLoopback`，带 site-local IPv4）：
     - 有 AP 网卡且上次成功保存的模式为「复用本机热点（`MANUAL`）」、SSID 与密码可用（密码 8–63 位或开放热点）→ 复用该热点，使用上次记住的 SSID/密码/频段/安全类型（写 `hotspotInterfaceName`）；
     - 无 AP 网卡且上次模式为自建热点（`LOCAL_ONLY_HOTSPOT`）→ 重新自建本地热点（`AppCarPlayHotspot` 启动 `LocalOnlyHotspot` 并读回实际 SSID/密码/频段/信道/安全类型）；**自建热点不读取、不保存热点信息，每次连接都重新创建**（`ConnectionPlan.selfBuild`）；
     - 注：Android 不向第三方 App 开放读取系统热点密码，复用热点时需要上次保存的 SSID/密码；读不到则走第 3 步手填。
  3. **手动配置兜底**：任何一步无法直接复用/自建（无 AP 且无法自建、或热点信息缺失）时，弹连接向导第 2 步让用户填写热点 SSID、密码、网卡名称（如 `ap0`）与网卡编码（非必填），第 1 步选择已配对 iPhone（显示已连接/未连接，预选上次手机）。
  - **保存与复用（`ConnectionPlan`，纯 Kotlin 可单测）**：只有在连接成功（`carPlayStatus == connected`）时才把本次配置写入 DataStore；连接失败/出错则回滚到连接前快照。
    - 设备信息：始终保存本次连接的蓝牙手机（名称/MAC）与 USB 信息（`bluetoothDeviceInfo` / `usbDeviceInfo`）。
    - 自建热点：`ConnectionPlan.forPersistence` 清空 `hotspotSsid/hotspotPassword/hotspotBand/hotspotChannel/hotspotSecurity/hotspotInterfaceName/hotspotInterfaceCode`，只保留 `transport=WIRELESS` 与 `hotspotMode=LOCAL_ONLY_HOTSPOT`——**不保存热点信息，下次连接重新创建**；系统实际分配的 SSID/密码仅写入本次历史快照（`engineWithActualHotspot`）。
    - 复用本机热点 / 用户手填：保存本次使用的 SSID、密码、频段、安全类型、AP 网卡名称/编码（`ConnectionPlan.manual`）；下次点击「连接」时，若上次手机已连接且本机 AP 仍在运行 → 直接用上次记住的 SSID/密码复用（`ConnectionPlan.reuse`）；若 AP 在但手机未连接/SSID 或密码缺失 → 向导预填上次 SSID/密码让用户确认或修改；手填内容成功后同样被记住，下次自动沿用。
   - **复用失败回退（忘记设备）**：复用上次保存的热点/手机配置连接失败并回滚后，弹「删除无法复用的配置？」确认窗（显示手机 / 热点 / 方式与失败原因；自建热点信息本就不保存，该窗只清手机/USB/配对，下次仍重新创建热点）：
     - 「取消」：保留已保存配置与配对，用户可稍后重试（如先连 iPhone 蓝牙再点连接）；
     - 「删除并重新连接」：`SettingInfo.forgetSavedDevice()` 清空手机 / USB / 热点字段与配对记录（保留 MFi 身份密钥、主题、主机 MAC 等引擎参数），随后自动重新走「连接」探测，从选手机/热点配置开始。
     - 调试入口：`adb shell am start -n com.xiezhicheng.carplay/.app.HomeActivity --ez showForget true` 预览确认弹窗。
  - `CarPlayProtocolSource` 负责 `CarPlayController` 生命周期；无线连接前会等 iPhone 蓝牙连上（最长 60s，期间不启动热点，超时提示并清理热点）。无已配对设备时仍走配对引导（开启 2 分钟可发现 + 跳系统蓝牙设置）。
- **设备接入自动拉起 + 自动连接 + 连接页 loading（2026-12-15）**：
  - 监听：`DeviceConnectionReceiver`（Manifest 注册，`AndroidManifest.xml`）接收蓝牙 `BluetoothDevice.ACTION_ACL_CONNECTED`（仅 `majorDeviceClass == PHONE`，Android 12+ 需 `BLUETOOTH_CONNECT`，未授权则忽略）与 `UsbManager.ACTION_USB_DEVICE_ATTACHED`（仅 Apple `vendorId=0x05AC`）；收到后带设备信息拉起 `HomeActivity`（`ACTION_DEVICE_CONNECTED`）。
  - 拉起首页：`HomeActivity` 在 `onCreate`/`onNewIntent`/`onResume` 读取 `pendingConnectedDevice` 并去重（同设备 2.5s 内只处理一次；会与 `USB_DEVICE_ATTACHED` Activity 隐式拉起并存，重复事件被忽略）；**正在连接或已连接时忽略新事件**，不打断会话。
  - 历史判定：`ConnectedDeviceHistory.isHistorical(device, connectionHistory, SettingInfo)`——无线按蓝牙 MAC 匹配历史记录或已保存 `bluetoothDeviceInfo`；有线按 USB VID/PID（序列号非空时需一致）匹配历史或已保存 `usbDeviceInfo`。**新设备（未在历史中）只拉起首页，不自动连接**。
  - 历史设备自动连接：无线 → 先检查权限、蓝牙适配器，按 MAC/名称找已配对设备，`ConnectionPlan.auto(engine, existingAp?.name)`（有 AP 且保存为复用热点则复用，否则自建热点）；有线 → `beginConnect(engine.copy(transport=WIRED), usb=..., auto=true)`（不传 `btDevice`，避免两个设备同时走两条路线）。`beginConnect` 立即打开 `CarPlayProjectionActivity`（`projectionAutoOpened=true`），用户在连接页看到 loading/进度，无需等待连接成功；失败时回滚配置，回首页/返回。
  - 连接页 loading（`ProjectionScreen`）：`connecting && !connected` 时展示深色连接页：旋转圆环 + 渐变进度条（`connectProgress`）+ 三步进度（`connectSteps`：连接手机 / 建立 CarPlay 会话 / 显示 CarPlay 画面）+ 阶段文案（`connectStageLabel`，来自 `CarPlayProtocolSource` 的 `stage`：等待蓝牙/创建热点/等待 iPhone/建立会话）+ 当前连接设备名 + 「查看连接步骤」展开列表；失败时展示错误原因与「返回首页」；连接成功后自动切换投屏 Surface。手动点「连接」同样先进入该页。
  - 调试：`adb shell am start -n com.xiezhicheng.carplay/.app.HomeActivity --ez demo true`；模拟设备接入可用 `adb shell am broadcast -a android.bluetooth.device.action.ACL_CONNECTED ...`（需系统权限）或直接 `adb shell am start -n com.xiezhicheng.carplay/.app.HomeActivity --ez ...`（设备 extras 由 Receiver 构造）；`--ez openProjection true` 可预览投屏页。
- **热点由 app 自建（engine 0 改动）**：`core/data/system/AppCarPlayHotspot.kt` 用 `WifiManager.startLocalOnlyHotspot` 启动系统热点并读回实际 SSID/密码/频段/信道/安全类型（系统分配，app 不能指定 SSID/密码）；启动前持有 `WifiManager.MulticastLock`（tag `carplay-app-hotspot-mdns`，`CHANGE_WIFI_MULTICAST_STATE`）保证 Bonjour/mDNS 组播收包，`stop()` 时释放并清空 `lastCredentials`（停止后「本次实际热点」失效）；随后 `CarPlayConfigMapper` 把引擎映射为 `WirelessHotspotMode.MANUAL`（`ManualHotspotManager` 只附着已运行热点，不创建热点），`engine` 模块保持与 upstream `4629dd1` 完全一致。MIUI 下 AP 接口为 `ap0`、`dummy0` 带 link-local 且先于 `ap0` 存在——`ManualHotspotManager.findLocalHotspotInterface()` 按 `ap*`/softap 优先并在 `isUsableInterface` 排除 `dummy*`/primary，IPv4 host 即返回。
- **当前行为（已验证）**：手机 02:34 点「连接」→ 日志 `hotspot backend=LocalOnlyHotspot iface=ap0 host=192.168.110.103` → `airplay connection accepted from /192.168.110.96` → pair-setup/pair-verify → 首页显示「CarPlay • 投屏中」「断开连接」。改为 app 自建热点后（13:41）日志显示 `hotspot backend=Manual hotspot iface=ap0 host=192.168.110.103`、`airplay listener attached advertised=192.168.110.103 port=7000`、`Bonjour services started`；RFCOMM 连接要求 iPhone 当前已连上车机蓝牙（`directlyConnected=1`），iPhone 未连接蓝牙时日志为 `wireless RFCOMM attempt=1/1 ... failed`（`directlyConnected=0`）——需先在 iPhone 蓝牙里连上车机再点「连接」；app 点「连接」后会先等 iPhone 蓝牙连上（最长 60s，期间不启动热点），超时会报错提示并清理热点，可直接重试。**尚未做**：视频/音频/触控渲染（当前 `NoOpMediaSink`）、手机名/电量/会话统计等卡片数据、断开重连与失败提示细化。
- **连接历史与设置页（2026-12-15）**：`SettingInfo.connectionHistory` 按设备只保留**最后一次**成功连接（设备/蓝牙 MAC/USB/热点模式·SSID·密码·频段·信道·安全/网卡/时间 + `hotspotNameUserFilled` 标记热点名称/密码是否用户手填）；`HomeActivity.commitPendingConfig()` 成功后写入（自建热点的历史快照保留系统实际分配的 SSID/密码，标系统分配；落盘配置不保存自建热点信息）、`forgetSavedDevice()` 保留；设置页（`SettingsActivity`）已按新设计稿改版：主页面展示「当前连接 / 已配对设备（自动重连、删除、连接、添加新设备）/ 连接与热点配置 / 显示与音频（占位）/ 高级调试与硬件参数」；历史连接记录（「（用户手填）」/「（系统分配）」标识）、当前 `AppHotspotProbe`/`AppCarPlayHotspot` 探测结果（已保存热点注明「用户手填」或「自建热点 · 每次重新创建」）、设备与热点编辑（保存后下次连接生效，不打断当前会话；自建热点模式隐藏热点字段）已移至「高级调试与硬件参数」页。调试：`--ez seedHistory true` / `--ez clearHistory true`。
- **CarPlay 实时投屏已接通（2026-12-15 起）**：`AndroidMediaSink`（SurfaceView 渲染 + AudioTrack 输出）替换 `NoOpMediaSink`；连接成功后全屏显示 iPhone 画面（`ProjectionScreen` 等比 letterbox；连接页 loading/进度/步骤，连接态无顶栏、BACK 回首页）；触控 `MotionEvent → CarPlayTouchMapper → onTouch → AirPlaySession.sendTouch`（2 指 HID，与引擎 `AirPlayHid.TOUCH_CONTACTS=2` 一致）；方向盘媒体键/Siri 经 `SteeringKeySource` 订阅；`CarPlayProtocolSource.sessionListener` 回填手机名/型号/MAC、会话开始时间、画面分辨率；无线/有线流程均已真机验证通过。
- **首页媒体卡与连接态（2026-12-16）**：连接 CarPlay 后优先绑定本 App 的 `CarPlayMediaSessionService`（`fromCarPlay=true`）作为媒体来源：iPhone 播放时显示歌曲/歌手/专辑/封面/进度，播放/暂停/上一首/下一首/拖动进度通过 MediaSession transport 回传 iPhone；无歌词时歌词区用「专辑 · xxx / iPhone · CarPlay 音频 / 正在播放」兜底；无真实媒体时显示「暂无媒体」（不再用演示歌曲占位，避免假播放按钮）；CarPlay 卡连接态显示手机名/连接方式/会话时长/画面分辨率/电量（若有），点击手机信息区域或三块信息 tile 直接跳投屏页。
- **无线自动连接保护（2026-12-16）**：`HomeActivity.maybeAutoStartCarPlay()` 对无线历史设备先检查 iPhone 当前是否已连上本机蓝牙（`isPhoneConnected`，与引擎 `isIphoneBluetoothConnected` 同口径：HEADSET/A2DP 已连接或 `isConnected`）；未连接时不自动发起连接，留在首页（避免一启动就停在「等待 iPhone 蓝牙连接」页）；真车开机 iPhone 自动回连车机蓝牙后仍由 `ACL_CONNECTED` 广播触发自动连接。投屏连接页在 `WAITING_BLUETOOTH` 阶段追加提示「请在 iPhone 的「设置 → 蓝牙」里连接本机；连上后会自动继续。」。iPhone 蓝牙断开时无线会话会以 `iAP2 link ended` 结束，属正常断开路径，需重新连上蓝牙后再点「连接」。
- **历史设备直连与排序（2026-12-16）**：蓝牙已连接的手机中存在历史设备时，点首页「连接」**直接**按设置页「已配对设备」顺序选第一台已连蓝牙的历史设备连接（`pickConnectedHistoryDevice`，用该设备历史快照的热点配置 `toEngineConfig` + `ConnectionPlan.auto`），不再弹出「选择手机 / 确认热点信息」向导；多台历史设备同时连上本机蓝牙时按设置中的顺序取第一台；无已连历史设备时才走原向导（预选上次手机）。设置页「已配对设备」行新增上移/下移箭头（`SettingsCallbacks.onMoveDevice` → `SettingsRepository.moveHistoryDevice`，首行禁上移/末行禁下移、越界收敛；自动重连开关与「连接」按钮保留），顺序持久化在 `connectionHistory` 列表顺序；连接成功时同设备历史**原位更新**（`upsertConnectionHistory`，不置顶、不打乱用户排序），会话结束（断开/失败）时把最后断开 CarPlay 的设备**置顶**（`promoteHistoryDevice`，`lastSessionDeviceKey` 在 `beginConnect` 时记录）。单测 `ConnectionHistoryTest` 新增 pick-by-order / move 边界 / promote / upsert / toEngineConfig 用例。
- **下一步（D1）**：实车验证 USB 有线与实车按键/触控；真实歌词按开放平台接口单独排期；补齐 3 指手势所需的多点 HID（当前 2 指）；iPhone 播放中（封面/控制按钮/上下一曲）与投屏触控需 iPhone 保持连接本机蓝牙后真机复验。

## 路线图：CarPlay 实时接入（2026-12-14 起）

> 目标：**明天开始接入 CarPlay 实时投屏**，先走 USB 有线最小闭环，再补无线、音频、触控与首页联动。
> 协议栈不拷贝源码，从 xcertplay 的 `:engine` 以 AAR 接入（构建命令见「与 xcertplay 的关系」）。

### D1（2026-12-14）：USB 有线实时投屏最小闭环

1. `:engine` 已以源码模块（git subtree）接入并 `implementation(project(":engine"))`，无需 AAR；先跑 `:engine:assembleDebug` 与 `:engine:testDebugUnitTest` 确认协议栈就绪；
2. 新建 `core/data/protocol/CarPlayProtocolSource` 接口 + `XcertplayCarPlaySource` 实现：暴露连接状态、视频帧、音频格式、触控/按键事件；
3. 首页 CarPlay 卡接真实状态（未连接/连接中/已连接/失败），「连接」按钮走 USB 会话启动；
4. 新增 `core/view/carplay/CarPlaySurfaceActivity`：全屏 `SurfaceView` 渲染 engine 解码帧，返回键回首页；
5. 音频走 `AudioTrack`（48kHz/16bit/立体声），申请音频焦点；
6. D1 验收：iPhone 插 USB → 首页显示「已连接」→ 进入投屏画面 ≥30fps → 车机出声 → 触控可用 → 拔线回首页并能重连。

### 阶段计划

| 阶段 | 时间 | 内容 | 验收标准 |
|---|---|---|---|
| P0 | D1 | engine AAR、协议源、首页状态、USB 会话启动 | 见 D1 验收 |
| P1 | D2 | 视频渲染：H.264/HEVC、分辨率/DPI 自适应、Surface 生命周期、旋转重建 | 1080p60 稳定 ≥30fps，无花屏/绿屏 |
| P2 | D3 | 音频输出与触控回传：AudioTrack、音频焦点/duck、多指触控坐标映射 | 音画同步；点击/滑动与手机一致 |
| P3 | D4 | 无线 CarPlay：蓝牙配对 + iAP2 握手 + Wi-Fi Direct/热点、自动重连 | 无线连接成功率 ≥90%，断连自动恢复 |
| P4 | D5 | 首页联动：CarPlay 媒体接管音乐卡、导航预览（剩余距离/下个路口）、会话时长/电量 | 卡片数据与车机状态实时一致 |
| P5 | D6 | 稳定性：来电打断、息屏/后台、崩溃恢复、冷启动 ≤2s | 连续 2 小时压力测试无崩溃/黑屏 |
| P6 | D7 | 实车回归：KX11 / 博越L，竖屏 1440×1920、昼夜、温升与功耗 | 实车验收清单全绿 |

### 技术方案要点

- **接口隔离**：UI/ViewModel 只依赖 `CarPlayProtocolSource`；`XcertplayCarPlaySource` 是唯一允许 import engine 的地方。
- **渲染**：engine 将解码帧写入 `Surface`（`SurfaceView`），Activity 全屏、`setKeepScreenOn`、`hideSystemBars`；配置变化/旋转重建 Surface。
- **音频**：`AudioTrack` 输出 PCM；收到导航播报请求时降低 CarPlay 音量（duck），结束恢复；音频路由（扬声器/蓝牙/头枕）后续在设置页提供。
- **触控**：`MotionEvent` 按视频分辨率/显示区域缩放后交给 engine（`TouchInjector`），支持单指/多指与长按。
- **复用**：`CarPlayController`、视频解码/覆盖层、`CarPlayMediaKeys`、方向盘按键服务等来自 engine/DiPlay，不复制源码。
- **权限**：USB Host/设备权限、麦克风（Siri）、通知使用权（媒体元数据）；首次插入 USB 需允许。

### 风险与回退

- **证书/MFi**：AirPlay 证书随 AAR/`assets` 携带，签名校验失败会握手失败；回退方案：沿用 DiPlay 的证书与 `EngineBootstrap` 初始化。
- **车机 USB**：KX11 部分口仅充电；需要开启 USB 调试/文件传输或换数据口，首次插入必须允许 USB 权限弹窗。
- **性能**：软解 1080p60 HEVC 可能掉帧，回退 H.264 或降分辨率；后续可评估硬件解码。
- **音频路由**：部分车机默认走蓝牙/外置功放，需增加输出通道设置。
- **后台限制**：车机/手机厂商省电策略会杀服务，需引导加入白名单并做断线重连。

### D8+ 后续

- 无线 CarPlay 完整链路、副驾屏/仪表投送、方向盘按键映射、设置页接入 CarPlay 项、诊断日志与一键上报；歌词按开放平台接口单独排期。

---

## 与 xcertplay 的关系

**当前（阶段一）：`engine/` 通过 git subtree 从 [shilapi/xcertplay](https://github.com/shilapi/xcertplay) 的 `:shared` 同步。**

- 上游基线：`xcertplay` 1.4.2（`master`，commit `1298fb3`），拆分后的 subtree 分支为 `shared-for-engine`（`3e65513`），首次接入为 squash commit `fed394c` / merge `4629dd1`。2026-12-17 在 xcertplay 本地提交 `75d0d61` 补上无线 CarPlay 的 `mainBuffered`（103 缓冲音频），经 `shared-for-engine-buffered`（`ed5ee8c`）subtree pull 为 merge `3529cd2`；详见 `docs/dev/SUBTREE.md`。
- `:engine` 保留上游包名（`com.shilapi.xcertplay.*`）与源目录；本地只做构建文件/依赖适配（`engine/build.gradle` 使用 `libs.*`，对应别名补在 `gradle/libs.versions.toml`：`androidx-app`、`androidx-media3-*`、`bouncycastle`、`concentus`）。
- **0 改动守卫**：`engine/` 必须与 `engine-upstream.lock` 记录的 subtree 基线一致；`./gradlew verifyEngineUntouched` 校验，并在 `:app` / `:engine` 等模块 `preBuild` 前自动执行（引擎有任何本地改动会直接让构建失败并列出文件）。
- 同步命令、冲突策略与升级步骤见 [`docs/dev/SUBTREE.md`](docs/dev/SUBTREE.md)。
- `:engine` 的 manifest 会合并权限与 3 个 service（`MyCarAppService`、`CarPlayVpnService`、`CarPlayMediaSessionService`）；`vehicle-api`/`vehicle-bridge` 从 Diplay-Geely 迁入，与 engine 无源码依赖。

**将来（可选）：AAR 形式发布。** 若需要以二进制形式给其他产品复用，可在 xcertplay 侧 `publishToMavenLocal` 后改为 `mavenLocal()` + 依赖坐标；本仓库当前采用源码模块，便于直接调试与同步。

---

## 待确认 / 实车验证清单

> 目标场景：**没连手机时，也能在车机上显示当前音乐信息**（歌名/歌手/播放状态）。
> 下面按依赖顺序列出待实车确认项，验证结果直接勾选并在括号里补车机型号/系统版本。

### 媒体信息（未连手机时显示车机音乐）

- [ ] **1. 车机播放器是否暴露 MediaSession**（决定能否显示歌名）
  1. 车机连蓝牙音乐或打开本地播放器，开始播放；
  2. 执行：`adb shell dumpsys media_session | findstr /i "package= state="`
  3. 预期：能看到音乐 App 的 `package=com.xxx` 和 `state=PLAYING`。有 → 本项目的 MediaSession 方案可用；输出为空/没有 `PLAYING` → 该播放器未注册 MediaSession，只能显示播放状态，歌名需车机厂商广播或私有接口（后续 `VehicleBridgeSource`）。
- [ ] **2. 车机是否允许第三方 App 获取“通知使用权”**
  - 设置里是否有「通知与状态栏 → 通知使用权」入口；
  - 勾选后执行：`adb shell settings get secure enabled_notification_listeners`，确认包含 `com.xiezhicheng.carplay/...MediaNotificationListenerService`。
  - 部分车机阉割该设置页；若无法授权，需要系统签名 `MEDIA_CONTENT_CONTROL` 或厂商方案。
- [ ] **3. 未授权时 A2DP 兜底是否正常**
  - 播放/暂停蓝牙音乐，界面播放状态应跟随变化（没有歌名，只有“播放中/已暂停/未播放”）。
- [ ] **4. 导航语音防抖**
  - 播放中触发导航播报，歌名应保持原曲目，不闪 “--”。
- [ ] **5. CarPlay 场景覆盖**
  - 连上 CarPlay 后，iAP2 元数据应覆盖 `bluetoothMediaInfo`（待 `CarPlayProtocolSource` 接入后验证）。

> 实车 ADB 前置：车机开启开发者选项/USB 调试（或无线调试），`adb devices` 能看到设备；若车机无法开 ADB，可在 App 内加一个临时诊断页展示 `dumpsys` 同等信息。

### 方向盘按键（Geely 实车验证）

- [ ] **1. 车桥已安装并授权**：`adb shell dumpsys package com.geely.desktop.vehicle.bridge | findstr versionName` 确认 `0.2.22.5`+；App 与车桥同一签名（`assertCaller` 白名单）。
- [ ] **2. 按键注册**：连上 CarPlay 后 `adb logcat -s SteeringKeySource GD-Bridge-Steering` 应出现 `steering keys registered: 200085, 200087, 200088, 200231 intercept=false`；车桥侧出现 `steering registered keys=... result=...`（无 OneOS 输入服务时会失败重试，属预期）。
- [ ] **3. 短按媒体键**：播放/暂停、下一曲、上一曲应控制 iPhone 正在播放的 CarPlay 音频；日志 `steering key=... -> media=3/4/5 sent=true`。
- [ ] **4. 麦克风键长按**：应唤起 Siri；日志 `steering key=200231 action=3 -> siri sent=true`；若 HiCar 抢答，先 `adb shell pm disable-user --user 0 com.geely.hicar` 再试。短按仍是车机语音（不会出现 Siri 日志，属预期）。
- [ ] **5. 会话结束即释放**：断开 CarPlay 后日志 `steering keys released`，按键回到车机原有行为。
- [ ] **6. 非 Geely / 未装车桥**：`SteeringKeySource` 只记失败日志、无崩溃，首页/CarPlay 其它功能正常。

### 架构/其它

- [ ] `AndroidSystemSource` / `CarPlayProtocolSource` / `VehicleBridgeSource` 是否收拢到 `core/system/`（当前以 `core/data/system/` 为准）。
- [ ] `HomeActivity` 媒体信息联调页在 `feature/home` 落地时替换。### 首页布局（顶部信息进卡 + 等高卡片 + 渐变底）

- 车机顶部系统状态栏可见，因此首页不再单独画时间栏：时间、日期、位置、天气、主题开关放进「车辆信息」卡片的头部。
- 背景用代码绘制（`drawBehind`）：竖向渐变 + 右上一个蓝色光晕 + 左下弱光晕，不依赖图片。
- 时间行与设计一致：`时间  星期日 · 12月13日   📍宁波 ☁多云 10℃   [白天/夜间]`，全部在同一行。
- 音乐卡内容居中：标题/歌手/歌词行居中，进度条与时间左右对齐，播放控制与音量条整体居中（音量滑条固定 112dp）。
- 车辆卡按内容高度；CarPlay 卡与音乐卡各占剩余高度的一半（`Modifier.weight(1f)` + `HomeCard(fillHeight = true)`），两卡始终等高，无数据时也保留高度。
- 页面不滚动：`safeDrawingPadding()` 保证状态栏/导航栏区域不被遮挡；页面内边距 22dp/10dp，卡片间距 10dp，卡内边距 20dp/12dp。
- 歌词行来自 `BluetoothMediaInfo.lyrics`（部分车机播放器提供，缺失则不显示），演示数据带两行示例。
- 封面与音量：封面从 `MediaMetadata` 的 `ALBUM_ART`/`ART`/`DISPLAY_ICON` 取图并压缩为 PNG 字节（`artworkBytes`），卡片用 `BitmapFactory` 解码显示、无图回退渐变音符；音量拖动调用 `AudioManager.setStreamVolume(STREAM_MUSIC, …)`，需要清单声明 `android.permission.MODIFY_AUDIO_SETTINGS`。
- 歌词来源限制：`MediaSession` 不标准提供歌词（多数播放器放在私有通道或通知大文本），当前无可靠来源时隐藏歌词区；接入 QQ/网易开放平台歌词接口需要账号与鉴权。
- debug 包默认注入演示数据便于联调；`adb shell am start -n com.xiezhicheng.carplay/.app.HomeActivity --ez demo false` 可关闭演示数据。



### 首页视觉与间距（按设计稿校准）

- 顶部信息条并入第一张卡：时间/日期（系统时钟，每秒刷新）、城市/天气（无信号时隐藏）、主题切换。
- 三张卡：车辆信息（六宫格）、CarPlay（导航同步 + 手机/传输方式）、音乐；后两张用 `weight(1f)` 等高，车辆卡按内容高度。
- 页面留白：左右 30dp、顶部 24dp、底部 40dp，卡片间距 18dp；车辆卡内边距 24/16dp，统计行高 74dp。
- 音乐卡：`HomeCard(padding=24/20)` + 居中 `Box`，封面 188dp（随 `fillMaxHeight` 约束），播放 42dp 蓝圆、上一首/下一首/音量 36dp 无底色图标；音量默认收起，点击图标展开 2dp 细滑条（8dp 圆点）。
- 截图对照：`docs/assets/home-dark.png`、`docs/assets/home-light.png`。

