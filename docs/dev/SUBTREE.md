# 与 xcertplay 的同步（git subtree）

`engine/` 是 [shilapi/xcertplay](https://github.com/shilapi/xcertplay) 仓库中 `shared/` 模块的 git subtree。
**`engine/` 必须保持 0 改动**：任何文件（源码、资源、`engine/build.gradle`、`AndroidManifest.xml`）都必须与 `engine-upstream.lock` 记录的基线完全一致；所有本地适配与业务逻辑只写在 `app/`（必要时 `vehicle-api/`、`vehicle-bridge/`）。本地构建适配通过根 `build.gradle.kts`、`gradle/libs.versions.toml` 与 `engine-upstream.lock` 维护。

## 当前基线

| 项 | 值 |
|---|---|
| 上游仓库 | https://github.com/shilapi/xcertplay |
| 上游版本 | 1.4.2（`master`）+ 本地补丁 `75d0d61`（mainBuffered）、`c5a5575`（route guidance）、`d7eedb4`（声明 RouteGuidanceDisplayComponent）、`56c3924`（无线组件标识 2 / 0x5200 同标识，见下） |
| 上游 commit | `1298fb3`（另有本地提交 `75d0d61`、`c5a5575`、`d7eedb4`、`56c3924`，未推送上游） |
| subtree 分支 | `shared-for-engine`（首次接入 `3e65513`）；历史 `shared-for-engine-buffered`（`ed5ee8c`，合入 `3529cd2`）；`shared-for-engine-navigation`（`cd73e58`）；最近 `shared-for-engine-rgd3`（`3406e54`，合入 `e662f6a`） |
| 首次接入 | CarPlayGeely `fed394c`（squash）+ `4629dd1`（merge） |
| 本地路径 | `engine/`（package `com.shilapi.xcertplay.*`，namespace `com.shilapi.xcertplay.shared`） |
| 守卫基线（`engine-upstream.lock`） | `88363aa7a50b9cc1a4387ce381476380a88e5eba`（RouteGuidanceDisplayComponent subtree pull merge commit，2026-12-18） |

## 本地补丁：mainBuffered（103，缓冲音频）

无线 CarPlay 需要 `mainBuffered` 特性与 `audioBufferSize=3 MiB` 的 `BufferedAudioStream`（流类型 103）。上游 `xcertplay` 1.4.2 没有这部分；为不直接改 `engine/`，在 `xcertplay` 仓库本地 `master` 提交 `75d0d61`（`feat(airplay): support main buffered audio (type 103) for wireless CarPlay`）后，按本节流程 split + subtree pull 同步进 `engine/`（本仓库 merge commit `3529cd2`）。

改动文件（xcertplay `shared/src/main/java/com/shilapi/xcertplay/`）：`airplay/BufferedAudioStream.kt`（新增）、`airplay/AirPlayConfig.kt`（`mainBufferedAudio`）、`airplay/AirPlayInfoPlist.kt`（features/mainBufferedInfo）、`airplay/CarPlayAudioFormats.kt`（103 AAC-LC 格式）、`airplay/AirPlaySession.kt`（103 流 + SETRATE/SETRATEANCHORTIME/GETANCHOR/FLUSHBUFFERED）、`airplay/CarPlayMediaEngine.kt`（buffered 生命周期/feedback/control）、`orchestration/CarPlayController.kt`（`mainBufferedAudio = true`）。

上游升级时若与这些文件冲突：以新上游代码为基础重新合入本补丁，或等上游合入等价实现后删除本地补丁并重新 split + pull，最后把 `engine-upstream.lock` 与上表改为新的 merge commit。

## 本地补丁：route guidance（0x5201/0x5202/0x5204，导航指引）

上游 `xcertplay` 1.4.2 的 `Iap2Messages.START_ROUTE_GUIDANCE_UPDATES` 订阅 body 为空，也不解析路线指引消息；首页 CarPlay 导航卡片需要 iAP2 导航频道数据。在 `xcertplay` 本地 `master` 提交 `c5a5575`（`feat(navigation): parse iAP2 route guidance for the home card`）：
- `iap2/message/Iap2Messages.kt`：`START_ROUTE_GUIDANCE_UPDATES` 订阅 body（见下，最终为 `u16(0, 组件标识)`）。
- `navigation/CarPlayNavigation.kt`（新增）：解析 0x5201 RouteGuidanceUpdate（maneuverType / 下一动作距离 / 道路名 / 预计到达时间 / 剩余时间 / 剩余距离 / drivingSide；`current()` 返回私有 `RouteGuidanceView`）、0x5202 ManeuverUpdate（距离、Apple maneuverType）、0x5204 LaneGuidanceInfoUpdate（车道角度与推荐标记）；静态 `listener` / `laneListener` 回调。
- `orchestration/CarPlayController.kt`：`onIap2Incoming` 中分派 `ROUTE_GUIDANCE_UPDATE` / `MANEUVER_UPDATE` / `LANE_GUIDANCE_INFO_UPDATE` 到 `CarPlayNavigation`。
split 分支 `shared-for-engine-navigation` = `cd73e5872c8fd3fe262fa0063d51a4c82f7e3005`；subtree pull 后的 merge commit = `15a763bf4405c0b9422c9bd63d05e9dce25d452f`（2026-12-18）。

离线真机验证发现：仅订阅 0x5200 还不够，iOS 需要配件的 IdentificationInformation 声明 ExternalAccessory `RouteGuidanceDisplayComponent`（field 30）才会下发 0x5201/0x5202/0x5204。补丁在 `xcertplay` 本地 `master` 提交 `d7eedb4`（`feat(navigation): declare RouteGuidanceDisplayComponent so iOS sends route guidance`）：
- `transport/Iap2IdentificationClient.kt`：IdentificationInformation 增加 `group(30)`，`MESSAGES_RECEIVED_FROM_PHONE` 增加 `0x5204` LaneGuidanceInfoUpdate；`iap2/catalog/Iap2Endpoint.kt` 的 group 30 schema 补上 3（MaxDestinationNameLength）/ 5（MaxManeuverDescriptionLength）。
- 真机日志确认 iPhone 接受 group 30 并声明 0x5204，但仍不发 0x5201/0x5202/0x5204。随后按公开实现 valinet/nbt-aacp `cp_iap2.c` 修正订阅标识：无线 CarPlay 的 route-guidance 组件标识是 2（组件 1 是 CarPlay transport），有线是 1；0x5200 的 parameter 0 必须是同一标识。提交 `56c3924`（`fix(navigation): name the wireless route-guidance display (id 2) in 0x5200`）：
  - `iap2/message/Iap2Messages.kt`：新增 `Iap2RouteGuidanceDisplay`（`WIRED_IDENTIFIER=1`、`WIRELESS_IDENTIFIER=2`、`NAME="Instrument Cluster"`）；`Iap2ControlMessages.subscriptions(routeGuidanceDisplayId)` 的 0x5200 body 改为仅 `u16(0, routeGuidanceDisplayId)`。
  - `transport/Iap2IdentificationClient.kt`：group 30 使用 `u16(0, 无线 ? 2 : 1)`、`string(1, "Instrument Cluster")`、长度 2..5=64、6=8、7=64、8=8。
  - `transport/Iap2WirelessControlClient.kt`：无线订阅调用 `Iap2ControlMessages.subscriptions(Iap2RouteGuidanceDisplay.WIRELESS_IDENTIFIER)`；有线 `Iap2WiredControlClient.subscriptions()` 默认用 1。
split 分支 `shared-for-engine-rgd3` = `b929fe93565ca825f126618fafe0452d1eaac700`；subtree pull 后的 merge commit（当前 `engine-upstream.lock` 基线）= `88363aa7a50b9cc1a4387ce381476380a88e5eba`（2026-12-18）。

## 首次接入（已完成，留档）

```powershell
# 1. clone xcertplay（GitHub 直连不稳定时可用镜像，例如 gh-proxy.com）
git clone https://github.com/shilapi/xcertplay.git C:\Users\xiezc\StudioProjects\xcertplay
cd C:\Users\xiezc\StudioProjects\xcertplay
git checkout 1298fb3

# 2. 把 shared/ 拆成只含 shared 内容的历史分支
git subtree split -P shared -b shared-for-engine

# 3. 在 CarPlayGeely 中挂载（要求 engine/ 前缀为空）
cd C:\Users\xiezc\AndroidStudioProjects\CarPlayGeely
git subtree add --prefix=engine ..\..\StudioProjects\xcertplay shared-for-engine --squash
```

## 0 改动守卫（verifyEngineUntouched）

- 基线 commit 写在仓库根的 `engine-upstream.lock`（注释行 + 一行 hash）。当前基线见「当前基线」表（`88363aa7a50b9cc1a4387ce381476380a88e5eba`，2026-12-18）。
- 手动校验：`./gradlew verifyEngineUntouched`
- 自动执行：根 `build.gradle.kts` 把该任务挂到各模块 `preBuild` / `check` 之前；任何 `:app`、`:engine` 等构建都会先校验。
- 判定：`git diff --name-status <基线> -- engine` 与 `git status --porcelain -- engine` 都必须为空；发现改动/未跟踪文件时构建失败并列出文件。
- 出现失败时：把改动迁回 `app/`（热点、配置映射等都在 app 侧）；**不要**用 `--no-verify` 或改 lock 绕过。确属上游缺陷时，先在 xcertplay 仓库修复并走升级流程，再更新 lock。
- 守卫依赖 git 历史（基线 commit 必须在仓库里）；浅克隆/无 `.git` 的源码包无法运行该任务。

## 升级上游

```powershell
cd C:\Users\xiezc\StudioProjects\xcertplay
git fetch origin
git checkout <new-tag-or-commit>
git subtree split -P shared -b shared-for-engine

cd C:\Users\xiezc\AndroidStudioProjects\CarPlayGeely
git subtree pull --prefix=engine ..\..\StudioProjects\xcertplay shared-for-engine --squash
```

冲突处理：
- 冲突一般出现在 `engine/build.gradle` 与 `gradle/libs.versions.toml`（上游依赖/版本变化）；优先采用上游构建改动，再补 CarPlayGeely 的 catalog 别名。
- 上游新增 `libs.*` 别名时同步补到 `gradle/libs.versions.toml`，否则 `:engine` 解析失败。
- 升级完成后把 `engine-upstream.lock` 改为本次 subtree pull 产生的 **merge commit**（`git rev-parse HEAD`），并更新本文件「当前基线」表；否则守卫会报 engine 改动。
- 不要在 `engine/` 中重命名包/目录；需要本地适配时放进独立 commit 并在本文件记录原因。

## 验证

```powershell
.\gradlew.bat verifyEngineUntouched
.\gradlew.bat :engine:assembleDebug :engine:testDebugUnitTest
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

> `:engine:*` 与 `:app:*` 构建会自动先跑 `verifyEngineUntouched`；`engine-upstream.lock` 未更新时升级后的 engine 会被守卫拦下。
