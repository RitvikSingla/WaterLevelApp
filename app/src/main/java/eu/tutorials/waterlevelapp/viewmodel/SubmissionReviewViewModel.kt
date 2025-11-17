package eu.tutorials.waterlevelapp.viewmodel

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import eu.tutorials.waterlevelapp.model.CapturedImageData
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.WaterReading
import eu.tutorials.waterlevelapp.repository.AuthRepository
import eu.tutorials.waterlevelapp.repository.SiteRepository
import eu.tutorials.waterlevelapp.repository.WaterReadingRepository
import eu.tutorials.waterlevelapp.repository.WaterReadingRepositoryImpl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.*
import javax.inject.Inject

data class SubmissionReviewState(
    val site: MonitoringSite? = null,
    val imageUri: Uri? = null,
    val waterLevel: Double = 0.0,
    val detectionMethod: String = "Manual Entry",
    val confidence: Double? = null,
    val flow: String? = null,
    val turbidity: String? = null,
    val temperature: Double? = null,
    val remarks: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationAccuracy: Float? = null,
    val distanceFromSite: Double? = null,
    val isSubmitting: Boolean = false,
    val submissionSuccess: Boolean = false,
    val submissionId: String? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class SubmissionReviewViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val siteRepository: SiteRepository,
    private val waterReadingRepository: WaterReadingRepository,
    private val waterReadingRepositoryImpl: WaterReadingRepositoryImpl,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(SubmissionReviewState())
    val state: StateFlow<SubmissionReviewState> = _state.asStateFlow()

    private val prefs = context.getSharedPreferences("captured_image_prefs", Context.MODE_PRIVATE)

    fun loadSubmissionData(siteId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }

            // Load site details
            val siteResult = siteRepository.getSiteById(siteId)
            siteResult.fold(
                onSuccess = { site ->
                    _state.update { it.copy(site = site) }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(error = "Failed to load site: ${e.message}")
                    }
                }
            )

            // Load captured image data from SharedPreferences
            try {
                val json = prefs.getString("latest_captured_image", null)
                if (json != null) {
                    val imageData = Json.decodeFromString<CapturedImageData>(json)

                    _state.update {
                        it.copy(
                            imageUri = imageData.uri,
                            waterLevel = imageData.detectedWaterLevel ?: 0.0,
                            detectionMethod = if (imageData.detectedWaterLevel != null) "AI Detection" else "Manual Entry",
                            confidence = imageData.confidence,
                            latitude = imageData.locationLatitude,
                            longitude = imageData.locationLongitude,
                            locationAccuracy = imageData.locationAccuracy,
                            distanceFromSite = imageData.distanceFromSite,
                            timestamp = imageData.timestamp,
                            flow = imageData.flow,
                            turbidity = imageData.turbidity,
                            temperature = imageData.temperature,
                            remarks = imageData.remarks,
                            isLoading = false
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = "No captured image data found"
                        )
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = "Failed to load image data: ${e.message}"
                    )
                }
            }
        }
    }

    fun updateWaterLevel(newValue: Double) {
        _state.update { it.copy(waterLevel = newValue) }
    }

    fun submitReading() {
        viewModelScope.launch {
            _state.update { it.copy(isSubmitting = true) }

            val currentState = _state.value
            val site = currentState.site

            if (site == null) {
                _state.update {
                    it.copy(
                        isSubmitting = false,
                        error = "Site information not available"
                    )
                }
                return@launch
            }

            // Get current user
            val userResult = authRepository.getCurrentUser()
            val user = userResult.getOrNull()

            if (user == null) {
                _state.update {
                    it.copy(
                        isSubmitting = false,
                        error = "User not authenticated"
                    )
                }
                return@launch
            }

            try {
                // Generate a single readingId for both image upload and reading record
                val readingId = UUID.randomUUID().toString()

                // Upload image first if available
                var imageUrl = ""
                currentState.imageUri?.let { uri ->
                    val uploadResult = waterReadingRepositoryImpl.uploadImage(uri, readingId)
                    uploadResult.fold(
                        onSuccess = { url -> imageUrl = url },
                        onFailure = { _ ->
                            // If upload fails, do not use local content URI as photoUrl
                            imageUrl = ""
                        }
                    )
                }

                // Create water reading
                val reading = WaterReading(
                    id = readingId,
                    siteId = site.id,
                    siteName = site.name,
                    userId = user.uid,
                    userName = user.name,
                    waterLevel = currentState.waterLevel,
                    detectionMethod = currentState.detectionMethod,
                    confidence = currentState.confidence,
                    flow = currentState.flow,
                    turbidity = currentState.turbidity,
                    temperature = currentState.temperature,
                    remarks = currentState.remarks,
                    photoUrl = imageUrl,
                    latitude = currentState.latitude ?: 0.0,
                    longitude = currentState.longitude ?: 0.0,
                    locationAccuracy = currentState.locationAccuracy ?: 0f,
                    distanceFromSite = currentState.distanceFromSite ?: 0.0,
                    timestamp = currentState.timestamp,
                    isSynced = imageUrl.isNotEmpty(),
                    isVerified = false
                )

                // Submit reading to Firebase
                val submitResult = waterReadingRepository.submitReading(reading)
                submitResult.fold(
                    onSuccess = {
                        // Clear captured image data from preferences
                        prefs.edit { remove("latest_captured_image") }

                        _state.update {
                            it.copy(
                                isSubmitting = false,
                                submissionSuccess = true,
                                submissionId = reading.id
                            )
                        }
                    },
                    onFailure = { e ->
                        _state.update {
                            it.copy(
                                isSubmitting = false,
                                error = "Failed to submit reading: ${e.message}"
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSubmitting = false,
                        error = "Error submitting reading: ${e.message}"
                    )
                }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }
}