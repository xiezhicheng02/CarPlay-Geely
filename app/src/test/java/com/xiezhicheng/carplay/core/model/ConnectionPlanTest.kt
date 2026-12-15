package com.xiezhicheng.carplay.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionPlanTest {

    private fun manualEngine(
        ssid: String = "CarPlay-Geely",
        password: String = "carplay1234",
        band: CarPlayHotspotBand = CarPlayHotspotBand.GHZ_5,
        channel: Int = 36,
        security: CarPlayHotspotSecurity = CarPlayHotspotSecurity.WPA2,
        interfaceName: String = "ap0",
        interfaceCode: String = "code-1",
    ): CarPlayEngineSettings = CarPlayEngineSettings.Default.copy(
        transport = CarPlayTransportMode.WIRELESS,
        hotspotMode = CarPlayHotspotMode.MANUAL,
        hotspotSsid = ssid,
        hotspotPassword = password,
        hotspotBand = band,
        hotspotChannel = channel,
        hotspotSecurity = security,
        hotspotInterfaceName = interfaceName,
        hotspotInterfaceCode = interfaceCode,
    )

    @Test
    fun selfBuildIgnoresSavedHotspotInfoAndAlwaysRecreates() {
        val saved = manualEngine()

        val plan = ConnectionPlan.selfBuild(saved)

        assertEquals(CarPlayTransportMode.WIRELESS, plan.transport)
        assertEquals(CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT, plan.hotspotMode)
        assertEquals("", plan.hotspotSsid)
        assertEquals("", plan.hotspotPassword)
        assertEquals(CarPlayHotspotBand.AUTO, plan.hotspotBand)
        assertEquals(0, plan.hotspotChannel)
        assertEquals(CarPlayHotspotSecurity.WPA2, plan.hotspotSecurity)
        assertEquals("", plan.hotspotInterfaceName)
        assertEquals("", plan.hotspotInterfaceCode)
    }

    @Test
    fun selfBuildKeepsDeviceUnrelatedEngineFields() {
        val saved = manualEngine().copy(hostName = "my-host", serialNumber = "SN-1")

        val plan = ConnectionPlan.selfBuild(saved)

        assertEquals("my-host", plan.hostName)
        assertEquals("SN-1", plan.serialNumber)
    }

    @Test
    fun reuseUsesLastSavedSsidPasswordBandAndInterface() {
        val saved = manualEngine()

        val plan = ConnectionPlan.reuse(saved, existingApName = "ap0")

        assertNotNull(plan)
        assertEquals(CarPlayHotspotMode.MANUAL, plan!!.hotspotMode)
        assertEquals("CarPlay-Geely", plan.hotspotSsid)
        assertEquals("carplay1234", plan.hotspotPassword)
        assertEquals(CarPlayHotspotBand.GHZ_5, plan.hotspotBand)
        assertEquals(36, plan.hotspotChannel)
        assertEquals(CarPlayHotspotSecurity.WPA2, plan.hotspotSecurity)
        assertEquals("ap0", plan.hotspotInterfaceName)
        assertEquals("code-1", plan.hotspotInterfaceCode)
    }

    @Test
    fun reuseKeepsSavedInterfaceNameWhenProbeNameIsBlank() {
        val saved = manualEngine(interfaceName = "wlan1")

        val plan = ConnectionPlan.reuse(saved, existingApName = "")

        assertEquals("wlan1", plan!!.hotspotInterfaceName)
    }

    @Test
    fun reuseRejectsSelfBuildModeEvenWithSavedHotspotInfo() {
        val selfBuildWithStaleInfo = manualEngine().copy(
            hotspotMode = CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT,
        )

        assertNull(ConnectionPlan.reuse(selfBuildWithStaleInfo, "ap0"))
    }

    @Test
    fun reuseRejectsIncompleteOrInvalidSavedConfig() {
        assertNull(ConnectionPlan.reuse(manualEngine(ssid = ""), "ap0"))
        assertNull(ConnectionPlan.reuse(manualEngine(password = ""), "ap0"))
        assertNull(ConnectionPlan.reuse(manualEngine(password = "short"), "ap0"))
        // 开放热点允许空密码
        assertNotNull(
            ConnectionPlan.reuse(
                manualEngine(password = "", security = CarPlayHotspotSecurity.OPEN),
                "ap0",
            ),
        )
    }

    @Test
    fun manualSavesEnteredSsidPasswordBandAndInterface() {
        val saved = manualEngine(ssid = "Old-SSID", password = "oldpassword", band = CarPlayHotspotBand.GHZ_2_4)

        val plan = ConnectionPlan.manual(
            engine = saved,
            ssid = "New-SSID",
            password = "newpassword",
            band = CarPlayHotspotBand.GHZ_5,
            interfaceName = "ap0",
            interfaceCode = "code-2",
        )

        assertEquals(CarPlayHotspotMode.MANUAL, plan.hotspotMode)
        assertEquals("New-SSID", plan.hotspotSsid)
        assertEquals("newpassword", plan.hotspotPassword)
        assertEquals(CarPlayHotspotBand.GHZ_5, plan.hotspotBand)
        assertEquals("ap0", plan.hotspotInterfaceName)
        assertEquals("code-2", plan.hotspotInterfaceCode)
        assertEquals(CarPlayHotspotSecurity.WPA2, plan.hotspotSecurity)
    }

    @Test
    fun manualKeepsSavedSecurityWhenPasswordUnchanged() {
        val saved = manualEngine(password = "wpa3pass1", security = CarPlayHotspotSecurity.WPA3)

        val plan = ConnectionPlan.manual(
            engine = saved,
            ssid = "CarPlay-Geely",
            password = "wpa3pass1",
            band = CarPlayHotspotBand.GHZ_5,
            interfaceName = "ap0",
            interfaceCode = "",
        )

        assertEquals(CarPlayHotspotSecurity.WPA3, plan.hotspotSecurity)
    }

    @Test
    fun manualWithEmptyPasswordBecomesOpenHotspot() {
        val plan = ConnectionPlan.manual(
            engine = manualEngine(),
            ssid = "Open-Hotspot",
            password = "",
            band = CarPlayHotspotBand.AUTO,
            interfaceName = "",
            interfaceCode = "",
        )

        assertEquals(CarPlayHotspotSecurity.OPEN, plan.hotspotSecurity)
        assertEquals("", plan.hotspotPassword)
    }

    @Test
    fun forPersistenceClearsSelfBuildHotspotButKeepsReuseAndManualConfig() {
        val selfBuild = manualEngine().copy(
            hotspotMode = CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT,
            hotspotSsid = "AndroidShare_1234",
            hotspotPassword = "systempass",
            hotspotBand = CarPlayHotspotBand.GHZ_5,
            hotspotChannel = 149,
            hotspotInterfaceName = "",
            hotspotInterfaceCode = "",
        )
        val persistedSelfBuild = ConnectionPlan.forPersistence(selfBuild)
        assertEquals(CarPlayHotspotMode.LOCAL_ONLY_HOTSPOT, persistedSelfBuild.hotspotMode)
        assertEquals("", persistedSelfBuild.hotspotSsid)
        assertEquals("", persistedSelfBuild.hotspotPassword)
        assertEquals(CarPlayHotspotBand.AUTO, persistedSelfBuild.hotspotBand)
        assertEquals(0, persistedSelfBuild.hotspotChannel)
        assertEquals("", persistedSelfBuild.hotspotInterfaceName)

        val reuse = manualEngine()
        assertEquals(reuse, ConnectionPlan.forPersistence(reuse))
    }

    @Test
    fun forPersistenceKeepsWiredEngineUnchanged() {
        val wired = manualEngine().copy(transport = CarPlayTransportMode.WIRED)

        assertTrue(ConnectionPlan.forPersistence(wired) == wired)
    }
}
