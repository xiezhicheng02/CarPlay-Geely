package com.xiezhicheng.carplay.core.data.system

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import androidx.core.content.ContextCompat
import com.shilapi.xcertplay.airplay.AirPlayConfig
import com.shilapi.xcertplay.airplay.AirPlayDisplayConfig
import com.shilapi.xcertplay.airplay.AirPlayIdentity
import com.shilapi.xcertplay.orchestration.CarPlayRuntimeConfig
import com.shilapi.xcertplay.orchestration.CarPlayTransport
import com.shilapi.xcertplay.orchestration.ManualHotspotBand
import com.shilapi.xcertplay.orchestration.ManualHotspotSecurity
import com.shilapi.xcertplay.orchestration.MfiTarget
import com.shilapi.xcertplay.orchestration.WirelessHotspotMode
import com.shilapi.xcertplay.transport.Iap2IdentificationConfig
import com.shilapi.xcertplay.transport.Iap2WirelessIdentification
import com.shilapi.xcertplay.transport.LockdownPairRecord
import com.shilapi.xcertplay.transport.UsbDeviceId
import com.xiezhicheng.carplay.core.model.CarPlayEngineSettings
import com.xiezhicheng.carplay.core.model.CarPlayHotspotBand
import com.xiezhicheng.carplay.core.model.CarPlayHotspotMode
import com.xiezhicheng.carplay.core.model.CarPlayHotspotSecurity
import com.xiezhicheng.carplay.core.model.CarPlayIdentitySettings
import com.xiezhicheng.carplay.core.model.CarPlayLockdownRecord
import com.xiezhicheng.carplay.core.model.CarPlayMfiMode
import com.xiezhicheng.carplay.core.model.CarPlayTransportMode
import com.xiezhicheng.carplay.core.model.SettingInfo
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID

/** 一次 CarPlay 启动所需的全部 xcertplay 配置（由 [SettingInfo] 映射而来）。 */
data class CarPlayLaunchConfig(
    val runtimeConfig: CarPlayRuntimeConfig,
    val airPlayConfig: AirPlayConfig,
    val identity: AirPlayIdentity,
    val identityGenerated: Boolean,
    val pairings: Map<String, String>,
    val lockdown: CarPlayLockdownRecord?,
)

/**
 * 把 [SettingInfo] 映射为 xcertplay 1.4.2 的运行时配置：
 * - 缺省/非法字段自动回退到安全默认值，保证页面默认配置即可启动协议栈；
 * - 引擎参数全部来自 [CarPlayEngineSettings]（经 SettingsRepository 持久化）。
 */
object CarPlayConfigMapper {

    private const val DEFAULT_MAC = "02:00:00:00:00:02"

    fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    fun decode(text: String): ByteArray? =
        runCatching { Base64.getDecoder().decode(text) }.getOrNull()?.takeIf { it.isNotEmpty() }

    /** 从持久化字段还原身份；字段缺失/损坏返回 null（调用方负责生成并回写）。 */
    fun identityFromSettings(settings: CarPlayIdentitySettings): AirPlayIdentity? {
        val priv = decode(settings.privateKeyBase64) ?: return null
        val pub = decode(settings.publicKeyBase64) ?: return null
        val pairingId = settings.pairingId.ifBlank { UUID.randomUUID().toString() }
        return AirPlayIdentity(privateKey = priv, publicKey = pub, pairingId = pairingId)
    }

    fun toLockdownRecord(record: LockdownPairRecord): CarPlayLockdownRecord = CarPlayLockdownRecord(
        hostId = record.hostId,
        systemBuid = record.systemBuid,
        wifiMacAddress = record.wifiMacAddress,
        devicePublicKeyPem = encode(record.devicePublicKeyPem),
        deviceCertificatePem = encode(record.deviceCertificatePem),
        hostPrivateKeyPem = encode(record.hostPrivateKeyPem),
        hostCertificatePem = encode(record.hostCertificatePem),
        rootPrivateKeyPem = encode(record.rootPrivateKeyPem),
        rootCertificatePem = encode(record.rootCertificatePem),
    )

