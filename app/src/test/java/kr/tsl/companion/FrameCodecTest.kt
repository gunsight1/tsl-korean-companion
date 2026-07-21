package kr.tsl.companion

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameCodecTest {
    @Test fun roundTripPreservesPayloadAndChecksum() {
        val original = byteArrayOf(0x31, 0x32, 0x33, 0x34)
        val frame = FrameCodec.decode(FrameCodec.encode(168, original))!!
        assertEquals(168, frame.type)
        assertArrayEquals(original, frame.payload)
        assertTrue(frame.checksumValid)
    }
}
