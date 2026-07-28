package kr.tsl.companion

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.compass.CompassOverlay
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.*

/**
 * Navigation + camera-based proximity + BLE speed control for the TSL companion.
 *
 * Architecture:
 *   1. osmdroid MapView shows current location and OSRM route.
 *   2. CameraX + ML Kit detects obstacles (vehicles, traffic lights, stop lines).
 *   3. Speed controller adjusts target speed based on distance to next maneuver
 *      and camera detections.
 *   4. Speed commands are sent through BleConnection → TSL module → CAN bus.
 */
class NavCameraActivity : AppCompatActivity() {

    // ── UI ──
    private lateinit var mapView: MapView
    private lateinit var cameraPreview: PreviewView
    private lateinit var currentSpeedText: TextView
    private lateinit var targetSpeedText: TextView
    private lateinit var speedStatusText: TextView
    private lateinit var nextManeuverText: TextView
    private lateinit var distanceText: TextView
    private lateinit var navStatusText: TextView
    private lateinit var cameraStatusText: TextView
    private lateinit var bleStatusIndicator: TextView
    private lateinit var destButton: Button
    private lateinit var navControlButton: Button
    private lateinit var emergencyStopButton: Button
    private lateinit var simPanel: View
    private lateinit var simSpeedSeek: SeekBar
    private lateinit var simSpeedValue: TextView
    private lateinit var simToggleButton: Button

    // ── Map / Navigation ──
    private var currentLocation: Location? = null
    private var destination: GeoPoint? = null
    private var routePolyline: Polyline? = null
    private var routeSteps: List<RouteStep> = emptyList()
    private var currentStepIndex = 0
    private var isNavigating = false

    // ── Camera / ML Kit ──
    private var cameraProvider: ProcessCameraProvider? = null
    private var cameraJob: Job? = null
    private var detectedObjectCount = 0
    private var nearestObjectDistance = Float.MAX_VALUE  // heuristic

    // ── Speed control ──
    private var currentSpeedKmh = 0   // from GPS or simulation
    private var targetSpeedKmh = 0
    private var speedControlActive = false
    private var isSimulationMode = false

    // ── Timing ──
    private val mainHandler = Handler(Looper.getMainLooper())
    private val updateIntervalMs = 200L
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    private val scope = CoroutineScope(Dispatchers.IO + Job())

