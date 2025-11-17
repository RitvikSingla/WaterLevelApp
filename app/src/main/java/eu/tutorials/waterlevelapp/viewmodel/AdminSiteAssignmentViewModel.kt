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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AdminSiteAssignmentState(
    val users: List<User> = emptyList(),
    val sites: List<MonitoringSite> = emptyList(),
    val searchText: String = "",
    val selectedUser: User? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val successMessage: String? = null,
    val error: String? = null
)

@HiltViewModel
class AdminSiteAssignmentViewModel @Inject constructor(
    siteRepository: SiteRepository,
    assignmentRepository: SiteAssignmentRepository
) : BaseAssignmentViewModel(siteRepository, assignmentRepository) {

    private val _state = MutableStateFlow(AdminSiteAssignmentState())
    val state: StateFlow<AdminSiteAssignmentState> = _state.asStateFlow()

    private val _users = MutableStateFlow<List<User>>(emptyList())
    private val _searchText = MutableStateFlow("")

    // Expose searchText as StateFlow
    val searchText: StateFlow<String> = _searchText.asStateFlow()

    // Expose selectedUser as StateFlow
    val selectedUser: StateFlow<User?> = _state.asStateFlow()
        .let { stateFlow ->
            MutableStateFlow(stateFlow.value.selectedUser).apply {
                viewModelScope.launch {
                    stateFlow.collect { value = it.selectedUser }
                }
            }
        }

    // Expose sites as StateFlow
    val sites: StateFlow<List<MonitoringSite>> = _state.asStateFlow()
        .let { stateFlow ->
            MutableStateFlow(stateFlow.value.sites).apply {
                viewModelScope.launch {
                    stateFlow.collect { value = it.sites }
                }
            }
        }

    val filteredUsers = _searchText.combine(_users) { text, users ->
        if (text.isBlank()) {
            users
        } else {
            users.filter {
                it.name.contains(text, ignoreCase = true) ||
                        it.employeeId?.contains(text, ignoreCase = true) == true ||
                        it.phoneNumber.contains(text, ignoreCase = true)
            }
        }
    }

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }

            // Load field personnel
            loadFieldPersonnel().fold(
                onSuccess = { users ->
                    _users.value = users
                    _state.update { it.copy(users = users) }
                },
                onFailure = { e ->
                    _state.update { it.copy(error = "Failed to load personnel: ${e.message}") }
                }
            )

            // Load sites
            loadSites().fold(
                onSuccess = { sites ->
                    _state.update { it.copy(sites = sites, isLoading = false) }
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

    fun onSearchTextChanged(text: String) {
        _searchText.value = text
        _state.update { it.copy(searchText = text) }
    }

    fun onUserSelected(user: User?) {
        _state.update { it.copy(selectedUser = user) }
    }

    fun onSiteAssigned(site: MonitoringSite, isAssigned: Boolean) {
        val user = _state.value.selectedUser ?: return
        val assignedSites = user.assignedSites.toMutableList()

        if (isAssigned && !assignedSites.contains(site.id)) {
            assignedSites.add(site.id)
        } else if (!isAssigned && assignedSites.contains(site.id)) {
            assignedSites.remove(site.id)
        }

        _state.update {
            it.copy(selectedUser = user.copy(assignedSites = assignedSites))
        }
    }

    fun saveAssignments() {
        viewModelScope.launch {
            val user = _state.value.selectedUser ?: return@launch
            _state.update { it.copy(isSaving = true) }

            try {
                // Get current assignments from Firebase
                val currentAssignments = loadAssignedSitesForUser(user.uid)
                    .getOrNull()
                    ?.toSet()
                    ?: emptySet()

                val newAssignments = user.assignedSites.toSet()

                // Sites to assign (in new but not in current)
                val toAssign = newAssignments - currentAssignments
                // Sites to unassign (in current but not in new)
                val toUnassign = currentAssignments - newAssignments

                var successCount = 0
                var failCount = 0

                // Process assignments
                toAssign.forEach { siteId ->
                    assignUserToSite(siteId, user.uid).fold(
                        onSuccess = { successCount++ },
                        onFailure = { failCount++ }
                    )
                }

                // Process unassignments
                toUnassign.forEach { siteId ->
                    unassignUserFromSite(siteId, user.uid).fold(
                        onSuccess = { successCount++ },
                        onFailure = { failCount++ }
                    )
                }

                _state.update {
                    it.copy(
                        isSaving = false,
                        successMessage = if (failCount == 0)
                            "Successfully updated ${successCount} assignments"
                        else
                            "$successCount succeeded, $failCount failed"
                    )
                }

                // Refresh data
                loadInitialData()
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        error = "Error saving assignments: ${e.message}"
                    )
                }
            }
        }
    }

    fun refreshData() {
        loadInitialData()
    }

    override fun clearMessages() {
        super.clearMessages()
        _state.update { it.copy(error = null, successMessage = null) }
    }
}