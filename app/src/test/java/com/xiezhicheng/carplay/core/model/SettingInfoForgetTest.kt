package com.xiezhicheng.carplay.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingInfoForgetTest {

    private fun sample(): SettingInfo = SettingInfo(
        themeMode = ThemeMode.DARK,
        bluetoothDeviceInfo = BluetoothDeviceInfo(
            macAddress = "78:FB:D8:BB:E6:70",
            deviceName = "xiezciPhone",
            connectState = BluetoothConnectState.CONNECTED,
        ),
        usbDeviceInfo = UsbDeviceInfo(
            vendorId = 0x05AC,
            productId = 0x12A8,
            deviceName = "iPhone",
            serial = "SERIAL-1",
        ),
        lastCarPlayConnectedAtMs = 1_700_000_000_000L,
        carPlayEngine = CarPlayEngineSettings.Default.copy(
            transport = CarPlayTransportMode.WIRELESS,
            hostMac = "02:11:22:33:44:55",
            hotspotMode = CarPlayHotspotMode.MANUAL,
            hotspotSsid = "CarPlay-Geely",
            hotspotPassword = "carplay1234",
            hotspotBand = CarPlayHotspotBand.GHZ_5,
            hotspotChannel = 36,
            hotspotSecurity = CarPlayHotspotSecurity.WPA2,
            hotspotInterfaceName = "ap0",
            hotspotInterfaceCode = "code-1",
            localMfiCertificateUri = "file:///cert.p7b",
        ),
        carPlayIdentity = CarPlayIdentitySettings(
            pairingId = "pair-1",
            privateKeyBase64 = "priv",
            publicKeyBase64 = "pub",
            pairings = mapOf("controller-1" to "long-term-key"),
            lockdownRecord = CarPlayLockdownRecord(hostId = "host-1"),
        ),
        mainHubAreaConfig = CarPlayRenderAreaConfig(viewportWidth = 1280, viewportHeight = 720),
    )

    @Test
    fun forgetSavedDeviceClearsDeviceHotspotAndPairings() {
        val forgotten = sample().forgetSavedDevice()

        assertEquals(BluetoothDeviceInfo.Empty, forgotten.bluetoothDeviceInfo)
        assertEquals(UsbDeviceInfo.Empty, forgotten.usbDeviceInfo)
        assertEquals(0L, forgotten.lastCarPlayConnectedAtMs)

        val engine = forgotten.carPlayEngine
        assertEquals("", engine.hotspotSsid)
        assertEquals("", engine.hotspotPassword)
        assertEquals(CarPlayHotspotBand.AUTO, engine.hotspotBand)
        assertEquals(0, engine.hotspotChannel)
        assertEquals(CarPlayHotspotSecurity.WPA2, engine.hotspotSecurity)
        assertEquals("", engine.hotspotInterfaceName)
        assertEquals("", engine.hotspotInterfaceCode)
        assertEquals(CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT, engine.hotspotMode)
        assertEquals(CarPlayTransportMode.WIRELESS, engine.transport)

        assertTrue(forgotten.carPlayIdentity.pairings.isEmpty())
        assertNull(forgotten.carPlayIdentity.lockdownRecord)
    }

    @Test
    fun forgetSavedDeviceKeepsIdentityKeysThemeAndEngineNonDeviceSettings() {
        val forgotten = sample().forgetSavedDevice()

        // MFi 身份密钥保留（只清配对记录）。
        assertEquals("pair-1", forgotten.carPlayIdentity.pairingId)
        assertEquals("priv", forgotten.carPlayIdentity.privateKeyBase64)
        assertEquals("pub", forgotten.carPlayIdentity.publicKeyBase64)

        // 主题、渲染区域与引擎其他参数保留。
        assertEquals(ThemeMode.DARK, forgotten.themeMode)
        assertEquals(1280, forgotten.mainHubAreaConfig.viewportWidth)
        assertEquals("02:11:22:33:44:55", forgotten.carPlayEngine.hostMac)
        assertEquals("file:///cert.p7b", forgotten.carPlayEngine.localMfiCertificateUri)

        // 空配置再次忘记不抛异常且仍为空。
        val again = forgotten.forgetSavedDevice()
        assertEquals(BluetoothDeviceInfo.Empty, again.bluetoothDeviceInfo)
        assertFalse(again.usbDeviceInfo.isPresent)
    }
}
