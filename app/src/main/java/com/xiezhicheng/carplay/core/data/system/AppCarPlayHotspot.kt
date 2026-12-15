package com.xiezhicheng.carplay.core.data.system

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.SoftApConfiguration
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.RequiresApi
import com.shilapi.xcertplay.orchestration.ManualHotspotBand
import com.shilapi.xcertplay.orchestration.ManualHotspotSecurity
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** 车机 app 自建热点后，交给 xcertplay 引擎的 MANUAL 附着参数。 */
data class AppHotspotCredentials(
    val ssid: String,
    val passphrase: String,
    val band: ManualHotspotBand,
    val channel: Int,
    val security: ManualHotspotSecurity,
)

/**
 * 由 app 自己启动 LocalOnlyHotspot，并读回实际生效的 SSID / 密码 / 频段 / 信道 / 安全类型。
 *
 * 引擎在 `WirelessHotspotMode.MANUAL` 下只做接口发现与 iAP2 通告（不创建热点），
 * 因此热点生命周期与 Android 版本差异全部收敛在 app 层，`engine` 模块无需改动。
 */
class AppCarPlayHotspot(context: Context) {
    private val appContext = context.applicationContext
    private var reservation: WifiManager.LocalOnlyHotspotReservation? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    @SuppressLint("MissingPermission")
    fun start(timeoutMillis: Long = 20_000L): AppHotspotCredentials {
        stop()
        val wifiManager = appContext.getSystemService(WifiManager::class.java)
            ?: throw IllegalStateException("WifiManager is unavailable")
        // 先持有组播锁：Bonjour/mDNS 依赖组播收包，否则 iPhone 的 AirPlay 发现可能收不到。
        multicastLock = acquireMulticastLock(wifiManager)
        val latch = CountDownLatch(1)
        val handler = Handler(Looper.getMainLooper())
        var credentials: AppHotspotCredentials? = null
        var failure: Throwable? = null
        val callback = object : WifiManager.LocalOnlyHotspotCallback() {
            override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation) {
                this@AppCarPlayHotspot.reservation = reservation
                try {
                    credentials = readCredentials(reservation)
                } catch (error: Throwable) {
                    failure = error
                }
                latch.countDown()
            }

            override fun onStopped() {
                if (failure == null) failure = IllegalStateException("LocalOnlyHotspot was stopped")
                latch.countDown()
            }

            override fun onFailed(reason: Int) {
                if (failure == null) {
                    failure = IllegalStateException("LocalOnlyHotspot failed (reason=$reason)")
                }
                latch.countDown()
            }
        }
        try {
            wifiManager.startLocalOnlyHotspot(callback, handler)
        } catch (error: Throwable) {
            stop()
            throw IllegalStateException("startLocalOnlyHotspot failed: ${error.message}", error)
        }
        val finished = latch.await(timeoutMillis, TimeUnit.MILLISECONDS)
        if (!finished) {
            stop()
            throw IllegalStateException("Timed out waiting for the local hotspot")
        }
        val error = failure
        if (error != null) {
            stop()
            throw error
        }
        val started = credentials ?: run {
            stop()
            throw IllegalStateException("Local hotspot started without credentials")
        }
        lastCredentials = started
        Log.i(
            TAG,
            "local hotspot started ssid=${started.ssid} band=${started.band} " +
                "channel=${started.channel} multicastLock=${multicastLock?.isHeld == true}",
        )
        return started
    }

    /** 关闭热点并释放组播锁；可重复调用。停止后本次实际热点凭据失效。 */
    fun stop() {
        lastCredentials = null
        val lock = multicastLock
        multicastLock = null
        if (lock != null) {
            runCatching { if (lock.isHeld) lock.release() }
                .onFailure { Log.w(TAG, "release multicast lock failed", it) }
        }
        val current = reservation
        reservation = null
        if (current != null) {
            runCatching { current.close() }.onFailure { Log.w(TAG, "close local hotspot failed", it) }
        }
    }

    private fun acquireMulticastLock(wifiManager: WifiManager): WifiManager.MulticastLock {
        val lock = wifiManager.createMulticastLock(MULTICAST_LOCK_TAG)
        lock.setReferenceCounted(false)
        try {
            lock.acquire()
        } catch (error: Throwable) {
            runCatching { if (lock.isHeld) lock.release() }
            throw IllegalStateException(
                "acquire multicast lock failed: ${error.message ?: error.javaClass.simpleName}",
                error,
            )
        }
        return lock
    }

    private fun readCredentials(
        reservation: WifiManager.LocalOnlyHotspotReservation,
    ): AppHotspotCredentials {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val config = runCatching { reservation.softApConfiguration }.getOrNull()
            if (config != null) {
                readSoftAp(config)?.let { return it }
            }
        }
        @Suppress("DEPRECATION")
        val legacy = runCatching { reservation.wifiConfiguration }.getOrNull()
        if (legacy != null) {
            val ssid = unquote(legacy.SSID).orEmpty()
            val passphrase = legacy.preSharedKey.orEmpty()
            if (ssid.isNotBlank()) {
                val security = if (passphrase.isEmpty()) {
                    ManualHotspotSecurity.OPEN
                } else {
                    ManualHotspotSecurity.WPA2
                }
                return AppHotspotCredentials(
                    ssid = ssid,
                    passphrase = passphrase,
                    band = ManualHotspotBand.AUTO,
                    channel = 0,
                    security = security,
                )
            }
        }
        throw IllegalStateException("Could not read the local hotspot configuration")
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun readSoftAp(config: SoftApConfiguration): AppHotspotCredentials? {
        val ssid = runCatching { config.ssid }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val passphrase = runCatching { config.passphrase }.getOrNull().orEmpty()
        val securityType = intMethod(config, "getSecurityType")
        val security = when (securityType) {
            SoftApConfiguration.SECURITY_TYPE_OPEN -> ManualHotspotSecurity.OPEN
            SoftApConfiguration.SECURITY_TYPE_WPA2_PSK -> ManualHotspotSecurity.WPA2
            SoftApConfiguration.SECURITY_TYPE_WPA3_SAE_TRANSITION ->
                ManualHotspotSecurity.WPA3_TRANSITION
            SoftApConfiguration.SECURITY_TYPE_WPA3_SAE -> ManualHotspotSecurity.WPA3
            null -> if (passphrase.isEmpty()) ManualHotspotSecurity.OPEN else ManualHotspotSecurity.WPA2
            else -> if (passphrase.isEmpty()) ManualHotspotSecurity.OPEN else ManualHotspotSecurity.WPA2
        }
        val bandValue = intMethod(config, "getBand")
        val channel = intMethod(config, "getChannel")?.takeIf { it in 1..196 } ?: 0
        val band = when (bandValue) {
            1 -> ManualHotspotBand.GHZ_2_4
            2 -> ManualHotspotBand.GHZ_5
            else -> when {
                channel in 1..14 -> ManualHotspotBand.GHZ_2_4
                channel >= 32 -> ManualHotspotBand.GHZ_5
                else -> ManualHotspotBand.AUTO
            }
        }
        return AppHotspotCredentials(
            ssid = ssid,
            passphrase = passphrase,
            band = band,
            channel = channel,
            security = security,
        )
    }

    private fun intMethod(target: Any, name: String): Int? =
        runCatching { target.javaClass.getMethod(name).invoke(target) as? Int }.getOrNull()

    private fun unquote(value: String?): String? {
        if (value == null) return null
        return if (value.length >= 2 && value.first() == '"' && value.last() == '"') {
            value.substring(1, value.length - 1)
        } else {
            value
        }
    }

    companion object {
        private const val TAG = "AppCarPlayHotspot"
        private const val MULTICAST_LOCK_TAG = "carplay-app-hotspot-mdns"

        /** 最近一次成功启动的 LocalOnlyHotspot 实际凭据；连接成功后回写到配置，供下次复用。 */
        @Volatile
        var lastCredentials: AppHotspotCredentials? = null
            private set
    }
}
