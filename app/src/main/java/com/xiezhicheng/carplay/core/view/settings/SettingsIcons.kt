package com.xiezhicheng.carplay.core.view.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * 设置页补充图标（24dp 视口、Material 风格 path）。首页 [com.xiezhicheng.carplay.core.view.design.AppIcons]
 * 里的图标仍由 `HomeIcon` 映射；这里只放设置页独有的图标，避免把设计系统图标表撑大。
 */
object SettingsIcons {

    private fun build(name: String, vararg paths: String): ImageVector {
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        )
        paths.forEach { data ->
            builder.addPath(
                pathData = PathParser().parsePathString(data).toNodes(),
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }
        return builder.build()
    }

    /** 删除设备（垃圾桶）。 */
    val Trash: ImageVector by lazy {
        build(
            "Trash",
            "M6,19c0,1.1 0.9,2 2,2h8c1.1,0 2,-0.9 2,-2V7H6v12zM19,4h-3.5l-1,-1h-5l-1,1H5v2h14V4z",
        )
    }

    /** 高级调试与硬件参数（锁）。 */
    val Lock: ImageVector by lazy {
        build(
            "Lock",
            "M18,8h-1V6c0,-2.76 -2.24,-5 -5,-5S7,3.24 7,6v2H6c-1.1,0 -2,0.9 -2,2v10c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V10c0,-1.1 -0.9,-2 -2,-2zM12,3c1.66,0 3,1.34 3,3v2H9V6c0,-1.66 1.34,-3 3,-3zM12,17c-1.1,0 -2,-0.9 -2,-2s0.9,-2 2,-2 2,0.9 2,2 -0.9,2 -2,2z",
        )
    }

    /** 添加新设备。 */
    val Plus: ImageVector by lazy {
        build(
            "Plus",
            "M19,13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z",
        )
    }

    /** 返回（左箭头）。 */
    val ChevronLeft: ImageVector by lazy {
        build(
            "ChevronLeft",
            "M15.41,7.41L14,6l-6,6 6,6 1.41,-1.41L10.83,12z",
        )
    }

    /** 选中标记。 */
    val Check: ImageVector by lazy {
        build(
            "Check",
            "M9,16.17L4.83,12l-1.42,1.41L9,19 21,7l-1.41,-1.41z",
        )
    }

    /** 上移历史设备（向上箭头）。 */
    val ArrowUp: ImageVector by lazy {
        build(
            "ArrowUp",
            "M7.41,15.41L12,10.83l4.59,4.58L18,14l-6,-6 -6,6z",
        )
    }

    /** 下移历史设备（向下箭头）。 */
    val ArrowDown: ImageVector by lazy {
        build(
            "ArrowDown",
            "M7.41,8.59L12,13.17l4.59,-4.58L18,10l-6,6 -6,-6z",
        )
    }

    /** 断开连接（断开的链环）。 */
    val Unlink: ImageVector by lazy {
        build(
            "Unlink",
            "M17,7h-4v1.9h4c1.71,0 3.1,1.39 3.1,3.1 0,1.07 -0.55,2.01 -1.38,2.56l1.36,1.36C21.16,14.73 22,13.46 22,12c0,-2.76 -2.24,-5 -5,-5zM2,4.27l3.11,3.11C3.29,8.12 2,9.91 2,12c0,2.76 2.24,5 5,5h4v-1.9H7c-1.71,0 -3.1,-1.39 -3.1,-3.1 0,-1.59 1.21,-2.9 2.76,-3.08L9.73,12H8v2h3.73l2,2H13v1.9h2.73L17.46,20 18.88,18.59 3.41,3.13 2,4.27z",
        )
    }
}
