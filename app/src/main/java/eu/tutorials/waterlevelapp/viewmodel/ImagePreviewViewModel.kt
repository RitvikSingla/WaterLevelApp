package eu.tutorials.waterlevelapp.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import eu.tutorials.waterlevelapp.model.CapturedImageData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import javax.inject.Inject
import kotlin.getValue

data class ImagePreviewState(
    val isLoading: Boolean = false,
    val capturedImageData: CapturedImageData? = null,
    val error: String? = null
)

@HiltViewModel
class ImagePreviewViewModel @Inject constructor(
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _state = MutableStateFlow(ImagePreviewState())
    val state: StateFlow<ImagePreviewState> = _state.asStateFlow()

    private val prefs = context.getSharedPreferences("captured_image_prefs", Context.MODE_PRIVATE)

    fun loadCapturedImageData(siteId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }

            try {
                val json = prefs.getString("latest_captured_image", null)

                if (json != null) {
                    val imageData = Json.decodeFromString<CapturedImageData>(json)

                    if (imageData.siteId == siteId) {
                        _state.update {
                            it.copy(
                                isLoading = false,
                                capturedImageData = imageData
                            )
                        }
                    } else {
                        _state.update {
                            it.copy(
                                isLoading = false,
                                error = "No captured image found for this site"
                            )
                        }
                    }
                } else {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = "No captured image found"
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

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun clearCapturedImageData() {
        prefs.edit().remove("latest_captured_image").apply()
    }
}
