package com.xiezhicheng.carplay.core.view.design

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * 首页用到的语义图标枚举。
 *
 * UI 状态里只保存枚举，不保存 `ImageVector`，方便做 preview / 单元测试；
 * 渲染时再通过 [iconVector] 映射到 [AppIcons]。
 */
enum class HomeIcon {
    MILEAGE,
    RANGE,
    FUEL,
    AC,
    WINDOW,
    LIGHT,
    CARPLAY,
    PHONE,
    WIFI,
    USB,
    SETTINGS,
    MUSIC,
    PLAY,
    PAUSE,
    PREVIOUS,
    NEXT,
    VOLUME,
    LOCATION,
    CLOUD,
    SYNC,
    CHEVRON_RIGHT,
    INFO,
    HEADLIGHT,
    SPEED,
    RPM,
    DOOR,
    TIRE,
}

fun HomeIcon.iconVector(): ImageVector = when (this) {
    HomeIcon.MILEAGE -> AppIcons.Mileage
    HomeIcon.RANGE -> AppIcons.Range
    HomeIcon.FUEL -> AppIcons.Fuel
    HomeIcon.AC -> AppIcons.Ac
    HomeIcon.WINDOW -> AppIcons.Window
    HomeIcon.LIGHT -> AppIcons.Light
    HomeIcon.CARPLAY -> AppIcons.CarPlay
    HomeIcon.PHONE -> AppIcons.Phone
    HomeIcon.WIFI -> AppIcons.Wifi
    HomeIcon.USB -> AppIcons.Usb
    HomeIcon.SETTINGS -> AppIcons.Settings
    HomeIcon.MUSIC -> AppIcons.MusicNote
    HomeIcon.PLAY -> AppIcons.Play
    HomeIcon.PAUSE -> AppIcons.Pause
    HomeIcon.PREVIOUS -> AppIcons.SkipPrevious
    HomeIcon.NEXT -> AppIcons.SkipNext
    HomeIcon.VOLUME -> AppIcons.Volume
    HomeIcon.LOCATION -> AppIcons.Location
    HomeIcon.CLOUD -> AppIcons.Cloud
    HomeIcon.SYNC -> AppIcons.Sync
    HomeIcon.CHEVRON_RIGHT -> AppIcons.ChevronRight
    HomeIcon.INFO -> AppIcons.Info
    HomeIcon.HEADLIGHT -> AppIcons.Headlight
    HomeIcon.SPEED -> AppIcons.Speed
    HomeIcon.RPM -> AppIcons.Rpm
    HomeIcon.DOOR -> AppIcons.Door
    HomeIcon.TIRE -> AppIcons.Tire
}
