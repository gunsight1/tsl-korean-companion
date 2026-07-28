package kr.tsl.companion

import android.annotation.SuppressLint
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.ArrayDeque

/** Process-wide BLE transport shared by the source-matching pages. */
object BleLink {
    private val handler = Handler(Looper.getMainLooper())
    private val pending = ArrayDeque<ByteArray>()
    private var writing = false
    private var gatt: BluetoothGatt? = null
    private var characteristic: BluetoothGattCharacteristic? = null
    private var configBuffer: ByteArray? = null
    private var pendingConfig: Map<String, Int>? = null

    fun attach(activeGatt: BluetoothGatt, activeCharacteristic: BluetoothGattCharacteristic) {
        gatt = activeGatt
        characteristic = activeCharacteristic
    }

    fun clear(activeGatt: BluetoothGatt? = null) {
        if (activeGatt == null || gatt === activeGatt) {
            handler.removeCallbacksAndMessages(null)
            pending.clear()
            writing = false
            gatt = null
            characteristic = null
            configBuffer = null
            pendingConfig = null
        }
    }

    fun isReady(): Boolean = gatt != null && characteristic != null

    fun hasLiveConfig(): Boolean = configBuffer != null

    fun supportsConfigByte(byteIndex: Int): Boolean = configBuffer?.indices?.contains(byteIndex) == true

    @SuppressLint("MissingPermission")
    fun send(frame: ByteArray): Boolean {
        if (gatt == null || characteristic == null) return false
        pending.addLast(frame.copyOf())
        drain()
        return true
    }

    fun setConfigBuffer(buffer: ByteArray) {
        configBuffer = buffer.copyOf()
        pendingConfig?.let {
            pendingConfig = null
            sendConfig(it)
        }
    }

    fun sendConfig(values: Map<String, Int>): Boolean {
        val source = configBuffer
        if (source == null) {
            // Never manufacture a zero-filled A3 profile before the module's
            // live A0 response has arrived. Apply the change after A0 is read.
            pendingConfig = values.toMap()
            Log.d("TSLBLE", "config queued until live A0 profile arrives")
            return true
        }
        val payload = OriginalConfig.merge(source, values)
        configBuffer = payload.copyOf()
        val frame = FrameCodec.encode(0xA3, payload)
        val accepted = send(frame)
        // Seatbelt alerts can be restored by the vehicle shortly after one
        // write. Repeat the exact live profile so the module receives the
        // disable command reliably without changing unrelated settings.
        if (values.keys.any { it == "frontLeftBuckle" || it == "frontRightBuckle" || it == "rearBuckle" }) {
            handler.postDelayed({ send(frame) }, 80)
            handler.postDelayed({ send(frame) }, 160)
        }
        return accepted
    }

    fun requestBatteryInfo(): Boolean {
        return send(FrameCodec.encode(0xD0, byteArrayOf(0x02)))
    }

    fun requestGaugeInfo(): Boolean = send(FrameCodec.encode(0xB0, byteArrayOf(0x01)))

    fun requestStatusInfo(): Boolean = send(FrameCodec.encode(0xA0, byteArrayOf()))

    /** Source pages/set/set: A9 carries the live A0 profile plus old/new keys. */
    fun sendPasswordChange(oldKey: String, newKey: String): Boolean {
        if (oldKey.length != 4 || newKey.length != 4) return false
        val source = configBuffer ?: return false
        if (source.size < 18) return false
        val payload = ByteArray(26)
        source.copyInto(payload, endIndex = 18)
        (oldKey + newKey).toByteArray(Charsets.US_ASCII).copyInto(payload, 18)
        return send(FrameCodec.encode(0xA9, payload))
    }

    private fun sendUidCommand(type: Int): Boolean {
        val source = configBuffer ?: return false
        if (source.size < 18) return false
        return send(FrameCodec.encode(type, source.copyOfRange(4, 18)))
    }

    /** Source pages/my/my: e.tx(165, getUidUint8Array(deviceinfo.buf)). */
    fun sendModuleReboot(): Boolean = sendUidCommand(0xA5)

