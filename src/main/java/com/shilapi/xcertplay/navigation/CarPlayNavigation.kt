package com.shilapi.xcertplay.navigation

import com.shilapi.xcertplay.iap2.wire.Iap2Frame
import com.shilapi.xcertplay.iap2.wire.Iap2Parameter
import com.shilapi.xcertplay.iap2.wire.Iap2ParameterList

/** One lane from iAP2 0x5204 LaneGuidanceInfoUpdate (angles: 0 straight, + right, - left). */
data class LaneGuidanceLane(
    val index: Int,
    val status: Int,
    val angle: Int,
    val highlightAngle: Int?,
) {
    /** The iPhone marks its recommended lane with status 2. */
    val recommended: Boolean get() = status == 2
}

/** Latest route-guidance snapshot decoded from iAP2 0x5201 / 0x5202. */
data class CarPlayNavigationSnapshot(
    val connected: Boolean = false,
    val maneuverType: Int? = null,
    val drivingSide: Int = 0,
    val distanceMeters: Int = 0,
    val road: String = "",
    val arrivalEpochSeconds: Long? = null,
    val remainingSeconds: Long? = null,
    val remainingMeters: Long? = null,
) {
    val hasRoute: Boolean get() = maneuverType != null
}

/**
 * Route guidance that the iPhone pushes over iAP2 while CarPlay navigation is running:
 * 0x5201 RouteGuidanceUpdate (route state / distance / ETA), 0x5202 ManeuverUpdate (next turn)
 * and 0x5204 LaneGuidanceInfoUpdate (lane strip). Hosts read [snapshot] / [lanes] or register
 * [listener] / [laneListener]; callbacks are delivered on the iAP2 reader thread.
 *
 * The session is fed by CarPlayController.onIap2Incoming and switched with [setConnected].
 */
object CarPlayNavigation {
    const val ROUTE_GUIDANCE_UPDATE = 0x5201
    const val ROUTE_GUIDANCE_MANEUVER_UPDATE = 0x5202
    const val LANE_GUIDANCE_UPDATE = 0x5204

    /** Called whenever the route snapshot changes (connected, route started / updated / cleared). */
    @Volatile var listener: ((CarPlayNavigationSnapshot) -> Unit)? = null

    /** Called with every lane strip update; empty list when the strip goes away. */
    @Volatile var laneListener: ((List<LaneGuidanceLane>) -> Unit)? = null

    private val lock = Any()
    private val laneLock = Any()
    private val state = RouteGuidanceState()
    @Volatile private var connected = false
    private var last = CarPlayNavigationSnapshot()
    private var lanes: List<LaneGuidanceLane> = emptyList()

    /** Current snapshot; refreshes time-dependent state (stale route auto-hide). */
    fun snapshot(): CarPlayNavigationSnapshot {
        val changed = synchronized(lock) { publishLocked() }
        changed?.let { listener?.invoke(it) }
        return last
    }

    fun lanes(): List<LaneGuidanceLane> = synchronized(laneLock) { lanes }

    /** Decodes a route / lane guidance frame. Returns true when the frame belongs to this module. */
    fun onFrame(frame: Iap2Frame): Boolean {
        when (frame.messageId) {
            LANE_GUIDANCE_UPDATE -> {
                val parsed = runCatching { parseLanes(frame.payload) }.getOrDefault(emptyList())
                synchronized(laneLock) { lanes = parsed }
                laneListener?.invoke(parsed)
                return true
            }
            ROUTE_GUIDANCE_UPDATE, ROUTE_GUIDANCE_MANEUVER_UPDATE -> {
                val changed = synchronized(lock) {
                    runCatching { state.accept(frame.messageId, frame.payload) }
                    publishLocked()
                }
                changed?.let { listener?.invoke(it) }
                return true
            }
            else -> return false
        }
    }

    fun setConnected(next: Boolean) {
        val changed = synchronized(lock) {
            if (connected == next) return
            connected = next
            if (!next) {
                state.clear()
                synchronized(laneLock) { lanes = emptyList() }
            }
            publishLocked()
        }
        changed?.let { listener?.invoke(it) }
        if (!next) laneListener?.invoke(emptyList())
    }

    fun reset() = setConnected(false)

