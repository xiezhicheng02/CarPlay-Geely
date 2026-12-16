# 与 xcertplay 的同步（git subtree）

`engine/` 是 [shilapi/xcertplay](https://github.com/shilapi/xcertplay) 仓库中 `shared/` 模块的 git subtree。
**`engine/` 必须保持 0 改动**：任何文件（源码、资源、`engine/build.gradle`、`AndroidManifest.xml`）都必须与 `engine-upstream.lock` 记录的基线完全一致；所有本地适配与业务逻辑只写在 `app/`（必要时 `vehicle-api/`、`vehicle-bridge/`）。本地构建适配通过根 `build.gradle.kts`、`gradle/libs.versions.toml` 与 `engine-upstream.lock` 维护。

## 当前基线

| 项 | 值 |
|---|---|
| 上游仓库 | https://github.com/shilapi/xcertplay |
| 上游版本 | 1.4.2（`master`）+ 本地补丁 `75d0d61`（mainBuffered，见下） |
| 上游 commit | `1298fb3`（另有本地提交 `75d0d61`，未推送上游） |
| subtree 分支 | `shared-for-engine`（首次接入 `3e65513`）；本次 `shared-for-engine-buffered`（`ed5ee8c`） |
| 首次接入 | CarPlayGeely `fed394c`（squash）+ `4629dd1`（merge） |
| 本地路径 | `engine/`（package `com.shilapi.xcertplay.*`，namespace `com.shilapi.xcertplay.shared`） |
| 守卫基线（`engine-upstream.lock`） | `3529cd2fb159b9b9811e81039eae293ef2939770`（buffered-audio subtree pull merge commit，2026-12-17） |

## 本地补丁：mainBuffered（103，缓冲音频）

无线 CarPlay 需要 `mainBuffered` 特性与 `audioBufferSize=3 MiB` 的 `BufferedAudioStream`（流类型 103）。上游 `xcertplay` 1.4.2 没有这部分；为不直接改 `engine/`，在 `xcertplay` 仓库本地 `master` 提交 `75d0d61`（`feat(airplay): support main buffered audio (type 103) for wireless CarPlay`）后，按本节流程 split + subtree pull 同步进 `engine/`（本仓库 merge commit `3529cd2`）。

改动文件（xcertplay `shared/src/main/java/com/shilapi/xcertplay/`）：`airplay/BufferedAudioStream.kt`（新增）、`airplay/AirPlayConfig.kt`（`mainBufferedAudio`）、`airplay/AirPlayInfoPlist.kt`（features/mainBufferedInfo）、`airplay/CarPlayAudioFormats.kt`（103 AAC-LC 格式）、`airplay/AirPlaySession.kt`（103 流 + SETRATE/SETRATEANCHORTIME/GETANCHOR/FLUSHBUFFERED）、`airplay/CarPlayMediaEngine.kt`（buffered 生命周期/feedback/control）、`orchestration/CarPlayController.kt`（`mainBufferedAudio = true`）。

上游升级时若与这些文件冲突：以新上游代码为基础重新合入本补丁，或等上游合入等价实现后删除本地补丁并重新 split + pull，最后把 `engine-upstream.lock` 与上表改为新的 merge commit。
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

- 基线 commit 写在仓库根的 `engine-upstream.lock`（注释行 + 一行 hash）。当前为首次接入 merge commit `4629dd124bcfe8adbca82cc3b2bab7a37264c240`。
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
