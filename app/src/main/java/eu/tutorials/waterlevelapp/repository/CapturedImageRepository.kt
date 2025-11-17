package eu.tutorials.waterlevelapp.repository

import android.net.Uri
import androidx.core.net.toUri
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import eu.tutorials.waterlevelapp.model.CapturedImageData
import eu.tutorials.waterlevelapp.model.WaterReading
import eu.tutorials.waterlevelapp.sync.CompositeSubmission
import eu.tutorials.waterlevelapp.sync.OfflineSyncManager
import eu.tutorials.waterlevelapp.utils.NetworkUtil
import kotlinx.coroutines.tasks.await
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CapturedImageRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val offlineSyncManager: OfflineSyncManager,
    private val networkUtil: NetworkUtil
) {

    private val imagesCollection = firestore.collection("captured_images")
    private val readingsCollection = firestore.collection("water_readings")
    private val storageRef = storage.reference.child("water_level_images")

    suspend fun saveCapturedImageData(
        capturedImageData: CapturedImageData,
        userId: String
    ): Result<String> {
        return try {
            // Upload image to Firebase Storage
            val imageRef = storageRef.child("${capturedImageData.siteId}/${capturedImageData.timestamp}.jpg")
            val uploadTask = imageRef.putFile(capturedImageData.uri).await()
            val downloadUrl = imageRef.downloadUrl.await()

            // Create document data for Firestore
            val imageData = hashMapOf(
                "id" to UUID.randomUUID().toString(),
                "userId" to userId,
                "siteId" to capturedImageData.siteId,
                "imageUrl" to downloadUrl.toString(),
                "timestamp" to capturedImageData.timestamp,
                "motionDetected" to capturedImageData.motionDetected,
                "exifData" to capturedImageData.exifData,
                "imageHash" to capturedImageData.imageHash,
                "isLiveCapture" to capturedImageData.isLiveCapture,
                "locationLatitude" to (capturedImageData.locationLatitude ?: 0.0),
                "locationLongitude" to (capturedImageData.locationLongitude ?: 0.0),
                "locationAccuracy" to (capturedImageData.locationAccuracy ?: 0f),
                "distanceFromSite" to (capturedImageData.distanceFromSite ?: 0.0),
                "detectedWaterLevel" to capturedImageData.detectedWaterLevel,
                "confidence" to capturedImageData.confidence,
                "flow" to capturedImageData.flow,
                "turbidity" to capturedImageData.turbidity,
                "temperature" to capturedImageData.temperature,
                "remarks" to capturedImageData.remarks,
                "createdAt" to System.currentTimeMillis()
            )

            // Save to Firestore
            val docRef = imagesCollection.add(imageData).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createWaterReadingFromImage(
        capturedImageData: CapturedImageData,
        waterLevel: Double? = null,
        notes: String? = null,
        userId: String,
        weatherCondition: String? = null,
        flowRate: Double? = null,
        readingId: String? = null
    ): Result<String> {
        return try {
            val finalReadingId = readingId ?: UUID.randomUUID().toString()
            
            // Check network connectivity
            if (!networkUtil.isOnline()) {
                // Queue composite submission for offline sync
                val compositeSubmission = CompositeSubmission(
                    capturedImageData = capturedImageData,
                    userId = userId,
                    readingId = finalReadingId,
                    waterLevel = waterLevel,
                    notes = notes,
                    weatherCondition = weatherCondition,
                    flowRate = flowRate
                )
                offlineSyncManager.enqueueCompositeSubmission(compositeSubmission)
                return Result.success(finalReadingId)
            }

            // Save image data first
            val imageResult = saveCapturedImageData(capturedImageData, userId)
            if (imageResult.isFailure) {
                return imageResult
            }

            val imageId = imageResult.getOrThrow()

            // Create water reading record
            val waterReading = hashMapOf(
                "id" to finalReadingId,
                "siteId" to capturedImageData.siteId,
                "timestamp" to capturedImageData.timestamp,
                "waterLevel" to (waterLevel ?: 0.0),
                "imageId" to imageId,
                "capturedBy" to userId,
                "locationLatitude" to (capturedImageData.locationLatitude ?: 0.0),
                "locationLongitude" to (capturedImageData.locationLongitude ?: 0.0),
                "locationAccuracy" to (capturedImageData.locationAccuracy ?: 0f),
                "distanceFromSite" to (capturedImageData.distanceFromSite ?: 0.0),
                "motionDetected" to capturedImageData.motionDetected,
                "notes" to notes,
                "isVerified" to false,
                "verifiedBy" to null,
                "verifiedAt" to null,
                "weatherCondition" to weatherCondition,
                "flowRate" to flowRate,
                "flow" to capturedImageData.flow,
                "turbidity" to capturedImageData.turbidity,
                "temperature" to capturedImageData.temperature,
                "remarks" to capturedImageData.remarks,
                "confidence" to capturedImageData.confidence,
                "detectionMethod" to if (capturedImageData.detectedWaterLevel != null) "AI Detection" else "Manual Entry",
                "isSynced" to false
            )

            // Save water reading to Firestore
            val docRef = readingsCollection.add(waterReading).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            // Queue composite submission for offline sync on failure
            val finalReadingId = readingId ?: UUID.randomUUID().toString()
            val compositeSubmission = CompositeSubmission(
                capturedImageData = capturedImageData,
                userId = userId,
                readingId = finalReadingId,
                waterLevel = waterLevel,
                notes = notes,
                weatherCondition = weatherCondition,
                flowRate = flowRate
            )
            offlineSyncManager.enqueueCompositeSubmission(compositeSubmission)
            Result.success(finalReadingId) // Return success since we've queued it
        }
    }

    suspend fun getCapturedImagesBySite(siteId: String): Result<List<CapturedImageData>> {
        return try {
            val documents = imagesCollection
                .whereEqualTo("siteId", siteId)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .get()
                .await()

            val images = documents.documents.mapNotNull { doc ->
                try {
                    val data = doc.data ?: return@mapNotNull null
                    CapturedImageData(
                        uri = (data["imageUrl"] as? String ?: "").toUri(),
                        timestamp = (data["timestamp"] as? Long) ?: 0L,
                        siteId = (data["siteId"] as? String) ?: "",
                        motionDetected = (data["motionDetected"] as? Boolean) ?: false,
                        exifData = (data["exifData"] as? Map<*, *>)?.mapKeys { it.key.toString() }?.mapValues { it.value.toString() } ?: emptyMap(),
                        imageHash = (data["imageHash"] as? String) ?: "",
                        isLiveCapture = (data["isLiveCapture"] as? Boolean) ?: false,
                        locationLatitude = data["locationLatitude"] as? Double,
                        locationLongitude = data["locationLongitude"] as? Double,
                        locationAccuracy = (data["locationAccuracy"] as? Number)?.toFloat(),
                        distanceFromSite = data["distanceFromSite"] as? Double,
                        detectedWaterLevel = data["detectedWaterLevel"] as? Double,
                        confidence = data["confidence"] as? Double,
                        flow = data["flow"] as? String,
                        turbidity = data["turbidity"] as? String,
                        temperature = data["temperature"] as? Double,
                        remarks = data["remarks"] as? String
                    )
                } catch (e: Exception) {
                    null
                }
            }

            Result.success(images)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getCapturedImagesByUser(userId: String): Result<List<CapturedImageData>> {
        return try {
            val documents = imagesCollection
                .whereEqualTo("userId", userId)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .get()
                .await()

            val images = documents.documents.mapNotNull { doc ->
                try {
                    val data = doc.data ?: return@mapNotNull null
                    CapturedImageData(
                        uri = (data["imageUrl"] as? String ?: "").toUri(),
                        timestamp = (data["timestamp"] as? Long) ?: 0L,
                        siteId = (data["siteId"] as? String) ?: "",
                        motionDetected = (data["motionDetected"] as? Boolean) ?: false,
                        exifData = (data["exifData"] as? Map<*, *>)?.mapKeys { it.key.toString() }?.mapValues { it.value.toString() } ?: emptyMap(),
                        imageHash = (data["imageHash"] as? String) ?: "",
                        isLiveCapture = (data["isLiveCapture"] as? Boolean) ?: false,
                        locationLatitude = data["locationLatitude"] as? Double,
                        locationLongitude = data["locationLongitude"] as? Double,
                        locationAccuracy = (data["locationAccuracy"] as? Number)?.toFloat(),
                        distanceFromSite = data["distanceFromSite"] as? Double,
                        detectedWaterLevel = data["detectedWaterLevel"] as? Double,
                        confidence = data["confidence"] as? Double,
                        flow = data["flow"] as? String,
                        turbidity = data["turbidity"] as? String,
                        temperature = data["temperature"] as? Double,
                        remarks = data["remarks"] as? String
                    )
                } catch (e: Exception) {
                    null
                }
            }

            Result.success(images)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateCapturedImageData(
        siteId: String,
        waterLevel: Double?,
        flow: String?,
        turbidity: String?,
        temperature: Double?,
        remarks: String?
    ): Result<Unit> {
        return try {
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getLatestCapturedImage(siteId: String): Result<CapturedImageData?> {
        return try {
            val documents = imagesCollection
                .whereEqualTo("siteId", siteId)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(1)
                .get()
                .await()

            val doc = documents.documents.firstOrNull()
            val data = doc?.data

            val imageData = if (data != null) {
                CapturedImageData(
                    uri = (data["imageUrl"] as? String ?: "").toUri(),
                    timestamp = (data["timestamp"] as? Long) ?: 0L,
                    siteId = (data["siteId"] as? String) ?: "",
                    motionDetected = (data["motionDetected"] as? Boolean) ?: false,
                    exifData = (data["exifData"] as? Map<*, *>)?.mapKeys { it.key.toString() }?.mapValues { it.value.toString() } ?: emptyMap(),
                    imageHash = (data["imageHash"] as? String) ?: "",
                    isLiveCapture = (data["isLiveCapture"] as? Boolean) ?: false,
                    locationLatitude = data["locationLatitude"] as? Double,
                    locationLongitude = data["locationLongitude"] as? Double,
                    locationAccuracy = (data["locationAccuracy"] as? Number)?.toFloat(),
                    distanceFromSite = data["distanceFromSite"] as? Double,
                    detectedWaterLevel = data["detectedWaterLevel"] as? Double,
                    confidence = data["confidence"] as? Double,
                    flow = data["flow"] as? String,
                    turbidity = data["turbidity"] as? String,
                    temperature = data["temperature"] as? Double,
                    remarks = data["remarks"] as? String
                )
            } else null

            Result.success(imageData)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCapturedImage(imageId: String): Result<Unit> {
        return try {
            // Get image document to find storage URL
            val doc = imagesCollection.document(imageId).get().await()
            val data = doc.data
            val imageUrl = data?.get("imageUrl") as? String

            // Delete from Firestore
            imagesCollection.document(imageId).delete().await()

            // Delete from Storage if URL exists
            imageUrl?.let { url ->
                // Only attempt Storage deletion when URL is a valid Firebase Storage URL
                val isStorageUrl = url.startsWith("gs://") || url.startsWith("https://")
                if (isStorageUrl) {
                    try {
                        storage.getReferenceFromUrl(url).delete().await()
                    } catch (e: Exception) {
                        // Storage deletion failed, but Firestore deletion succeeded
                    }
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}