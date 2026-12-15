package com.xiezhicheng.carplay

import com.shilapi.xcertplay.airplay.AirPlayIdentity
import com.shilapi.xcertplay.orchestration.CarPlayTransport
import com.shilapi.xcertplay.orchestration.ManualHotspotBand
import com.shilapi.xcertplay.orchestration.ManualHotspotSecurity
import com.shilapi.xcertplay.orchestration.MfiTarget
import com.shilapi.xcertplay.orchestration.WirelessHotspotMode
import com.shilapi.xcertplay.transport.LockdownPairRecord
import com.xiezhicheng.carplay.core.data.system.AppHotspotCredentials
import com.xiezhicheng.carplay.core.data.system.CarPlayConfigMapper
import com.xiezhicheng.carplay.core.model.CarPlayEngineSettings
import com.xiezhicheng.carplay.core.model.CarPlayHotspotBand
import com.xiezhicheng.carplay.core.model.CarPlayHotspotMode
import com.xiezhicheng.carplay.core.model.CarPlayHotspotSecurity
import com.xiezhicheng.carplay.core.model.CarPlayIdentitySettings
import com.xiezhicheng.carplay.core.model.CarPlayLockdownRecord
import com.xiezhicheng.carplay.core.model.CarPlayMfiMode
import com.xiezhicheng.carplay.core.model.CarPlayTransportMode
import com.xiezhicheng.carplay.core.model.SettingInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class CarPlayConfigMapperTest {

    private fun settings(engine: CarPlayEngineSettings = CarPlayEngineSettings.Default) =
        SettingInfo(carPlayEngine = engine)

    @Test
    fun defaultConfigIsWirelessWithOfflineMfiAndUsable() {
        val launch = CarPlayConfigMapper.build(
            settings(),
            1440,
            1920,
            hasPermission = false,
            offlineCertificateUri = "content://com.xiezhicheng.carplay.offline-mfi/offline_mfi/certificate.p7b",
            offlinePrivateKeyUri = "content://com.xiezhicheng.carplay.offline-mfi/offline_mfi/identity.pk8",
        )

        val runtime = launch.runtimeConfig
        assertEquals(CarPlayTransport.WIRELESS, runtime.transport)
        assertEquals(MfiTarget.LOCAL_FILES, runtime.mfiTarget)
        assertEquals("content://com.xiezhicheng.carplay.offline-mfi/offline_mfi/certificate.p7b", runtime.localMfiCertificateUri)
        assertEquals("content://com.xiezhicheng.carplay.offline-mfi/offline_mfi/identity.pk8", runtime.localMfiPrivateKeyUri)
        assertEquals(WirelessHotspotMode.LOCAL_ONLY_HOTSPOT, runtime.wirelessHotspotMode)
        assertFalse(runtime.locationReportingEnabled)
        assertEquals("CarPlay-Geely", runtime.label)
        assertEquals("fe80::2", runtime.linkLocal)
        assertTrue(runtime.identification.serialNumber.isNotBlank())
        val wireless = runtime.identification.wireless
        assertNotNull(wireless)
        assertEquals("CarPlay-Geely", wireless!!.ssid)

        val airPlay = launch.airPlayConfig
        assertEquals("CarPlay-Geely", airPlay.deviceName)
        assertTrue(airPlay.deviceId.matches(Regex("([0-9A-F]{2}:){5}[0-9A-F]{2}")))
        assertEquals(airPlay.deviceId, airPlay.btMac)
        assertEquals(airPlay.deviceId, runtime.identification.wireless!!.bluetoothMac)
        assertEquals(1440, airPlay.main.widthPixels)
        assertEquals(1920, airPlay.main.heightPixels)
        assertEquals(60, airPlay.main.fps)
        assertTrue(airPlay.wirelessAudio)
    }

    @Test
    fun appOwnedLocalHotspotIsAttachedInManualMode() {
        val launch = CarPlayConfigMapper.build(
            settings(), 1080, 1920, hasPermission = false,
            offlineCertificateUri = "content://x/certificate.p7b",
            offlinePrivateKeyUri = "content://x/identity.pk8",
            appHotspot = AppHotspotCredentials(
                ssid = "CarPlay-1234",
                passphrase = "abcdefgh",
                band = ManualHotspotBand.GHZ_2_4,
                channel = 6,
                security = ManualHotspotSecurity.WPA2,
            ),
        )
        val runtime = launch.runtimeConfig
        assertEquals(CarPlayTransport.WIRELESS, runtime.transport)
        assertEquals(WirelessHotspotMode.MANUAL, runtime.wirelessHotspotMode)
        assertEquals("CarPlay-1234", runtime.manualHotspotSsid)
        assertEquals("abcdefgh", runtime.manualHotspotPassphrase)
        assertEquals(ManualHotspotBand.GHZ_2_4, runtime.manualHotspotBand)
        assertEquals(6, runtime.manualHotspotChannel)
        assertEquals(ManualHotspotSecurity.WPA2, runtime.manualHotspotSecurity)
        assertEquals("CarPlay-1234", runtime.identification.wireless!!.ssid)
    }

    @Test
    fun wirelessManualHotspotIsNormalized() {
        val engine = CarPlayEngineSettings(
            transport = CarPlayTransportMode.WIRELESS,
            hotspotMode = CarPlayHotspotMode.MANUAL,
            hotspotSsid = "MyCarPlay",
            hotspotPassword = "12345678",
            hotspotBand = CarPlayHotspotBand.GHZ_5,
            hotspotChannel = 149,
            hotspotSecurity = CarPlayHotspotSecurity.WPA2,
        )
        val launch = CarPlayConfigMapper.build(settings(engine), 1920, 1080, hasPermission = false, existingIdentity = AirPlayIdentity.generate())

        val runtime = launch.runtimeConfig
        assertEquals(CarPlayTransport.WIRELESS, runtime.transport)
        assertEquals(WirelessHotspotMode.MANUAL, runtime.wirelessHotspotMode)
        assertEquals("MyCarPlay", runtime.manualHotspotSsid)
        assertEquals("12345678", runtime.manualHotspotPassphrase)
        assertEquals(ManualHotspotBand.GHZ_5, runtime.manualHotspotBand)
        assertEquals(149, runtime.manualHotspotChannel)
        assertEquals(ManualHotspotSecurity.WPA2, runtime.manualHotspotSecurity)
        val wireless = runtime.identification.wireless
        assertNotNull(wireless)
        assertEquals("MyCarPlay", wireless!!.ssid)
        assertEquals(launch.airPlayConfig.deviceId, wireless.bluetoothMac)
        assertTrue(launch.airPlayConfig.wirelessAudio)
    }

    @Test
    fun invalidManualHotspotFallsBackToOpenAndAutoChannel() {
        val engine = CarPlayEngineSettings(
            transport = CarPlayTransportMode.WIRELESS,
            hotspotMode = CarPlayHotspotMode.MANUAL,
            hotspotSsid = "  ",
            hotspotPassword = "short",
            hotspotBand = CarPlayHotspotBand.GHZ_2_4,
            hotspotChannel = 100,
            hotspotSecurity = CarPlayHotspotSecurity.WPA3,
        )
        val launch = CarPlayConfigMapper.build(settings(engine), 1280, 720, hasPermission = false)
        val runtime = launch.runtimeConfig
        assertEquals("CarPlay-Geely", runtime.manualHotspotSsid)
        assertNull(runtime.manualHotspotPassphrase)
        assertEquals(ManualHotspotSecurity.OPEN, runtime.manualHotspotSecurity)
        assertEquals(0, runtime.manualHotspotChannel)
        assertEquals("CarPlay-Geely", runtime.identification.wireless!!.ssid)
    }

    @Test
    fun missingMfiTargetOptionsFallBackToUsbCh341() {
        val i2c = CarPlayConfigMapper.build(settings(CarPlayEngineSettings(mfiMode = CarPlayMfiMode.I2C)), 1280, 720, false)
        assertEquals(MfiTarget.USB_CH341, i2c.runtimeConfig.mfiTarget)

        val remote = CarPlayConfigMapper.build(settings(CarPlayEngineSettings(mfiMode = CarPlayMfiMode.REMOTE)), 1280, 720, false)
        assertEquals(MfiTarget.USB_CH341, remote.runtimeConfig.mfiTarget)

        val noIdentity = CarPlayConfigMapper.build(settings(CarPlayEngineSettings(mfiMode = CarPlayMfiMode.LOCAL_FILES)), 1280, 720, false)
        assertEquals(MfiTarget.USB_CH341, noIdentity.runtimeConfig.mfiTarget)

        val local = CarPlayConfigMapper.build(
            settings(CarPlayEngineSettings(mfiMode = CarPlayMfiMode.LOCAL_FILES)),
            1280, 720, false,
            offlineCertificateUri = "content://x/certificate.p7b",
            offlinePrivateKeyUri = "content://x/identity.pk8",
        )
        assertEquals(MfiTarget.LOCAL_FILES, local.runtimeConfig.mfiTarget)

        val validI2c = CarPlayConfigMapper.build(
            settings(CarPlayEngineSettings(mfiMode = CarPlayMfiMode.I2C, i2cPath = "/dev/i2c-6")),
            1280, 720, false,
        )
        assertEquals(MfiTarget.I2C, validI2c.runtimeConfig.mfiTarget)
        assertEquals("/dev/i2c-6", validI2c.runtimeConfig.linuxI2cPath)
    }

    @Test
    fun identityIsGeneratedAndRoundTrips() {
        val launch = CarPlayConfigMapper.build(settings(), 1280, 720, false)
        assertTrue(launch.identityGenerated)
        assertTrue(launch.identity.publicKey.isNotEmpty())

        val stored = CarPlayIdentitySettings(
            pairingId = launch.identity.pairingId,
            privateKeyBase64 = CarPlayConfigMapper.encode(launch.identity.privateKey),
            publicKeyBase64 = CarPlayConfigMapper.encode(launch.identity.publicKey),
            pairings = mapOf("controller-1" to launch.identity.publicKeyHex),
        )
        val restored = CarPlayConfigMapper.identityFromSettings(stored)
        assertNotNull(restored)
        assertEquals(launch.identity.pairingId, restored!!.pairingId)
        assertTrue(launch.identity.publicKey.contentEquals(restored.publicKey))

        val reused = CarPlayConfigMapper.build(
            settings().copy(carPlayIdentity = stored.copy(pairingId = "p-1", privateKeyBase64 = "", publicKeyBase64 = "")),
            1280, 720, false,
            existingIdentity = restored,
        )
        assertFalse(reused.identityGenerated)
        assertEquals(restored.pairingId, reused.identity.pairingId)
        assertEquals(stored.pairings, reused.pairings)
    }

    @Test
    fun lockdownRecordRoundTrips() {
        val raw = LockdownPairRecord.restore(
            hostId = "HOST",
            systemBuid = "BUID",
            wifiMacAddress = "02:00:00:00:00:02",
            devicePublicKeyPem = "dev-pub".toByteArray(),
            deviceCertificatePem = "dev-cert".toByteArray(),
            hostPrivateKeyPem = "host-key".toByteArray(),
            hostCertificatePem = "host-cert".toByteArray(),
            rootPrivateKeyPem = "root-key".toByteArray(),
            rootCertificatePem = "root-cert".toByteArray(),
        )
        val record: CarPlayLockdownRecord = CarPlayConfigMapper.toLockdownRecord(raw)
        val restored = CarPlayConfigMapper.restoreLockdown(record)
        assertNotNull(restored)
        assertEquals("HOST", restored!!.hostId)
        assertEquals("BUID", restored.systemBuid)
        assertTrue("dev-pub".toByteArray().contentEquals(restored.devicePublicKeyPem))

        assertNull(
            CarPlayConfigMapper.restoreLockdown(
                record.copy(hostId = "", devicePublicKeyPem = ""),
            ),
        )
        // 损坏的 Base64 视为没有配对记录
        assertNull(CarPlayConfigMapper.restoreLockdown(record.copy(deviceCertificatePem = "%%%")))
    }

    @Test
    fun invalidNetworkFieldsFallBackToSafeDefaults() {
        val launch = CarPlayConfigMapper.build(
            settings(
                CarPlayEngineSettings(
                    hostMac = "not-a-mac",
                    linkLocal = "not-ipv6",
                    ch341VendorId = -1,
                    ch341ProductId = 999999,
                    ch341MfiResetGpio = 9,
                    availableCurrentMilliAmps = 999999,
                    fps = 240,
                ),
            ),
            800, 600, false,
        )
        val runtime = launch.runtimeConfig
        assertTrue(launch.airPlayConfig.deviceId.matches(Regex("([0-9A-F]{2}:){5}[0-9A-F]{2}")))
        assertEquals(launch.airPlayConfig.deviceId, launch.airPlayConfig.btMac)
        assertEquals("fe80::2", runtime.linkLocal)
        assertNull(runtime.ch341MfiResetGpio)
        assertEquals(0xffff, runtime.availableCurrentMilliAmps)
        assertEquals(60, launch.airPlayConfig.main.fps)
    }
}
