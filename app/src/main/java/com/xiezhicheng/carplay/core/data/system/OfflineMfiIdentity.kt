package com.xiezhicheng.carplay.core.data.system

import android.content.Context
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/**
 * 离线 MFi 身份（DiPlay 同方案）：把打包在 assets 里的 `offline-mfi/certificate.p7b`
 * 与 `offline-mfi/identity.pk8` 安装到应用私有目录，再通过 [FileProvider] 暴露为 content:// URI，
 * 供 xcertplay 以 `MfiTarget.LOCAL_FILES` 使用——不需要 CH341/I2C 等 MFi 硬件。
 *
 * 凭证文件不入 git（见 .gitignore）；本地构建时从 `car-adb/runtime-assets/offline-mfi` 拷入 assets。
 */
object OfflineMfiIdentity {

    const val AUTHORITY_SUFFIX = ".offline-mfi"

    private const val ASSET_DIR = "offline-mfi"
    private const val STORAGE_DIR = "offline-mfi"
    private const val CERT_FILE = "certificate.p7b"
    private const val KEY_FILE = "identity.pk8"

    data class Uris(val certificateUri: String, val privateKeyUri: String)

    /** 确保离线凭证已安装到私有目录；返回 content:// URI，缺失/失败时返回 null。 */
    fun ensureInstalled(context: Context): Uris? {
        val app = context.applicationContext
        val dir = File(app.filesDir, STORAGE_DIR)
        val cert = File(dir, CERT_FILE)
        val key = File(dir, KEY_FILE)
        if (!usable(cert) || !usable(key)) {
            if (!install(app, dir, cert, key)) return null
        }
        val authority = app.packageName + AUTHORITY_SUFFIX
        return runCatching {
            val certUri = FileProvider.getUriForFile(app, authority, cert).toString()
            val keyUri = FileProvider.getUriForFile(app, authority, key).toString()
            Uris(certUri, keyUri)
        }.getOrNull()
    }

    private fun usable(file: File): Boolean = file.isFile && file.length() > 0L

    private fun install(app: Context, dir: File, cert: File, key: File): Boolean = runCatching {
        dir.mkdirs()
        copyAsset(app, "$ASSET_DIR/$CERT_FILE", cert)
        copyAsset(app, "$ASSET_DIR/$KEY_FILE", key)
        usable(cert) && usable(key)
    }.getOrDefault(false)

    private fun copyAsset(app: Context, asset: String, target: File) {
        val temp = File(target.parentFile, target.name + ".tmp")
        app.assets.open(asset).use { input ->
            FileOutputStream(temp).use { output -> input.copyTo(output) }
        }
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
    }
}
