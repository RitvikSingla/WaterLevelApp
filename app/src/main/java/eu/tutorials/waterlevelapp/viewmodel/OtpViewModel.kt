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

data class OtpState(
    val phoneNumber: String = "",
    val verificationId: String = "",
    val otp: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val navigationEvent: OtpNavigationEvent? = null
)

sealed class OtpNavigationEvent {
    data class NavigateToRegistration(val phoneNumber: String, val uid: String) : OtpNavigationEvent()
    object NavigateToHome : OtpNavigationEvent()
}

@HiltViewModel
class OtpViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(OtpState())
    val state: StateFlow<OtpState> = _state.asStateFlow()

    fun initialize(phoneNumber: String, verificationId: String) {
        _state.update {
            it.copy(
                phoneNumber = phoneNumber,
                verificationId = verificationId
            )
        }
    }

    fun onOtpChange(otp: String) {
        if (otp.length <= 6 && otp.all { it.isDigit() }) {
            _state.update { it.copy(otp = otp) }
        }
    }

    fun verifyOtp() {
        val currentState = _state.value
        if (currentState.otp.length != 6) {
            _state.update { it.copy(error = "Please enter a valid 6-digit OTP") }
            return
        }

        _state.update { it.copy(isLoading = true) }

        viewModelScope.launch {
            try {
                val result = authRepository.verifyOtp(currentState.verificationId, currentState.otp)

                result.fold(
                    onSuccess = { uid ->
                        android.util.Log.d("OtpViewModel", "OTP verified successfully, UID: $uid")
                        checkUserProfile(uid, currentState.phoneNumber)
                    },
                    onFailure = { exception ->
                        android.util.Log.e("OtpViewModel", "OTP verification failed", exception)
                        _state.update {
                            it.copy(
                                isLoading = false,
                                error = exception.message ?: "Invalid OTP. Please try again."
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                android.util.Log.e("OtpViewModel", "Exception during OTP verification", e)
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = e.message ?: "An unexpected error occurred"
                    )
                }
            }
        }
    }

    private suspend fun checkUserProfile(uid: String, phoneNumber: String) {
        try {
            android.util.Log.d("OtpViewModel", "Checking if user profile exists for UID: $uid")

            val userExistsResult = authRepository.checkUserExists(uid)

            userExistsResult.fold(
                onSuccess = { exists ->
                    android.util.Log.d("OtpViewModel", "User exists: $exists")

                    _state.update {
                        it.copy(
                            isLoading = false,
                            navigationEvent = if (exists) {
                                android.util.Log.d("OtpViewModel", "Navigating to Home")
                                OtpNavigationEvent.NavigateToHome
                            } else {
                                android.util.Log.d("OtpViewModel", "Navigating to Registration")
                                OtpNavigationEvent.NavigateToRegistration(phoneNumber, uid)
                            }
                        )
                    }
                },
                onFailure = { exception ->
                    android.util.Log.e("OtpViewModel", "Error checking user existence", exception)
                    // If we can't check, assume new user and go to registration
                    _state.update {
                        it.copy(
                            isLoading = false,
                            navigationEvent = OtpNavigationEvent.NavigateToRegistration(phoneNumber, uid)
                        )
                    }
                }
            )
        } catch (e: Exception) {
            android.util.Log.e("OtpViewModel", "Exception in checkUserProfile", e)
            // On any error, navigate to registration to be safe
            _state.update {
                it.copy(
                    isLoading = false,
                    navigationEvent = OtpNavigationEvent.NavigateToRegistration(phoneNumber, uid)
                )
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