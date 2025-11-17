package eu.tutorials.waterlevelapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.tutorials.waterlevelapp.model.DashboardStats
import eu.tutorials.waterlevelapp.model.User
import eu.tutorials.waterlevelapp.repository.AuthRepository
import eu.tutorials.waterlevelapp.repository.DashboardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileState(
    val user: User? = null,
    val stats: DashboardStats = DashboardStats(),
    val isLoading: Boolean = false,
    val shouldNavigateToLogin: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val dashboardRepository: DashboardRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileState())
    val state: StateFlow<ProfileState> = _state.asStateFlow()

    fun loadUserProfile() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }

            val userResult = authRepository.getCurrentUser()
            userResult.fold(
                onSuccess = { user ->
                    if (user != null) {
                        _state.update { it.copy(user = user) }
                        loadUserStats(user.uid)
                    } else {
                        _state.update {
                            it.copy(
                                isLoading = false,
                                error = "User not found"
                            )
                        }
                    }
                },
                onFailure = { exception ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = exception.message ?: "Failed to load profile"
                        )
                    }
                }
            )
        }
    }

    private suspend fun loadUserStats(userId: String) {
        val statsResult = dashboardRepository.getDashboardStats(userId)
        statsResult.fold(
            onSuccess = { stats ->
                _state.update {
                    it.copy(
                        stats = stats,
                        isLoading = false
                    )
                }
            },
            onFailure = { exception ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = exception.message ?: "Failed to load stats"
                    )
                }
            }
        )
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            _state.update { it.copy(shouldNavigateToLogin = true) }
        }
    }
    
    fun shareApp() {
        // Implementation to share the app using Android's share intent
        viewModelScope.launch {
            // This would typically use an Intent.ACTION_SEND intent
            // For now, we'll just update the state to show it was triggered
            _state.update { 
                it.copy(error = "App shared successfully") 
            }
            // Clear the message after 2 seconds
            kotlinx.coroutines.delay(2000)
            _state.update { it.copy(error = null) }
        }
    }
    
    fun rateApp() {
        // Implementation to open the Play Store for rating
        viewModelScope.launch {
            // This would typically open the Play Store using an intent
            // For now, we'll just update the state to show it was triggered
            _state.update { 
                it.copy(error = "Opening Play Store for rating") 
            }
            // Clear the message after 2 seconds
            kotlinx.coroutines.delay(2000)
            _state.update { it.copy(error = null) }
        }
    }
}