    fun restoreLockdown(record: CarPlayLockdownRecord): LockdownPairRecord? = runCatching {
        val hostId = record.hostId
        val systemBuid = record.systemBuid
        val wifiMac = record.wifiMacAddress
        if (hostId.isBlank() || systemBuid.isBlank() || wifiMac.isBlank()) return null
        LockdownPairRecord.restore(
            hostId = hostId,
            systemBuid = systemBuid,
            wifiMacAddress = wifiMac,
            devicePublicKeyPem = decode(record.devicePublicKeyPem) ?: return null,
            deviceCertificatePem = decode(record.deviceCertificatePem) ?: return null,
            hostPrivateKeyPem = decode(record.hostPrivateKeyPem) ?: return null,
            hostCertificatePem = decode(record.hostCertificatePem) ?: return null,
            rootPrivateKeyPem = decode(record.rootPrivateKeyPem) ?: return null,
            rootCertificatePem = decode(record.rootCertificatePem) ?: return null,
        )
    }.getOrNull()

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    fun map(
        context: Context,
        settings: SettingInfo,
        existingIdentity: AirPlayIdentity? = null,
        appHotspot: AppHotspotCredentials? = null,
    ): CarPlayLaunchConfig {
        val (width, height) = displaySize(context)
        val offline = OfflineMfiIdentity.ensureInstalled(context)
        return build(
            settings = settings,
            widthPixels = width,
            heightPixels = height,
            hasPermission = hasLocationPermission(context),
            existingIdentity = existingIdentity,
            offlineCertificateUri = offline?.certificateUri.orEmpty(),
            offlinePrivateKeyUri = offline?.privateKeyUri.orEmpty(),
            appHotspot = appHotspot,
        )
    }

    /** 纯函数版本（不依赖 Android Context），便于单元测试与预览。 */
    fun build(
        settings: SettingInfo,
        widthPixels: Int,
        heightPixels: Int,
        hasPermission: Boolean,
        existingIdentity: AirPlayIdentity? = null,
        offlineCertificateUri: String = "",
        offlinePrivateKeyUri: String = "",
        appHotspot: AppHotspotCredentials? = null,
    ): CarPlayLaunchConfig {
        val engine = settings.carPlayEngine
        val identity = existingIdentity
            ?: identityFromSettings(settings.carPlayIdentity)
            ?: AirPlayIdentity.generate()
        val generated = existingIdentity == null && identityFromSettings(settings.carPlayIdentity) == null

        val hostMac = normalizeMac(resolveHostMac(engine, identity))
        val macBytes = macToBytes(hostMac)
        val wireless = engine.transport == CarPlayTransportMode.WIRELESS
        val locationEnabled = engine.locationReportingEnabled && hasPermission
        val hotspot = resolveHotspot(engine, wireless, appHotspot)
        val localCertUri = localUri(engine.localMfiCertificateUri, offlineCertificateUri)
        val localKeyUri = localUri(engine.localMfiPrivateKeyUri, offlinePrivateKeyUri)

        val runtime = CarPlayRuntimeConfig(
            iphoneDevices = emptyList(),
            mfiTarget = resolveMfiTarget(engine, localCertUri, localKeyUri),
            ch341Devices = listOf(
                UsbDeviceId(
                    vendorId = engine.ch341VendorId.coerceIn(0, 0xffff),
                    productId = engine.ch341ProductId.coerceIn(0, 0xffff),
                ),
            ),
            ch341MfiResetGpio = engine.ch341MfiResetGpio.takeIf { it in 0..5 },
            linuxI2cPath = engine.i2cPath.trim().takeIf { it.isNotEmpty() },
            remoteMfiServer = engine.remoteMfiServer.trim().takeIf { it.isNotEmpty() },
            remoteMfiToken = engine.remoteMfiToken.takeIf { it.isNotEmpty() },
            localMfiCertificateUri = localCertUri,
            localMfiPrivateKeyUri = localKeyUri,
            hostMac = macBytes,
            linkLocal = normalizeLinkLocal(engine.linkLocal),
            identification = buildIdentification(engine, hostMac, hotspot, wireless, locationEnabled),
            availableCurrentMilliAmps = engine.availableCurrentMilliAmps.coerceIn(0, 0xffff),
            label = engine.label.ifBlank { "CarPlay-Geely" },
            hostName = engine.hostName.ifBlank { "carplay-geely" },
            transport = if (wireless) CarPlayTransport.WIRELESS else CarPlayTransport.WIRED,
            wirelessHotspotMode = hotspot.mode,
            manualHotspotSsid = hotspot.ssid,
            manualHotspotPassphrase = hotspot.password,
            manualHotspotBand = hotspot.band,
            manualHotspotChannel = hotspot.channel,
            manualHotspotSecurity = hotspot.security,
            locationReportingEnabled = locationEnabled,
            wifiHighPerformanceEnabled = engine.wifiHighPerformanceEnabled,
        )

        val airPlay = AirPlayConfig(
            deviceName = engine.deviceName.ifBlank { "CarPlay-Geely" },
            deviceId = hostMac,
            btMac = hostMac,
            sourceVersion = "366.0",
            main = AirPlayDisplayConfig(
                widthPixels = widthPixels,
                heightPixels = heightPixels,
                fps = engine.fps.coerceIn(30, 60),
            ),
            rightHandDrive = engine.rightHandDrive,
            hevc = engine.hevc,
            wirelessAudio = wireless,
            manufacturer = engine.manufacturer.ifBlank { "CarPlayGeely" },
            model = engine.modelName.ifBlank { "CarPlayGeely" },
            oemLabel = engine.label.ifBlank { "CarPlay-Geely" },
        )

        return CarPlayLaunchConfig(
            runtimeConfig = runtime,
            airPlayConfig = airPlay,
            identity = identity,
            identityGenerated = generated,
            pairings = settings.carPlayIdentity.pairings,
            lockdown = settings.carPlayIdentity.lockdownRecord,
        )
    }