    private fun publishLocked(): CarPlayNavigationSnapshot? {
        val maneuver = state.current()
        val next = CarPlayNavigationSnapshot(
            connected = connected,
            maneuverType = maneuver?.type,
            drivingSide = maneuver?.drivingSide ?: 0,
            distanceMeters = maneuver?.distanceMeters ?: 0,
            road = maneuver?.road.orEmpty(),
            arrivalEpochSeconds = maneuver?.arrivalEpochSeconds,
            remainingSeconds = maneuver?.remainingSeconds,
            remainingMeters = maneuver?.remainingMeters,
        )
        if (next == last) return null
        last = next
        return next
    }

    private fun parseLanes(payload: ByteArray): List<LaneGuidanceLane> {
        val outer = Iap2ParameterList.parse(payload)
        return outer.all(LANE_INFORMATION).mapNotNull { parameter ->
            val fields = runCatching { Iap2ParameterList.parse(parameter.payload) }.getOrNull()
                ?: return@mapNotNull null
            LaneGuidanceLane(
                index = fields.first(FIELD_INDEX)?.u16() ?: 0,
                status = fields.first(FIELD_STATUS)?.u8() ?: 0,
                angle = fields.first(FIELD_ANGLE)?.s16() ?: 0,
                highlightAngle = fields.first(FIELD_ANGLE_HIGHLIGHT)?.s16(),
            )
        }.sortedBy { it.index }
    }

    private fun Iap2Parameter.u16(): Int =
        if (payload.size >= 2) ((payload[0].toInt() and 0xff) shl 8) or (payload[1].toInt() and 0xff) else 0

    private fun Iap2Parameter.u8(): Int = payload.firstOrNull()?.toInt()?.and(0xff) ?: 0

    private fun Iap2Parameter.s16(): Int = u16().let { if (it and 0x8000 != 0) it - 0x10000 else it }

    private const val LANE_INFORMATION = 0x0002
    private const val FIELD_INDEX = 0x0000
    private const val FIELD_STATUS = 0x0001
    private const val FIELD_ANGLE = 0x0002
    private const val FIELD_ANGLE_HIGHLIGHT = 0x0003
}

/** Minimal iAP2 route-guidance decoder (TLV based; keeps the latest maneuver instructions). */
private data class RouteGuidanceView(
    val distanceMeters: Int,
    val type: Int,
    val drivingSide: Int,
    val road: String,
    val remainingSeconds: Long?,
    val remainingMeters: Long?,
    val arrivalEpochSeconds: Long?,
)

