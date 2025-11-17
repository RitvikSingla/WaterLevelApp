package eu.tutorials.waterlevelapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.User
import eu.tutorials.waterlevelapp.model.UserRole
import eu.tutorials.waterlevelapp.repository.AuthRepository
import eu.tutorials.waterlevelapp.repository.DashboardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import java.util.Calendar

data class SiteSelectionState(
    val sites: List<MonitoringSite> = emptyList(),
    val filteredSites: List<MonitoringSite> = emptyList(),
    val userLocation: LatLng? = null,
    val isMapView: Boolean = true,
    val isLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class SiteSelectionViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val dashboardRepository: DashboardRepository
) : ViewModel() {

    private val _state = MutableStateFlow(SiteSelectionState())
    val state: StateFlow<SiteSelectionState> = _state.asStateFlow()

    init {
        getUserLocation()
    }

    fun loadSites() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            // Determine user and role to load appropriate sites
            val userResult = authRepository.getCurrentUser()
            userResult.fold(
                onSuccess = { user: User? ->
                    when (user?.role) {
                        UserRole.FIELD_PERSONNEL -> {
                            // Load assigned sites and observe updates
                            val userId = user.uid
                            val sitesResult = dashboardRepository.getAssignedSites(userId)
                            sitesResult.fold(
                                onSuccess = { sites ->
                                    _state.update {
                                        it.copy(
                                            sites = sites,
                                            filteredSites = sites,
                                            isLoading = false
                                        )
                                    }
                                },
                                onFailure = { exception ->
                                    _state.update {
                                        it.copy(
                                            isLoading = false,
                                            error = exception.message ?: "Failed to load sites"
                                        )
                                    }
                                }
                            )

                            // Observe assigned sites for real-time updates
                            launch {
                                dashboardRepository.observeAssignedSites(userId).collect { sites ->
                                    _state.update { it.copy(sites = sites, filteredSites = sites) }
                                }
                            }
                        }
                        UserRole.ADMIN -> {
                            // For admin, show all sites (no filtering here)
                            val sitesResult = dashboardRepository.getAllSites()
                            sitesResult.fold(
                                onSuccess = { sites ->
                                    _state.update {
                                        it.copy(
                                            sites = sites,
                                            filteredSites = sites,
                                            isLoading = false
                                        )
                                    }
                                },
                                onFailure = { exception ->
                                    _state.update {
                                        it.copy(
                                            isLoading = false,
                                            error = exception.message ?: "Failed to load sites"
                                        )
                                    }
                                }
                            )
                        }
                        else -> {
                            // Public user or no user: load nearby sites and filter pending (not read today)
                            val nearbyResult = dashboardRepository.getNearbySites(
                                latitude = 30.3398,
                                longitude = 76.3869,
                                radiusKm = 50.0
                            )

                            nearbyResult.fold(
                                onSuccess = { sites ->
                                    val pendingSites = sites.filter { !isReadToday(it.lastReadingTime) }
                                    _state.update {
                                        it.copy(
                                            sites = sites,
                                            filteredSites = pendingSites,
                                            isLoading = false
                                        )
                                    }
                                },
                                onFailure = { exception ->
                                    _state.update {
                                        it.copy(
                                            sites = emptyList(),
                                            filteredSites = emptyList(),
                                            isLoading = false,
                                            error = exception.message ?: "Failed to load sites"
                                        )
                                    }
                                }
                            )
                        }
                    }
                },
                onFailure = { exception ->
                    // Treat as public user on failure
                    val nearbyResult = dashboardRepository.getNearbySites(
                        latitude = 30.3398,
                        longitude = 76.3869,
                        radiusKm = 50.0
                    )
                    nearbyResult.fold(
                        onSuccess = { sites ->
                            val pendingSites = sites.filter { !isReadToday(it.lastReadingTime) }
                            _state.update {
                                it.copy(
                                    sites = sites,
                                    filteredSites = pendingSites,
                                    isLoading = false
                                )
                            }
                        },
                        onFailure = { e ->
                            _state.update {
                                it.copy(
                                    sites = emptyList(),
                                    filteredSites = emptyList(),
                                    isLoading = false,
                                    error = e.message ?: "Failed to load sites"
                                )
                            }
                        }
                    )
                }
            )
        }
    }

    fun searchSites(query: String) {
        _state.update { currentState ->
            val filtered = if (query.isBlank()) {
                currentState.sites
            } else {
                currentState.sites.filter { site ->
                    site.name.contains(query, ignoreCase = true) ||
                            site.riverName.contains(query, ignoreCase = true) ||
                            site.location.address.contains(query, ignoreCase = true)
                }
            }
            currentState.copy(filteredSites = filtered)
        }
    }

    fun toggleViewMode() {
        _state.update { it.copy(isMapView = !it.isMapView) }
    }

    fun centerOnUserLocation() {
        val userLocation = _state.value.userLocation
        if (userLocation != null) {
            // This would be handled by updating camera position in UI
            // Camera position update is typically done in the composable with rememberCameraPositionState
        }
    }

    fun setUserLocation(latitude: Double, longitude: Double) {
        _state.update {
            it.copy(userLocation = LatLng(latitude, longitude))
        }
    }

    private fun getUserLocation() {
        _state.update {
            it.copy(userLocation = LatLng(30.3398, 76.3869))
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    private fun isReadToday(timestamp: Long?): Boolean {
        if (timestamp == null) return false
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val todayStart = cal.timeInMillis
        return timestamp >= todayStart
    }
}