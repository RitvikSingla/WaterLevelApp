package eu.tutorials.waterlevelapp.viewmodel

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.WaterReading
import eu.tutorials.waterlevelapp.repository.SiteRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SiteDetailState(
    val site: MonitoringSite? = null,
    val readings: List<WaterReading> = emptyList(),
    val userLocation: LatLng? = null,
    val isWithinGeofence: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val distanceToSite: Float? = null
)

@HiltViewModel
class SiteDetailViewModel @Inject constructor(
    private val siteRepository: SiteRepository
) : ViewModel() {

    private val _state = MutableStateFlow(SiteDetailState())
    val state: StateFlow<SiteDetailState> = _state.asStateFlow()

    init {
        // Don't automatically get location - wait for permission
    }

    fun loadSiteDetails(siteId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }

            val siteResult = siteRepository.getSiteById(siteId)
            siteResult.fold(
                onSuccess = { site ->
                    _state.update { it.copy(site = site) }
                    loadReadings(siteId)
                    checkGeofence(siteId)
                },
                onFailure = { exception ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = exception.message ?: "Failed to load site"
                        )
                    }
                }
            )
        }
    }

    private suspend fun loadReadings(siteId: String) {
        // Get last 30 days of readings, limit to 50
        val readingsResult = siteRepository.getSiteReadings(siteId, days = 30)
        readingsResult.fold(
            onSuccess = { readings ->
                // Sort by timestamp descending to get latest first
                val sortedReadings = readings.sortedByDescending { it.timestamp }.take(50)
                _state.update {
                    it.copy(
                        readings = sortedReadings,
                        isLoading = false
                    )
                }
            },
            onFailure = {
                _state.update { it.copy(isLoading = false) }
            }
        )
    }

    private suspend fun checkGeofence(siteId: String) {
        val location = _state.value.userLocation ?: return

        val geofenceResult = siteRepository.isWithinGeofence(
            siteId,
            location.latitude,
            location.longitude
        )

        geofenceResult.fold(
            onSuccess = { isWithin ->
                _state.update { it.copy(isWithinGeofence = isWithin) }
            },
            onFailure = { }
        )
    }

    fun hasLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
    }

    private var locationManager: LocationManager? = null
    private var locationListener: LocationListener? = null

    fun requestLocationPermission() {
        // In a real app, this would trigger location services
        _state.update {
            it.copy(userLocation = LatLng(30.3398, 76.3869))
        }

        // Re-check geofence with the new location
        _state.value.site?.let { site ->
            viewModelScope.launch {
                checkGeofence(site.id)
                calculateDistanceToSite()
            }
        }
    }

    fun startLocationUpdates(context: Context) {
        if (!hasLocationPermission(context)) return

        locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

        locationListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val newLocation = LatLng(location.latitude, location.longitude)
                _state.update { it.copy(userLocation = newLocation) }

                _state.value.site?.let { site ->
                    viewModelScope.launch {
                        checkGeofence(site.id)
                        calculateDistanceToSite()
                    }
                }
            }

            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }

        try {
            locationManager?.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                5000, // Update every 5 seconds
                5f,   // Or when moved 5 meters
                locationListener as LocationListener
            )
        } catch (e: SecurityException) {
            // Handle permission exception
        }
    }

    fun stopLocationUpdates() {
        locationListener?.let { listener ->
            locationManager?.removeUpdates(listener)
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopLocationUpdates()
    }

    private fun calculateDistanceToSite() {
        val userLocation = _state.value.userLocation ?: return
        val site = _state.value.site ?: return

        val lat = site.location.latitude
        val lon = site.location.longitude

        if (lat == null || lon == null) {
            _state.update { it.copy(distanceToSite = null) }
            return
        }

        val results = FloatArray(1)

        Location.distanceBetween(
            userLocation.latitude, userLocation.longitude,
            lat, lon,
            results
        )

        val distanceInMeters = results[0]
        _state.update { it.copy(distanceToSite = distanceInMeters) }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }
}