package eu.tutorials.waterlevelapp.repository

import android.app.Activity
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthProvider
import eu.tutorials.waterlevelapp.model.User

interface AuthRepository {
    fun isUserLoggedIn(): Boolean
    fun getCurrentUserId(): String?
    suspend fun getCurrentUser(): Result<User?>
    suspend fun verifyPhoneNumber(
        phoneNumber: String,
        activity: Activity,
        onCodeSent: (String, PhoneAuthProvider.ForceResendingToken) -> Unit,
        onVerificationFailed: (Exception) -> Unit
    )
    suspend fun verifyOtp(verificationId: String, code: String): Result<String>
    suspend fun signInWithCredential(credential: PhoneAuthCredential): Result<String>
    suspend fun createUserProfile(user: User): Result<Unit>
    suspend fun checkUserExists(uid: String): Result<Boolean>
    suspend fun logout()
}