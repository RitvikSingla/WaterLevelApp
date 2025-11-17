package eu.tutorials.waterlevelapp.viewmodel

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.core.content.ContextCompat
import androidx.core.graphics.scale
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import eu.tutorials.waterlevelapp.model.CapturedImageData
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.repository.SiteRepository
import eu.tutorials.waterlevelapp.repository.CapturedImageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import kotlin.math.sqrt

data class LocationMapState(
    val site: MonitoringSite? = null,
    val userLocation: LatLng? = null,
    val isWithinGeofence: Boolean = false,
    val isLoading: Boolean = false,
    val capturedImageUri: Uri? = null,
    val capturedImageData: CapturedImageData? = null,
    val error: String? = null,
    val distanceFromSite: Double? = null,
    val locationAccuracy: Float? = null,
    val isLocationEnabled: Boolean = false,
    val geofenceRadius: Double = 100.0,
    val canCaptureImage: Boolean = false,
    val locationUpdateCount: Int = 0
)

@HiltViewModel
class LocationMapViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val siteRepository: SiteRepository,
    private val capturedImageRepository: CapturedImageRepository
) : ViewModel() {

    private val _state = MutableStateFlow(LocationMapState())
    val state: StateFlow<LocationMapState> = _state.asStateFlow()

    private var locationManager: LocationManager? = null
    private var locationListener: LocationListener? = null
    private var locationUpdateCount = 0

    init {
        locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    }

    fun loadSiteDetails(siteId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }

            try {
                val siteResult = siteRepository.getSiteById(siteId)
                siteResult.fold(
                    onSuccess = { site ->
                        _state.update {
                            it.copy(
                                site = site,
                                isLoading = false,
                                geofenceRadius = site.geofenceRadius
                            )
                        }
                        // Check if user is within geofence if location is available
                        _state.value.userLocation?.let { userLoc ->
                            checkGeofenceStatus(siteId, userLoc.latitude, userLoc.longitude)
                        }
                    },
                    onFailure = { exception ->
                        _state.update {
                            it.copy(
                                isLoading = false,
                                error = "Failed to load site details: ${exception.message}"
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = "Error loading site: ${e.message}"
                    )
                }
            }
        }
    }

    fun getCurrentLocation() {
        if (!hasLocationPermission()) {
            _state.update {
                it.copy(error = "Location permission not granted")
            }
            return
        }

        locationListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                locationUpdateCount++
                val latLng = LatLng(location.latitude, location.longitude)
                val distance = calculateDistanceFromSite(latLng)
                val canCapture = distance != null && distance <= _state.value.geofenceRadius

                _state.update {
                    it.copy(
                        userLocation = latLng,
                        distanceFromSite = distance,
                        locationAccuracy = location.accuracy,
                        locationUpdateCount = locationUpdateCount,
                        canCaptureImage = canCapture
                    )
                }

                // Check geofence status when location updates
                _state.value.site?.let { site ->
                    checkGeofenceStatus(site.id, location.latitude, location.longitude)
                }
            }

            override fun onProviderEnabled(provider: String) {
                _state.update { it.copy(isLocationEnabled = true) }
            }

            override fun onProviderDisabled(provider: String) {
                _state.update { it.copy(isLocationEnabled = false) }
            }
        }

        try {
            // Check if location services are enabled
            val isGpsEnabled = locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) ?: false
            val isNetworkEnabled = locationManager?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ?: false

            if (!isGpsEnabled && !isNetworkEnabled) {
                _state.update {
                    it.copy(error = "Location services are disabled. Please enable GPS or network location.")
                }
                return
            }

            // Try to get last known location first
            try {
                val lastKnownLocation = locationManager?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: locationManager?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)

                lastKnownLocation?.let { location ->
                    val latLng = LatLng(location.latitude, location.longitude)
                    _state.update { it.copy(userLocation = latLng) }

                    // Check geofence status with last known location
                    _state.value.site?.let { site ->
                        checkGeofenceStatus(site.id, location.latitude, location.longitude)
                    }
                }
            } catch (e: SecurityException) {
                // Handle case where getLastKnownLocation fails due to permissions
                _state.update {
                    it.copy(error = "Unable to get last known location: ${e.message}")
                }
            }

            // Request location updates
            val provider = if (isGpsEnabled) LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER

            locationManager?.requestLocationUpdates(
                provider,
                1000L, // 1 second
                1f, // 1 meter
                locationListener!!
            )
        } catch (e: SecurityException) {
            _state.update {
                it.copy(error = "Location permission denied: ${e.message}")
            }
        } catch (e: Exception) {
            _state.update {
                it.copy(error = "Error getting location: ${e.message}")
            }
        }
    }

    private fun checkGeofenceStatus(siteId: String, latitude: Double, longitude: Double) {
        viewModelScope.launch {
            try {
                val geofenceResult = siteRepository.isWithinGeofence(siteId, latitude, longitude)
                geofenceResult.fold(
                    onSuccess = { isWithin ->
                        val distance = calculateDistanceFromSite(_state.value.userLocation)
                        val canCapture = isWithin && _state.value.userLocation != null

                        _state.update {
                            it.copy(
                                isWithinGeofence = isWithin,
                                distanceFromSite = distance,
                                canCaptureImage = canCapture
                            )
                        }
                    },
                    onFailure = { exception ->
                        _state.update {
                            it.copy(error = "Failed to check geofence: ${exception.message}")
                        }
                    }
                )
            } catch (e: Exception) {
                _state.update {
                    it.copy(error = "Error checking geofence: ${e.message}")
                }
            }
        }
    }

    fun captureImageWithLocation(
        imageCapture: ImageCapture,
        siteId: String,
        motionDetected: Boolean
    ) {
        // First validate location before attempting to capture
        val locationValidation = validateLocationForCapture()
        if (!locationValidation.isValid) {
            _state.update {
                it.copy(error = locationValidation.errorMessage)
            }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }

            try {
                // Create output file
                val photoFile = createImageFile(siteId)
                val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()

                imageCapture.takePicture(
                    outputOptions,
                    ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                            val imageUri = Uri.fromFile(photoFile)

                            // Validate captured image and create data with location
                            validateCapturedImageWithLocation(
                                imageUri,
                                motionDetected,
                                siteId,
                                _state.value.userLocation
                            )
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

    private fun validateCapturedImageWithLocation(
        uri: Uri,
        motionDetected: Boolean,
        siteId: String,
        userLocation: LatLng?
    ) {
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

                // Perform anti-spoofing checks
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

                // Create captured image data with location information
                val capturedImageData = CapturedImageData(
                    uri = uri,
                    timestamp = System.currentTimeMillis(),
                    siteId = siteId,
                    motionDetected = motionDetected,
                    exifData = validationResult.exifData,
                    imageHash = generateImageHash(bitmap),
                    isLiveCapture = true,
                    // Add location data
                    locationLatitude = userLocation?.latitude,
                    locationLongitude = userLocation?.longitude,
                    locationAccuracy = getLocationAccuracy(),
                    distanceFromSite = calculateDistanceFromSite(userLocation)
                )

                // Save to database
                saveCapturedImageToDatabase(capturedImageData)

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

    private fun performAntiSpoofingChecks(uri: Uri, motionDetected: Boolean): ValidationResult {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val exifInterface = androidx.exifinterface.media.ExifInterface(inputStream!!)
            inputStream.close()

            val exifData = mutableMapOf<String, String>()

            // Extract EXIF data
            exifData["make"] = exifInterface.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_MAKE) ?: "Unknown"
            exifData["model"] = exifInterface.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_MODEL) ?: "Unknown"
            exifData["datetime"] = exifInterface.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_DATETIME) ?: "Unknown"
            exifData["orientation"] = exifInterface.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION) ?: "Unknown"
            exifData["flash"] = exifInterface.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_FLASH) ?: "Unknown"
            exifData["focal_length"] = exifInterface.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_FOCAL_LENGTH) ?: "Unknown"
            exifData["iso"] = exifInterface.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_ISO_SPEED_RATINGS) ?: "Unknown"
            exifData["exposure_time"] = exifInterface.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_EXPOSURE_TIME) ?: "Unknown"

            // Check for motion detection
            if (!motionDetected) {
                return ValidationResult(
                    isValid = false,
                    errorMessage = "No motion detected. Please move the device to ensure live capture.",
                    exifData = exifData
                )
            }

            // Check EXIF data validity
            val currentTime = System.currentTimeMillis()
            val imageTime = exifData["datetime"]?.let {
                try {
                    SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.getDefault()).parse(it)?.time
                } catch (e: Exception) {
                    null
                }
            }

            val timeDiff = imageTime?.let { currentTime - it } ?: Long.MAX_VALUE

            if (timeDiff > 30000) { // More than 30 seconds old
                return ValidationResult(
                    isValid = false,
                    errorMessage = "Image appears to be too old. Please capture a fresh image.",
                    exifData = exifData
                )
            }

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

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun getLocationAccuracy(): Float? {
        return if (hasLocationPermission()) {
            try {
                locationManager?.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.accuracy
                    ?: locationManager?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)?.accuracy
            } catch (e: SecurityException) {
                null
            }
        } else {
            null
        }
    }

    private fun calculateDistanceFromSite(userLocation: LatLng?): Double? {
        val site = _state.value.site ?: return null
        val userLoc = userLocation ?: return null

        val lat = site.location.latitude
        val lon = site.location.longitude
        if (lat == null || lon == null) {
            return null
        }
        return calculateDistance(
            userLoc.latitude,
            userLoc.longitude,
            lat,
            lon
        )
    }

    private fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadius = 6371.0 // Earth's radius in kilometers
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
                kotlin.math.cos(Math.toRadians(lat1)) * kotlin.math.cos(Math.toRadians(lat2)) *
                kotlin.math.sin(dLon / 2) * kotlin.math.sin(dLon / 2)
        val c = 2 * kotlin.math.atan2(sqrt(a), sqrt(1 - a))
        return earthRadius * c
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    private fun saveCapturedImageToDatabase(capturedImageData: CapturedImageData) {
        viewModelScope.launch {
            try {
                // For now, we'll use a placeholder userId
                // In a real app, you'd get this from the authenticated user
                val userId = "current_user_id" // TODO: Get from auth repository

                val result = capturedImageRepository.saveCapturedImageData(
                    capturedImageData = capturedImageData,
                    userId = userId
                )

                if (result.isFailure) {
                    _state.update {
                        it.copy(error = "Failed to save image to database: ${result.exceptionOrNull()?.message}")
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(error = "Error saving image: ${e.message}")
                }
            }
        }
    }

    fun clearCapturedImage() {
        _state.update {
            it.copy(
                capturedImageUri = null,
                capturedImageData = null
            )
        }
    }

    @SuppressLint("DefaultLocale")
    fun validateLocationForCapture(): ValidationResult {
        val userLocation = _state.value.userLocation
        val site = _state.value.site

        return when {
            userLocation == null -> ValidationResult(
                isValid = false,
                errorMessage = "Location not available. Please enable location services.",
                exifData = emptyMap()
            )
            site == null -> ValidationResult(
                isValid = false,
                errorMessage = "Site information not loaded.",
                exifData = emptyMap()
            )
            !_state.value.isWithinGeofence -> {
                val distance = _state.value.distanceFromSite ?: 0.0
                ValidationResult(
                    isValid = false,
                    errorMessage = "You are ${String.format("%.1f", distance)}m away from the site. Please move within ${_state.value.geofenceRadius}m radius.",
                    exifData = emptyMap()
                )
            }
            _state.value.locationAccuracy != null && _state.value.locationAccuracy!! > 50 -> ValidationResult(
                isValid = false,
                errorMessage = "Location accuracy is poor (${String.format("%.1f", _state.value.locationAccuracy!!)}m). Please wait for better GPS signal.",
                exifData = emptyMap()
            )
            _state.value.locationUpdateCount < 3 -> ValidationResult(
                isValid = false,
                errorMessage = "Please wait for location to stabilize (${_state.value.locationUpdateCount}/3 updates received).",
                exifData = emptyMap()
            )
            else -> ValidationResult(
                isValid = true,
                errorMessage = null,
                exifData = emptyMap()
            )
        }
    }

    fun getLocationStatus(): LocationStatus {
        val userLocation = _state.value.userLocation
        val isWithinGeofence = _state.value.isWithinGeofence
        val accuracy = _state.value.locationAccuracy
        val distance = _state.value.distanceFromSite

        return when {
            userLocation == null -> LocationStatus.NOT_AVAILABLE
            accuracy != null && accuracy > 100 -> LocationStatus.POOR_ACCURACY
            !isWithinGeofence -> LocationStatus.OUTSIDE_GEOFENCE
            accuracy != null && accuracy > 20 -> LocationStatus.LOW_ACCURACY
            else -> LocationStatus.READY
        }
    }

    fun forceLocationUpdate() {
        if (hasLocationPermission()) {
            locationListener?.let { listener ->
                locationManager?.removeUpdates(listener)
            }
            getCurrentLocation()
        }
    }

    override fun onCleared() {
        super.onCleared()
        locationListener?.let { listener ->
            locationManager?.removeUpdates(listener)
        }
    }
}

enum class LocationStatus {
    NOT_AVAILABLE,
    POOR_ACCURACY,
    OUTSIDE_GEOFENCE,
    LOW_ACCURACY,
    READY
}
