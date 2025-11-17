package eu.tutorials.waterlevelapp.viewmodel

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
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

data class AllAssignmentsState(
    val sites: List<MonitoringSite> = emptyList(),
    val fieldPersonnel: List<User> = emptyList(),
    val filterIndex: Int = 0,
    val searchQuery: String = "",
    val sortBy: SortOption = SortOption.NAME,
    val isLoading: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null
)

enum class SortOption {
    NAME, RIVER, ASSIGNED_COUNT, LOCATION
}

@HiltViewModel
class AllAssignmentsViewModel @Inject constructor(
    siteRepository: SiteRepository,
    assignmentRepository: SiteAssignmentRepository
) : BaseAssignmentViewModel(siteRepository, assignmentRepository) {

    private val _state = MutableStateFlow(AllAssignmentsState())
    val state: StateFlow<AllAssignmentsState> = _state.asStateFlow()

    init {
        loadAllAssignments()
    }

    fun loadAllAssignments() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }

            // Load all sites
            loadSites().fold(
                onSuccess = { sites ->
                    _state.update { it.copy(sites = sites) }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(error = "Failed to load sites: ${e.message}")
                    }
                }
            )

            // Load field personnel
            loadFieldPersonnel().fold(
                onSuccess = { personnel ->
                    _state.update {
                        it.copy(
                            fieldPersonnel = personnel,
                            isLoading = false
                        )
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = "Failed to load personnel: ${e.message}"
                        )
                    }
                }
            )
        }
    }

    fun getFilteredAndSortedSites(): List<MonitoringSite> {
        val currentState = _state.value
        var filteredSites = when (currentState.filterIndex) {
            1 -> currentState.sites.filter { it.assignedUsers.isNotEmpty() }
            2 -> currentState.sites.filter { it.assignedUsers.isEmpty() }
            else -> currentState.sites
        }

        // Apply search filter
        if (currentState.searchQuery.isNotBlank()) {
            filteredSites = filteredSites.filter {
                it.name.contains(currentState.searchQuery, ignoreCase = true) ||
                        it.riverName.contains(currentState.searchQuery, ignoreCase = true) ||
                        it.location.address.contains(currentState.searchQuery, ignoreCase = true)
            }
        }

        // Apply sorting
        return when (currentState.sortBy) {
            SortOption.NAME -> filteredSites.sortedBy { it.name }
            SortOption.RIVER -> filteredSites.sortedBy { it.riverName }
            SortOption.ASSIGNED_COUNT -> filteredSites.sortedByDescending { it.assignedUsers.size }
            SortOption.LOCATION -> filteredSites.sortedBy { it.location.address }
        }
    }

    fun setFilter(index: Int) {
        _state.update { it.copy(filterIndex = index) }
    }

    fun setSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
    }

    fun setSortOption(option: SortOption) {
        _state.update { it.copy(sortBy = option) }
    }

    fun bulkUnassignSite(siteId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }

            val site = _state.value.sites.find { it.id == siteId }
            if (site == null) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = "Site not found"
                    )
                }
                return@launch
            }

            var successCount = 0
            var failCount = 0

            site.assignedUsers.forEach { userId ->
                unassignUserFromSite(siteId, userId).fold(
                    onSuccess = { successCount++ },
                    onFailure = { failCount++ }
                )
            }

            _state.update {
                it.copy(
                    isLoading = false,
                    successMessage = if (failCount == 0)
                        "Successfully unassigned all $successCount personnel"
                    else
                        "$successCount unassigned, $failCount failed"
                )
            }

            loadAllAssignments()
        }
    }

    fun getAssignmentStats(): AssignmentStats {
        val sites = _state.value.sites
        return AssignmentStats(
            totalSites = sites.size,
            assignedSites = sites.count { it.assignedUsers.isNotEmpty() },
            unassignedSites = sites.count { it.assignedUsers.isEmpty() },
            totalPersonnel = _state.value.fieldPersonnel.size,
            totalAssignments = sites.sumOf { it.assignedUsers.size },
            averageAssignmentsPerSite = if (sites.isNotEmpty())
                sites.sumOf { it.assignedUsers.size }.toFloat() / sites.size
            else 0f
        )
    }

     override fun clearMessages() {
        super.clearMessages()
        _state.update { it.copy(error = null, successMessage = null) }
    }
}

data class AssignmentStats(
    val totalSites: Int,
    val assignedSites: Int,
    val unassignedSites: Int,
    val totalPersonnel: Int,
    val totalAssignments: Int,
    val averageAssignmentsPerSite: Float
)