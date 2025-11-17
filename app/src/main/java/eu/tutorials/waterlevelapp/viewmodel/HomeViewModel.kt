package eu.tutorials.waterlevelapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.tutorials.waterlevelapp.model.DashboardStats
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.User
import eu.tutorials.waterlevelapp.model.UserRole
import eu.tutorials.waterlevelapp.model.WaterReading
import eu.tutorials.waterlevelapp.repository.AuthRepository
import eu.tutorials.waterlevelapp.repository.DashboardRepository
import eu.tutorials.waterlevelapp.repository.SiteRepository
import eu.tutorials.waterlevelapp.service.SampleDataProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.collections.take

data class HomeState(
    val currentUser: User? = null,
    val sites: List<MonitoringSite> = emptyList(),
    val stats: DashboardStats = DashboardStats(),
    val recentReadings: List<WaterReading> = emptyList(),
    val pendingSyncCount: Int = 0,
    val isLoading: Boolean = false,
    val error: String? = null,
    val shouldNavigateToRegistration: Boolean = false
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val dashboardRepository: DashboardRepository,
    private val siteRepository: SiteRepository
) : ViewModel() {

    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()

    init {
        observePendingSync()
    }

    private fun observePendingSync() {
        viewModelScope.launch {
            dashboardRepository.observePendingSyncCount().collect { count ->
                _state.update { it.copy(pendingSyncCount = count) }
            }
        }
    }

    fun loadDashboardData() {
        viewModelScope.launch {
            try {
                _state.update { it.copy(isLoading = true) }

                val userResult = authRepository.getCurrentUser()
                userResult.fold(
                    onSuccess = { user ->
                        if (user == null) {
                            android.util.Log.d("HomeViewModel", "User is null - showing public data")
                            _state.update {
                                it.copy(
                                    currentUser = null,
                                    isLoading = false,
                                    shouldNavigateToRegistration = true
                                )
                            }
                            loadNearbySites()
                            return@fold
                        }

                        _state.update { it.copy(currentUser = user) }
                        loadUserSpecificData(user)
                    },
                    onFailure = { exception ->
                        android.util.Log.e("HomeViewModel", "Failed to load user", exception)
                        _state.update {
                            it.copy(
                                currentUser = null,
                                isLoading = false,
                                shouldNavigateToRegistration = true
                            )
                        }
                        loadNearbySites()
                    }
                )
            } catch (e: Exception) {
                android.util.Log.e("HomeViewModel", "Exception in loadDashboardData", e)
                _state.update {
                    it.copy(
                        currentUser = null,
                        isLoading = false,
                        shouldNavigateToRegistration = true
                    )
                }
                loadNearbySites()
            }
        }
    }

    private suspend fun loadUserSpecificData(user: User) {
        val userId = user.uid

        when (user.role) {
            UserRole.FIELD_PERSONNEL -> {
                loadAssignedSites(userId)
                // Observe assigned sites for real-time updates
                viewModelScope.launch {
                    dashboardRepository.observeAssignedSites(userId).collect { sites ->
                        _state.update {
                            it.copy(
                                sites = sites,
                                stats = it.stats.copy(totalSites = sites.size)
                            )
                        }
                    }
                }
            }
            UserRole.ADMIN -> {
                loadAllSites()
            }
            else -> {
                loadNearbySites()
            }
        }

        loadStats(userId)
        // Observe dashboard stats and recent readings for real-time updates
        viewModelScope.launch {
            dashboardRepository.observeDashboardStats(userId).collect { stats ->
                _state.update { current ->
                    current.copy(
                        stats = stats.copy(totalSites = current.stats.totalSites)
                    )
                }
            }
        }
        viewModelScope.launch {
            dashboardRepository.observeRecentReadings(userId, limit = 5).collect { readings ->
                _state.update { it.copy(recentReadings = readings) }
            }
        }
    }

    private suspend fun loadAllSites() {
        try {
            val sitesResult = dashboardRepository.getAllSites()
            sitesResult.fold(
                onSuccess = { sites ->
                    _state.update {
                        it.copy(
                            sites = sites,
                            isLoading = false,
                            stats = it.stats.copy(totalSites = sites.size)
                        )
                    }
                },
                onFailure = { _ ->
                    _state.update {
                        it.copy(
                            sites = emptyList(),
                            isLoading = false
                        )
                    }
                }
            )
        } catch (e: Exception) {
            _state.update { it.copy(isLoading = false) }
        }
    }

    private suspend fun loadAssignedSites(userId: String) {
        try {
            val sitesResult = dashboardRepository.getAssignedSites(userId)
            sitesResult.fold(
                onSuccess = { sites ->
                    _state.update {
                        it.copy(
                            sites = sites,
                            isLoading = false,
                            stats = it.stats.copy(totalSites = sites.size)
                        )
                    }
                },
                onFailure = { _ ->
                    _state.update {
                        it.copy(
                            sites = emptyList(),
                            isLoading = false
                        )
                    }
                }
            )
        } catch (e: Exception) {
            _state.update { it.copy(isLoading = false) }
        }
    }

    private suspend fun loadNearbySites() {
        try {
            val sitesResult = dashboardRepository.getNearbySites(
                latitude = 30.3398,
                longitude = 76.3869,
                radiusKm = 50.0
            )

            sitesResult.fold(
                onSuccess = { sites ->
                    _state.update { it.copy(sites = sites, isLoading = false) }
                },
                onFailure = { _ ->
                    _state.update {
                        it.copy(
                            sites = emptyList(),
                            isLoading = false
                        )
                    }
                }
            )
        } catch (e: Exception) {
            _state.update { it.copy(isLoading = false) }
        }
    }

    // Remove duplicate observePendingSync definition if present and keep a single implementation
    // Deleted Flow-based observePendingSync to avoid overload conflicts

    fun deleteSite(siteId: String) {
        viewModelScope.launch {
            val result = siteRepository.deleteSite(siteId)
            result.fold(
                onSuccess = {
                    val user = state.value.currentUser
                    when (user?.role) {
                        UserRole.ADMIN -> {
                            loadAllSites()
                        }
                        UserRole.FIELD_PERSONNEL -> {
                            loadAssignedSites(user.uid)
                        }
                        else -> {
                            loadNearbySites()
                        }
                    }
                },
                onFailure = { e ->
                    _state.update { it.copy(error = e.message ?: "Failed to delete site") }
                }
            )
        }
    }
private suspend fun loadStats(userId: String) {
        try {
            val statsResult = dashboardRepository.getDashboardStats(userId)
            statsResult.fold(
                onSuccess = { stats ->
                    android.util.Log.d("HomeViewModel", "Stats loaded successfully")
                    _state.update { currentState ->
                        currentState.copy(
                            stats = stats.copy(totalSites = currentState.stats.totalSites)
                        )
                    }
                },
                onFailure = {
                    android.util.Log.e("HomeViewModel", "Failed to load stats")
                    // Sample data already in fallback
                }
            )
        } catch (e: Exception) {
            android.util.Log.e("HomeViewModel", "Exception loading stats", e)
        }
    }

    private suspend fun loadRecentReadings(userId: String) {
        try {
            val readingsResult = dashboardRepository.getRecentReadings(userId, limit = 5)
            readingsResult.fold(
                onSuccess = { readings ->
                    android.util.Log.d("HomeViewModel", "Readings loaded: ${readings.size}")
                    _state.update { it.copy(recentReadings = readings) }
                },
                onFailure = {
                    android.util.Log.e("HomeViewModel", "Failed to load readings")
                    // Sample data already in fallback
                }
            )
        } catch (e: Exception) {
            android.util.Log.e("HomeViewModel", "Exception loading readings", e)
        }
    }

    fun refreshData() {
        viewModelScope.launch {
            val userId = _state.value.currentUser?.uid ?: return@launch

            dashboardRepository.syncPendingReadings()

            _state.value.currentUser?.let { user ->
                loadUserSpecificData(user)
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun clearNavigationToRegistration() {
        _state.update { it.copy(shouldNavigateToRegistration = false) }
    }
}