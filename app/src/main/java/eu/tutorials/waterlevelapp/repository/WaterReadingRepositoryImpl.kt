package eu.tutorials.waterlevelapp.repository

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import eu.tutorials.waterlevelapp.model.WaterReading
import eu.tutorials.waterlevelapp.sync.OfflineSyncManager
import eu.tutorials.waterlevelapp.utils.NetworkUtil
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WaterReadingRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val offlineSyncManager: OfflineSyncManager,
    private val networkUtil: NetworkUtil
) : WaterReadingRepository {

    private val readingsCollection = firestore.collection("water_readings")
    private val sitesCollection = firestore.collection("monitoring_sites")

    override suspend fun submitReading(reading: WaterReading): Result<Unit> {
        return try {
            Log.d("WaterReadingRepo", "Submitting reading: ${reading.id}")

            // Check network connectivity
            if (!networkUtil.isOnline()) {
                Log.d("WaterReadingRepo", "No network, queuing reading for offline sync")
                offlineSyncManager.enqueueWaterReading(reading)
                return Result.success(Unit)
            }

            // Save reading to Firestore
            readingsCollection.document(reading.id)
                .set(reading)
                .await()

            // Update site's last reading
            updateSiteLastReading(reading)

            Log.d("WaterReadingRepo", "Reading submitted successfully")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("WaterReadingRepo", "Error submitting reading, queuing for offline sync", e)
            // Queue for offline sync on failure
            offlineSyncManager.enqueueWaterReading(reading)
            Result.success(Unit) // Return success since we've queued it
        }
    }

    private suspend fun updateSiteLastReading(reading: WaterReading) {
        try {
            sitesCollection.document(reading.siteId)
                .update(
                    mapOf(
                        "lastReadingTime" to reading.timestamp,
                        "lastReading" to mapOf(
                            "waterLevel" to reading.waterLevel,
                            "timestamp" to reading.timestamp,
                            "userId" to reading.userId
                        )
                    )
                )
                .await()
        } catch (e: Exception) {
            Log.e("WaterReadingRepo", "Failed to update site last reading", e)
        }
    }

    override suspend fun getReadingById(id: String): Result<WaterReading?> {
        return try {
            val doc = readingsCollection.document(id).get().await()
            val reading = doc.toObject(WaterReading::class.java)
            val sanitizedReading = reading?.let { sanitizeWaterReading(it) }
            Result.success(sanitizedReading)
        } catch (e: Exception) {
            Log.e("WaterReadingRepo", "Error getting reading by ID", e)
            Result.failure(e)
        }
    }
    
    private fun sanitizeWaterReading(reading: WaterReading): WaterReading {
        // Replace "null" strings with actual null values
        val sanitizedFlow = when {
            reading.flow == "null" || reading.flow?.isBlank() == true -> null
            else -> reading.flow
        }
        
        val sanitizedTurbidity = when {
            reading.turbidity == "null" || reading.turbidity?.isBlank() == true -> null
            else -> reading.turbidity
        }
        
        // Handle temperature which is a Double? type
        val sanitizedTemperature = when {
            reading.temperature == 0.0 || reading.temperature == null -> null
            else -> reading.temperature
        }
        
        val sanitizedRemarks = when {
            reading.remarks == "null" || reading.remarks?.isBlank() == true -> null
            else -> reading.remarks
        }
        
        return reading.copy(
            flow = sanitizedFlow,
            turbidity = sanitizedTurbidity,
            temperature = sanitizedTemperature,
            remarks = sanitizedRemarks
        )
    }

    override fun getUnsyncedReadings(): Flow<List<WaterReading>> = flow {
        try {
            val snapshot = readingsCollection
                .whereEqualTo("isSynced", false)
                .get()
                .await()

            val readings = snapshot.documents.mapNotNull { doc ->
                doc.toObject(WaterReading::class.java)?.let { sanitizeWaterReading(it) }
            }

            emit(readings)
        } catch (e: Exception) {
            Log.e("WaterReadingRepo", "Error getting unsynced readings", e)
            emit(emptyList())
        }
    }

    override suspend fun markAsSynced(readingIds: List<String>): Result<Unit> {
        return try {
            val batch = firestore.batch()

            readingIds.forEach { id ->
                val docRef = readingsCollection.document(id)
                batch.update(docRef, "isSynced", true)
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("WaterReadingRepo", "Error marking as synced", e)
            Result.failure(e)
        }
    }

    suspend fun uploadImage(imageUri: android.net.Uri, readingId: String): Result<String> {
        return try {
            val baseRef = storage.reference
                .child("water_readings")
                .child(readingId)

            val primaryRef = baseRef.child("image.jpg")

            // Add content type to reduce server-side session mismatch issues
            val metadata = com.google.firebase.storage.StorageMetadata.Builder()
                .setContentType("image/jpeg")
                .build()

            try {
                primaryRef.putFile(imageUri, metadata).await()
            } catch (first: Exception) {
                // Simple one-time retry with a fresh object name to avoid stale session 404s
                Log.w("WaterReadingRepo", "Upload failed, retrying with new name", first)
                val retryRef = baseRef.child("image_${System.currentTimeMillis()}.jpg")
                retryRef.putFile(imageUri, metadata).await()
                val retryUrl = retryRef.downloadUrl.await()
                return Result.success(retryUrl.toString())
            }

            val downloadUrl = primaryRef.downloadUrl.await()
            Result.success(downloadUrl.toString())
        } catch (e: Exception) {
            Log.e("WaterReadingRepo", "Error uploading image", e)
            Result.failure(e)
        }
    }

    suspend fun getUserReadings(userId: String): Result<List<WaterReading>> {
        return try {
            val snapshot = readingsCollection
                .whereEqualTo("userId", userId)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(50)
                .get()
                .await()

            val readings = snapshot.documents.mapNotNull { doc ->
                doc.toObject(WaterReading::class.java)?.let { sanitizeWaterReading(it) }
            }

            Result.success(readings)
        } catch (e: Exception) {
            Log.e("WaterReadingRepo", "Error getting user readings", e)
            Result.failure(e)
        }
    }

    suspend fun getSiteReadings(siteId: String, limit: Int = 20): Result<List<WaterReading>> {
        return try {
            val snapshot = readingsCollection
                .whereEqualTo("siteId", siteId)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .get()
                .await()

            val readings = snapshot.documents.mapNotNull { doc ->
                doc.toObject(WaterReading::class.java)?.let { sanitizeWaterReading(it) }
            }

            Result.success(readings)
        } catch (e: Exception) {
            Log.e("WaterReadingRepo", "Error getting site readings", e)
            Result.failure(e)
        }
    }
}