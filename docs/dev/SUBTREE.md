# 与 xcertplay 的同步（git subtree）

`engine/` 是 [shilapi/xcertplay](https://github.com/shilapi/xcertplay) 仓库中 `shared/` 模块的 git subtree。
**不要手动改 `engine/` 下来自上游的源码**；只允许改动构建适配文件（`engine/build.gradle`、`gradle/libs.versions.toml`、`app/build.gradle.kts`）。

## 当前基线

| 项 | 值 |
|---|---|
| 上游仓库 | https://github.com/shilapi/xcertplay |
| 上游版本 | 1.4.2（`master`） |
| 上游 commit | `1298fb3` |
| subtree 分支 | `shared-for-engine`（`git subtree split -P shared`，`3e65513`） |
| 首次接入 | CarPlayGeely `fed394c`（squash）+ `4629dd1`（merge） |
| 本地路径 | `engine/`（package `com.shilapi.xcertplay.*`，namespace `com.shilapi.xcertplay.shared`） |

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
- 不要在 `engine/` 中重命名包/目录；需要本地适配时放进独立 commit 并在本文件记录原因。

## 验证

```powershell
.\gradlew.bat :engine:assembleDebug :engine:testDebugUnitTest
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```
