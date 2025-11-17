package eu.tutorials.waterlevelapp.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import android.location.Location
import android.location.LocationManager
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.*
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.UserRole
import eu.tutorials.waterlevelapp.repository.AuthRepository
import eu.tutorials.waterlevelapp.repository.SiteRepository
import eu.tutorials.waterlevelapp.screens.ValidationStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class GeofenceState(
    val site: MonitoringSite? = null,
    val userLocation: Location? = null,
    val validationStatus: ValidationStatus = ValidationStatus.CHECKING,
    val distanceToSite: Double = 0.0,
    val statusMessage: String = "Checking your location...",
    val canRequestOverride: Boolean = false,
    val isLoading: Boolean = false
)

@HiltViewModel
class GeofenceViewModel @Inject constructor(
    private val siteRepository: SiteRepository,
    private val authRepository: AuthRepository,
    application: Application
) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(GeofenceState())
    val state: StateFlow<GeofenceState> = _state.asStateFlow()

    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(application)

    private val locationRequest = LocationRequest.Builder(
        Priority.PRIORITY_HIGH_ACCURACY,
        5000L
    ).apply {
        setMinUpdateIntervalMillis(2000L)
        setMaxUpdateDelayMillis(10000L)
    }.build()

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(locationResult: LocationResult) {
            Log.d("GeofenceViewModel", "Location update received")
            locationResult.lastLocation?.let { location ->
                Log.d("GeofenceViewModel", "Location: ${location.latitude}, ${location.longitude}")
                updateLocation(location)
            }
        }
    }

    fun loadSite(siteId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }

            val siteResult = siteRepository.getSiteById(siteId)
            siteResult.fold(
                onSuccess = { site ->
                    Log.d("GeofenceViewModel", "Site loaded: ${site?.name}")
                    _state.update { it.copy(site = site, isLoading = false) }
                    checkUserRole()
                },
                onFailure = { e ->
                    Log.e("GeofenceViewModel", "Failed to load site", e)
                    _state.update {
                        it.copy(
                            isLoading = false,
                            validationStatus = ValidationStatus.GPS_DISABLED,
                            statusMessage = "Failed to load site information"
                        )
                    }
                }
            )
        }
    }

    private suspend fun checkUserRole() {
        val userResult = authRepository.getCurrentUser()
        userResult.fold(
            onSuccess = { user ->
                val canOverride = user?.role in listOf(
                    UserRole.ADMIN,
                    UserRole.SUPERVISOR
                )
                _state.update { it.copy(canRequestOverride = canOverride) }
            },
            onFailure = {
                Log.e("GeofenceViewModel", "Failed to check user role", it)
            }
        )
    }

    @SuppressLint("MissingPermission")
    fun startLocationUpdates() {
        viewModelScope.launch {
            try {
                Log.d("GeofenceViewModel", "Starting location updates")

                // Check if location is enabled
                if (!isLocationEnabled()) {
                    Log.w("GeofenceViewModel", "Location services disabled")
                    _state.update {
                        it.copy(
                            validationStatus = ValidationStatus.GPS_DISABLED,
                            statusMessage = "Please enable location services to continue"
                        )
                    }
                    return@launch
                }

                // First try to get last known location for immediate feedback
                try {
                    val lastLocation = fusedLocationClient.lastLocation.await()
                    if (lastLocation != null) {
                        Log.d("GeofenceViewModel", "Got last known location")
                        updateLocation(lastLocation)
                    } else {
                        Log.d("GeofenceViewModel", "No last known location")
                    }
                } catch (e: Exception) {
                    Log.e("GeofenceViewModel", "Error getting last location", e)
                }

                // Get current location with high priority
                try {
                    val cancellationTokenSource = com.google.android.gms.tasks.CancellationTokenSource()
                    val currentLocation = fusedLocationClient.getCurrentLocation(
                        Priority.PRIORITY_HIGH_ACCURACY,
                        cancellationTokenSource.token
                    ).await()

                    if (currentLocation != null) {
                        Log.d("GeofenceViewModel", "Got current location")
                        updateLocation(currentLocation)
                    } else {
                        Log.w("GeofenceViewModel", "Current location is null")
                        _state.update {
                            it.copy(
                                validationStatus = ValidationStatus.CHECKING,
                                statusMessage = "Waiting for GPS signal..."
                            )
                        }
                    }
                } catch (e: Exception) {
                    Log.e("GeofenceViewModel", "Error getting current location", e)
                }

                // Start continuous updates
                fusedLocationClient.requestLocationUpdates(
                    locationRequest,
                    locationCallback,
                    android.os.Looper.getMainLooper()
                )
                Log.d("GeofenceViewModel", "Continuous location updates requested")

            } catch (e: Exception) {
                Log.e("GeofenceViewModel", "Error starting location updates", e)
                _state.update {
                    it.copy(
                        validationStatus = ValidationStatus.GPS_DISABLED,
                        statusMessage = "Failed to start location tracking: ${e.message}"
                    )
                }
            }
        }
    }

    private fun isLocationEnabled(): Boolean {
        val locationManager = getApplication<Application>().getSystemService(
            android.content.Context.LOCATION_SERVICE
        ) as LocationManager

        val gpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        val networkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)

        Log.d("GeofenceViewModel", "GPS enabled: $gpsEnabled, Network enabled: $networkEnabled")

        return gpsEnabled || networkEnabled
    }

    @SuppressLint("DefaultLocale")
    private fun updateLocation(location: Location) {
        val site = _state.value.site

        if (site == null) {
            Log.w("GeofenceViewModel", "Site is null, cannot update location")
            return
        }

        val lat = site.location.latitude
        val lon = site.location.longitude
        if (lat == null || lon == null) {
            Log.w("GeofenceViewModel", "Site coordinates are missing; skipping distance calculation")
            _state.update {
                it.copy(
                    userLocation = location,
                    distanceToSite = 0.0,
                    validationStatus = ValidationStatus.CHECKING,
                    statusMessage = "Site coordinates unavailable"
                )
            }
            return
        }

        val distance = calculateDistance(
            location.latitude,
            location.longitude,
            lat,
            lon
        )

        Log.d("GeofenceViewModel", "Distance to site: ${distance}m (geofence: ${site.geofenceRadius}m)")

        val isInside = distance <= site.geofenceRadius

        val status = if (isInside) {
            ValidationStatus.INSIDE_GEOFENCE
        } else {
            ValidationStatus.OUTSIDE_GEOFENCE
        }

        val message = when {
            isInside -> "You are inside the geofence. Ready to capture reading!"
            distance <= site.geofenceRadius * 1.5 -> "You are close! Move ${String.format("%.0f", distance - site.geofenceRadius)}m closer"
            else -> "You are too far. Move ${String.format("%.0f", distance - site.geofenceRadius)}m closer to the site"
        }

        _state.update {
            it.copy(
                userLocation = location,
                distanceToSite = distance,
                validationStatus = status,
                statusMessage = message
            )
        }
    }

    private fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadius = 6371000.0 // meters
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadius * c
    }

    fun refreshLocation() {
        _state.update {
            it.copy(
                validationStatus = ValidationStatus.CHECKING,
                statusMessage = "Refreshing location..."
            )
        }
        startLocationUpdates()
    }

    fun onPermissionDenied() {
        _state.update {
            it.copy(
                validationStatus = ValidationStatus.PERMISSION_DENIED,
                statusMessage = "Location permission is required to verify your position"
            )
        }
    }

    fun requestOverride() {
        Log.d("GeofenceViewModel", "Override requested for site: ${_state.value.site?.name}")
        // TODO: Implement override request logic
    }

    override fun onCleared() {
        super.onCleared()
        fusedLocationClient.removeLocationUpdates(locationCallback)
        Log.d("GeofenceViewModel", "Location updates stopped")
    }
}