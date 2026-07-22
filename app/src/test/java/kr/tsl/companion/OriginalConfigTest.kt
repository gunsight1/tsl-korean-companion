package kr.tsl.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OriginalConfigTest {
    @Test
    fun everyMappedFieldRoundTripsThroughLiveFrame() {
        val values = OriginalConfig.defaultValues()
        OriginalConfig.fields
            .filter { it.byteIndex >= 0 && it.options.size > 1 }
            .forEach { values[it.id] = it.options.last().value }

        val seed = ByteArray(76) { index -> (index * 37 + 11).toByte() }
        val merged = OriginalConfig.merge(seed, values)
        val decoded = OriginalConfig.decode(merged)

        OriginalConfig.fields
            .filter { it.byteIndex >= 0 && it.width > 0 }
            .forEach { field ->
                val expected = values.getValue(field.id) and ((1 shl field.width) - 1)
                assertEquals(field.id, expected, decoded.getValue(field.id))
            }
        for (index in 0 until 24) assertEquals("prefix[$index]", seed[index], merged[index])
        val mappedBytes = OriginalConfig.fields.filter { it.byteIndex >= 0 && it.width > 0 }.map { it.byteIndex }.toSet()
        for (index in 35 until seed.size) {
            if (index !in mappedBytes) assertEquals("suffix[$index]", seed[index], merged[index])
        }
    }

    @Test
    fun mappedBitsDoNotOverlap() {
        val occupied = mutableSetOf<String>()
        OriginalConfig.fields.filter { it.byteIndex >= 0 && it.width > 0 }.forEach { field ->
            for (bit in field.shift until (field.shift + field.width)) {
                assertTrue("overlapping bit ${field.byteIndex}:$bit", occupied.add("${field.byteIndex}:$bit"))
            }
        }
    }

    @Test
    fun automaticAirDryingUsesOnlyBitsSixAndSevenOfByte59() {
        val seed = ByteArray(76)
        seed[59] = 0x15

        val merged = OriginalConfig.merge(seed, mapOf("airAutoArid" to 2))

        assertEquals(0x95.toByte(), merged[59])
        assertEquals(2, OriginalConfig.decode(merged).getValue("airAutoArid"))
    }

    @Test
    fun automaticAirDryingDoesNotWriteShortProfiles() {
        val seed = ByteArray(59) { 0x5A }

        val merged = OriginalConfig.merge(seed, mapOf("airAutoArid" to 3))

        assertEquals(seed.toList(), merged.toList())
    }
}
