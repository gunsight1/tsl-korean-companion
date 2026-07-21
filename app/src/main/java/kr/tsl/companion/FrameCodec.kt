package kr.tsl.companion

data class TslFrame(val type: Int, val payload: ByteArray, val checksumValid: Boolean)

object FrameCodec {
    fun encode(type: Int, payload: ByteArray = byteArrayOf()): ByteArray {
        require(type in 0..255)
        require(payload.size <= 0xffff)
        val output = ByteArray(payload.size + 6)
        output[0] = 0x55
        output[1] = 0x7f
        output[2] = type.toByte()
        output[3] = (payload.size shr 8).toByte()
        output[4] = payload.size.toByte()
        payload.copyInto(output, destinationOffset = 5)
        var sum = 0
        for (index in 2 until output.lastIndex) sum = (sum + (output[index].toInt() and 0xff)) and 0xff
        output[output.lastIndex] = sum.toByte()
        return output
    }

    fun decode(bytes: ByteArray): TslFrame? {
        if (bytes.size < 6 || bytes[0] != 0x55.toByte() || bytes[1] != 0x7f.toByte()) return null
        val size = ((bytes[3].toInt() and 0xff) shl 8) or (bytes[4].toInt() and 0xff)
        if (bytes.size != size + 6) return null
        var sum = 0
        for (index in 2 until bytes.lastIndex) sum = (sum + (bytes[index].toInt() and 0xff)) and 0xff
        val payload = bytes.copyOfRange(5, bytes.lastIndex)
        return TslFrame(bytes[2].toInt() and 0xff, payload, sum == (bytes.last().toInt() and 0xff))
    }
}