    /** Source pages/set/set reset action: e.tx(164, getUidUint8Array(deviceinfo.buf)). */
    fun sendFactoryReset(): Boolean = sendUidCommand(0xA4)

    fun requestShortcutInfo(): Boolean {
        val accepted = send(FrameCodec.encode(0xAB, byteArrayOf(0x02)))
        Log.d("TSLBLE", "request shortcut 0xAB accepted=$accepted")
        return accepted
    }

    fun requestBleButtonInfo(): Boolean {
        val accepted = send(FrameCodec.encode(0xBA, byteArrayOf(0x02)))
        Log.d("TSLBLE", "request ble buttons 0xBA accepted=$accepted")
        return accepted
    }

    /** Source pages/bleHost: F0 payload is the A0 UID followed by the host command. */
    fun sendBleHostCommand(command: ByteArray): Boolean {
        val source = configBuffer ?: return false
        if (source.size < 18) return false
        val payload = ByteArray(14 + command.size)
        source.copyInto(payload, 0, 4, 18)
        command.copyInto(payload, 14)
        return send(FrameCodec.encode(0xF0, payload))
    }

    fun sendShortcutBuffer(payload: ByteArray): Boolean =
        payload.size == 256 && send(FrameCodec.encode(0xAB, payload))

    fun sendBleButtonBuffer(payload: ByteArray): Boolean =
        payload.size == 256 && send(FrameCodec.encode(0xBA, payload))

    /** Direct vehicle command used by the source status controls. */
    fun sendVehicleAction(command: Int): Boolean {
        if (command !in 0..255) return false
        val frame = FrameCodec.encode(0xA7, byteArrayOf(command.toByte()))
        if (gatt == null || characteristic == null) return false
        pending.addFirst(frame.copyOf())
        drain()
        val accepted = true
        Log.d("TSLBLE", "vehicle A7 command=%02X accepted=%s frame=%s".format(command, accepted, frame.joinToString(" ") { "%02X".format(it.toInt() and 0xff) }))
        return accepted
    }

    fun sendMomentaryVehicleAction(command: Int): Boolean {
        if (!sendVehicleAction(command)) return false
        handler.postDelayed({ sendVehicleAction(0x10) }, 180)
        return true
    }

    /**
     * Execute one source status-page action through the module's verified
     * shortcut test path. The source protocol has no separate action frame:
     * it tests a configured shortcut slot. Use the reserved last shortcut
     * slot temporarily, then restore the exact module buffer.
     */
    fun testShortcutAction(base: ByteArray, actionCode: Int): Boolean {
        if (base.size != 256 || actionCode !in 0..255) return false
        val slot = 126 // slots 0..126 are commands; the final two bytes are reserved.
        val temporary = base.copyOf()
        if ((temporary[slot * 2].toInt() and 0xff) == 0) temporary[slot * 2] = 1
        temporary[slot * 2 + 1] = actionCode.toByte()
        if (!sendShortcutBuffer(temporary)) return false
        handler.postDelayed({ testModuleAction(slot.toLong()) }, 350)
        handler.postDelayed({ sendShortcutBuffer(base) }, 950)
        return true
    }

    fun testModuleAction(id: Long): Boolean =
        send(FrameCodec.encode(0xBB, byteArrayOf((id and 0xff).toByte())))

    private fun drain() {
        if (writing) return
        val activeGatt = gatt ?: return
        val activeCharacteristic = characteristic ?: return
        if (pending.isEmpty()) return
        val frame = pending.removeFirst()
        activeCharacteristic.writeType = if ((activeCharacteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }
        activeCharacteristic.value = frame
        writing = activeGatt.writeCharacteristic(activeCharacteristic)
        Log.d("TSLBLE", "gatt write type=%02X result=$writing pending=${pending.size}".format(frame.getOrNull(2)?.toInt()?.and(0xff) ?: -1))
        if (!writing) {
            pending.addFirst(frame)
            handler.postDelayed({ drain() }, 120)
        }
    }

    fun onWriteComplete(status: Int = 0) {
        Log.d("TSLBLE", "gatt write complete status=$status")
        writing = false
        handler.postDelayed({ drain() }, 120)
    }
}
