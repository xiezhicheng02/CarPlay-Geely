package com.xiezhicheng.carplay.core.view.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * 首页用的手写图标集（24dp 视口，Material 风格 path），不引入 material-icons-extended。
 * 所有图标只描述形状，颜色由 `Icon(tint = ...)` 统一着色。
 */
object AppIcons {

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

    /** 里程（计时器样式） */
    val Mileage: ImageVector by lazy {
        build(
            "Mileage",
            "M11,17c1.1,0 2,-0.9 2,-2s-0.9,-2 -2,-2 -2,0.9 -2,2 0.9,2 2,2zM19.03,7.39l1.42,-1.42c-0.43,-0.51 -0.9,-0.99 -1.41,-1.41l-1.42,1.42C16.07,4.74 14.12,4 12,4c-4.97,0 -9,4.03 -9,9s4.02,9 9,9 9,-4.03 9,-9c0,-2.12 -0.74,-4.07 -1.97,-5.61zM12,20c-3.87,0 -7,-3.13 -7,-7s3.13,-7 7,-7 7,3.13 7,7 -3.13,7 -7,7zM13,1h-2v3h2V1z",
        )
    }

    /** 车速（表盘） */
    val Speed: ImageVector by lazy {
        build(
            "Speed",
            "M12,4a8,8 0 1,0 0,16a8,8 0 0,0 0,-16zM12,6a6,6 0 1,1 0,12a6,6 0 0,1 0,-12zM11,12h2l3,-4l-2.2,5H11z",
        )
    }

    /** 转速（指针表） */
    val Rpm: ImageVector by lazy {
        build(
            "Rpm",
            "M12,3a9,9 0 1,0 0,18a9,9 0 0,0 0,-18zM12,5a7,7 0 1,1 0,14a7,7 0 0,1 0,-14zM8,8h1.6v1.6H8zM14.4,8H16v1.6h-1.6zM6.4,12H8v1.6H6.4zM16,12h1.6v1.6H16zM11,12h2l2.6,3.4l-1.6,1.2L11,14z",
        )
    }

    /** 车门（门+车窗） */
    val Door: ImageVector by lazy {
        build(
            "Door",
            "M5,3h14v18H5z M7,5v5h4V5zM13,5v5h3V5z",
        )
    }

    /** 胎压（轮胎环） */
    val Tire: ImageVector by lazy {
        build(
            "Tire",
            "M12,2a10,10 0 1,0 0,20a10,10 0 0,0 0,-20zM12,4a8,8 0 1,1 0,16a8,8 0 0,1 0,-16zM12,8a4,4 0 1,1 0,8a4,4 0 0,1 0,-8z",
        )
    }

    /** 剩余续航（电池） */
    val Range: ImageVector by lazy {
        build(
            "Range",
            "M15.67,4H14V2h-4v2H8.33C7.6,4 7,4.6 7,5.33v15.33C7,21.4 7.6,22 8.33,22h7.33c0.74,0 1.34,-0.6 1.34,-1.33V5.33C17,4.6 16.4,4 15.67,4z",
        )
    }

    /** 平均油耗（油枪） */
    val Fuel: ImageVector by lazy {
        build(
            "Fuel",
            "M19.77,7.23l0.01,-0.01 -3.72,-3.72L15,4.56l2.11,2.11c-0.94,0.36 -1.61,1.26 -1.61,2.33 0,1.38 1.12,2.5 2.5,2.5 0.36,0 0.69,-0.08 1,-0.21v7.21c0,0.89 -0.73,1.62 -1.62,1.62 -0.89,0 -1.61,-0.72 -1.61,-1.61L15.77,7.71C15.75,7.01 15.24,6.5 14.54,6.5H8.46C7.65,6.5 7,7.15 7,7.96v12.04c0,0.55 0.45,1 1,1h5c0.55,0 1,-0.45 1,-1V10h1.54c0.55,0 1,0.45 1,1v7.15c0,1.61 1.31,2.92 2.92,2.92 1.61,0 2.92,-1.31 2.92,-2.92V9.14c0,-0.73 -0.29,-1.4 -0.76,-1.91zM11,11H8V8h3v3z",
        )
    }

    /** 空调（雪花） */
    val Ac: ImageVector by lazy {
        build(
            "Ac",
            "M22,11h-4.17l3.24,-3.24 -1.41,-1.42L15,11h-2V9l4.66,-4.66 -1.42,-1.41L13,6.17V2h-2v4.17L7.76,2.93 6.34,4.34 11,9v2H9L4.34,6.34 2.93,7.76 6.17,11H2v2h4.17l-3.24,3.24 1.41,1.42L9,13h2v2l-4.66,4.66 1.42,1.41L11,17.83V22h2v-4.17l3.24,3.24 1.42,-1.41L13,15v-2h2l4.66,4.66 1.41,-1.42L17.83,13H22z",
        )
    }

