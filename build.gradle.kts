// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

// ---------------------------------------------------------------------------
// engine 守卫任务：engine/ 必须与 engine-upstream.lock 记录的 subtree 基线完全一致（0 改动）。
// 任何构建都会在 preBuild 前自动执行；发现 engine/ 有本地改动时直接失败并列出文件。
// 修复：把改动移到 app 模块；确需改上游时走 docs/dev/SUBTREE.md 的升级流程并更新 lock 文件。
// ---------------------------------------------------------------------------
val engineGuardTask = tasks.register("verifyEngineUntouched") {
    group = "verification"
    description = "Guard task: engine/ must match the xcertplay subtree baseline (zero local changes)."
    inputs.property("engineLock", rootProject.layout.projectDirectory.file("engine-upstream.lock").asFile.absolutePath)
    inputs.property("engineRepoRoot", rootProject.layout.projectDirectory.asFile.absolutePath)
    doLast {
        val lockFile = File(inputs.properties["engineLock"] as String)
        val repoRoot = File(inputs.properties["engineRepoRoot"] as String)
        require(lockFile.isFile) {
            "缺少 engine-upstream.lock，无法校验 engine/ 是否保持 0 改动"
        }
        val baseline = lockFile.readLines(Charsets.UTF_8)
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
            ?: error("engine-upstream.lock 中没有基线 commit")

        fun git(vararg args: String): Pair<Int, String> {
            val process = ProcessBuilder(listOf("git") + args)
                .directory(repoRoot)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }.trim()
            return process.waitFor() to output
        }

        val (revCode, revOut) = git("rev-parse", "--verify", "$baseline^{commit}")
        if (revCode != 0) {
            error("engine-upstream.lock 中的基线 '$baseline' 在当前仓库不存在：$revOut")
        }
        val (diffCode, diffOut) = git("diff", "--name-status", baseline, "--", "engine")
        if (diffCode != 0) error("git diff 校验 engine/ 失败：$diffOut")
        val (statusCode, statusOut) = git("status", "--porcelain", "--", "engine")
        if (statusCode != 0) error("git status 校验 engine/ 失败：$statusOut")

        val changed = listOf(diffOut, statusOut).filter { it.isNotBlank() }.joinToString("\n")
        if (changed.isNotBlank()) {
            error(
                "engine/ 必须保持 0 改动（与基线 $baseline 完全一致），禁止在 engine/ 内做本地修改。\n" +
                    "请把改动写到 app 模块（热点、配置映射等都在 app）；若确需升级上游，请按 docs/dev/SUBTREE.md 执行 subtree pull 并更新 engine-upstream.lock。\n" +
                    "当前发现：\n$changed",
            )
        }
        println("verifyEngineUntouched: engine/ 与基线 $baseline 一致（0 改动）")
    }
}

subprojects {
    tasks.matching { it.name == "preBuild" || it.name == "check" }.configureEach {
        dependsOn(engineGuardTask)
    }
}
