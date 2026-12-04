package be.capicharge.car

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.car.app.CarContext
import androidx.car.app.hardware.CarHardwareManager
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.common.OnCarDataAvailableListener
import androidx.car.app.hardware.info.Speed
import androidx.core.content.ContextCompat
import be.capicharge.browser.DrivingState
import be.capicharge.browser.SpeedSource

private const val TAG = "CapiDriving"

/** The car's own speed wins: the phone's GPS speed is ignored while the car reported within this time. */
private const val CAR_FRESH_MS = 5_000L

private const val TICK_MS = 1_000L

/**
 * Measures whether the car is driving, for the optional driving lock (X.11, ADR-7). Speed comes
 * from the car through Android Auto ([CarHardwareManager], permission `CAR_SPEED`); when the car
 * doesn't send it, from the phone's GPS (location permission, asked when the lock is turned on).
 * Runs only between [start] and [stop], i.e. while the setting is on and the car screen is open.
 */
class DrivingMonitor(private val carContext: CarContext, private val state: DrivingState) {
    private val detector = DrivingDetector()
    private val gpsFilter = GpsSpeedFilter()
    private val main = Handler(Looper.getMainLooper())
    private var running = false
    private var carSpeedAt = 0L

    private val ticker = object : Runnable {
        override fun run() {
            if (detector.tick(SystemClock.elapsedRealtime())) publish()
            main.postDelayed(this, TICK_MS)
        }
    }

    private val carListener = OnCarDataAvailableListener<Speed> { speed ->
        // Some cars only fill one of the two; either is the car's own measurement.
        val value = listOf(speed.rawSpeedMetersPerSecond, speed.displaySpeedMetersPerSecond)
            .firstOrNull { it.status == CarValue.STATUS_SUCCESS && it.value != null }?.value
            ?: return@OnCarDataAvailableListener
        carSpeedAt = SystemClock.elapsedRealtime()
        onSpeed(value * 3.6f, SpeedSource.CAR)
    }

    private val gpsListener = LocationListener { location: Location ->
        if (!location.hasSpeed()) return@LocationListener
        if (SystemClock.elapsedRealtime() - carSpeedAt < CAR_FRESH_MS) return@LocationListener
        // The GPS wanders while parked: drop speeds within its own error and smooth out spikes.
        val speedError = if (location.hasSpeedAccuracy()) location.speedAccuracyMetersPerSecond else null
        val positionError = if (location.hasAccuracy()) location.accuracy else null
        onSpeed(gpsFilter.onSample(location.speed, speedError, positionError), SpeedSource.PHONE)
    }

    /** How long the car must stand still before the lock lifts (the user's setting). */
    var stopAfterMs: Long
        get() = detector.stopAfterMs
        set(value) {
            detector.stopAfterMs = value
            if (detector.tick(SystemClock.elapsedRealtime())) publish()
        }

    fun start() {
        if (running) return
        running = true
        detector.reset()
        gpsFilter.reset()
        state.source.value = null
        state.testSpeed = { kmh -> onSpeed(kmh, SpeedSource.TEST) }
        startCarSpeed()
        startGps()
        main.postDelayed(ticker, TICK_MS)
        Log.i(TAG, "started")
    }

    fun stop() {
        if (!running) return
        running = false
        main.removeCallbacks(ticker)
        runCatching { carInfo()?.removeSpeedListener(carListener) }
        runCatching { carContext.getSystemService(LocationManager::class.java)?.removeUpdates(gpsListener) }
        state.testSpeed = null
        detector.reset()
        publish()
        Log.i(TAG, "stopped")
    }

    private fun onSpeed(kmh: Float, source: SpeedSource) {
        if (!running) return
        if (state.source.value != source) Log.i(TAG, "speed from $source: ${"%.1f".format(kmh)} km/h")
        state.source.value = source
        if (detector.onSpeed(kmh, SystemClock.elapsedRealtime())) publish()
    }

    private fun publish() {
        if (state.locked.value != detector.driving) Log.i(TAG, "driving=${detector.driving} (speed from ${state.source.value})")
        state.locked.value = detector.driving
    }

    private fun carInfo() = runCatching { carContext.getCarService(CarHardwareManager::class.java).carInfo }.getOrNull()

    /** Cars that don't send speed answer with an unavailable status, or the call fails: the GPS covers those. */
    private fun startCarSpeed() {
        try {
            carInfo()?.addSpeedListener(ContextCompat.getMainExecutor(carContext), carListener)
        } catch (e: Exception) {
            Log.i(TAG, "no speed from the car: $e")
        }
    }

    @SuppressLint("MissingPermission") // checked just above
    private fun startGps() {
        val allowed = ContextCompat.checkSelfPermission(carContext, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val locations = carContext.getSystemService(LocationManager::class.java)
        if (!allowed || locations == null || !locations.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            Log.i(TAG, "no GPS fallback (permission=$allowed)")
            return
        }
        locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, TICK_MS, 0f, gpsListener, Looper.getMainLooper())
    }
}
