package kr.tsl.companion

import android.Manifest
import android.content.Intent
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.Gravity
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.util.Locale
import java.util.UUID
import android.util.Log

class MainActivity : AppCompatActivity() {
    private val serviceUuid = UUID.fromString("0000FFF0-0000-1000-8000-00805F9B34FB")
    private val characteristicUuid = UUID.fromString("0000FFF1-0000-1000-8000-00805F9B34FB")
    private val cccdUuid = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")

    private lateinit var statusText: TextView
    private lateinit var connectionText: TextView
    private lateinit var frameText: TextView
    private lateinit var emptyText: TextView
    private lateinit var deviceList: LinearLayout
    private lateinit var scanButton: Button
    private lateinit var scanTitle: TextView
    private lateinit var debugButton: Button
    private lateinit var settingsButton: View
    private lateinit var statusButton: View
    private lateinit var myButton: View
    private lateinit var navButton: View

    private var scanner: android.bluetooth.le.BluetoothLeScanner? = null
    private var gatt: BluetoothGatt? = null
    private val shownDevices = mutableSetOf<String>()
    private val debugHandler = Handler(Looper.getMainLooper())
    private var debugEnabled = false
    private var forceUpgradePreview = false
    private val bondedFallbackRunnable = Runnable {
        if (shownDevices.isEmpty()) addBondedTslCandidates()
    }
    private val debugFrameRunnable = object : Runnable {
        override fun run() {
            if (!debugEnabled) return
            val sample = FrameCodec.encode(0x52, byteArrayOf(0x01, 0x00, 0x01))
            showFrame(sample, simulated = true)
            debugHandler.postDelayed(this, 2500)
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) startScan() else updateStatus("블루투스 권한이 필요합니다")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.statusBarColor = getColor(R.color.colorPrimary)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        setContentView(R.layout.activity_main)
        window.statusBarColor = getColor(R.color.colorPrimary)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isStatusBarContrastEnforced = false
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.navigationInsetFill)) { view, insets ->
            val navBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            (view.layoutParams as android.widget.LinearLayout.LayoutParams).apply {
                height = navBottom
                view.layoutParams = this
            }
            insets
        }
        statusText = findViewById(R.id.statusText)
        scanTitle = findViewById(R.id.bleScanTitle)
        scanTitle.text = "블루투스 검색 중..."
        findViewById<TextView>(R.id.bleHelp).setOnClickListener {
            showBleHelp()
        }
        findViewById<TextView>(R.id.bleHelp).setOnLongClickListener {
            toggleDebugConnection()
            true
        }
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.topHeader)) { view, insets ->
            val statusTop = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            (view.layoutParams as LinearLayout.LayoutParams).apply {
                topMargin = statusTop
                view.layoutParams = this
            }
            insets
        }
        connectionText = findViewById(R.id.connectionText)
        frameText = findViewById(R.id.frameText)
        emptyText = findViewById(R.id.emptyText)
        deviceList = findViewById(R.id.deviceList)
        scanButton = findViewById(R.id.scanButton)
        scanButton.background = getDrawable(R.drawable.original_stop_button)
        scanButton.backgroundTintList = null
        scanButton.setPadding(0, 0, 0, 0)
        scanButton.textSize = 14f
        // Measured against the source mini-program search-stop control.
        scanButton.layoutParams = LinearLayout.LayoutParams(dp(107), dp(34))
        debugButton = findViewById(R.id.debugButton)
        settingsButton = findViewById(R.id.settingsButton)
        statusButton = findViewById(R.id.statusButton)
        myButton = findViewById(R.id.myButton)
        scanButton.setOnClickListener { requestPermissionAndScan() }
        // Original pages/ble/ble.wxml binds a long press on the scan control to ffkjBootInto.
        scanButton.setOnLongClickListener { toggleForceUpgradePreview(); true }
        debugButton.setOnClickListener { toggleDebugConnection() }
        statusText.setOnLongClickListener { toggleDebugConnection(); true }
        settingsButton.setOnClickListener {
            startActivity(Intent(this, SettingsDetailActivity::class.java)
                .putExtra(SettingsDetailActivity.EXTRA_SECTION, SettingsDetailActivity.ALL_CONFIG))
        }
        statusButton.setOnClickListener {
            startActivity(Intent(this, RootInfoActivity::class.java).putExtra(RootInfoActivity.EXTRA_PAGE, RootInfoActivity.STATUS))
        }
        myButton.setOnClickListener {
            startActivity(Intent(this, RootInfoActivity::class.java).putExtra(RootInfoActivity.EXTRA_PAGE, RootInfoActivity.MY))
        }
        findViewById<View>(R.id.navButton).setOnClickListener {
            startActivity(Intent(this, NavCameraActivity::class.java))
        }
        updateAdapterState()
        // A simulated connection is intentionally persistent so that a cold app
        // restart does not make the connected-only pages disappear during UI review.
        if (getSharedPreferences("original_a3_profile", MODE_PRIVATE).getBoolean("debug_connection", false)) {
            enableDebugConnection(openGauge = false)
        } else {
            requestPermissionAndScan()
        }
    }

    override fun onDestroy() {
        stopScan()
        debugHandler.removeCallbacksAndMessages(null)
        BleConnection.onGattDisconnected()
        gatt?.close()
        super.onDestroy()
    }

    private fun updateAdapterState() {
        val manager = getSystemService(BluetoothManager::class.java)
        val adapter = manager?.adapter
        scanner = adapter?.bluetoothLeScanner
        @Suppress("MissingPermission")
        Log.i("TSLBLE", "bonded=${adapter?.bondedDevices?.map { it.name to it.address }}")
        when {
            adapter == null -> updateStatus("이 기기에서는 블루투스 LE를 사용할 수 없습니다")
            !adapter.isEnabled -> updateStatus("블루투스를 켠 뒤 검색하세요")
            !hasPermissions() -> updateStatus("검색하려면 블루투스 권한이 필요합니다")
            else -> updateStatus("모듈 검색 준비됨")
        }
    }

    private fun hasPermissions(): Boolean = if (android.os.Build.VERSION.SDK_INT >= 31) {
        checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    } else {
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestPermissionAndScan() {
        // Keep the explicitly enabled safe simulation alive.  It never opens a
        // BLE GATT connection or sends a frame, and is disabled by the hidden
        // long-press control before a real scan is requested.
        if (debugEnabled) return
        if (!hasPermissions()) {
            val permissions = if (android.os.Build.VERSION.SDK_INT >= 31) {
                arrayOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.ACCESS_FINE_LOCATION
                )
            } else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
            permissionLauncher.launch(permissions)
        } else startScan()
    }

    /** Source help_ble content, served by the original mini-program's help endpoint. */
    private fun showBleHelp() {
        AlertDialog.Builder(this)
            .setTitle("블루투스 도움말")
            .setMessage(
                "기기 블루투스 신호가 검색되지 않는 경우:\n\n" +
                    "1. 기기에 전원이 들어와 있는지 확인하세요.\n" +
                    "2. WeChat이 시스템 블루투스 권한을 받았는지 확인하세요.\n" +
                    "3. WeChat이 시스템 위치 권한을 받았고, 시스템 위치가 켜져 있는지 확인하세요."
            )
            .setPositiveButton("확인", null)
            .show()
    }

    /**
     * Mirrors the source FFKJ-BOOT long-press entry point without starting a
     * peripheral advertisement. The companion remains read-only for real hardware.
     */
    private fun toggleForceUpgradePreview() {
        if (scanButton.text.toString().contains("중지")) {
            Toast.makeText(this, "검색 중에는 강제 업그레이드 모드를 시작할 수 없습니다", Toast.LENGTH_SHORT).show()
            return
        }
        forceUpgradePreview = !forceUpgradePreview
        if (forceUpgradePreview) {
            stopScan()
            updateStatus("강제 업그레이드 모드 · 실제 BLE 광고 없음")
            AlertDialog.Builder(this)
                .setTitle("강제 업그레이드 모드")
                .setMessage("원본은 FFKJ-BOOT 이름의 BLE 광고를 시작합니다.\n이 미리보기에서는 실제 BLE 광고를 시작하지 않습니다.")
                .setNegativeButton("닫기", null)
                .setPositiveButton("모드 종료") { _, _ -> toggleForceUpgradePreview() }
                .show()
        } else {
            updateStatus("강제 업그레이드 모드가 종료되었습니다 · 실제 BLE 광고 없음")
            Toast.makeText(this, "강제 업그레이드 모드를 종료했습니다", Toast.LENGTH_SHORT).show()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startScan() {
        updateAdapterState()
        if (!hasPermissions()) return
        val currentScanner = scanner
        if (currentScanner == null) {
            updateStatus("블루투스가 꺼져 있거나 LE 검색을 사용할 수 없습니다")
            return
        }
        stopScan()
        shownDevices.clear()
        deviceList.removeAllViews()
        debugHandler.removeCallbacks(bondedFallbackRunnable)
        emptyText.visibility = View.VISIBLE
        updateStatus("블루투스 검색 중...")
        scanTitle.text = "블루투스 검색 중..."
        // The WeChat API accepts the short service id ("FFF0"), but Android's
        // native ScanFilter is stricter: some TSL6 modules advertise their
        // service only as manufacturer/scan-response data.  A native service
        // filter therefore silently drops the exact device the source app
        // shows.  Scan broadly and apply the TSL/name check in the callback;
        // the GATT connection still verifies FFF0/FFF1 before use.
        Log.i("TSLBLE", "startScan: unfiltered BLE scan")
        currentScanner.startScan(scanCallback)
        // A TSL module may keep its advertisement quiet while it is already
        // paired/connected elsewhere.  Keep the source page useful by showing
        // a matching bonded TSL device after the normal discovery window;
        // tapping it still goes through the real GATT verification path.
        debugHandler.postDelayed(bondedFallbackRunnable, 3500)
        scanButton.text = "검색 중지"
        scanButton.setOnClickListener { stopScan(); updateStatus("검색을 중지했습니다"); resetScanButton() }
    }

    @SuppressLint("MissingPermission")
    private fun stopScan() {
        scanner?.stopScan(scanCallback)
        debugHandler.removeCallbacks(bondedFallbackRunnable)
    }

    @SuppressLint("MissingPermission")
    private fun addBondedTslCandidates() {
        val adapter = getSystemService(BluetoothManager::class.java)?.adapter ?: return
        adapter.bondedDevices
            .filter { device ->
                val name = device.name?.uppercase(Locale.US) ?: return@filter false
                name.contains("TSL") || name.contains("FFKJ")
            }
            .forEach { device ->
                val address = device.address ?: return@forEach
                if (shownDevices.add(address)) {
                    Log.i("TSLBLE", "bonded fallback name=${device.name} address=$address")
                    emptyText.visibility = View.GONE
                    addBleRow(device.name ?: "TSL 호환 기기", address, -70, selected = false) {
                        connect(device, device.name ?: "TSL 호환 기기")
                    }
                }
            }
    }

    private fun resetScanButton() {
        scanButton.text = "블루투스 검색"
        scanTitle.text = "검색이 중지되었습니다"
        scanButton.setOnClickListener { requestPermissionAndScan() }
    }

    private fun toggleDebugConnection() {
        if (debugEnabled) disableDebugConnection() else enableDebugConnection()
    }

    private fun enableDebugConnection(openGauge: Boolean = true) {
        stopScan()
        resetScanButton()
        debugEnabled = true
        getSharedPreferences("original_a3_profile", MODE_PRIVATE).edit().putBoolean("debug_connection", true).apply()
        shownDevices.clear()
        deviceList.removeAllViews()
        emptyText.visibility = View.GONE
        addDebugRow()
        // Keep the source mini-program's fixed application title even when the
        // local-only review connection is active; transport safety stays in the
        // implementation, not in the visible source-matching header.
        updateStatus("TSL 전자 모듈")
        connectionText.text = "디버그 연결됨 · 가상 FFF0/FFF1"
        debugButton.text = "디버그 연결 종료"
        frameText.text = "디버그 수신 프레임 생성 준비됨\n실제 모듈 패킷이 아닙니다"
        debugHandler.post(debugFrameRunnable)
        if (openGauge && getSharedPreferences("original_a3_profile", MODE_PRIVATE).getBoolean("quick_auto_gauge", false)) {
            startActivity(Intent(this, GaugeActivity::class.java))
        }
    }

    private fun disableDebugConnection() {
        debugEnabled = false
        getSharedPreferences("original_a3_profile", MODE_PRIVATE).edit().putBoolean("debug_connection", false).apply()
        debugHandler.removeCallbacksAndMessages(null)
        debugButton.text = "디버그 연결 가정"
        deviceList.removeAllViews()
        emptyText.visibility = View.VISIBLE
        connectionText.text = "연결된 모듈 없음"
        frameText.text = "수신 프레임 대기 중"
        // Returning from the safe simulation must restore the same live-search
        // surface that the original page shows on launch.
        requestPermissionAndScan()
    }

    /*
    private fun addDebugRow() {
        val row = TextView(this).apply {
            text = "TSL-DEBUG\n가상 주소 · FFF0/FFF1 · 연결됨\n실제 기기나 모듈에는 연결하지 않습니다"
            textSize = 14f
            setTextColor(getColor(R.color.colorText))
            setBackgroundResource(R.drawable.original_ble_card)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            contentDescription = "디버그 모의 연결"
        }
        deviceList.addView(row)
    }

    */
    private fun addDebugRow() {
        addBleRow("TSL-DEBUG", "FF:F0:FF:F1", -50, selected = true) {
            Toast.makeText(this, "로컬 디버그 연결이 유지됩니다", Toast.LENGTH_SHORT).show()
        }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val address = result.device.address ?: return
            val advertisedName = result.scanRecord?.deviceName
            val name = advertisedName?.takeIf { it.isNotBlank() }
                ?: result.device.name?.takeIf { it.isNotBlank() }
            val advertisedServices = result.scanRecord?.serviceUuids?.joinToString { it.uuid.toString() }
            Log.d("TSLBLE", "result address=$address name=$name rssi=${result.rssi} services=$advertisedServices")
            // Match the source page's behaviour of ignoring nameless BLE
            // advertisements while retaining TSL6/FFKJ variants whose name
            // arrives in the scan response rather than BluetoothDevice.name.
            if (name.isNullOrBlank()) return
            val tslName = name.contains("TSL", ignoreCase = true) || name.contains("FFKJ", ignoreCase = true)
            val tslService = result.scanRecord?.serviceUuids?.any { it.uuid == serviceUuid } == true
            if (!tslName && !tslService) return
            if (!shownDevices.add(address)) return
            runOnUiThread { addDeviceRow(result) }
        }

        override fun onScanFailed(errorCode: Int) {
            Log.e("TSLBLE", "scan failed errorCode=$errorCode")
            runOnUiThread { updateStatus("검색 오류: $errorCode"); resetScanButton() }
        }
    }

    @SuppressLint("MissingPermission")
    /*
    private fun addDeviceRow(result: ScanResult) {
        emptyText.visibility = View.GONE
        val device = result.device
        val name = device.name?.takeIf { it.isNotBlank() } ?: "이름 없는 TSL 호환 기기"
        val row = TextView(this).apply {
            text = "$name\n${device.address} · 신호 ${result.rssi} dBm\n눌러서 연결 및 수신 상태 확인"
            textSize = 14f
            setTextColor(getColor(R.color.colorText))
            setBackgroundResource(R.drawable.original_ble_card)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            contentDescription = "$name 연결"
            setOnClickListener { connect(device, name) }
        }
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        params.bottomMargin = dp(8)
        deviceList.addView(row, params)
    }

    */
    private fun addDeviceRow(result: ScanResult) {
        emptyText.visibility = View.GONE
        val device = result.device
        val name = device.name?.takeIf { it.isNotBlank() } ?: "이름 없는 TSL 호환 기기"
        addBleRow(name, device.address, result.rssi, selected = false) { connect(device, name) }
    }

    /** Exact visual grammar of pages/ble/ble.wxml device entries. */
    private fun addBleRow(
        name: String,
        mac: String,
        rssi: Int,
        selected: Boolean,
        onClick: () -> Unit
    ) {
        val row = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48)
            )
            isClickable = true
            contentDescription = "$name 연결"
            setOnClickListener { onClick() }
        }
        val bluetoothIcon = TextView(this).apply {
            text = "ᛒ"
            textSize = 26f
            gravity = Gravity.CENTER
            setTextColor(getColor(R.color.colorSourceBluetoothBlue))
        }
        row.addView(bluetoothIcon, FrameLayout.LayoutParams(dp(38), dp(48)).apply {
            leftMargin = dp(4)
        })
        val title = TextView(this).apply {
            text = name
            textSize = 16f
            setTextColor(getColor(if (selected) R.color.colorSourceGreen else R.color.colorSignalOrange))
            setSingleLine(true)
        }
        row.addView(title, FrameLayout.LayoutParams(dp(220), dp(24)).apply {
            leftMargin = dp(44)
            topMargin = dp(2)
        })
        val macText = TextView(this).apply {
            text = mac
            textSize = 12f
            setTextColor(getColor(R.color.colorGaugeInactive))
            setSingleLine(true)
        }
        row.addView(macText, FrameLayout.LayoutParams(dp(220), dp(20)).apply {
            leftMargin = dp(44)
            topMargin = dp(25)
        })
        val signal = FrameLayout(this)
        val litBars = when {
            rssi >= -55 -> 6
            rssi >= -65 -> 5
            rssi >= -75 -> 4
            rssi >= -85 -> 3
            rssi >= -95 -> 2
            else -> 1
        }
        val heights = intArrayOf(10, 15, 20, 25, 30, 35)
        heights.forEachIndexed { index, height ->
            signal.addView(View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(5).toFloat()
                    setColor(getColor(if (index < litBars) R.color.colorSourceSignalGreen else R.color.colorSourceSignalIdle))
                }
            }, FrameLayout.LayoutParams(dp(5), dp(height), Gravity.BOTTOM).apply {
                leftMargin = dp(index * 10)
            })
        }
        val rssiText = TextView(this).apply {
            text = "${rssi}dbm"
            textSize = 9f
            setTextColor(getColor(R.color.colorText))
            gravity = Gravity.CENTER_HORIZONTAL
        }
        signal.addView(rssiText, FrameLayout.LayoutParams(dp(60), dp(14)).apply {
            topMargin = dp(25)
        })
        row.addView(signal, FrameLayout.LayoutParams(dp(60), dp(40), Gravity.END or Gravity.CENTER_VERTICAL).apply {
            rightMargin = dp(6)
        })
        deviceList.addView(row)
    }

    @SuppressLint("MissingPermission")
    private fun connect(device: BluetoothDevice, name: String) {
        stopScan()
        resetScanButton()
        gatt?.close()
        connectionText.text = "$name 연결 중"
        updateStatus("연결 중입니다. 모듈에는 명령을 보내지 않습니다")
        gatt = device.connectGatt(this, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        BleConnection.onGattReady(gatt!!, name)
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            runOnUiThread {
                when (newState) {
                    BluetoothGatt.STATE_CONNECTED -> {
                        connectionText.text = "연결됨 · 서비스 확인 중"
                        gatt.requestMtu(247)
                    }
                    BluetoothGatt.STATE_DISCONNECTED -> {
                        connectionText.text = "연결 해제됨 (상태 코드 $status)"
                        BleConnection.onGattDisconnected()
                        updateStatus("모듈 연결이 끊어졌습니다")
                    }
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            gatt.discoverServices()
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            val service = gatt.getService(serviceUuid)
            val characteristic = service?.getCharacteristic(characteristicUuid)
            runOnUiThread {
                if (status != BluetoothGatt.GATT_SUCCESS || characteristic == null) {
                    connectionText.text = "TSL 서비스(FFF0/FFF1)를 찾지 못했습니다"
                    updateStatus("다른 블루투스 기기이거나 호환되지 않는 모듈입니다")
                } else {
                    connectionText.text = "TSL 서비스 확인됨 · 수신 알림 설정 중"
                    enableNotifications(gatt, characteristic)
                }
            }
        }

        @SuppressLint("MissingPermission")
        private fun enableNotifications(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            val descriptor = characteristic.getDescriptor(cccdUuid)
            if (!gatt.setCharacteristicNotification(characteristic, true) || descriptor == null) {
                connectionText.text = "수신 알림을 설정하지 못했습니다"
                return
            }
            descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            gatt.writeDescriptor(descriptor)
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            runOnUiThread {
                connectionText.text = if (status == BluetoothGatt.GATT_SUCCESS) "연결됨 · 수신 프레임 대기 중" else "수신 알림 설정 실패: $status"
                updateStatus("연결은 읽기 전용으로 유지됩니다")
            }
        }

        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) {
            showFrame(value)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            showFrame(characteristic.value ?: byteArrayOf())
        }
    }

    private fun showFrame(value: ByteArray, simulated: Boolean = false) = runOnUiThread {
        val hex = value.joinToString(" ") { String.format(Locale.US, "%02X", it.toInt() and 0xff) }
        val decoded = FrameCodec.decode(value)
        val prefix = if (simulated) "디버그 수신 프레임 (실제 패킷 아님)" else "수신"
        frameText.text = if (decoded == null) "수신 ${value.size}바이트\n$hex" else {
            "$prefix · 유형 ${decoded.type} · 검사합 ${if (decoded.checksumValid) "정상" else "불일치"}\n$hex"
        }
    }

    private fun updateStatus(message: String) { statusText.text = message }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
