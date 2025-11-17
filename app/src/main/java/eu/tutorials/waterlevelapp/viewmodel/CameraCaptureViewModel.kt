package eu.tutorials.waterlevelapp.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import android.net.Uri
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import androidx.core.graphics.scale
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.abs
import androidx.core.content.edit

data class CameraCaptureState(
    val isLoading: Boolean = false,
    val capturedImageUri: Uri? = null,
    val capturedImageData: CapturedImageData? = null,
    val error: String? = null
)

@HiltViewModel
class CameraCaptureViewModel @Inject constructor(
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _state = MutableStateFlow(CameraCaptureState())
    val state: StateFlow<CameraCaptureState> = _state.asStateFlow()

    private val prefs = context.getSharedPreferences("captured_image_prefs", Context.MODE_PRIVATE)

    fun captureImage(
        imageCapture: ImageCapture,
        siteId: String,
        motionDetected: Boolean
    ) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }

            try {
                // Create output file
                val photoFile = createImageFile(siteId)
                val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()

                imageCapture.takePicture(
                    outputOptions,
                    context.mainExecutor,
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                            val imageUri = Uri.fromFile(photoFile)
                            
                            // Validate captured image
                            validateCapturedImage(imageUri, motionDetected, siteId)
                        }

                        override fun onError(exception: ImageCaptureException) {
                            _state.update { 
                                it.copy(
                                    isLoading = false,
                                    error = "Failed to capture image: ${exception.message}"
                                )
                            }
                        }
                    }
                )
            } catch (e: Exception) {
                _state.update { 
                    it.copy(
                        isLoading = false,
                        error = "Error capturing image: ${e.message}"
                    )
                }
            }
        }
    }

    private fun validateCapturedImage(uri: Uri, motionDetected: Boolean, siteId: String) {
        viewModelScope.launch {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                val bitmap = BitmapFactory.decodeStream(inputStream)
                inputStream?.close()

                if (bitmap == null) {
                    _state.update { 
                        it.copy(
                            isLoading = false,
                            error = "Failed to process captured image"
                        )
                    }
                    return@launch
                }

                // Anti-spoofing checks
                val validationResult = performAntiSpoofingChecks(uri, motionDetected)
                
                if (!validationResult.isValid) {
                    _state.update { 
                        it.copy(
                            isLoading = false,
                            error = validationResult.errorMessage
                        )
                    }
                    return@launch
                }

                // Create captured image data
                val capturedImageData = CapturedImageData(
                    uri = uri,
                    timestamp = System.currentTimeMillis(),
                    siteId = siteId,
                    motionDetected = motionDetected,
                    exifData = validationResult.exifData,
                    imageHash = generateImageHash(bitmap),
                    isLiveCapture = true
                )

                // Store in SharedPreferences
                saveCapturedImageData(capturedImageData)

                _state.update { 
                    it.copy(
                        isLoading = false,
                        capturedImageUri = uri,
                        capturedImageData = capturedImageData
                    )
                }
            } catch (e: Exception) {
                _state.update { 
                    it.copy(
                        isLoading = false,
                        error = "Error validating image: ${e.message}"
                    )
                }
            }
        }
    }

    private fun saveCapturedImageData(data: CapturedImageData) {
        try {
            val json = Json.encodeToString(data)
            prefs.edit { putString("latest_captured_image", json) }
        } catch (e: Exception) {
            // Handle error
        }
    }

    private fun performAntiSpoofingChecks(uri: Uri, motionDetected: Boolean): ValidationResult {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val exifInterface = ExifInterface(inputStream!!)
            inputStream.close()

            val exifData = mutableMapOf<String, String>()

            // Extract EXIF data
            exifData["make"] = exifInterface.getAttribute(ExifInterface.TAG_MAKE) ?: "Unknown"
            exifData["model"] = exifInterface.getAttribute(ExifInterface.TAG_MODEL) ?: "Unknown"
            exifData["datetime"] = exifInterface.getAttribute(ExifInterface.TAG_DATETIME) ?: "Unknown"
            exifData["orientation"] = exifInterface.getAttribute(ExifInterface.TAG_ORIENTATION) ?: "1"
            exifData["flash"] = exifInterface.getAttribute(ExifInterface.TAG_FLASH) ?: "Unknown"
            exifData["focal_length"] = exifInterface.getAttribute(ExifInterface.TAG_FOCAL_LENGTH) ?: "Unknown"
            exifData["iso"] = exifInterface.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS) ?: "Unknown"
            exifData["exposure_time"] = exifInterface.getAttribute(ExifInterface.TAG_EXPOSURE_TIME) ?: "Unknown"

            // Check for motion detection
            if (!motionDetected) {
                return ValidationResult(
                    isValid = false,
                    errorMessage = "No motion detected. Please move the device to ensure live capture.",
                    exifData = exifData
                )
            }

            // Check EXIF timestamp validity
            val currentTime = System.currentTimeMillis()
            val exifDateTime = exifInterface.getAttribute(ExifInterface.TAG_DATETIME)
            if (exifDateTime != null) {
                try {
                    val exifTime = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.getDefault())
                        .parse(exifDateTime)?.time ?: 0
                    val timeDiff = abs(currentTime - exifTime)

                    if (timeDiff > 5 * 60 * 1000) {
                        return ValidationResult(
                            isValid = false,
                            errorMessage = "EXIF timestamp mismatch. Please retake the photo.",
                            exifData = exifData
                        )
                    }
                } catch (e: Exception) {
                    // Continue - timestamp check failed but allow capture
                }
            }

            // All checks passed
            ValidationResult(
                isValid = true,
                errorMessage = null,
                exifData = exifData
            )
        } catch (e: Exception) {
            ValidationResult(
                isValid = false,
                errorMessage = "Failed to validate image metadata: ${e.message}",
                exifData = emptyMap()
            )
        }
    }

    private fun generateImageHash(bitmap: Bitmap): String {
        // Create a smaller version for hashing
        val smallBitmap = bitmap.scale(32, 32)
        val pixels = IntArray(32 * 32)
        smallBitmap.getPixels(pixels, 0, 32, 0, 0, 32, 32)
        
        // Simple hash based on pixel values
        var hash = 0
        for (pixel in pixels) {
            hash = hash * 31 + pixel
        }
        
        return hash.toString()
    }

    private fun createImageFile(siteId: String): File {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val storageDir = File(context.getExternalFilesDir(null), "water_level_captures")
        if (!storageDir.exists()) {
            storageDir.mkdirs()
        }
        return File(storageDir, "WL_${siteId}_${timeStamp}.jpg")
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun clearCapturedImage() {
        _state.update { 
            it.copy(
                capturedImageUri = null,
                capturedImageData = null
            )
        }
    }
}

data class ValidationResult(
    val isValid: Boolean,
    val errorMessage: String?,
    val exifData: Map<String, String>
)