    /** 车窗（四格） */
    val Window: ImageVector by lazy {
        build(
            "Window",
            "M3,3h8v8H3zM13,3h8v8h-8zM3,13h8v8H3zM13,13h8v8h-8z",
        )
    }

    /** 灯光（灯泡/亮光） */
    val Light: ImageVector by lazy {
        build(
            "Light",
            "M6,14c-0.55,0 -1,0.45 -1,1s0.45,1 1,1h12c0.55,0 1,-0.45 1,-1s-0.45,-1 -1,-1H6zM12,4c-4.42,0 -8,3.58 -8,8 0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2 0,-4.42 -3.58,-8 -8,-8z",
        )
    }

    /** 定位 */
    val Location: ImageVector by lazy {
        build(
            "Location",
            "M12,2C8.13,2 5,5.13 5,9c0,5.25 7,13 7,13s7,-7.75 7,-13c0,-3.87 -3.13,-7 -7,-7zM12,11.5c-1.38,0 -2.5,-1.12 -2.5,-2.5s1.12,-2.5 2.5,-2.5 2.5,1.12 2.5,2.5 -1.12,2.5 -2.5,2.5z",
        )
    }

    /** 天气（云） */
    val Cloud: ImageVector by lazy {
        build(
            "Cloud",
            "M19.35,10.04C18.67,6.59 15.64,4 12,4 9.11,4 6.6,5.64 5.35,8.04 2.34,8.36 0,10.91 0,14c0,3.31 2.69,6 6,6h13c2.76,0 5,-2.24 5,-5 0,-2.64 -2.05,-4.78 -4.65,-4.96z",
        )
    }

    /** CarPlay 徽标（圆角方 + 播放三角，近似设计稿） */
    val CarPlay: ImageVector by lazy {
        build(
            "CarPlay",
            "M5,3h14c1.1,0 2,0.9 2,2v14c0,1.1 -0.9,2 -2,2H5c-1.1,0 -2,-0.9 -2,-2V5c0,-1.1 0.9,-2 2,-2z" +
                "M6.5,19h11c0.83,0 1.5,-0.67 1.5,-1.5v-11c0,-0.83 -0.67,-1.5 -1.5,-1.5h-11C5.67,5 5,5.67 5,6.5v11C5,18.33 5.67,19 6.5,19z",
            "M10,8.2l6.2,3.8 -6.2,3.8z",
        )
    }

    /** 手机 */
    val Phone: ImageVector by lazy {
        build(
            "Phone",
            "M17,1.01L7,1c-1.1,0 -2,0.9 -2,2v18c0,1.1 0.9,2 2,2h10c1.1,0 2,-0.9 2,-2V3c0,-1.1 -0.9,-1.99 -2,-1.99zM17,19H7V5h10v14z",
        )
    }

    /** Wi-Fi */
    val Wifi: ImageVector by lazy {
        build(
            "Wifi",
            "M1,9l2,2c4.97,-4.97 13.03,-4.97 18,0l2,-2C16.93,2.93 7.08,2.93 1,9zM9,17l3,3 3,-3c-1.65,-1.66 -4.34,-1.66 -6,0zM5,13l2,2c2.76,-2.76 7.24,-2.76 10,0l2,-2C15.14,9.14 8.87,9.14 5,13z",
        )
    }

    /** USB */
    val Usb: ImageVector by lazy {
        build(
            "Usb",
            "M15,7v4h1v2h-3V5h2L12,2 9,5h2v8H8v-2.07c0.7,-0.37 1.2,-1.08 1.2,-1.93 0,-1.21 -0.99,-2.2 -2.2,-2.2S4.8,7.79 4.8,9c0,0.85 0.5,1.56 1.2,1.93V13c0,1.11 0.89,2 2,2h3v3.05c-0.71,0.37 -1.2,1.1 -1.2,1.95 0,1.22 0.99,2.2 2.2,2.2s2.2,-0.98 2.2,-2.2c0,-0.85 -0.49,-1.58 -1.2,-1.95V15h3c1.11,0 2,-0.89 2,-2v-2h1V7h-4z",
        )
    }

