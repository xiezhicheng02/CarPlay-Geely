package com.xiezhicheng.carplay.core.view.home

import com.xiezhicheng.carplay.core.model.AcCirculation
import com.xiezhicheng.carplay.core.model.AcMode
import com.xiezhicheng.carplay.core.model.CarPlayConnectionType
import com.xiezhicheng.carplay.core.model.Doors
import com.xiezhicheng.carplay.core.model.LightState
import com.xiezhicheng.carplay.core.model.TirePressures
import com.xiezhicheng.carplay.core.model.WindowSummary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 首页文案与格式化。
 *
 * 统一规则：数据缺失显示 "--"；不编造数字。UI 组件只渲染这里产出的字符串。
 */
object HomeTexts {

    private val zh: Locale = Locale.SIMPLIFIED_CHINESE

    // region 顶部时间

    /** 日出/日落数据未就绪时的回退：06:00 之前或 18:00 之后视为夜间。 */
    fun fallbackNight(nowMs: Long): Boolean {
        val hour = Calendar.getInstance(zh).apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY)
        return hour < 6 || hour >= 18
    }

    fun clock(nowMs: Long): String =
        SimpleDateFormat("HH:mm", zh).format(Date(nowMs))

    fun date(nowMs: Long): String =
        SimpleDateFormat("M月d日", zh).format(Date(nowMs))

    fun weekday(nowMs: Long): String {
        val calendar = Calendar.getInstance(zh).apply { timeInMillis = nowMs }
        return when (calendar.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "星期一"
            Calendar.TUESDAY -> "星期二"
            Calendar.WEDNESDAY -> "星期三"
            Calendar.THURSDAY -> "星期四"
            Calendar.FRIDAY -> "星期五"
            Calendar.SATURDAY -> "星期六"
            else -> "星期日"
        }
    }

    /** 上次连接距今：今天 / 昨天 / N 天前；未知返回 null。 */
    fun relativeDay(lastMs: Long, nowMs: Long): String? {
        if (lastMs <= 0L) return null
        val oneDay = 24 * 60 * 60 * 1000L
        val todayStart = Calendar.getInstance(zh).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return when {
            lastMs >= todayStart -> "今天"
            lastMs >= todayStart - oneDay -> "昨天"
            else -> "${((todayStart - lastMs) / oneDay) + 1} 天前"
        }
    }

    // endregion

    // region 车辆概览

    fun speed(kmh: Int?): String = if (kmh == null) "--" else "$kmh km/h"

    fun speedCaption(kmh: Int?): String = if (kmh == null) "暂无车速信号" else "当前车速"

    fun rpm(value: Int?): String = if (value == null) "--" else "$value rpm"

    fun rpmCaption(value: Int?): String = if (value == null) "暂无转速信号" else "发动机转速"

    fun doors(doors: Doors): String = when (doors.anyOpen) {
        true -> "有车门未关"
        false -> "已全部关闭"
        null -> "未知"
    }

    fun doorsCaption(doors: Doors, locked: Boolean?): String = when {
        doors.anyOpen == true -> "请注意车门"
        locked == true -> "车门已上锁"
        locked == false -> "车门未上锁"
        else -> "车门状态暂未获取"
    }

    fun tireSummary(tires: TirePressures): String {
        val values = listOfNotNull(
            tires.frontLeftKpa, tires.frontRightKpa, tires.rearLeftKpa, tires.rearRightKpa
        )
        if (values.isEmpty()) return "--"
        val min = values.min() / 100f
        val max = values.max() / 100f
        return if (kotlin.math.abs(max - min) < 0.05f) {
            "%.1f bar".format(zh, max)
        } else {
            "%.1f–%.1f bar".format(zh, min, max)
        }
    }

    fun tireCaption(tires: TirePressures): String =
        if (listOfNotNull(tires.frontLeftKpa, tires.frontRightKpa, tires.rearLeftKpa, tires.rearRightKpa).isEmpty())
            "暂无胎压信号" else "四轮胎压"


    fun mileage(totalKm: Int?): String =
        if (totalKm == null) "--" else "${formatThousands(totalKm)} km"

    fun trip(km: Float?): String =
        if (km == null) "本次行程 --" else "本次行程 ${"%.1f".format(zh, km)} km"

    fun range(remainKm: Int?): String =
        if (remainKm == null) "--" else "$remainKm km"

    fun fuelCaption(percent: Int?): String =
        if (percent == null) "油量 --" else "油量 $percent%"

    fun consumption(value: Float?): String =
        if (value == null) "--" else "${"%.1f".format(zh, value)} L/100km"

    fun consumptionCaption(value: Float?): String =
        if (value == null) "暂无油耗信号" else "近 100 km 平均"

    fun acValue(targetC: Float?): String =
        if (targetC == null) "--" else "${"%.1f".format(zh, targetC)} ℃"

    fun acCaption(mode: AcMode?, circulation: AcCirculation?): String {
        val parts = buildList {
            when (mode) {
                AcMode.AUTO -> add("自动")
                AcMode.MANUAL -> add("手动")
                null -> Unit
            }
            when (circulation) {
                AcCirculation.INNER -> add("内循环")
                AcCirculation.OUTER -> add("外循环")
                null -> Unit
            }
        }
        return if (parts.isEmpty()) "空调状态 --" else parts.joinToString(" · ")
    }

    fun windowSummary(summary: WindowSummary): String = when (summary) {
        WindowSummary.ALL_CLOSED -> "已全部关闭"
        WindowSummary.PARTIALLY_OPEN -> "部分开启"
        WindowSummary.UNKNOWN -> "未知"
    }

    fun windowCaption(summary: WindowSummary): String = when (summary) {
        WindowSummary.ALL_CLOSED -> "4 扇 · 天窗关闭"
        WindowSummary.PARTIALLY_OPEN -> "部分车窗开启"
        WindowSummary.UNKNOWN -> "暂未获取"
    }

    fun lightState(state: LightState): String = when (state) {
        LightState.OFF -> "灯光关闭"
        LightState.PARKING_LIGHT -> "示宽灯"
        LightState.LOW_BEAM -> "近光灯"
        LightState.HIGH_BEAM -> "远光灯"
        LightState.AUTO_LOW_BEAM -> "自动大灯"
        LightState.UNKNOWN -> "未知"
    }

    fun lightCaption(state: LightState): String = when (state) {
        LightState.OFF -> "灯光已关闭"
        LightState.PARKING_LIGHT -> "示宽灯"
        LightState.LOW_BEAM -> "示宽灯 · 自动大灯"
        LightState.HIGH_BEAM -> "远光灯 · 自动大灯"
        LightState.AUTO_LOW_BEAM -> "自动大灯"
        LightState.UNKNOWN -> "暂未获取"
    }

    private fun formatThousands(value: Int): String =
        String.format(zh, "%,d", value)

    // endregion

    // region CarPlay

    fun connectionType(type: CarPlayConnectionType): String = when (type) {
        CarPlayConnectionType.WIRED_USB -> "USB 数据线"
        CarPlayConnectionType.WIRELESS_BT_WIFI -> "无线连接"
        CarPlayConnectionType.UNKNOWN -> "连接方式未知"
    }

    fun carPlayStatus(connected: Boolean): String = if (connected) "投屏中" else "未连接"

    fun lastConnected(phoneName: String, lastMs: Long, nowMs: Long): String {
        if (phoneName.isBlank()) return "配对后可快速连接"
        val relative = relativeDay(lastMs, nowMs)
        return if (relative == null) {
            "上次连接 $phoneName"
        } else {
            "上次连接 $phoneName · $relative"
        }
    }

    fun mediaDuration(ms: Long): String {
        if (ms <= 0L) return "--:--"
        val totalSeconds = ms / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return "%d:%02d".format(zh, minutes, seconds)
    }

    // endregion
}