    // ── Permissions ──
    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            startCamera()
        } else {
            Toast.makeText(this, "카메라 권한이 필요합니다", Toast.LENGTH_LONG).show()
        }
    }

    // ═══════════════════════ LIFECYCLE ═══════════════════════

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Configuration.getInstance().apply {
            userAgentValue = packageName
            osmdroidTileCache = cacheDir.resolve("osmdroid")
        }
        setContentView(R.layout.activity_nav_camera)

        initViews()
        initMap()
        updateBleIndicator()
        mainHandler.post(updateRunnable)
    }

    override fun onResume() {
        super.onResume()
        mapView.onResume()
        if (hasCameraPermission()) startCamera() else requestCameraPermission()
    }

    override fun onPause() {
        super.onPause()
        mapView.onPause()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        cameraJob?.cancel()
        mapView.onDetach()
        super.onDestroy()
    }

    // ═══════════════════════ INIT ═══════════════════════

    private fun initViews() {
        mapView = findViewById(R.id.mapView)
        cameraPreview = findViewById(R.id.cameraPreview)
        currentSpeedText = findViewById(R.id.currentSpeedText)
        targetSpeedText = findViewById(R.id.targetSpeedText)
        speedStatusText = findViewById(R.id.speedStatusText)
        nextManeuverText = findViewById(R.id.nextManeuverText)
        distanceText = findViewById(R.id.distanceText)
        navStatusText = findViewById(R.id.navStatusText)
        cameraStatusText = findViewById(R.id.cameraStatusText)
        bleStatusIndicator = findViewById(R.id.bleStatusIndicator)
        destButton = findViewById(R.id.destButton)
        navControlButton = findViewById(R.id.navControlButton)
        emergencyStopButton = findViewById(R.id.emergencyStopButton)
        simPanel = findViewById(R.id.simulationPanel)
        simSpeedSeek = findViewById(R.id.simSpeedSeek)
        simSpeedValue = findViewById(R.id.simSpeedValue)
        simToggleButton = findViewById(R.id.simToggleButton)

        destButton.setOnClickListener { showDestinationDialog() }
        navControlButton.setOnClickListener {
            if (isNavigating) stopNavigation() else startNavigation()
        }
        emergencyStopButton.setOnClickListener {
            emergencyStop()
        }
        simToggleButton.setOnClickListener {
            isSimulationMode = !isSimulationMode
            simPanel.visibility = if (isSimulationMode) View.VISIBLE else View.GONE
            simToggleButton.text = if (isSimulationMode) "실제 모드로 전환" else "시뮬레이션 모드 전환"
            if (!isSimulationMode) currentSpeedKmh = 0
            updateHud()
        }
        simSpeedSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                simSpeedValue.text = "$p km/h"
                if (isSimulationMode) currentSpeedKmh = p
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
    }

    // ═══════════════════════ MAP ═══════════════════════

    private fun initMap() {
        mapView.setTileSource(TileSourceFactory.MAPNIK)
        mapView.setMultiTouchControls(true)
        mapView.controller.setZoom(16.0)
        // Default to South Korea center
        mapView.controller.setCenter(GeoPoint(37.5665, 126.9780))
        mapView.minZoomLevel = 5.0
        mapView.maxZoomLevel = 19.0

        val compass = CompassOverlay(this, mapView)
        compass.enableCompass()
        mapView.overlays.add(compass)
    }

    /** Move map to a location without adding a marker. */
    private fun animateTo(lat: Double, lng: Double) {
        mapView.controller.animateTo(GeoPoint(lat, lng))
    }

    // ═══════════════════════ NAVIGATION ═══════════════════════

    private fun showDestinationDialog() {
        val input = android.widget.EditText(this).apply {
            hint = "위도,경도 (예: 37.5665,126.9780)"
            inputType = android.text.InputType.TYPE_CLASS_TEXT
        }
        AlertDialog.Builder(this)
            .setTitle("목적지 설정")
            .setView(input)
            .setPositiveButton("설정") { _, _ ->
                val parts = input.text.toString().trim().split(",")
                if (parts.size >= 2) {
                    try {
                        val lat = parts[0].trim().toDouble()
                        val lng = parts[1].trim().toDouble()
                        setDestination(GeoPoint(lat, lng))
                    } catch (_: NumberFormatException) {
                        Toast.makeText(this, "올바른 좌표를 입력하세요", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(this, "위도,경도 형식으로 입력", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun setDestination(dest: GeoPoint) {
        destination = dest

        // Clear old markers
        mapView.overlays.removeAll { it is Marker }
        // Add destination marker
        val marker = Marker(mapView).apply {
            position = dest
            title = "목적지"
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        }
        mapView.overlays.add(marker)
        animateTo(dest.latitude, dest.longitude)
        navStatusText.text = "경로 계산 중..."

        // Fetch route
        val origin = currentLocation
        if (origin != null) {
            fetchRoute(origin.latitude, origin.longitude, dest.latitude, dest.longitude)
        } else {
            Toast.makeText(this, "현재 위치를 알 수 없습니다. GPS를 켜주세요", Toast.LENGTH_SHORT).show()
            // Use a default origin near Seoul City Hall for testing
            fetchRoute(37.5665, 126.9780, dest.latitude, dest.longitude)
        }
    }

    private fun fetchRoute(fromLat: Double, fromLng: Double, toLat: Double, toLng: Double) {
        scope.launch {
            try {
                val url = "https://router.project-osrm.org/route/v1/driving/" +
                    "$fromLng,$fromLat;$toLng,$toLat" +
                    "?overview=full&steps=true&geometries=geojson&alternatives=false"
                val request = Request.Builder().url(url).build()
                val response = withContext(Dispatchers.IO) { httpClient.newCall(request).execute() }
                val body = response.body?.string() ?: return@launch

                withContext(Dispatchers.Main) {
                    parseRouteResponse(body)
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    navStatusText.text = "경로 계산 실패 (네트워크 확인)"
                    Toast.makeText(this@NavCameraActivity, "OSRM 경로 요청 실패", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun parseRouteResponse(json: String) {
        try {
            val root = JSONObject(json)
            if (root.getString("code") != "Ok") {
                navStatusText.text = "경로를 찾을 수 없음"
                return
            }
            val route = root.getJSONArray("routes").getJSONObject(0)
            val geometry = route.getJSONObject("geometry")
            val coords = geometry.getJSONArray("coordinates")
            val points = mutableListOf<GeoPoint>()
            for (i in 0 until coords.length()) {
                val pair = coords.getJSONArray(i)
                points.add(GeoPoint(pair.getDouble(1), pair.getDouble(0)))
            }

            // Draw polyline
            routePolyline?.let { mapView.overlays.remove(it) }
            routePolyline = Polyline().apply {
                setPoints(points)
                outlinePaint.apply {
                    color = Color.parseColor("#286B5A")
                    strokeWidth = 8f
                    isAntiAlias = true
                }
            }
            mapView.overlays.add(routePolyline)
            mapView.invalidate()

            // Parse steps
            val legs = route.getJSONArray("legs")
            val steps = mutableListOf<RouteStep>()
            for (li in 0 until legs.length()) {
                val leg = legs.getJSONObject(li)
                val stepArray = leg.getJSONArray("steps")
                for (si in 0 until stepArray.length()) {
                    val s = stepArray.getJSONObject(si)
                    val maneuver = s.getJSONObject("maneuver")
                    val loc = maneuver.getJSONArray("location")
                    steps.add(RouteStep(
                        instruction = s.optString("name", "").ifBlank {
                            maneuver.optString("type", "turn") + " " + maneuver.optString("modifier", "")
                        },
                        distance = s.getDouble("distance"),   // meters
                        lat = loc.getDouble(1),
                        lng = loc.getDouble(0),
                        type = maneuver.optString("type", "")
                    ))
                }
            }
            routeSteps = steps
            currentStepIndex = 0
            navStatusText.text = "경로 로드 완료 (${steps.size}개 구간)"

            // Fit route in view
            if (points.isNotEmpty()) {
                mapView.zoomToBoundingBox(
                    org.osmdroid.util.BoundingBox.fromGeoPoints(points),
                    true,
                    60
                )
            }
        } catch (_: Exception) {
            navStatusText.text = "경로 파싱 오류"
        }
    }

    private fun startNavigation() {
        if (destination == null) {
            Toast.makeText(this, "먼저 목적지를 설정하세요", Toast.LENGTH_SHORT).show()
            return
        }
        if (routeSteps.isEmpty()) {
            Toast.makeText(this, "경로가 없습니다. 목적지를 다시 설정하세요", Toast.LENGTH_SHORT).show()
            return
        }
        isNavigating = true
        navControlButton.text = "네비 중지"
        speedControlActive = true
        navStatusText.text = "주행 중..."
        speedStatusText.text = "속도 제어 활성"
        Toast.makeText(this, "네비게이션 시작", Toast.LENGTH_SHORT).show()
    }

    private fun stopNavigation() {
        isNavigating = false
        speedControlActive = false
        targetSpeedKmh = 0
        BleConnection.writeSpeedCmd(0)
        navControlButton.text = "네비 시작"
        navStatusText.text = "네비 중지됨"
        speedStatusText.text = "속도 제어 비활성"
        updateHud()
    }

    /** Called every update interval from the GPS simulation or actual GPS. */
    private fun updateNavigation() {
        if (!isNavigating || routeSteps.isEmpty()) return

        val loc = currentLocation
        if (loc == null && !isSimulationMode) return

        // Find which step we're on
        for (i in currentStepIndex until routeSteps.size) {
            val step = routeSteps[i]
            val dist = if (isSimulationMode) {
                // Simulate getting closer
                100.0 - (i * 25.0).coerceAtMost(90.0)
            } else {
                haversine(loc!!.latitude, loc.longitude, step.lat, step.lng)
            }
            if (dist < 50.0 && i < routeSteps.size - 1) {
                currentStepIndex = i + 1
                break
            }
            if (dist < 120.0) break
        }

        val currentStep = routeSteps.getOrNull(currentStepIndex) ?: return
        val distToManeuver = if (isSimulationMode) {
            (100.0 - currentStepIndex * 20.0).coerceAtLeast(5.0)
        } else {
            haversine(loc!!.latitude, loc.longitude, currentStep.lat, currentStep.lng)
        }

        // Update HUD
        val instr = currentStep.instruction.ifBlank { currentStep.type }
        nextManeuverText.text = "다음: $instr"
        distanceText.text = "${distToManeuver.toInt()} m"

        // Determine target speed based on distance and maneuver type
        val isSharpTurn = setOf("left", "right", "sharp left", "sharp right", "uturn")
            .any { currentStep.type.lowercase().contains(it) || instr.lowercase().contains(it) }

        targetSpeedKmh = when {
            distToManeuver < 20 -> if (isSharpTurn) 5 else 10
            distToManeuver < 50 -> if (isSharpTurn) 12 else 20
            distToManeuver < 100 -> if (isSharpTurn) 20 else 30
            distToManeuver < 200 -> if (isSharpTurn) 30 else 45
            else -> 60  // default cruising
        }

        // Camera override: if an object is very close, slow down
        if (nearestObjectDistance < 30f) {
            targetSpeedKmh = minOf(targetSpeedKmh, 10)
        } else if (nearestObjectDistance < 60f) {
            targetSpeedKmh = minOf(targetSpeedKmh, 20)
        }

        // Apply speed
        if (speedControlActive) {
            BleConnection.writeSpeedCmd(targetSpeedKmh)
        }

        updateHud()
    }

    // ═══════════════════════ CAMERA ═══════════════════════

    private fun hasCameraPermission(): Boolean =
        checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun requestCameraPermission() {
        permLauncher.launch(arrayOf(Manifest.permission.CAMERA))
    }

    private fun startCamera() {
        cameraStatusText.text = "카메라: 시작 중..."
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            val provider = providerFuture.get()
            cameraProvider = provider

            val preview = Preview.Builder().build().also {
                it.surfaceProvider = cameraPreview.surfaceProvider
            }

            val analyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analyzer.setAnalyzer(ContextCompat.getMainExecutor(this)) { imageProxy ->
                processCameraFrame(imageProxy)
            }

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            try {
                provider.unbindAll()
                provider.bindToLifecycle(this, cameraSelector, preview, analyzer)
                cameraStatusText.text = "카메라: 활성"
            } catch (e: Exception) {
                cameraStatusText.text = "카메라: 오류 ${e.message}"
            }
        }, ContextCompat.getMainExecutor(this))
    }

    /** ML Kit object detection on each camera frame. */
    private fun processCameraFrame(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null) { imageProxy.close(); return }

        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

        val options = ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
            .enableMultipleObjects()
            .build()

        val detector = ObjectDetection.getClient(options)

        detector.process(inputImage)
            .addOnSuccessListener { objects ->
                detectedObjectCount = objects.size
                // Heuristic: more objects / bigger bounding boxes = nearer
                nearestObjectDistance = if (objects.isEmpty()) {
                    Float.MAX_VALUE
                } else {
                    // Estimate distance from bounding box size
                    val maxBoxArea = objects.maxOf { obj ->
                        obj.boundingBox.width().toFloat() * obj.boundingBox.height().toFloat()
                    }
                    // Larger box = closer object. Map to approximate distance in meters
                    val imageArea = (imageProxy.width * imageProxy.height).toFloat()
                    val ratio = (maxBoxArea / imageArea).coerceIn(0f, 1f)
                    // Very roughly: ratio 0.5 -> ~20m, ratio 0.1 -> ~100m
                    (50f / (ratio + 0.1f)).coerceIn(5f, 200f)
                }
                runOnUiThread { updateCameraStatus() }
            }
            .addOnFailureListener {
                detectedObjectCount = 0
                nearestObjectDistance = Float.MAX_VALUE
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    private fun updateCameraStatus() {
        val status = when {
            detectedObjectCount == 0 -> "카메라: 전방 없음"
            nearestObjectDistance < 30f -> "⚠ 장애물 근접! ${nearestObjectDistance.toInt()}m"
            nearestObjectDistance < 60f -> "장애물 ${nearestObjectDistance.toInt()}m 전방"
            else -> "장애물 ${detectedObjectCount}개 감지"
        }
        cameraStatusText.text = status
    }

    // ═══════════════════════ SPEED CONTROL ═══════════════════════

    private fun updateHud() {
        currentSpeedText.text = "$currentSpeedKmh km/h"
        targetSpeedText.text = "목표: $targetSpeedKmh km/h"

        val statusColor = when {
            !speedControlActive -> R.color.colorMuted
            abs(currentSpeedKmh - targetSpeedKmh) <= 5 -> R.color.colorSourceGreen
            currentSpeedKmh > targetSpeedKmh + 5 -> R.color.colorDanger
            else -> R.color.colorSignalOrange
        }
        speedStatusText.setTextColor(getColor(statusColor))
        updateBleIndicator()
    }

    private fun updateBleIndicator() {
        bleStatusIndicator.text = if (BleConnection.isConnected()) {
            "BLE 연결됨 (${BleConnection.connectedDeviceName})"
        } else {
            "BLE 연결 안됨"
        }
    }

    private fun emergencyStop() {
        targetSpeedKmh = 0
        if (speedControlActive) {
            BleConnection.emergencyStop()
        }
        currentSpeedKmh = 0
        if (isSimulationMode) {
            simSpeedSeek.progress = 0
            simSpeedValue.text = "0 km/h"
        }
        updateHud()
        speedStatusText.text = "⚠ 긴급 정지!"
        Toast.makeText(this, "긴급 정지 명령 전송", Toast.LENGTH_LONG).show()
    }

    // ═══════════════════════ PERIODIC UPDATE ═══════════════════════

    private val updateRunnable = object : Runnable {
        override fun run() {
            // Advance simulation speed when simulating
            if (isSimulationMode && isNavigating) {
                val seekProgress = simSpeedSeek.progress
                currentSpeedKmh = seekProgress
                simSpeedValue.text = "$seekProgress km/h"
            }

            updateNavigation()
            mainHandler.postDelayed(this, updateIntervalMs)
        }
    }

    // ═══════════════════════ UTILITY ═══════════════════════

    private data class RouteStep(
        val instruction: String,
        val distance: Double,
        val lat: Double,
        val lng: Double,
        val type: String
    )

    companion object {
        /** Haversine distance in meters. */
        fun haversine(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val R = 6371000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
            return R * 2 * atan2(sqrt(a), sqrt(1 - a))
        }
    }
}
