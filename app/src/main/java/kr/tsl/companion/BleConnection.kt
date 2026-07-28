package kr.tsl.companion

import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import java.util.UUID

/**
 * Singleton to share the active BLE GATT connection between MainActivity and
 * NavCameraActivity.  Only one TSL module is connected at a time.
 *
 * writeSpeedCmd(targetSpeedKmh) encodes and sends a CAN speed-control frame
 * through the connected TSL module.  The exact frame type and payload are
 * defined by the TSL protocol; edit TYPE_CAN_CMD / buildSpeedPayload() when
 * the real CAN mapping is known.
 */
object BleConnection {
    private const val SERVICE_UUID = "0000FFF0-0000-1000-8000-00805F9B34FB"
    private const val CHAR_WRITE_UUID = "0000FFF1-0000-1000-8000-00805F9B34FB"

    // TSL CAN command frame type (source uses 0x51 for outbound CAN commands)
    private const val TYPE_CAN_CMD = 0x51

    var gatt: BluetoothGatt? = null
        private set

    var connectedDeviceName: String = ""
        private set

    /** Set when MainActivity connects or disconnects. */
    fun onGattReady(g: BluetoothGatt, name: String) {
        gatt = g
        connectedDeviceName = name
    }

    fun onGattDisconnected() {
        gatt?.close()
        gatt = null
        connectedDeviceName = ""
    }

    /** True if the singleton has a usable GATT connection. */
    fun isConnected(): Boolean {
        val g = gatt ?: return false
        return try { g.services.isNotEmpty() } catch (_: Exception) { false }
    }

    /**
     * Build a TSL CAN speed-control frame and write it to the characteristic.
     *
     * @param targetSpeedKmh  desired speed 0..120 km/h
     * @return  true if the write was queued
     */
    fun writeSpeedCmd(targetSpeedKmh: Int): Boolean {
        val g = gatt ?: return false
        val service = try {
            g.getService(UUID.fromString(SERVICE_UUID))
        } catch (_: Exception) { null } ?: return false
        val char = service.getCharacteristic(UUID.fromString(CHAR_WRITE_UUID)) ?: return false

        val payload = buildSpeedPayload(targetSpeedKmh.coerceIn(0, 120))
        val frame = FrameCodec.encode(TYPE_CAN_CMD, payload)

        return try {
            char.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            g.writeCharacteristic(char)
            true
        } catch (_: Exception) { false }
    }

    /**
     * TSL CAN speed command payload layout (placeholder — replace with actual
     * CAN ID + data bytes once the module protocol is known).
     *
     * Default:  [CAN_ID_HI, CAN_ID_LO, DLC, speed_byte, 0x00, checksum]
     */
    private fun buildSpeedPayload(speedKmh: Int): ByteArray {
        val spd = speedKmh.toByte()
        // Example CAN ID 0x0C1 (adaptive cruise control target speed)
        return byteArrayOf(0x00, 0xC1.toByte(), 0x03, spd, 0x00, 0x00)
    }

    /** Stop the vehicle immediately. */
    fun emergencyStop(): Boolean = writeSpeedCmd(0)
}
