package kr.tsl.companion

import org.junit.Assert.assertEquals
import org.junit.Test

class OriginalConfigTest {
    @Test
    fun packsOriginalA3BitPositions() {
        val values = OriginalConfig.defaultValues().apply {
            put("autoSportMode", 5)
            put("KERS", 3)
            put("pluseHighBeam", 2)
            put("apAutoOpenType", 3)
            put("TimeOpenChargeDoor", 4)
            put("dynamicBrakeLight", 2)
            put("frontLeftBuckle", 1)
        }
        val buffer = OriginalConfig.encode(values)
        assertEquals(0x65, buffer[24].toInt() and 0xFF)
        assertEquals(0x02, buffer[25].toInt() and 0xFF)
        assertEquals(0x06, buffer[28].toInt() and 0xFF)
        assertEquals(0x80, buffer[29].toInt() and 0xFF)
        assertEquals(0x80, buffer[33].toInt() and 0xFF)
        assertEquals(0x02, buffer[34].toInt() and 0xFF)
    }
}
