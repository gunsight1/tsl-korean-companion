package kr.tsl.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleIdentityTest {
    @Test
    fun recognizesSupportedTslGenerations() {
        assertEquals("TSL6", ModuleFamily.fromName("TSL6代模块"))
        assertEquals("TSL7", ModuleFamily.fromName("TSL 7 Module"))
        assertEquals("TSL8", ModuleFamily.fromName("TSL8"))
        assertEquals("TSL9", ModuleFamily.fromName("FFKJ TSL9"))
        assertTrue(ModuleFamily.isSupportedName("TSL7 Module"))
        assertTrue(ModuleFamily.isSupportedName("FFKJ Module"))
        assertFalse(ModuleFamily.isSupportedName("random BLE device"))
    }

    @Test
    fun derivesTeslaModelFromVinCode() {
        assertEquals("Model 3", VehicleIdentity.fromVin("7SAYGDEE5NF496564".replace('Y', '3')))
        assertEquals("Model Y", VehicleIdentity.fromVin("7SAYGDEE5NF496564"))
        assertEquals("Model S", VehicleIdentity.fromVin("7SASGDEE5NF496564"))
        assertEquals("Model X", VehicleIdentity.fromVin("7SAXGDEE5NF496564"))
        assertEquals("TSL7", VehicleIdentity.display("TSL7", null, "TSL"))
    }
}
