package eu.tutorials.waterlevelapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.tutorials.waterlevelapp.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SplashState(
    val isLoading: Boolean = true,
    val shouldNavigateToLogin: Boolean = false,
    val shouldNavigateToHome: Boolean = false
)

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(SplashState())
    val state: StateFlow<SplashState> = _state.asStateFlow()

    fun checkAuthenticationStatus() {
        viewModelScope.launch {
            try {
                // Check if user is logged in AND has user data in Firestore
                val userResult = authRepository.getCurrentUser()
                userResult.fold(
                    onSuccess = { user ->
                        if (user != null) {
                            // User is properly authenticated and has data
                            _state.update { 
                                it.copy(
                                    isLoading = false,
                                    shouldNavigateToHome = true
                                ) 
                            }
                        } else {
                            // Firebase Auth has user but no Firestore data, or no user at all
                            _state.update { 
                                it.copy(
                                    isLoading = false,
                                    shouldNavigateToLogin = true
                                ) 
                            }
                        }
                    },
                    onFailure = {
                        // Error getting user data, navigate to login
                        _state.update { 
                            it.copy(
                                isLoading = false,
                                shouldNavigateToLogin = true
                            ) 
                        }
                    }
                )
            } catch (e: Exception) {
                // Any exception, navigate to login
                _state.update { 
                    it.copy(
                        isLoading = false,
                        shouldNavigateToLogin = true
                    ) 
                }
            }
        }
    }

    fun clearNavigationFlags() {
        _state.update { 
            it.copy(
                shouldNavigateToLogin = false,
                shouldNavigateToHome = false
            ) 
        }
    }
}