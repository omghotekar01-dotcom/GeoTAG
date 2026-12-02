package com.example.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.model.GeoMath
import com.example.model.GpsTelemetry
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

class LocationTracker(private val context: Context) {

    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _telemetry = MutableStateFlow(GpsTelemetry())
    val telemetry: StateFlow<GpsTelemetry> = _telemetry.asStateFlow()

    private var isTracking = false
    private var lastGeocodedLat: Double? = null
    private var lastGeocodedLon: Double? = null
    private var lastGeocodeTimeMillis: Long = 0L

    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                val azimuthRad = orientationAngles[0]
                val azimuthDeg = ((Math.toDegrees(azimuthRad.toDouble()).toFloat() + 360f) % 360f)
                _telemetry.update { it.copy(azimuthDegrees = azimuthDeg) }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            handleLocation(location)
        }
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun startTracking() {
        val permitted = hasLocationPermission()
        _telemetry.update { it.copy(hasPermission = permitted) }
        if (!permitted) {
            _telemetry.update { it.copy(isAcquiring = false) }
            return
        }
        if (isTracking) return
        isTracking = true

        _telemetry.update { it.copy(isAcquiring = true, hasPermission = true) }

        // Register compass sensor if available
        sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.let { sensor ->
            sensorManager.registerListener(
                sensorListener,
                sensor,
                SensorManager.SENSOR_DELAY_UI
            )
        }

        // Fetch last known location immediately for instant feedback
        fusedClient.lastLocation.addOnSuccessListener { location ->
            if (location != null) {
                handleLocation(location)
            }
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2500L)
            .setMinUpdateIntervalMillis(1200L)
            .setMinUpdateDistanceMeters(1f)
            .build()

        fusedClient.requestLocationUpdates(
            request,
            locationCallback,
            Looper.getMainLooper()
        )
    }

    @SuppressLint("MissingPermission")
    fun refreshNow() {
        if (!hasLocationPermission()) return
        _telemetry.update { it.copy(isAcquiring = true, hasPermission = true) }
        fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { location ->
                if (location != null) {
                    handleLocation(location, forceGeocode = true)
                } else {
                    _telemetry.update { it.copy(isAcquiring = false) }
                }
            }
            .addOnFailureListener {
                _telemetry.update { it.copy(isAcquiring = false) }
            }
    }

    fun stopTracking() {
        if (!isTracking) return
        isTracking = false
        fusedClient.removeLocationUpdates(locationCallback)
        sensorManager?.unregisterListener(sensorListener)
    }

    private fun handleLocation(location: Location, forceGeocode: Boolean = false) {
        val alt = if (location.hasAltitude()) location.altitude else null
        val acc = if (location.hasAccuracy()) location.accuracy else null
        val bearing = if (location.hasBearing() && location.bearing != 0f) {
            location.bearing
        } else {
            _telemetry.value.azimuthDegrees
        }

        _telemetry.update { current ->
            current.copy(
                latitude = location.latitude,
                longitude = location.longitude,
                altitudeMeters = alt,
                accuracyMeters = acc,
                azimuthDegrees = bearing,
                timestampMillis = System.currentTimeMillis(),
                isAcquiring = false,
                hasPermission = true
            )
        }

        val shouldGeocode = forceGeocode || shouldRefreshGeocode(location.latitude, location.longitude)
        if (shouldGeocode) {
            lastGeocodedLat = location.latitude
            lastGeocodedLon = location.longitude
            lastGeocodeTimeMillis = System.currentTimeMillis()
            scope.launch {
                val address = reverseGeocode(location.latitude, location.longitude)
                if (address != null) {
                    val city = address.locality
                        ?: address.subAdminArea
                        ?: address.adminArea
                        ?: ""
                    val state = address.adminArea ?: ""
                    val country = address.countryName ?: ""
                    val lines = (0..address.maxAddressLineIndex)
                        .mapNotNull { idx -> address.getAddressLine(idx)?.takeIf { it.isNotBlank() } }
                    val fullAddr = lines.joinToString(", ").ifBlank {
                        listOfNotNull(
                            address.thoroughfare,
                            city.takeIf { it.isNotBlank() },
                            state.takeIf { it.isNotBlank() },
                            country.takeIf { it.isNotBlank() }
                        ).joinToString(", ")
                    }

                    _telemetry.update { current ->
                        current.copy(
                            city = city,
                            stateRegion = state,
                            country = country,
                            fullAddress = fullAddr
                        )
                    }
                }
            }
        }
    }

    private fun shouldRefreshGeocode(lat: Double, lon: Double): Boolean {
        val prevLat = lastGeocodedLat ?: return true
        val prevLon = lastGeocodedLon ?: return true
        val elapsed = System.currentTimeMillis() - lastGeocodeTimeMillis
        val movedMeters = GeoMath.distanceMeters(prevLat, prevLon, lat, lon)
        return movedMeters > 25.0 || elapsed > 12_000L
    }

    private suspend fun reverseGeocode(lat: Double, lon: Double): Address? =
        withContext(Dispatchers.IO) {
            if (!Geocoder.isPresent()) return@withContext null
            val geocoder = Geocoder(context, Locale.getDefault())
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (cont.isActive) cont.resume(addresses.firstOrNull())
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(null)
                            }
                        })
                    }
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
                }
            } catch (_: Exception) {
                null
            }
        }
}
