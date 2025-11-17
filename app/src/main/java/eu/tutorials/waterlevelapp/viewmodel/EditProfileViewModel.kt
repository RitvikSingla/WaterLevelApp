package eu.tutorials.waterlevelapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.tutorials.waterlevelapp.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

data class EditProfileState(
    val name: String = "",
    val phoneNumber: String = "",
    val employeeId: String = "",
    val isLoading: Boolean = false,
    val isProfileUpdated: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class EditProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val firestore: FirebaseFirestore
) : ViewModel() {

    private val _state = MutableStateFlow(EditProfileState())
    val state: StateFlow<EditProfileState> = _state.asStateFlow()

    fun loadUserData() {
        viewModelScope.launch {
            val userResult = authRepository.getCurrentUser()
            userResult.fold(
                onSuccess = { user ->
                    user?.let {
                        _state.update { state ->
                            state.copy(
                                name = it.name,
                                phoneNumber = it.phoneNumber,
                                employeeId = it.employeeId ?: ""
                            )
                        }
                    }
                },
                onFailure = { exception ->
                    _state.update {
                        it.copy(error = exception.message ?: "Failed to load profile")
                    }
                }
            )
        }
    }

    fun onNameChange(name: String) {
        _state.update { it.copy(name = name) }
    }

    fun onEmployeeIdChange(employeeId: String) {
        _state.update { it.copy(employeeId = employeeId) }
    }

    fun updateProfile() {
        val currentState = _state.value
        if (currentState.name.isBlank()) {
            _state.update { it.copy(error = "Name cannot be empty") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }

            try {
                val userId = authRepository.getCurrentUserId()
                if (userId != null) {
                    val updates = mutableMapOf<String, Any>(
                        "name" to currentState.name.trim()
                    )

                    if (currentState.employeeId.isNotBlank()) {
                        updates["employeeId"] = currentState.employeeId.trim()
                    }

                    firestore.collection("users")
                        .document(userId)
                        .update(updates)
                        .await()

                    _state.update {
                        it.copy(
                            isLoading = false,
                            isProfileUpdated = true
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = "User not found"
                        )
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = e.message ?: "Failed to update profile"
                    )
                }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }
}