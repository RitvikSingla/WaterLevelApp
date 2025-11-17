package eu.tutorials.waterlevelapp.viewmodel

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.PhoneAuthProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.tutorials.waterlevelapp.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginState(
    val phoneNumber: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val navigationEvent: LoginNavigationEvent? = null
)

sealed class LoginNavigationEvent {
    data class NavigateToOtp(val phoneNumber: String, val verificationId: String) : LoginNavigationEvent()
}

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(LoginState())
    val state: StateFlow<LoginState> = _state.asStateFlow()

    fun onPhoneNumberChange(phoneNumber: String) {
        _state.update { it.copy(phoneNumber = phoneNumber) }
    }

    fun sendOtp(activity: Activity) {
        val phoneNumber = _state.value.phoneNumber.trim()

        if (!isValidPhoneNumber(phoneNumber)) {
            _state.update { it.copy(error = "Please enter a valid phone number with country code") }
            return
        }

        _state.update { it.copy(isLoading = true) }

        viewModelScope.launch {
            authRepository.verifyPhoneNumber(
                phoneNumber = phoneNumber,
                activity = activity,
                onCodeSent = { verificationId, _ ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            navigationEvent = LoginNavigationEvent.NavigateToOtp(phoneNumber, verificationId)
                        )
                    }
                },
                onVerificationFailed = { exception ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = exception.message ?: "OTP sending failed"
                        )
                    }
                }
            )
        }
    }

    private fun isValidPhoneNumber(phoneNumber: String): Boolean {
        return phoneNumber.startsWith("+") && phoneNumber.length >= 10
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun onNavigationComplete() {
        _state.update { it.copy(navigationEvent = null) }
    }
}