    /** 设置（齿轮） */
    val Settings: ImageVector by lazy {
        build(
            "Settings",
            "M19.14,12.94c0.04,-0.3 0.06,-0.61 0.06,-0.94c0,-0.32 -0.02,-0.64 -0.07,-0.94l2.03,-1.58c0.18,-0.14 0.23,-0.41 0.12,-0.61l-1.92,-3.32c-0.12,-0.22 -0.37,-0.29 -0.59,-0.22l-2.39,0.96c-0.5,-0.38 -1.03,-0.7 -1.62,-0.94L14.4,2.81c-0.04,-0.24 -0.24,-0.41 -0.48,-0.41h-3.84c-0.24,0 -0.43,0.17 -0.47,0.41L9.25,5.35C8.66,5.59 8.12,5.92 7.63,6.29L5.24,5.33c-0.22,-0.08 -0.47,0 -0.59,0.22L2.74,8.87C2.62,9.08 2.66,9.34 2.86,9.48l2.03,1.58C4.84,11.36 4.8,11.69 4.8,12s0.02,0.64 0.07,0.94l-2.03,1.58c-0.18,0.14 -0.23,0.41 -0.12,0.61l1.92,3.32c0.12,0.22 0.37,0.29 0.59,0.22l2.39,-0.96c0.5,0.38 1.03,0.7 1.62,0.94l0.36,2.54c0.05,0.24 0.24,0.41 0.48,0.41h3.84c0.24,0 0.44,-0.17 0.47,-0.41l0.36,-2.54c0.59,-0.24 1.13,-0.56 1.62,-0.94l2.39,0.96c0.22,0.08 0.47,0 0.59,-0.22l1.92,-3.32c0.12,-0.22 0.07,-0.47 -0.12,-0.61L19.14,12.94zM12,15.6c-1.98,0 -3.6,-1.62 -3.6,-3.6s1.62,-3.6 3.6,-3.6s3.6,1.62 3.6,3.6S13.98,15.6 12,15.6z",
        )
    }

    /** 音乐（音符） */
    val MusicNote: ImageVector by lazy {
        build(
            "MusicNote",
            "M12,3v10.55c-0.59,-0.34 -1.27,-0.55 -2,-0.55 -2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4V7h4V3h-6z",
        )
    }

    val Play: ImageVector by lazy { build("Play", "M8,5v14l11,-7z") }
    val Pause: ImageVector by lazy { build("Pause", "M6,19h4L10,5L6,5v14zM14,5v14h4L18,5h-4z") }
    val SkipPrevious: ImageVector by lazy { build("SkipPrevious", "M6,6h2v12L6,18zM9.5,12l8.5,6L18,6z") }
    val SkipNext: ImageVector by lazy { build("SkipNext", "M6,18l8.5,-6L6,6v12zM16,6v12h2L18,6h-2z") }

    /** 音量 */
    val Volume: ImageVector by lazy {
        build(
            "Volume",
            "M3,9v6h4l5,5L12,4L7,9L3,9zM16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v8.05c1.48,-0.73 2.5,-2.25 2.5,-4.02zM14,3.23v2.06c2.89,0.86 5,3.54 5,6.71s-2.11,5.85 -5,6.71v2.06c4.01,-0.91 7,-4.49 7,-8.77s-2.99,-7.86 -7,-8.77z",
        )
    }

    /** 导航同步（旋转箭头） */
    val Sync: ImageVector by lazy {
        build(
            "Sync",
            "M12,4V1L8,5l4,4V6c3.31,0 6,2.69 6,6 0,1.01 -0.25,1.96 -0.7,2.8l1.46,1.46C19.54,15.03 20,13.57 20,12c0,-4.42 -3.58,-8 -8,-8zM12,18c-3.31,0 -6,-2.69 -6,-6 0,-1.01 0.25,-1.96 0.7,-2.8L5.24,7.74C4.46,8.97 4,10.43 4,12c0,4.42 3.58,8 8,8v3l4,-4 -4,-4v3z",
        )
    }

    val ChevronRight: ImageVector by lazy { build("ChevronRight", "M10,6L8.59,7.41 13.17,12l-4.58,4.59L10,18l6,-6z") }

    val Info: ImageVector by lazy {
        build(
            "Info",
            "M11,7h2v2h-2zM11,11h2v6h-2zM12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8 8,3.59 8,8 -3.59,8 -8,8z",
        )
    }

    /** 近光/远光共用的大灯 */
    val Headlight: ImageVector by lazy {
        build(
            "Headlight",
            "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8 8,3.59 8,8 -3.59,8 -8,8zM11,8h2v8h-2z",
        )
    }
}
