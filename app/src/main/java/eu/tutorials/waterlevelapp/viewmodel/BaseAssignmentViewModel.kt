package eu.tutorials.waterlevelapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.User
import eu.tutorials.waterlevelapp.repository.SiteAssignmentRepository
import eu.tutorials.waterlevelapp.repository.SiteRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Base ViewModel for assignment operations
 * Reduces code duplication across different assignment screens
 */
abstract class BaseAssignmentViewModel(
    protected val siteRepository: SiteRepository,
    protected val assignmentRepository: SiteAssignmentRepository
) : ViewModel() {

    protected val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    protected val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    protected val _successMessage = MutableStateFlow<String?>(null)
    val successMessage: StateFlow<String?> = _successMessage.asStateFlow()

    /**
     * Load all sites from repository
     */
    protected suspend fun loadSites(): Result<List<MonitoringSite>> {
        return siteRepository.getAllSites()
    }

    /**
     * Load field personnel from repository
     */
    protected suspend fun loadFieldPersonnel(): Result<List<User>> {
        return assignmentRepository.getFieldPersonnel()
    }

    /**
     * Load assigned users for a site
     */
    protected suspend fun loadAssignedUsersForSite(siteId: String): Result<List<User>> {
        return assignmentRepository.getAssignedUsersForSite(siteId)
    }

    /**
     * Assign a user to a site
     */
    protected suspend fun assignUserToSite(siteId: String, userId: String): Result<Unit> {
        return assignmentRepository.assignSiteToUser(siteId, userId)
    }

    /**
     * Unassign a user from a site
     */
    protected suspend fun unassignUserFromSite(siteId: String, userId: String): Result<Unit> {
        return assignmentRepository.unassignSiteFromUser(siteId, userId)
    }

    /**
     * Load assigned site IDs for a user
     */
    protected suspend fun loadAssignedSitesForUser(userId: String): Result<List<String>> {
        return assignmentRepository.getAssignedSitesForUser(userId)
    }

    /**
     * Clear error message
     */
    fun clearError() {
        _error.value = null
    }

    /**
     * Clear all messages
     */
    open fun clearMessages() {
        _error.value = null
        _successMessage.value = null
    }

    /**
     * Handle operation result
     */
    protected fun handleResult(
        result: Result<Unit>,
        successMessage: String,
        errorPrefix: String,
        onSuccess: (() -> Unit)? = null
    ) {
        result.fold(
            onSuccess = {
                _successMessage.value = successMessage
                onSuccess?.invoke()
            },
            onFailure = { e ->
                _error.value = "$errorPrefix: ${e.message}"
            }
        )
    }
}