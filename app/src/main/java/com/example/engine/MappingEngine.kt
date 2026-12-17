package com.example.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class PositionPoint(val x: Float, val y: Float, val timestamp: Long)

data class WifiSampleData(
    val x: Float,
    val y: Float,
    val rssi: Int,
    val score: Float,
    val ssid: String,
    val bssid: String,
    val timestamp: Long
)

class MappingEngine(private val context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val stepDetectorSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
    private val rotationVectorSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val gyroscopeSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private val _currentX = MutableStateFlow(0f)
    val currentX: StateFlow<Float> = _currentX.asStateFlow()

    private val _currentY = MutableStateFlow(0f)
    val currentY: StateFlow<Float> = _currentY.asStateFlow()

    private val _currentHeading = MutableStateFlow(0f)
    val currentHeading: StateFlow<Float> = _currentHeading.asStateFlow()

    private val _currentRssi = MutableStateFlow(-65)
    val currentRssi: StateFlow<Int> = _currentRssi.asStateFlow()

    private val _currentSsid = MutableStateFlow("")
    val currentSsid: StateFlow<String> = _currentSsid.asStateFlow()

    private val _currentBssid = MutableStateFlow("00:00:00:00:00:00")
    val currentBssid: StateFlow<String> = _currentBssid.asStateFlow()

    private val _stepCount = MutableStateFlow(0)
    val stepCount: StateFlow<Int> = _stepCount.asStateFlow()

    private val _pathLength = MutableStateFlow(0f)
    val pathLength: StateFlow<Float> = _pathLength.asStateFlow()

    private val _pathPoints = MutableStateFlow<List<PositionPoint>>(
        listOf(PositionPoint(0f, 0f, System.currentTimeMillis()))
    )
    val pathPoints: StateFlow<List<PositionPoint>> = _pathPoints.asStateFlow()

    private val _samples = MutableStateFlow<List<WifiSampleData>>(emptyList())
    val samples: StateFlow<List<WifiSampleData>> = _samples.asStateFlow()

    private val _isWifiConnected = MutableStateFlow(true)
    val isWifiConnected: StateFlow<Boolean> = _isWifiConnected.asStateFlow()

    private val _isLocationEnabled = MutableStateFlow(true)
    val isLocationEnabled: StateFlow<Boolean> = _isLocationEnabled.asStateFlow()

    private val _hasStepSensor = MutableStateFlow(stepDetectorSensor != null)
    val hasStepSensor: StateFlow<Boolean> = _hasStepSensor.asStateFlow()

    private val _warningMessage = MutableStateFlow<String?>(null)
    val warningMessage: StateFlow<String?> = _warningMessage.asStateFlow()

    private var xPos = 0f
    private var yPos = 0f
    private var currentHeadingVal = 0f
    private var referenceHeadingOffset = 0f
    private var isFirstHeading = true

    private var lastStepTime = 0L
    private val minStepIntervalMs = 250L
    private var stepLength = 1.75f * 0.415f

    private var lastGyroTime = 0L

    fun updateUserHeight(heightMeters: Float) {
        stepLength = heightMeters.coerceIn(1.2f, 2.3f) * 0.415f
    }

    fun start() {
        stepDetectorSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        rotationVectorSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        gyroscopeSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    fun resetSession() {
        xPos = 0f
        yPos = 0f
        currentHeadingVal = 0f
        referenceHeadingOffset = 0f
        isFirstHeading = true
        lastStepTime = 0L
        lastGyroTime = 0L

        _currentX.value = 0f
        _currentY.value = 0f
        _currentHeading.value = 0f
        _stepCount.value = 0
        _pathLength.value = 0f
        _samples.value = emptyList()
        _pathPoints.value = listOf(PositionPoint(0f, 0f, System.currentTimeMillis()))
    }

    /**
     * Recalibrate origin (0, 0) and heading reference mid-walk without wiping collected samples.
     */
    fun resetToOrigin() {
        xPos = 0f
        yPos = 0f
        isFirstHeading = true
        currentHeadingVal = 0f
        _currentX.value = 0f
        _currentY.value = 0f
        _currentHeading.value = 0f

        val pts = _pathPoints.value.toMutableList()
        pts.add(PositionPoint(0f, 0f, System.currentTimeMillis()))
        _pathPoints.value = pts
    }

    private fun checkHardwareStatus(): Boolean {
        val locOn = try {
            locationManager.isLocationEnabled
        } catch (_: Exception) {
            true
        }
        _isLocationEnabled.value = locOn

        val wifiOn = try {
            val net = connectivityManager.activeNetwork
            val caps = connectivityManager.getNetworkCapabilities(net)
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } catch (_: Exception) {
            wifiManager.isWifiEnabled
        }
        _isWifiConnected.value = wifiOn

        return wifiOn && locOn
    }

    /**
     * Reads current Wi-Fi RSSI / SSID without storing a mapping sample (used on Home screen every 1s).
     */
    @Suppress("DEPRECATION")
    fun pollLiveWifiStatus() {
        checkHardwareStatus()
        try {
            val info = wifiManager.connectionInfo
            val rssi = info?.rssi ?: -127
            val rawSsid = info?.ssid?.removeSurrounding("\"") ?: ""
            val cleanSsid = if (rawSsid == "<unknown ssid>" || rawSsid.isBlank()) "" else rawSsid
            val bssid = info?.bssid ?: "00:00:00:00:00:00"

            if (rssi > -120 && _isWifiConnected.value) {
                _currentRssi.value = rssi
                _currentSsid.value = cleanSsid.ifBlank { "Wi-Fi Network" }
                _currentBssid.value = bssid
            } else {
                _isWifiConnected.value = false
                _currentSsid.value = ""
            }
        } catch (_: Exception) {
            _isWifiConnected.value = false
        }
    }

    /**
     * Polls WifiManager.connectionInfo.rssi once per second during active mapping and records a sample.
     */
    @Suppress("DEPRECATION")
    fun sampleWifi() {
        checkHardwareStatus()
        if (!_isLocationEnabled.value) {
            _warningMessage.value = "Location services are off — turn on Location to sample Wi-Fi."
            return
        }
        if (!_isWifiConnected.value) {
            _warningMessage.value = "Wi-Fi disconnected — sampling paused until reconnected."
            return
        }

        try {
            val connectionInfo = wifiManager.connectionInfo
            val rssi = connectionInfo?.rssi ?: -127
            val rawSsid = connectionInfo?.ssid?.removeSurrounding("\"") ?: ""
            val ssid = if (rawSsid == "<unknown ssid>" || rawSsid.isBlank()) "Wi-Fi" else rawSsid
            val bssid = connectionInfo?.bssid ?: "00:00:00:00:00:00"

            if (rssi <= -120) {
                _isWifiConnected.value = false
                _warningMessage.value = "Wi-Fi signal lost — sampling paused."
                return
            }

            _currentRssi.value = rssi
            _currentSsid.value = ssid
            _currentBssid.value = bssid
            _warningMessage.value = if (stepDetectorSensor == null) {
                "Step sensor unavailable on this device — sampling at current position."
            } else null

            val score = calculateScore(rssi)
            val sample = WifiSampleData(xPos, yPos, rssi, score, ssid, bssid, System.currentTimeMillis())

            val currentList = _samples.value.toMutableList()
            if (currentList.size < 10_000) {
                currentList.add(sample)
                _samples.value = currentList
            }
        } catch (e: Exception) {
            _warningMessage.value = "Unable to read Wi-Fi signal: ${e.localizedMessage ?: "error"}"
        }
    }

    fun calculateScore(rssi: Int): Float = HeightMapBuilder.normalizeRssi(rssi)

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return

        when (event.sensor.type) {
            Sensor.TYPE_STEP_DETECTOR -> {
                val now = SystemClock.elapsedRealtime()
                if (now - lastStepTime >= minStepIntervalMs) {
                    lastStepTime = now
                    xPos += stepLength * sin(currentHeadingVal)
                    yPos += stepLength * cos(currentHeadingVal)

                    _currentX.value = xPos
                    _currentY.value = yPos
                    _stepCount.value += 1
                    _pathLength.value += stepLength

                    val pts = _pathPoints.value.toMutableList()
                    pts.add(PositionPoint(xPos, yPos, System.currentTimeMillis()))
                    _pathPoints.value = pts
                }
            }

            Sensor.TYPE_ROTATION_VECTOR -> {
                val rotationMatrix = FloatArray(9)
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                val orientation = FloatArray(3)
                SensorManager.getOrientation(rotationMatrix, orientation)
                val rawAzimuth = orientation[0]

                if (isFirstHeading) {
                    referenceHeadingOffset = rawAzimuth
                    isFirstHeading = false
                    currentHeadingVal = 0f
                } else {
                    val sensorHeading = wrapAngle(rawAzimuth - referenceHeadingOffset)
                    val diff = wrapAngle(sensorHeading - currentHeadingVal)
                    // Complementary smoothing: heading = alpha * sensorHeading + (1 - alpha) * (heading + gyroDelta)
                    currentHeadingVal = wrapAngle(currentHeadingVal + 0.98f * diff)
                }
                _currentHeading.value = currentHeadingVal
            }

            Sensor.TYPE_GYROSCOPE -> {
                val now = SystemClock.elapsedRealtime()
                if (lastGyroTime != 0L) {
                    val dt = (now - lastGyroTime) / 1000.0f
                    if (dt in 0.0001f..0.5f) {
                        val omegaZ = event.values[2]
                        val gyroDelta = -omegaZ * dt
                        currentHeadingVal = wrapAngle(currentHeadingVal + 0.02f * gyroDelta)
                        _currentHeading.value = currentHeadingVal
                    }
                }
                lastGyroTime = now
            }
        }
    }

    private fun wrapAngle(rad: Float): Float {
        var a = rad
        val twoPi = (2.0 * PI).toFloat()
        while (a > PI) a -= twoPi
        while (a < -PI) a += twoPi
        return a
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
