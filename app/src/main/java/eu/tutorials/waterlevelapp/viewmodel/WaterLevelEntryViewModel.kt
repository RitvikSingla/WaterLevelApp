package eu.tutorials.waterlevelapp.viewmodel

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import eu.tutorials.waterlevelapp.model.CapturedImageData
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.repository.CapturedImageRepository
import eu.tutorials.waterlevelapp.repository.SiteRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.*
import javax.inject.Inject

data class WaterLevelEntryState(
    val site: MonitoringSite? = null,
    val capturedImageData: CapturedImageData? = null,
    val waterLevel: String = "",
    val flow: String = "",
    val turbidity: String = "",
    val temperature: String = "",
    val remarks: String = "",
    val isMLProcessing: Boolean = false,
    val mlDetectedValue: Double? = null,
    val mlConfidence: Float? = null,
    val isManualEntry: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class WaterLevelEntryViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val siteRepository: SiteRepository,
    private val imageRepository: CapturedImageRepository,
    private val auth: FirebaseAuth
) : ViewModel() {

    private val _state = MutableStateFlow(WaterLevelEntryState())
    val state: StateFlow<WaterLevelEntryState> = _state.asStateFlow()

    private val prefs = appContext.getSharedPreferences("captured_image_prefs", Context.MODE_PRIVATE)

    fun loadSiteAndImage(siteId: String) {
        viewModelScope.launch {
            try {
                // Load site
                val siteResult = siteRepository.getSiteById(siteId)
                siteResult.fold(
                    onSuccess = { site ->
                        _state.update { it.copy(site = site) }
                    },
                    onFailure = { e ->
                        _state.update { it.copy(error = "Failed to load site: ${e.message}") }
                    }
                )

                // Load captured image data
                val json = prefs.getString("latest_captured_image", null)
                if (json != null) {
                    try {
                        val imageData = Json.decodeFromString<CapturedImageData>(json)
                        _state.update { it.copy(capturedImageData = imageData) }

                        // Automatically try ML detection
                        processImageWithML(imageData.uri)
                    } catch (e: Exception) {
                        _state.update { it.copy(error = "Failed to load image data") }
                    }
                } else {
                    _state.update { it.copy(error = "No captured image found") }
                }
            } catch (e: Exception) {
                _state.update { it.copy(error = "Error loading data: ${e.message}") }
            }
        }
    }

    private fun processImageWithML(imageUri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(isMLProcessing = true) }

            try {
                // TODO: INTEGRATE YOUR ML MODEL HERE
                kotlinx.coroutines.delay(2000) // Simulate processing time

                // Simulate ML detection result
                val simulatedValue = 12.5
                val simulatedConfidence = 0.85f

                _state.update {
                    it.copy(
                        isMLProcessing = false,
                        mlDetectedValue = simulatedValue,
                        mlConfidence = simulatedConfidence,
                        waterLevel = simulatedValue.toString()
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isMLProcessing = false,
                        error = "ML detection failed. Please enter manually.",
                        isManualEntry = true
                    )
                }
            }
        }
    }

    fun updateWaterLevel(value: String) {
        _state.update { it.copy(waterLevel = value) }
    }

    fun updateFlow(value: String) {
        _state.update { it.copy(flow = value) }
    }

    fun updateTurbidity(value: String) {
        _state.update { it.copy(turbidity = value) }
    }

    fun updateTemperature(value: String) {
        _state.update { it.copy(temperature = value) }
    }

    fun updateRemarks(value: String) {
        _state.update { it.copy(remarks = value) }
    }

    fun enableManualEntry() {
        _state.update {
            it.copy(
                isManualEntry = true,
                waterLevel = ""
            )
        }
    }

    fun retryMLDetection() {
        _state.value.capturedImageData?.let { imageData ->
            _state.update {
                it.copy(
                    isManualEntry = false,
                    waterLevel = "",
                    mlDetectedValue = null,
                    mlConfidence = null
                )
            }
            processImageWithML(imageData.uri)
        }
    }

    fun saveAllData(
        waterLevel: String,
        flow: String,
        turbidity: String,
        temperature: String,
        remarks: String
    ) {
        viewModelScope.launch {
            try {
                val currentState = _state.value
                val imageData = currentState.capturedImageData ?: return@launch

                // Create updated captured image data with all fields
                val updatedImageData = imageData.copy(
                    detectedWaterLevel = waterLevel.toDoubleOrNull(),
                    confidence = currentState.mlConfidence?.toDouble(),
                    flow = flow.takeIf { it.isNotBlank() },
                    turbidity = turbidity.takeIf { it.isNotBlank() },
                    temperature = temperature.toDoubleOrNull(),
                    remarks = remarks.takeIf { it.isNotBlank() }
                )

                // Save to SharedPreferences for review screen
                val json = Json.encodeToString(updatedImageData)
                prefs.edit {
                    putString("latest_captured_image", json)
                }

                _state.update {
                    it.copy(
                        waterLevel = waterLevel,
                        flow = flow,
                        turbidity = turbidity,
                        temperature = temperature,
                        remarks = remarks,
                        capturedImageData = updatedImageData
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(error = "Failed to save data: ${e.message}") }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun clearSuccess() {
        _state.update { it.copy(successMessage = null) }
    }
}

data class MLResult(
    val value: Double,
    val confidence: Float
)