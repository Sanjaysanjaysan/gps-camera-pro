package com.example.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.model.GpsLocationState
import com.example.model.GpsSignalStatus
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs

class GpsLocationManager(private val context: Context) {

    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context.applicationContext)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _locationState = MutableStateFlow(GpsLocationState())
    val locationState: StateFlow<GpsLocationState> = _locationState.asStateFlow()

    private var isUpdating = false
    private var geocodeJob: Job? = null
    private var lastGeocodedLat: Double? = null
    private var lastGeocodedLng: Double? = null

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val fresh = result.lastLocation ?: return
            handleLocationReceived(fresh, isFreshFix = true)
        }
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasPreciseLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isLocationEnabled(): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lm.isLocationEnabled
        } else {
            @Suppress("DEPRECATION")
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    /**
     * Starts foreground-only GPS updates while the camera screen is visible.
     * Never tracks in the background.
     */
    @SuppressLint("MissingPermission")
    fun startUpdates() {
        if (!hasLocationPermission()) {
            _locationState.value = GpsLocationState(
                status = GpsSignalStatus.PERMISSION_DENIED,
                errorMessage = "Location permission not granted. Grant location access for verified GPS stamps."
            )
            return
        }

        if (!isLocationEnabled()) {
            _locationState.value = GpsLocationState(
                status = GpsSignalStatus.DISABLED,
                errorMessage = "Device GPS is turned off. Enable Location Services to acquire coordinates."
            )
            return
        }

        if (isUpdating) return
        isUpdating = true

        // Only mark acquiring if we don't already have a fix
        if (!_locationState.value.hasValidCoordinates) {
            _locationState.value = _locationState.value.copy(
                status = GpsSignalStatus.ACQUIRING,
                errorMessage = null
            )
        }

        // Load last known location strictly labeled as LAST_KNOWN (never disguised as a fresh fix)
        fusedClient.lastLocation.addOnSuccessListener { lastLoc ->
            if (lastLoc != null && !_locationState.value.isFreshFix) {
                handleLocationReceived(lastLoc, isFreshFix = false)
            }
        }

        val priority = if (hasPreciseLocationPermission()) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }

        val request = LocationRequest.Builder(priority, 3500L)
            .setMinUpdateIntervalMillis(1500L)
            .setMinUpdateDistanceMeters(1.5f)
            .build()

        try {
            fusedClient.requestLocationUpdates(
                request,
                locationCallback,
                Looper.getMainLooper()
            )
        } catch (se: SecurityException) {
            isUpdating = false
            _locationState.value = GpsLocationState(
                status = GpsSignalStatus.PERMISSION_DENIED,
                errorMessage = "Location permission revoked."
            )
        }
    }

    fun stopUpdates() {
        if (isUpdating) {
            fusedClient.removeLocationUpdates(locationCallback)
            isUpdating = false
        }
    }

    /**
     * Requests a single fresh high-accuracy fix explicitly when the user taps Refresh GPS.
     */
    @SuppressLint("MissingPermission")
    fun refreshLocation() {
        if (!hasLocationPermission()) {
            _locationState.value = GpsLocationState(
                status = GpsSignalStatus.PERMISSION_DENIED,
                errorMessage = "Location permission is required to acquire GPS coordinates."
            )
            return
        }
        if (!isLocationEnabled()) {
            _locationState.value = GpsLocationState(
                status = GpsSignalStatus.DISABLED,
                errorMessage = "GPS is disabled on this device. Please turn on Location Services."
            )
            return
        }

        _locationState.value = _locationState.value.copy(
            status = GpsSignalStatus.ACQUIRING,
            errorMessage = null
        )

        val priority = if (hasPreciseLocationPermission()) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }
        val tokenSource = CancellationTokenSource()
        fusedClient.getCurrentLocation(priority, tokenSource.token)
            .addOnSuccessListener { fresh ->
                if (fresh != null) {
                    lastGeocodedLat = null
                    lastGeocodedLng = null
                    handleLocationReceived(fresh, isFreshFix = true)
                } else {
                    val current = _locationState.value
                    _locationState.value = if (current.hasValidCoordinates) {
                        current.copy(
                            status = if (current.isFreshFix) GpsSignalStatus.LOCKED else GpsSignalStatus.LAST_KNOWN,
                            errorMessage = "Could not refresh fix right now. Move outdoors for better GPS reception."
                        )
                    } else {
                        GpsLocationState(
                            status = GpsSignalStatus.UNAVAILABLE,
                            errorMessage = "Location unavailable. Move outdoors or check GPS signal."
                        )
                    }
                }
            }
            .addOnFailureListener { e ->
                val current = _locationState.value
                _locationState.value = if (current.hasValidCoordinates) {
                    current.copy(
                        status = if (current.isFreshFix) GpsSignalStatus.LOCKED else GpsSignalStatus.LAST_KNOWN,
                        errorMessage = e.localizedMessage ?: "Location refresh failed."
                    )
                } else {
                    GpsLocationState(
                        status = GpsSignalStatus.UNAVAILABLE,
                        errorMessage = e.localizedMessage ?: "Location unavailable."
                    )
                }
            }

        if (!isUpdating) {
            startUpdates()
        }
    }

    private fun handleLocationReceived(location: Location, isFreshFix: Boolean) {
        val current = _locationState.value
        val status = if (isFreshFix) GpsSignalStatus.LOCKED else GpsSignalStatus.LAST_KNOWN
        val movedEnoughForGeocode = lastGeocodedLat == null || lastGeocodedLng == null ||
            abs(location.latitude - (lastGeocodedLat ?: 0.0)) > 0.00025 ||
            abs(location.longitude - (lastGeocodedLng ?: 0.0)) > 0.00025

        _locationState.value = current.copy(
            status = status,
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
            altitudeMeters = if (location.hasAltitude()) location.altitude else null,
            locationTimestampMillis = location.time.takeIf { it > 0L } ?: System.currentTimeMillis(),
            isFreshFix = isFreshFix,
            errorMessage = null
        )

        if (movedEnoughForGeocode || current.fullAddress.isNullOrBlank()) {
            triggerReverseGeocoding(location.latitude, location.longitude)
        }
    }

    private fun triggerReverseGeocoding(latitude: Double, longitude: Double) {
        geocodeJob?.cancel()
        geocodeJob = scope.launch {
            val result = reverseGeocode(latitude, longitude)
            if (result != null) {
                lastGeocodedLat = latitude
                lastGeocodedLng = longitude
                val street = listOfNotNull(
                    result.subThoroughfare?.takeIf { it.isNotBlank() },
                    result.thoroughfare?.takeIf { it.isNotBlank() }
                ).joinToString(" ").ifBlank { result.featureName?.takeIf { it.isNotBlank() } }

                val localityOrVillage = result.subLocality?.takeIf { it.isNotBlank() }
                    ?: result.locality?.takeIf { it.isNotBlank() }
                val cityOrDistrict = result.locality?.takeIf { it.isNotBlank() }
                    ?: result.subAdminArea?.takeIf { it.isNotBlank() }
                val state = result.adminArea?.takeIf { it.isNotBlank() }
                val country = result.countryName?.takeIf { it.isNotBlank() }
                val postal = result.postalCode?.takeIf { it.isNotBlank() }

                val fullLine = (0..result.maxAddressLineIndex)
                    .mapNotNull { idx -> result.getAddressLine(idx)?.takeIf { it.isNotBlank() } }
                    .joinToString(", ")
                    .ifBlank {
                        listOfNotNull(street, localityOrVillage, cityOrDistrict, state, postal, country)
                            .distinct()
                            .joinToString(", ")
                    }

                _locationState.value = _locationState.value.copy(
                    fullAddress = fullLine.ifBlank { null },
                    streetAddress = street,
                    localityOrVillage = localityOrVillage,
                    cityOrDistrict = cityOrDistrict,
                    state = state,
                    country = country,
                    postalCode = postal,
                    geocoderStatusMessage = null
                )
            } else {
                _locationState.value = _locationState.value.copy(
                    geocoderStatusMessage = "Address lookup unavailable (offline or Geocoder service unreachable)"
                )
            }
        }
    }

    private suspend fun reverseGeocode(latitude: Double, longitude: Double): Address? =
        withContext(Dispatchers.IO) {
            if (!Geocoder.isPresent()) return@withContext null
            val geocoder = Geocoder(context, Locale.getDefault())
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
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
                    geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
                }
            } catch (_: IOException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
}
