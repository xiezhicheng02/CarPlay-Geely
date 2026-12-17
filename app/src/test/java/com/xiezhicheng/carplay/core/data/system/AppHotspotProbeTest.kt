package com.xiezhicheng.carplay.core.data.system

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppHotspotProbeTest {

    @Test
    fun `android ap interface names are recognised`() {
        assertTrue(AppHotspotProbe.isApInterfaceName("ap0"))
        assertTrue(AppHotspotProbe.isApInterfaceName("AP1"))
        assertTrue(AppHotspotProbe.isApInterfaceName("wifiap0"))
        assertTrue(AppHotspotProbe.isApInterfaceName("softap0"))
    }

    @Test
    fun `interface names with spaces and non ap interfaces are rejected`() {
        assertFalse(AppHotspotProbe.isApInterfaceName("wifi ap"))
        assertFalse(AppHotspotProbe.isApInterfaceName("wlan0"))
        assertFalse(AppHotspotProbe.isApInterfaceName("p2p0"))
        assertFalse(AppHotspotProbe.isApInterfaceName("eth0"))
        assertFalse(AppHotspotProbe.isApInterfaceName(""))
    }
}
