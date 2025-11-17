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
import eu.tutorials.waterlevelapp.model.User
import eu.tutorials.waterlevelapp.repository.SiteAssignmentRepository
import eu.tutorials.waterlevelapp.repository.SiteRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AdminSitesMapState(
    val sites: List<MonitoringSite> = emptyList(),
    val fieldPersonnel: List<User> = emptyList(),
    val assignedUsers: List<User> = emptyList(),
    val userLocation: LatLng? = null,
    val isLoading: Boolean = false,
    val successMessage: String? = null,
    val error: String? = null
)

@HiltViewModel
class AdminSitesMapViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val siteRepository: SiteRepository,
    private val assignmentRepository: SiteAssignmentRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AdminSitesMapState())
    val state: StateFlow<AdminSitesMapState> = _state.asStateFlow()

    private var locationManager: LocationManager? = null
    private var locationListener: LocationListener? = null

    init {
        locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        loadFieldPersonnel()
    }

    fun loadAllSites() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }

            val sitesResult = siteRepository.getAllSites()
            sitesResult.fold(
                onSuccess = { sites ->
                    _state.update {
                        it.copy(
                            sites = sites,
                            isLoading = false
                        )
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = "Failed to load sites: ${e.message}"
                        )
                    }
                }
            )
        }
    }

    private fun loadFieldPersonnel() {
        viewModelScope.launch {
            val personnelResult = assignmentRepository.getFieldPersonnel()
            personnelResult.fold(
                onSuccess = { personnel ->
                    _state.update { it.copy(fieldPersonnel = personnel) }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(error = "Failed to load personnel: ${e.message}")
                    }
                }
            )
        }
    }

    fun loadSitePersonnel(siteId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }

            val assignedResult = assignmentRepository.getAssignedUsersForSite(siteId)
            assignedResult.fold(
                onSuccess = { users ->
                    _state.update {
                        it.copy(
                            assignedUsers = users,
                            isLoading = false
                        )
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = "Failed to load assigned users: ${e.message}"
                        )
                    }
                }
            )
        }
    }

    fun assignUserToSite(siteId: String, userId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }

            val result = assignmentRepository.assignSiteToUser(siteId, userId)
            result.fold(
                onSuccess = {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            successMessage = "Personnel assigned successfully"
                        )
                    }
                    loadSitePersonnel(siteId)
                    loadAllSites() // Refresh sites to update marker colors
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = "Failed to assign: ${e.message}"
                        )
                    }
                }
            )
        }
    }

    fun unassignUserFromSite(siteId: String, userId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }

            val result = assignmentRepository.unassignSiteFromUser(siteId, userId)
            result.fold(
                onSuccess = {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            successMessage = "Personnel unassigned successfully"
                        )
                    }
                    loadSitePersonnel(siteId)
                    loadAllSites() // Refresh sites to update marker colors
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = "Failed to unassign: ${e.message}"
                        )
                    }
                }
            )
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
            val isGpsEnabled = locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) ?: false
            val isNetworkEnabled = locationManager?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ?: false

            if (!isGpsEnabled && !isNetworkEnabled) {
                _state.update {
                    it.copy(error = "Location services are disabled")
                }
                return
            }

            try {
                val lastKnownLocation = locationManager?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: locationManager?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)

                lastKnownLocation?.let { location ->
                    val latLng = LatLng(location.latitude, location.longitude)
                    _state.update { it.copy(userLocation = latLng) }
                }
            } catch (e: SecurityException) {
                _state.update {
                    it.copy(error = "Unable to get location: ${e.message}")
                }
            }

            val provider = if (isGpsEnabled) LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER

            locationManager?.requestLocationUpdates(
                provider,
                5000L,
                10f,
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

    fun clearMessages() {
        _state.update {
            it.copy(
                successMessage = null,
                error = null
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        locationListener?.let { listener ->
            locationManager?.removeUpdates(listener)
        }
    }

    fun deleteSite(siteId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            val result = siteRepository.deleteSite(siteId)
            result.fold(
                onSuccess = {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            successMessage = "Site deleted successfully"
                        )
                    }
                    loadAllSites()
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = "Failed to delete site: ${e.message}"
                        )
                    }
                }
            )
        }
    }
}