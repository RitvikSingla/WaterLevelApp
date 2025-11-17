
package eu.tutorials.waterlevelapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.tutorials.waterlevelapp.model.User
import eu.tutorials.waterlevelapp.model.UserRole
import eu.tutorials.waterlevelapp.repository.AuthRepository
import eu.tutorials.waterlevelapp.repository.SiteRepository
import eu.tutorials.waterlevelapp.util.IdGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RegistrationState(
    val phoneNumber: String = "",
    val uid: String = "",
    val name: String = "",
    val selectedRole: UserRole = UserRole.PUBLIC_USER,
    val roleDropdownExpanded: Boolean = false,
    val assignedSitesText: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val navigationEvent: RegistrationNavigationEvent? = null
) {
    val isFormValid: Boolean
        get() {
            if (name.isBlank()) return false
            if (selectedRole == UserRole.FIELD_PERSONNEL && assignedSitesText.isBlank()) return false
            return true
        }
}

sealed class RegistrationNavigationEvent {
    object NavigateToHome : RegistrationNavigationEvent()
}

@HiltViewModel
class RegistrationViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val siteRepository: SiteRepository? = null
) : ViewModel() {

    private val _state = MutableStateFlow(RegistrationState())
    val state: StateFlow<RegistrationState> = _state.asStateFlow()

    fun initialize(phoneNumber: String, uid: String) {
        _state.update {
            it.copy(
                phoneNumber = phoneNumber,
                uid = uid
            )
        }
    }

    fun onNameChange(name: String) {
        _state.update { it.copy(name = name) }
    }

    fun onRoleChange(role: UserRole) {
        _state.update { it.copy(selectedRole = role) }
    }

    fun onRoleDropdownExpandedChange(expanded: Boolean) {
        _state.update { it.copy(roleDropdownExpanded = expanded) }
    }

    fun onAssignedSitesChange(sites: String) {
        _state.update { it.copy(assignedSitesText = sites) }
    }

    fun register() {
        if (!_state.value.isFormValid) {
            _state.update { it.copy(error = "Please fill all required fields") }
            return
        }

        _state.update { it.copy(isLoading = true) }

        viewModelScope.launch {
            try {
                val currentState = _state.value

                android.util.Log.d("RegistrationViewModel", "Starting registration for UID: ${currentState.uid}")

                val assignedSiteIds = if (currentState.selectedRole == UserRole.FIELD_PERSONNEL) {
                    val siteNames = currentState.assignedSitesText
                        .split(",")
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                    
                    // This is a simplified approach. For a real app, you'd handle cases
                    // where a site name is not found.
                    siteRepository?.getSiteIdsByNames(siteNames)?.getOrNull() ?: emptyList()
                } else {
                    emptyList()
                }

                val employeeId = IdGenerator.generate(currentState.selectedRole)

                val user = User(
                    uid = currentState.uid,
                    phoneNumber = currentState.phoneNumber,
                    name = currentState.name.trim(),
                    role = currentState.selectedRole,
                    assignedSites = assignedSiteIds,
                    employeeId = employeeId,
                    createdAt = System.currentTimeMillis(),
                    isActive = true
                )

                android.util.Log.d("RegistrationViewModel", "Creating user profile: ${user.name}, role: ${user.role}, sites: ${user.assignedSites}")

                val result = authRepository.createUserProfile(user)

                result.fold(
                    onSuccess = {
                        android.util.Log.d("RegistrationViewModel", "User profile created successfully")
                        
                        // Navigate immediately after successful creation
                        android.util.Log.d("RegistrationViewModel", "Setting navigation event to NavigateToHome")
                        _state.update {
                            it.copy(
                                isLoading = false,
                                navigationEvent = RegistrationNavigationEvent.NavigateToHome
                            )
                        }
                        android.util.Log.d("RegistrationViewModel", "Navigation event set successfully")
                    },
                    onFailure = { exception ->
                        android.util.Log.e("RegistrationViewModel", "Failed to create profile", exception)
                        _state.update {
                            it.copy(
                                isLoading = false,
                                error = "Registration failed: ${exception.message}"
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                android.util.Log.e("RegistrationViewModel", "Exception during registration", e)
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = "An unexpected error occurred: ${e.message}"
                    )
                }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun onNavigationComplete() {
        _state.update { it.copy(navigationEvent = null) }
    }
}