private class RouteGuidanceState(
    private val nanoTime: () -> Long = System::nanoTime,
    private val staleRouteNs: Long = STALE_ROUTE_NS,
    private val emptyListHideNs: Long = EMPTY_LIST_HIDE_NS,
) {
    private data class Maneuver(val type: Int, val drivingSide: Int, val afterRoad: String)

    private val maneuvers = mutableMapOf<Int, Maneuver>()
    private var routeActive = false
    private var activeIndex = -1
    private var distanceMeters = 0
    private var currentRoad = ""
    private var arrivalEpochSeconds: Long? = null
    private var remainingSeconds: Long? = null
    private var remainingMeters: Long? = null
    private var emptyListSinceNs: Long? = null
    private var lastRouteUpdateNs: Long? = null

    fun accept(messageId: Int, payload: ByteArray) {
        if (!validTlvs(payload)) return
        when (messageId) {
            CarPlayNavigation.ROUTE_GUIDANCE_UPDATE -> parseRouteUpdate(payload)
            CarPlayNavigation.ROUTE_GUIDANCE_MANEUVER_UPDATE -> parseManeuverUpdate(payload)
        }
    }

    fun current(): RouteGuidanceView? {
        val maneuver = activeManeuver() ?: return null
        return RouteGuidanceView(
            distanceMeters = distanceMeters,
            type = maneuver.type,
            drivingSide = maneuver.drivingSide,
            road = maneuver.afterRoad.ifEmpty { currentRoad },
            remainingSeconds = remainingSeconds,
            remainingMeters = remainingMeters,
            arrivalEpochSeconds = arrivalEpochSeconds,
        )
    }

    fun clear() {
        routeActive = false
        activeIndex = -1
        distanceMeters = 0
        currentRoad = ""
        arrivalEpochSeconds = null
        remainingSeconds = null
        remainingMeters = null
        emptyListSinceNs = null
        lastRouteUpdateNs = null
        maneuvers.clear()
    }

    private fun activeManeuver(): Maneuver? {
        if (!routeActive || activeIndex < 0) return null
        val updated = lastRouteUpdateNs ?: return null
        if (nanoTime() - updated >= staleRouteNs) return null
        val emptySince = emptyListSinceNs
        if (emptySince != null && nanoTime() - emptySince >= emptyListHideNs) return null
        return maneuvers[activeIndex]
    }

    private fun parseRouteUpdate(data: ByteArray) {
        lastRouteUpdateNs = nanoTime()
        var state: Int? = null
        var distance: Int? = null
        var firstManeuver: Int? = null
        var listPresent = false
        forEachTlv(data) { type, value, valueLength ->
            when {
                type == 0x01 && valueLength >= 1 -> state = data[value].toInt() and 0xff
                type == 0x03 -> currentRoad = utf8(data, value, valueLength)
                type == 0x05 && valueLength >= 8 -> arrivalEpochSeconds = u64(data, value).takeIf { it > 0 }
                type == 0x06 && valueLength >= 8 -> remainingSeconds = u64(data, value)
                type == 0x07 && valueLength >= 4 -> remainingMeters = u32(data, value)
                type == 0x0a && valueLength >= 4 -> {
                    distance = u32(data, value).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                }
                type == 0x0d -> {
                    listPresent = true
                    if (valueLength >= 2) firstManeuver = u16(data, value)
                }
            }
        }

        // Only NoRouteSet (0) and Arrived (2) end the route.
        if (state == 0 || state == 2) {
            clear()
            return
        }
        // The iPhone briefly sends an empty current list around reroutes; keep the cached details
        // and hide only when it stays empty.
        if (listPresent && firstManeuver == null) {
            if (emptyListSinceNs == null) emptyListSinceNs = nanoTime()
            return
        }
        if (firstManeuver != null) emptyListSinceNs = null
        if (state != null) routeActive = true
        if (firstManeuver != null) {
            activeIndex = firstManeuver!!
            routeActive = true
        }
        if (distance != null) distanceMeters = distance!!.coerceAtLeast(0)
    }

    private fun parseManeuverUpdate(data: ByteArray) {
        var index: Int? = null
        var type: Int? = null
        var drivingSide = 0
        var afterRoad = ""
        forEachTlv(data) { id, value, valueLength ->
            when {
                id == 0x01 && valueLength >= 2 -> index = u16(data, value)
                id == 0x03 && valueLength >= 1 -> type = data[value].toInt() and 0xff
                id == 0x04 -> afterRoad = utf8(data, value, valueLength)
                id == 0x08 && valueLength >= 1 -> drivingSide = data[value].toInt() and 0xff
            }
        }
        if (index != null && type != null) maneuvers[index!!] = Maneuver(type!!, drivingSide, afterRoad)
    }

    private inline fun forEachTlv(data: ByteArray, block: (Int, Int, Int) -> Unit) {
        var offset = 0
        while (offset < data.size) {
            val length = u16(data, offset)
            block(u16(data, offset + 2), offset + TLV_HEADER_BYTES, length - TLV_HEADER_BYTES)
            offset += length
        }
    }

    private fun validTlvs(data: ByteArray): Boolean {
        var offset = 0
        while (offset < data.size) {
            if (offset + TLV_HEADER_BYTES > data.size) return false
            val length = u16(data, offset)
            if (length < TLV_HEADER_BYTES || length > data.size - offset) return false
            offset += length
        }
        return offset == data.size
    }

    private fun u16(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xff) shl 8) or (data[offset + 1].toInt() and 0xff)

    private fun u32(data: ByteArray, offset: Int): Long =
        ((data[offset].toLong() and 0xff) shl 24) or
            ((data[offset + 1].toLong() and 0xff) shl 16) or
            ((data[offset + 2].toLong() and 0xff) shl 8) or
            (data[offset + 3].toLong() and 0xff)

    private fun u64(data: ByteArray, offset: Int): Long = (u32(data, offset) shl 32) or u32(data, offset + 4)

    // iAP2 utf8 parameters are NUL-terminated.
    private fun utf8(data: ByteArray, offset: Int, length: Int): String {
        var end = offset
        while (end < offset + length && data[end] != 0.toByte()) end++
        return String(data, offset, end - offset, Charsets.UTF_8).trim()
    }

    companion object {
        private const val TLV_HEADER_BYTES = 4
        private const val STALE_ROUTE_NS = 30_000_000_000L
        private const val EMPTY_LIST_HIDE_NS = 3_000_000_000L
    }
}
