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

data class SiteAssignmentState(
    val site: MonitoringSite? = null,
    val fieldPersonnel: List<User> = emptyList(),
    val assignedUsers: List<User> = emptyList(),
    val searchQuery: String = "",
    val filterType: PersonnelFilter = PersonnelFilter.ALL,
    val selectedUsers: Set<String> = emptySet(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val successMessage: String? = null,
    val error: String? = null
)

enum class PersonnelFilter {
    ALL, ASSIGNED, AVAILABLE
}

@HiltViewModel
class SiteAssignmentViewModel @Inject constructor(
    siteRepository: SiteRepository,
    assignmentRepository: SiteAssignmentRepository
) : BaseAssignmentViewModel(siteRepository, assignmentRepository) {

    private val _state = MutableStateFlow(SiteAssignmentState())
    val state: StateFlow<SiteAssignmentState> = _state.asStateFlow()

    fun loadSiteAndPersonnel(siteId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }

            // Load site
            siteRepository.getSiteById(siteId).fold(
                onSuccess = { site ->
                    _state.update { it.copy(site = site) }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = "Failed to load site: ${e.message}"
                        )
                    }
                    return@launch
                }
            )

            // Load field personnel
            loadFieldPersonnel().fold(
                onSuccess = { personnel ->
                    _state.update { it.copy(fieldPersonnel = personnel) }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = "Failed to load personnel: ${e.message}"
                        )
                    }
                    return@launch
                }
            )

            // Load assigned users
            loadAssignedUsersForSite(siteId).fold(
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

    fun assignUserToSite(userId: String) {
        viewModelScope.launch {
            val siteId = _state.value.site?.id ?: return@launch

            _state.update { it.copy(isSaving = true) }

            assignUserToSite(siteId, userId).fold(
                onSuccess = {
                    _state.update {
                        it.copy(
                            isSaving = false,
                            successMessage = "Personnel assigned successfully",
                            selectedUsers = it.selectedUsers - userId
                        )
                    }
                    refreshAssignedUsers(siteId)
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            isSaving = false,
                            error = "Failed to assign: ${e.message}"
                        )
                    }
                }
            )
        }
    }

    fun unassignUserFromSite(userId: String) {
        viewModelScope.launch {
            val siteId = _state.value.site?.id ?: return@launch

            _state.update { it.copy(isSaving = true) }

            unassignUserFromSite(siteId, userId).fold(
                onSuccess = {
                    _state.update {
                        it.copy(
                            isSaving = false,
                            successMessage = "Personnel unassigned successfully",
                            selectedUsers = it.selectedUsers - userId
                        )
                    }
                    refreshAssignedUsers(siteId)
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            isSaving = false,
                            error = "Failed to unassign: ${e.message}"
                        )
                    }
                }
            )
        }
    }

    fun bulkAssign(userIds: List<String>) {
        viewModelScope.launch {
            val siteId = _state.value.site?.id ?: return@launch
            _state.update { it.copy(isSaving = true) }

            var successCount = 0
            var failCount = 0

            userIds.forEach { userId ->
                assignUserToSite(siteId, userId).fold(
                    onSuccess = { successCount++ },
                    onFailure = { failCount++ }
                )
            }

            _state.update {
                it.copy(
                    isSaving = false,
                    successMessage = if (failCount == 0)
                        "$successCount personnel assigned successfully"
                    else
                        "$successCount assigned, $failCount failed",
                    selectedUsers = emptySet()
                )
            }

            refreshAssignedUsers(siteId)
        }
    }

    fun bulkUnassign(userIds: List<String>) {
        viewModelScope.launch {
            val siteId = _state.value.site?.id ?: return@launch
            _state.update { it.copy(isSaving = true) }

            var successCount = 0
            var failCount = 0

            userIds.forEach { userId ->
                unassignUserFromSite(siteId, userId).fold(
                    onSuccess = { successCount++ },
                    onFailure = { failCount++ }
                )
            }

            _state.update {
                it.copy(
                    isSaving = false,
                    successMessage = if (failCount == 0)
                        "$successCount personnel unassigned successfully"
                    else
                        "$successCount unassigned, $failCount failed",
                    selectedUsers = emptySet()
                )
            }

            refreshAssignedUsers(siteId)
        }
    }

    private suspend fun refreshAssignedUsers(siteId: String) {
        loadAssignedUsersForSite(siteId).fold(
            onSuccess = { users ->
                _state.update { it.copy(assignedUsers = users) }
            },
            onFailure = { e ->
                _state.update {
                    it.copy(error = "Failed to refresh: ${e.message}")
                }
            }
        )
    }

    fun setSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
    }

    fun setFilter(filter: PersonnelFilter) {
        _state.update { it.copy(filterType = filter) }
    }

    fun toggleUserSelection(userId: String) {
        _state.update {
            val newSelection = if (userId in it.selectedUsers)
                it.selectedUsers - userId
            else
                it.selectedUsers + userId
            it.copy(selectedUsers = newSelection)
        }
    }

    fun clearSelection() {
        _state.update { it.copy(selectedUsers = emptySet()) }
    }

    fun getFilteredPersonnel(): List<User> {
        val currentState = _state.value
        val assignedUserIds = currentState.assignedUsers.map { it.uid }.toSet()

        var personnel = when (currentState.filterType) {
            PersonnelFilter.ALL -> currentState.fieldPersonnel
            PersonnelFilter.ASSIGNED -> currentState.assignedUsers
            PersonnelFilter.AVAILABLE -> currentState.fieldPersonnel.filter {
                it.uid !in assignedUserIds
            }
        }

        if (currentState.searchQuery.isNotBlank()) {
            personnel = personnel.filter {
                it.name.contains(currentState.searchQuery, ignoreCase = true) ||
                        it.phoneNumber.contains(currentState.searchQuery, ignoreCase = true) ||
                        it.employeeId?.contains(currentState.searchQuery, ignoreCase = true) == true
            }
        }

        return personnel.sortedBy { it.name }
    }

    override fun clearMessages() {
        super.clearMessages()
        _state.update { it.copy(successMessage = null, error = null) }
    }
}