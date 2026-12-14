package com.xiezhicheng.carplay.core.data.system

import android.content.Context
import android.location.Geocoder
import android.os.Build
import android.util.Log
import com.xiezhicheng.carplay.core.model.LocationWeatherInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * 逆地理编码 + 天气查询（Open-Meteo，免 key）。
 *
 * - 定位回调驱动：移动超过 1km 或距上次查询超过 10 分钟才发请求；
 * - 城市名用系统 [Geocoder] 反查（需要在后台线程调用）；
 * - 天气用 Open-Meteo `current` 字段，WMO code 转中文描述；
 * - 失败只记录一次日志，保留上一次成功的数据，不影响首页其它信息。
 */
class LocationWeatherSource(
    context: Context,
    private val carSystemMutableFlow: MutableStateFlow<com.xiezhicheng.carplay.core.model.CarSystemInfo>,
) {
    private val app = context.applicationContext
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "location-weather")
    }

    @Volatile private var lastLat: Double = Double.NaN
    @Volatile private var lastLon: Double = Double.NaN
    @Volatile private var lastFetchMs: Long = 0L
    @Volatile private var lastGeocodeMs: Long = 0L
    @Volatile private var lastWarnMs: Long = 0L
    @Volatile private var cityName: String? = null

    fun onLocation(latitude: Double, longitude: Double) {
        val movedMeters = haversineMeters(lastLat, lastLon, latitude, longitude)
        val stale = System.currentTimeMillis() - lastFetchMs > FETCH_INTERVAL_MS
        if (!movedMeters.isNaN() && movedMeters < MOVE_THRESHOLD_M && !stale) return
        if (executor.isShutdown) return
        lastLat = latitude
        lastLon = longitude
        lastFetchMs = System.currentTimeMillis()
        executor.execute { refresh(latitude, longitude) }
    }

    private fun refresh(latitude: Double, longitude: Double) {
        try {
            if (cityName == null || System.currentTimeMillis() - lastGeocodeMs > GEOCODE_INTERVAL_MS) {
                cityName = reverseGeocode(latitude, longitude) ?: cityName
                lastGeocodeMs = System.currentTimeMillis()
            }
            val weather = fetchWeather(latitude, longitude)
            carSystemMutableFlow.update { old ->
                old.copy(
                    locationWeatherInfo = old.locationWeatherInfo.copy(
                        timestampMs = System.currentTimeMillis(),
                        latitude = latitude,
                        longitude = longitude,
                        cityName = cityName ?: old.locationWeatherInfo.cityName,
                        weatherDesc = weather?.desc ?: old.locationWeatherInfo.weatherDesc,
                        temperature = weather?.temperature ?: old.locationWeatherInfo.temperature,
                        weatherIconKey = weather?.iconKey ?: old.locationWeatherInfo.weatherIconKey,
                        sunriseMs = weather?.sunriseMs?.takeIf { it > 0 } ?: old.locationWeatherInfo.sunriseMs,
                        sunsetMs = weather?.sunsetMs?.takeIf { it > 0 } ?: old.locationWeatherInfo.sunsetMs,
                    ),
                )
            }
        } catch (e: Exception) {
            warnOnce("刷新位置/天气失败: ${e.message}", e)
        }
    }

    private fun reverseGeocode(latitude: Double, longitude: Double): String? {
        if (!Geocoder.isPresent()) return null
        return try {
            @Suppress("DEPRECATION")
            val addresses = Geocoder(app, Locale.SIMPLIFIED_CHINESE)
                .getFromLocation(latitude, longitude, 1)
            val address = addresses?.firstOrNull() ?: return null
            address.locality
                ?: address.subAdminArea
                ?: address.adminArea
                ?: address.featureName
        } catch (e: Exception) {
            warnOnce("逆地理编码失败: ${e.message}", e)
            null
        }
    }

    private data class WeatherData(
        val desc: String,
        val temperature: Float,
        val iconKey: String,
        val sunriseMs: Long,
        val sunsetMs: Long,
    )

    /** 查询当前天气 + 当日日出/日落。 */
    private fun fetchWeather(latitude: Double, longitude: Double): WeatherData? {
        val url = URL(
            "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude" +
                "&current=temperature_2m,weather_code&daily=sunrise,sunset&forecast_days=1&timezone=auto" +
                "&timeformat=unixtime"
        )
        var connection: HttpURLConnection? = null
        return try {
            connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5_000
                readTimeout = 5_000
                requestMethod = "GET"
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                warnOnce("天气接口 HTTP ${connection.responseCode}", null)
                return null
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val current = JSONObject(body).getJSONObject("current")
            val root = JSONObject(body)
            val code = current.optInt("weather_code", -1)
            val temp = current.optDouble("temperature_2m", Double.NaN).toFloat()
            if (temp.isNaN()) return null
            val daily = root.optJSONObject("daily")
            val sunriseMs = parseEpochSeconds(daily?.optJSONArray("sunrise")?.optLong(0, -1L) ?: -1L)
            val sunsetMs = parseEpochSeconds(daily?.optJSONArray("sunset")?.optLong(0, -1L) ?: -1L)
            WeatherData(
                desc = weatherText(code),
                temperature = temp,
                iconKey = code.toString(),
                sunriseMs = sunriseMs,
                sunsetMs = sunsetMs,
            )
        } catch (e: Exception) {
            warnOnce("天气请求失败: ${e.message}", e)
            null
        } finally {
            connection?.disconnect()
        }
    }

    /** Open-Meteo `timeformat=unixtime` 返回 UTC 秒；转成毫秒并拒绝无效值。 */
    private fun parseEpochSeconds(seconds: Long): Long =
        if (seconds in 1_000_000_000L..4_000_000_000L) seconds * 1000L else -1L

    private fun warnOnce(message: String, error: Throwable?) {
        val now = System.currentTimeMillis()
        if (now - lastWarnMs < WARN_INTERVAL_MS) return
        lastWarnMs = now
        Log.w(TAG, message, error)
    }

    fun stop() {
        executor.shutdownNow()
    }

    companion object {
        private const val TAG = "LocationWeather"
        private const val FETCH_INTERVAL_MS = 10 * 60 * 1000L
        private const val GEOCODE_INTERVAL_MS = 60 * 60 * 1000L
        private const val WARN_INTERVAL_MS = 10 * 60 * 1000L
        private const val MOVE_THRESHOLD_M = 1_000.0

        /** WMO weather code → 中文描述（Open-Meteo 文档定义）。 */
        fun weatherText(code: Int): String = when (code) {
            0 -> "晴"
            1 -> "少云"
            2 -> "多云"
            3 -> "阴"
            45, 48 -> "雾"
            51 -> "小毛毛雨"
            53 -> "毛毛雨"
            55 -> "大毛毛雨"
            56, 57 -> "冻毛毛雨"
            61 -> "小雨"
            63 -> "中雨"
            65 -> "大雨"
            66, 67 -> "冻雨"
            71 -> "小雪"
            73 -> "中雪"
            75 -> "大雪"
            77 -> "雪粒"
            80 -> "小阵雨"
            81 -> "阵雨"
            82 -> "强阵雨"
            85 -> "小阵雪"
            86 -> "阵雪"
            95 -> "雷阵雨"
            96, 99 -> "雷暴冰雹"
            else -> "未知"
        }

        private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            if (lat1.isNaN() || lon1.isNaN()) return Double.NaN
            val r = 6_371_000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
                kotlin.math.cos(Math.toRadians(lat1)) * kotlin.math.cos(Math.toRadians(lat2)) *
                kotlin.math.sin(dLon / 2) * kotlin.math.sin(dLon / 2)
            return 2 * r * kotlin.math.asin(kotlin.math.sqrt(a))
        }
    }
}
