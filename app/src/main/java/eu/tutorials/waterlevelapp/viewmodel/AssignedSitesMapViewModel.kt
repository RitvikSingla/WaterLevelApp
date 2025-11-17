package eu.tutorials.waterlevelapp.viewmodel

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.repository.AuthRepository
import eu.tutorials.waterlevelapp.repository.DashboardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AssignedSitesMapState(
    val sites: List<MonitoringSite> = emptyList(),
    val userLocation: LatLng? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class AssignedSitesMapViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dashboardRepository: DashboardRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AssignedSitesMapState())
    val state: StateFlow<AssignedSitesMapState> = _state.asStateFlow()

    private var locationManager: LocationManager? = null
    private var locationListener: LocationListener? = null

    init {
        locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    }

    fun loadAssignedSites() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }

            try {
                val userId = authRepository.getCurrentUserId()
                if (userId == null) {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = "User not authenticated"
                        )
                    }
                    return@launch
                }

                // Initial one-off load to populate UI immediately
                val result = dashboardRepository.getAssignedSites(userId)
                result.fold(
                    onSuccess = { sites ->
                        _state.update {
                            it.copy(
                                sites = sites,
                                isLoading = false
                            )
                        }
                    },
                    onFailure = { exception ->
                        _state.update {
                            it.copy(
                                isLoading = false,
                                error = "Failed to load assigned sites: ${exception.message}"
                            )
                        }
                    }
                )

                // Start observing for real-time updates across screens
                launch {
                    dashboardRepository.observeAssignedSites(userId).collectLatest { sites ->
                        _state.update { it.copy(sites = sites) }
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = "Error loading sites: ${e.message}"
                    )
                }
            }
        }
    }

    fun getCurrentLocation() {
        if (!hasLocationPermission()) {
            _state.update { 
                it.copy(error = "Location permission not granted")
            }
            return
        }

        locationListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val latLng = LatLng(location.latitude, location.longitude)
                _state.update { it.copy(userLocation = latLng) }
            }

            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }

        try {
            // Check if location services are enabled
            val isGpsEnabled = locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) ?: false
            val isNetworkEnabled = locationManager?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ?: false
            
            if (!isGpsEnabled && !isNetworkEnabled) {
                _state.update { 
                    it.copy(error = "Location services are disabled. Please enable GPS or network location.")
                }
                return
            }

            // Try to get last known location first
            try {
                val lastKnownLocation = locationManager?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: locationManager?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                
                lastKnownLocation?.let { location ->
                    val latLng = LatLng(location.latitude, location.longitude)
                    _state.update { it.copy(userLocation = latLng) }
                }
            } catch (e: SecurityException) {
                // Handle case where getLastKnownLocation fails due to permissions
                _state.update { 
                    it.copy(error = "Unable to get last known location: ${e.message}")
                }
            }

            // Request location updates
            val provider = if (isGpsEnabled) LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER
            
            locationManager?.requestLocationUpdates(
                provider,
                5000L, // 5 seconds
                10f, // 10 meters
                locationListener!!
            )
        } catch (e: SecurityException) {
            _state.update { 
                it.copy(error = "Location permission denied: ${e.message}")
            }
        } catch (e: Exception) {
            _state.update { 
                it.copy(error = "Error getting location: ${e.message}")
            }
        }
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    override fun onCleared() {
        super.onCleared()
        locationListener?.let { listener ->
            locationManager?.removeUpdates(listener)
        }
    }
}