    private data class Hotspot(
        val mode: WirelessHotspotMode,
        val ssid: String?,
        val password: String?,
        val band: ManualHotspotBand,
        val channel: Int,
        val security: ManualHotspotSecurity,
    )

    private fun resolveHotspot(
        engine: CarPlayEngineSettings,
        wireless: Boolean,
        appHotspot: AppHotspotCredentials?,
    ): Hotspot {
        if (!wireless) {
            return Hotspot(WirelessHotspotMode.WIFI_P2P, null, null, ManualHotspotBand.AUTO, 0, ManualHotspotSecurity.WPA2)
        }
        // app 自建 LocalOnlyHotspot：引擎以 MANUAL 模式附着到已运行热点，不创建热点。
        if (engine.hotspotMode == CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT && appHotspot != null) {
            return Hotspot(
                mode = WirelessHotspotMode.MANUAL,
                ssid = appHotspot.ssid,
                password = appHotspot.passphrase.takeIf { it.isNotEmpty() },
                band = appHotspot.band,
                channel = appHotspot.channel,
                security = appHotspot.security,
            )
        }
        val ssid = engine.hotspotSsid.trim().ifBlank { "CarPlay-Geely" }.takeIf { ' ' !in it }
        val passOk = engine.hotspotPassword.length in 8..63
        val security = when (engine.hotspotSecurity) {
            CarPlayHotspotSecurity.OPEN -> ManualHotspotSecurity.OPEN
            CarPlayHotspotSecurity.WPA2 -> if (passOk) ManualHotspotSecurity.WPA2 else ManualHotspotSecurity.OPEN
            CarPlayHotspotSecurity.WPA3_TRANSITION -> if (passOk) ManualHotspotSecurity.WPA3_TRANSITION else ManualHotspotSecurity.OPEN
            CarPlayHotspotSecurity.WPA3 -> if (passOk) ManualHotspotSecurity.WPA3 else ManualHotspotSecurity.OPEN
        }
        val password = if (passOk) engine.hotspotPassword else null
        val band = when (engine.hotspotBand) {
            CarPlayHotspotBand.AUTO -> ManualHotspotBand.AUTO
            CarPlayHotspotBand.GHZ_2_4 -> ManualHotspotBand.GHZ_2_4
            CarPlayHotspotBand.GHZ_5 -> ManualHotspotBand.GHZ_5
        }
        val channel = engine.hotspotChannel.takeIf { ch ->
            when (band) {
                ManualHotspotBand.AUTO -> ch in 1..196
                ManualHotspotBand.GHZ_2_4 -> ch in 1..14
                ManualHotspotBand.GHZ_5 -> ch in 32..177
            }
        } ?: 0
        val mode = when (engine.hotspotMode) {
            CarPlayHotspotMode.WIFI_P2P -> WirelessHotspotMode.WIFI_P2P
            CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT -> WirelessHotspotMode.LOCAL_ONLY_HOTSPOT
            CarPlayHotspotMode.MANUAL -> WirelessHotspotMode.MANUAL
        }
        return Hotspot(mode, ssid, password, band, channel, security)
    }

