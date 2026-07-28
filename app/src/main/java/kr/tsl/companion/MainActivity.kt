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
    private var connecting = false
    private val shownDevices = mutableSetOf<String>()
    private var incomingBleBytes = ByteArray(0)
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
    private val tslHandshakeRunnable = object : Runnable {
        override fun run() {
            val activeGatt = gatt ?: return
            sendTslHandshake(activeGatt)
            debugHandler.postDelayed(this, 3500)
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
        if (savedInstanceState == null && !intent.getBooleanExtra("open_module", false)) {
            startActivity(Intent(this, RootInfoActivity::class.java).putExtra(RootInfoActivity.EXTRA_PAGE, RootInfoActivity.STATUS))
        }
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
        val profile = getSharedPreferences("original_a3_profile", MODE_PRIVATE)
        if (!profile.getBoolean("debug_connection", false)) {
            profile.edit().putBoolean("ble_connected", false).apply()
            connectionText.text = "TSL 모듈 연결 확인 중"
            scanTitle.text = "TSL 모듈 연결 확인 중..."
        }
        // A simulated connection is intentionally persistent so that a cold app
        // restart does not make the connected-only pages disappear during UI review.
        if (getSharedPreferences("original_a3_profile", MODE_PRIVATE).getBoolean("debug_connection", false)) {
            enableDebugConnection(openGauge = false)
        } else {
            // The source page keeps discovery alive and connects as soon as the
            // module appears. A saved MAC is used as the automatic selection,
            // not as a one-shot direct connection before discovery.
            reconnectSavedOrScan()
        }
    }

    override fun onDestroy() {
        stopScan()
        debugHandler.removeCallbacksAndMessages(null)
        // Keep the live GATT session while moving between the source pages.
        BleConnection.onGattDisconnected()
        super.onDestroy()
    }

    private fun updateAdapterState() {
        val manager = getSystemService(BluetoothManager::class.java)
        val adapter = manager?.adapter
        val permissionReady = adapter != null && hasPermissions()
        scanner = if (permissionReady) adapter?.bluetoothLeScanner else null
        if (permissionReady) {
            @Suppress("MissingPermission")
            Log.i("TSLBLE", "bonded=${adapter?.bondedDevices?.map { it.name to it.address }}")
        }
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

    @SuppressLint("MissingPermission")
    private fun connectSavedDevice(): Boolean {
        if (!hasPermissions()) {
            Log.w("TSLBLE", "saved reconnect skipped: BLE permission missing")
            return false
        }
        val prefs = getSharedPreferences("original_a3_profile", MODE_PRIVATE)
        val address = prefs.getString("ble_device_mac", null)?.trim().orEmpty()
        if (address.isBlank()) {
            Log.i("TSLBLE", "saved reconnect skipped: no saved MAC")
            return false
        }
        val adapter = getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter == null) {
            Log.w("TSLBLE", "saved reconnect skipped: no Bluetooth adapter")
            return false
        }
        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull()
        if (device == null) {
            Log.w("TSLBLE", "saved reconnect skipped: invalid MAC=$address")
            return false
        }
        Log.i("TSLBLE", "saved reconnect attempt name=${device.name} address=$address")
        connect(device, prefs.getString("ble_device_name", null) ?: "TSL 모듈")
        return true
    }

    private fun reconnectSavedOrScan() {
        if (!connectSavedDevice()) {
            Log.i("TSLBLE", "saved reconnect unavailable; starting scan")
            requestPermissionAndScan()
        }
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
            val tslName = ModuleFamily.isSupportedName(name)
            val tslService = result.scanRecord?.serviceUuids?.any { it.uuid == serviceUuid } == true
            if (!tslName && !tslService) return
            if (!shownDevices.add(address)) return
            runOnUiThread {
                val savedMac = getSharedPreferences("original_a3_profile", MODE_PRIVATE)
                    .getString("ble_device_mac", null)
                if (!connecting && savedMac.equals(address, ignoreCase = true)) {
                    addBleRow(name, address, result.rssi, selected = true) { connect(result.device, name) }
                    connecting = true
                    stopScan()
                    connect(result.device, name)
                } else {
                    addDeviceRow(result)
                }
            }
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
    private fun addDeviceRow(result: ScanResult, selected: Boolean = false) {
        emptyText.visibility = View.GONE
        val device = result.device
        val name = device.name?.takeIf { it.isNotBlank() } ?: "이름 없는 TSL 호환 기기"
        addBleRow(name, device.address, result.rssi, selected = selected) { connect(device, name) }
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
        Log.i("TSLBLE", "connectGatt start name=$name address=${device.address}")
        connecting = true
        stopScan()
        resetScanButton()
        debugHandler.removeCallbacks(tslHandshakeRunnable)
        getSharedPreferences("original_a3_profile", MODE_PRIVATE).edit()
            .remove("vehicle_type")
            .remove("module_id")
            .remove("debug_id")
            .remove("module_vin")
            .remove("debug_vin")
            .remove("module_mac")
            .putBoolean("module_profile_loaded", false)
            .putString("ble_device_name", name ?: "TSL 모듈")
            .putString("module_family", ModuleFamily.fromName(name))
            .putString("ble_device_mac", device.address)
            .apply()
        gatt?.close()
        connectionText.text = "$name 연결 중"
        scanTitle.text = "TSL ?? ?? ?..."
        updateStatus("TSL ?? ?? ????")
        val attempt = device.connectGatt(this, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        gatt = attempt
        BleConnection.onGattReady(gatt!!, name)
        debugHandler.postDelayed({
            if (this.gatt === attempt && !BleLink.isReady() && connecting) {
                Log.w("TSLBLE", "saved/direct GATT attempt timed out; falling back to scan")
                connecting = false
                BleLink.clear(attempt)
                attempt.close()
                gatt = null
                requestPermissionAndScan()
            }
        }, 8_000)
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothGatt.STATE_DISCONNECTED) {
                BleLink.clear(gatt)
                connecting = false
                debugHandler.removeCallbacks(tslHandshakeRunnable)
                getSharedPreferences("original_a3_profile", MODE_PRIVATE).edit()
                    .putBoolean("ble_connected", false)
                    .putBoolean("module_profile_loaded", false)
                    .remove("vehicle_type")
                    .remove("module_id")
                    .remove("debug_id")
                    .remove("module_vin")
                    .remove("debug_vin")
                    .remove("module_mac")
                    .apply()
            }
            runOnUiThread {
                when (newState) {
                    BluetoothGatt.STATE_CONNECTED -> {
                        connecting = true
                        connectionText.text = "연결됨 · 서비스 확인 중"
                        gatt.requestMtu(247)
                    }
                    BluetoothGatt.STATE_DISCONNECTED -> {
                        connectionText.text = "연결 해제됨 (상태 코드 $status)"
                        BleConnection.onGattDisconnected()
                        updateStatus("모듈 연결이 끊어졌습니다")
                        reconnectSavedOrScan()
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
                    BleLink.attach(gatt, characteristic)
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
            if (status == BluetoothGatt.GATT_SUCCESS) {
                getSharedPreferences("original_a3_profile", MODE_PRIVATE).edit()
                    .putBoolean("ble_connected", true)
                    .apply()
                sendTslHandshake(gatt)
                debugHandler.removeCallbacks(tslHandshakeRunnable)
                // Refresh every source-backed page after the live link is ready.
                // The pages still request on entry, but the first launch must not
                // show an older locally cached AB/BA profile.
                val activeGatt = gatt
                debugHandler.postDelayed({
                    if (this@MainActivity.gatt === activeGatt && BleLink.isReady()) {
                        BleLink.requestBatteryInfo()
                        BleLink.requestShortcutInfo()
                        BleLink.requestBleButtonInfo()
                    }
                }, 1_000)
                // A8 authentication is accepted once per connection. Repeating
                // it every few seconds makes some TSL6 modules beep repeatedly.
            }
            runOnUiThread {
                val connected = status == BluetoothGatt.GATT_SUCCESS
                if (connected) {
                    val address = gatt.device.address
                    val name = getSharedPreferences("original_a3_profile", MODE_PRIVATE)
                        .getString("ble_device_name", null)
                        ?.takeIf { it.isNotBlank() }
                        ?: "TSL 모듈"
                    shownDevices.clear()
                    shownDevices.add(address)
                    deviceList.removeAllViews()
                    emptyText.visibility = View.GONE
                    addBleRow(name, address, -50, selected = true) {
                        connect(gatt.device, name)
                    }
                }
                val family = getSharedPreferences("original_a3_profile", MODE_PRIVATE)
                    .getString("module_family", null)
                    ?: ModuleFamily.fromName(getSharedPreferences("original_a3_profile", MODE_PRIVATE).getString("ble_device_name", null))
                connectionText.text = if (connected) "$family 연결됨 · 수신 프레임 대기 중" else "$family 연결 실패 · 상태 코드 $status"
                scanTitle.text = if (connected) "$family 모듈 연결됨" else "블루투스 검색 중지됨"
                updateStatus(if (connected) "$family 모듈 연결됨" else "$family 모듈 연결에 실패했습니다")
            }
        }

        override fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
            BleLink.onWriteComplete(status)
        }

        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) {
            acceptBleBytes(value)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            val value = characteristic.value ?: byteArrayOf()
            acceptBleBytes(value)
        }
    }

    private fun acceptBleBytes(value: ByteArray) {
        incomingBleBytes += value
        while (incomingBleBytes.size >= 5) {
            val start = incomingBleBytes.indexOfFirst { it == 0x55.toByte() }
            if (start < 0) {
                incomingBleBytes = ByteArray(0)
                return
            }
            if (start > 0) incomingBleBytes = incomingBleBytes.copyOfRange(start, incomingBleBytes.size)
            if (incomingBleBytes[1] != 0x7F.toByte()) {
                incomingBleBytes = incomingBleBytes.copyOfRange(1, incomingBleBytes.size)
                continue
            }
            val payloadSize = ((incomingBleBytes[3].toInt() and 0xff) shl 8) or
                (incomingBleBytes[4].toInt() and 0xff)
            val frameSize = payloadSize + 6
            if (incomingBleBytes.size < frameSize) return
            val frame = incomingBleBytes.copyOfRange(0, frameSize)
            incomingBleBytes = incomingBleBytes.copyOfRange(frameSize, incomingBleBytes.size)
            applyModuleResponse(frame)
            showFrame(frame)
        }
    }

    private fun applyModuleResponse(value: ByteArray) {
        val frame = FrameCodec.decode(value) ?: return
        if (frame.type == 0xD0) {
            applyBatteryResponse(frame.payload)
            return
        }
        if (frame.type == 0xD1) {
            applyBatteryCellResponse(frame.payload)
            return
        }
        if (frame.type == 0xAB || frame.type == 0xBA) {
            if (frame.payload.size >= 256) {
                val key = if (frame.type == 0xAB) "shortcut_module_raw" else "ble_button_module_raw"
                getSharedPreferences("original_a3_profile", MODE_PRIVATE).edit()
                    .putString(key, frame.payload.joinToString(" ") { "%02X".format(it.toInt() and 0xff) })
                    .apply()
            }
            return
        }
        if (frame.type == 0xF0) {
            applyBleHostResponse(frame.payload)
            return
        }
        if (frame.type == 0xA8) {
            applyAuthResponse(frame.payload)
            return
        }
        if (frame.type == 0xB0) {
            applyGaugeResponse(frame.payload)
            return
        }
        if (frame.type != 0xA0 || frame.payload.size < 35) return
        val payload = frame.payload
        val prefs = getSharedPreferences("original_a3_profile", MODE_PRIVATE)
        val values = OriginalConfig.decode(payload)
        BleLink.setConfigBuffer(payload)
        prefs.edit().apply {
            values.forEach { (id, setting) -> putInt(id, setting) }
            if (payload.size >= 16) {
                val id = payload.copyOfRange(4, 16).joinToString("") { "%02X".format(it.toInt() and 0xff) }
                putString("module_id", id)
                putString("debug_id", id)
            }
            putString("vehicle_type", ModuleFamily.fromName(prefs.getString("ble_device_name", null)))
            if (payload.size >= 18) {
                val mac = byteArrayOf(payload[17], payload[16], payload[15], payload[14], payload[13], payload[12])
                    .joinToString(":") { "%02X".format(it.toInt() and 0xff) }
                putString("module_mac", mac)
                putString("ble_device_mac", mac)
            }
            if (payload.size >= 58) {
                val vin = payload.copyOfRange(41, 58).toString(Charsets.US_ASCII).trim { it <= ' ' || it == '\u0000' }
                if (vin.isNotBlank()) {
                    putString("debug_vin", vin)
                    putString("module_vin", vin)
                    putString("vehicle_type", VehicleIdentity.fromVin(vin) ?: "TSL")
                }
            }
            putBoolean("module_profile_loaded", true)
        }.apply()
    }

    private fun applyBatteryResponse(payload: ByteArray) {
        if (payload.size < 4) return
        fun u16(index: Int) = ((payload[index].toInt() and 0xff) or ((payload[index + 1].toInt() and 0xff) shl 8))
        fun u32(index: Int): Long = (payload[index].toLong() and 0xff) or
            ((payload[index + 1].toLong() and 0xff) shl 8) or
            ((payload[index + 2].toLong() and 0xff) shl 16) or
            ((payload[index + 3].toLong() and 0xff) shl 24)
        val packed = u32(0)
        val voltage = (packed and 0xffff) / 100.0
        var current = -0.1 * ((packed ushr 16) and 0xffff)
        if (current < -3276.7) current += 6553.6
        val power = voltage * current / 1000.0
        val charge = if (payload.size >= 12) u32(8) * 0.001 else 0.0
        val discharge = if (payload.size >= 8) u32(4) * 0.001 else 0.0
        val remaining = if (payload.size >= 16) (u32(12) and 0xffff) * 0.02 else 0.0
        val reserve = if (payload.size >= 18) u16(16) * 0.01 else 0.0
        val total = if (payload.size >= 16) (u32(12) ushr 16) * 0.02 else 0.0
        val soc = if (remaining > 0.0 && total > 0.0) (remaining / total * 100.0).coerceIn(0.0, 100.0)
            else if (payload.size >= 26) ((((payload[25].toInt() and 0xff) shl 8) or (payload[24].toInt() and 0xff)) ushr 7 and 127).toDouble() else 0.0
        val actualSoc = if (remaining > 0.0 && total > 0.0) (remaining / total * 100.0).coerceIn(0.0, 100.0) else 0.0
        getSharedPreferences("original_a3_profile", MODE_PRIVATE).edit()
            .putString("battery_raw", payload.joinToString(" ") { "%02X".format(it.toInt() and 0xff) })
            .putString("battery_voltage", "%.2f V".format(Locale.US, voltage))
            .putString("battery_current", "%.1f A".format(Locale.US, current))
            .putString("battery_power", "%.2f kW".format(Locale.US, power))
            .putString("battery_charge", "%.2f kWh".format(Locale.US, charge))
            .putString("battery_discharge", "%.2f kWh".format(Locale.US, discharge))
            .putString("battery_remaining", "%.2f kWh".format(Locale.US, remaining))
            .putString("battery_reserve", "%.2f kWh".format(Locale.US, reserve))
            .putString("battery_total", "%.2f kWh".format(Locale.US, total))
            .putString("battery_soc", "%.2f %%".format(Locale.US, soc))
            .putString("battery_actual_soc", "%.2f %%".format(Locale.US, actualSoc))
            .apply()
        if (payload.size >= 25) {
            val cellPack = (payload[20].toInt() and 0xff) shl 16 or
                ((payload[19].toInt() and 0xff) shl 8) or (payload[18].toInt() and 0xff)
            val batteryPack = u32(21)
            val cellMax = 0.002 * (cellPack and 0xfff)
            val cellMin = 0.002 * ((cellPack ushr 12) and 0xfff)
            getSharedPreferences("original_a3_profile", MODE_PRIVATE).edit()
                .putString("battery_cell_max", "%.3f V".format(Locale.US, cellMax))
                .putString("battery_cell_min", "%.3f V".format(Locale.US, cellMin))
                .putString("battery_cell_diff", "%.0f mV".format(Locale.US, (cellMax - cellMin) * 1000.0))
                .putString("battery_temperature", "%.1f °C".format(Locale.US, 0.5 * ((batteryPack ushr 22) and 0x1ff) - 40.0))
                .putString("battery_preheating", if (((batteryPack ushr 20) and 0x3) == 2L) "켜짐" else "꺼짐")
                .apply()
        }
        getSharedPreferences("original_a3_profile", MODE_PRIVATE).edit()
            .remove("battery_cells")
            .apply()
    }

    private fun applyBatteryCellResponse(payload: ByteArray) {
        if (payload.size < 8) return
        fun u16(index: Int) = (payload[index].toInt() and 0xff) or
            ((payload[index + 1].toInt() and 0xff) shl 8)
        val prefs = getSharedPreferences("original_a3_profile", MODE_PRIVATE)
        val cells = linkedMapOf<Int, Double>()
        prefs.getString("battery_cells", null).orEmpty().split(';').forEach { item ->
            val parts = item.split('=')
            if (parts.size == 2) parts[0].toIntOrNull()?.let { index ->
                parts[1].toDoubleOrNull()?.let { cells[index] = it }
            }
        }
        val start = (payload[0].toInt() and 0xff) * 3
        for (offset in 0 until 3) {
            val voltage = u16(2 + offset * 2) * 0.0001
            if (voltage > 0.0) cells[start + offset + 1] = voltage
        }
        val sorted = cells.toSortedMap()
        if (sorted.isEmpty()) return
        val min = sorted.values.minOrNull() ?: return
        val max = sorted.values.maxOrNull() ?: return
        val avg = sorted.values.average()
        prefs.edit()
            .putString("battery_cells", sorted.entries.joinToString(";") { "${it.key}=${"%.3f".format(Locale.US, it.value)}" })
            .putString("battery_cell_min", "%.3f V".format(Locale.US, min))
            .putString("battery_cell_max", "%.3f V".format(Locale.US, max))
            .putString("battery_cell_diff", "%.0f mV".format(Locale.US, (max - min) * 1000.0))
            .putString("battery_cell_avg", "%.3f V".format(Locale.US, avg))
            .apply()
    }

    private fun applyBleHostResponse(payload: ByteArray) {
        if (payload.isEmpty()) return
        // Requests carry the module UID before the host command, while the
        // module's response observed on TSL6 starts directly with the F0
        // result type. Accept both layouts so scan results are not discarded.
        val directType = payload[0].toInt() and 0xff
        val body = if (directType == 3 || directType == 4 || directType == 6) {
            payload
        } else {
            if (payload.size < 16) return
            payload.copyOfRange(14, payload.size)
        }
        val edit = getSharedPreferences("original_a3_profile", MODE_PRIVATE).edit()
            .putString("ble_host_module_raw", payload.joinToString(" ") { "%02X".format(it.toInt() and 0xff) })
        when (body[0].toInt() and 0xff) {
            3 -> if (body.size >= 10) {
                val rssi = body[2].toInt()
                val addrType = body[3].toInt() and 0xff
                val mac = body.copyOfRange(4, 10).joinToString(":") { "%02X".format(it.toInt() and 0xff) }
                val name = body.copyOfRange(10, minOf(body.size, 34)).toString(Charsets.UTF_8).trim { it <= ' ' || it == '\u0000' }
                edit.putString("ble_host_last", "$name | $mac | RSSI $rssi | type $addrType")
                    .putString("ble_host_device_name", name)
                    .putString("ble_host_device_mac", mac)
                    .putInt("ble_host_device_addr_type", addrType)
            }
            4 -> edit.putString("ble_host_bonded_raw", body.joinToString(" ") { "%02X".format(it.toInt() and 0xff) })
            6 -> {
                val status = body.getOrNull(2)?.toInt()?.and(0xff) ?: -1
                edit.putString("ble_host_last", "connection status $status")
            }
        }
        edit.apply()
    }

    private fun applyGaugeResponse(payload: ByteArray) {
        if (payload.size < 8) return
        fun u32(offset: Int): Long = (payload[offset].toLong() and 0xff) or
            ((payload[offset + 1].toLong() and 0xff) shl 8) or
            ((payload[offset + 2].toLong() and 0xff) shl 16) or
            ((payload[offset + 3].toLong() and 0xff) shl 24)
        val first = u32(0)
        val second = u32(4)
        val edit = getSharedPreferences("original_a3_profile", MODE_PRIVATE).edit()
            .putBoolean("gauge_live_valid", true)
            .putInt("gauge_live_speed", (first and 511L).toInt())
            .putInt("gauge_live_gear", ((first ushr 9) and 7L).toInt())
            .putInt("gauge_live_turn", ((first ushr 12) and 3L).toInt())
            .putInt("gauge_live_autopilot", ((first ushr 14) and 3L).toInt())
            .putInt("gauge_live_door", ((first ushr 16) and 15L).toInt())
            .putInt("gauge_live_light", (((first ushr 20) and 15L).toInt() or (((first ushr 27) and 1L).toInt() shl 4)))
            .putBoolean("gauge_live_frunk", ((second ushr 1) and 1L) != 0L)
            .putBoolean("gauge_live_trunk", ((second ushr 5) and 1L) != 0L)
            .putBoolean("gauge_live_sport", ((second ushr 3) and 1L) != 0L)
        if (payload.size >= 18) {
            val heatState = (payload[17].toInt() ushr 4) and 0x3
            edit.putString("battery_preheating", if (heatState != 0) "켜짐" else "꺼짐")
                .putInt("battery_preheating_state", heatState)
        }
        edit.apply()
    }

    private fun applyAuthResponse(payload: ByteArray) {
        val status = payload.firstOrNull()?.toInt()?.and(0xff) ?: return
        val prefs = getSharedPreferences("original_a3_profile", MODE_PRIVATE)
        val family = ModuleFamily.fromName(prefs.getString("ble_device_name", null))
        val ok = status == 1
        prefs.edit().putBoolean("ble_authenticated", ok).putInt("ble_auth_status", status).apply()
        runOnUiThread {
            when (status) {
                0 -> {
                    connectionText.text = "블루투스 비밀번호가 올바르지 않습니다"
                    updateStatus("$family 인증 실패")
                }
                1 -> updateStatus("$family 인증 완료")
                254 -> connectionText.text = "모듈 블루투스 비밀번호 입력 필요"
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun sendTslHandshake(gatt: BluetoothGatt) {
        if (!BleLink.send(byteArrayOf(0x55, 0x7F.toByte(), 0xA0.toByte(), 0x00, 0x00, 0xA0.toByte()))) {
            Log.w("TSLBLE", "TSL6 status poll skipped: link is not ready")
        }
        debugHandler.postDelayed({
            if (this.gatt !== gatt) return@postDelayed
            val key = getSharedPreferences("original_a3_profile", MODE_PRIVATE)
                .getString("ble_password", "1234")?.takeIf { it.length == 4 } ?: "1234"
            val frame = FrameCodec.encode(0xA8, key.toByteArray(Charsets.US_ASCII))
            if (!BleLink.send(frame)) Log.w("TSLBLE", "TSL6 init skipped: link is not ready")
        }, 250)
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