    private fun buildIdentification(
        engine: CarPlayEngineSettings,
        hostMac: String,
        hotspot: Hotspot,
        wireless: Boolean,
        locationEnabled: Boolean,
    ): Iap2IdentificationConfig {
        val serial = engine.serialNumber.trim().ifBlank { "DIPLAY-" + hostMac.replace(":", "").takeLast(6) }
        return Iap2IdentificationConfig(
            name = engine.hostName.ifBlank { "carplay-geely" },
            modelIdentifier = engine.modelName.ifBlank { "CarPlayGeely" },
            manufacturer = engine.manufacturer.ifBlank { "CarPlayGeely" },
            serialNumber = serial,
            firmwareVersion = engine.firmwareVersion.ifBlank { "1.0.0" },
            hardwareVersion = engine.hardwareVersion.ifBlank { "1.0" },
            carPlayUsbInterfaceNumber = engine.carPlayUsbInterfaceNumber.coerceIn(0, 255),
            wireless = if (wireless) {
                Iap2WirelessIdentification(
                    bluetoothMac = hostMac,
                    ssid = hotspot.ssid ?: "CarPlay-Geely",
                )
            } else {
                null
            },
            locationInformationEnabled = locationEnabled,
        )
    }

    private fun resolveMfiTarget(engine: CarPlayEngineSettings, certUri: String?, keyUri: String?): MfiTarget = when (engine.mfiMode) {
        CarPlayMfiMode.I2C -> if (engine.i2cPath.trim().isNotEmpty()) MfiTarget.I2C else MfiTarget.USB_CH341
        CarPlayMfiMode.REMOTE -> if (engine.remoteMfiServer.trim().isNotEmpty()) MfiTarget.REMOTE else MfiTarget.USB_CH341
        CarPlayMfiMode.LOCAL_FILES -> if (certUri != null && keyUri != null) MfiTarget.LOCAL_FILES else MfiTarget.USB_CH341
        CarPlayMfiMode.USB_CH341 -> MfiTarget.USB_CH341
    }

    private fun localUri(configured: String, bundled: String): String? {
        val own = configured.trim()
        if (own.startsWith("content://")) return own
        val fallback = bundled.trim()
        return fallback.takeIf { it.startsWith("content://") }
    }

    /** 车机自身 MAC/deviceId：显式配置优先，否则由长期身份公钥派生（稳定，换安装/重启不变）。 */
    private fun resolveHostMac(engine: CarPlayEngineSettings, identity: AirPlayIdentity): String {
        val configured = normalizeMac(engine.hostMac)
        if (configured != DEFAULT_MAC) return configured
        return macFromPublicKey(identity.publicKey) ?: DEFAULT_MAC
    }

    private fun macFromPublicKey(publicKey: ByteArray): String? {
        if (publicKey.isEmpty()) return null
        val digest = MessageDigest.getInstance("SHA-256").digest(publicKey)
        val bytes = digest.copyOf(6)
        bytes[0] = ((bytes[0].toInt() and 0xfc) or 0x02).toByte()
        return bytes.joinToString(":") { "%02X".format(it) }
    }

    private fun displaySize(context: Context): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = context.getSystemService(WindowManager::class.java)?.currentWindowMetrics?.bounds
            if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                return bounds.width() to bounds.height()
            }
        }
        val metrics = context.resources.displayMetrics
        return metrics.widthPixels to metrics.heightPixels
    }

    private fun normalizeMac(value: String): String {
        val hex = value.replace(Regex("[^0-9A-Fa-f]"), "").uppercase()
        if (hex.length != 12) return DEFAULT_MAC
        return hex.chunked(2).joinToString(":")
    }

    private fun macToBytes(mac: String): ByteArray = ByteArray(6) { i ->
        mac.substring(i * 3, i * 3 + 2).toInt(16).toByte()
    }

    private fun normalizeLinkLocal(value: String): String {
        val v = value.trim()
        val ok = v.contains(':') && !v.contains('%') && runCatching {
            val addr = java.net.InetAddress.getByName(v)
            addr is java.net.Inet6Address && addr.isLinkLocalAddress
        }.getOrDefault(false)
        return if (ok) v else "fe80::2"
    }
}
