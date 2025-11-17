package eu.tutorials.waterlevelapp.repository

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.SyncStatus
import eu.tutorials.waterlevelapp.model.WaterReading
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HistoryRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : HistoryRepository {

    private val readingsCollection = firestore.collection("water_readings")
    private val sitesCollection = firestore.collection("monitoring_sites")

    companion object {
        private const val TAG = "HistoryRepository"
        private const val DEFAULT_PAGE_SIZE = 20
    }

    override suspend fun getReadingsWithFilter(
        filter: HistoryFilter,
        page: Int,
        pageSize: Int
    ): Result<HistoryPage> {
        return try {
            Log.d(TAG, "Fetching readings with filter: $filter, page: $page, pageSize: $pageSize")

            var query: Query = readingsCollection.orderBy("timestamp", Query.Direction.DESCENDING)

            // Apply filters
            filter.userId?.let { userId ->
                query = query.whereEqualTo("userId", userId)
            }

            filter.startDate?.let { startDate ->
                query = query.whereGreaterThanOrEqualTo("timestamp", startDate)
            }

            filter.endDate?.let { endDate ->
                query = query.whereLessThanOrEqualTo("timestamp", endDate)
            }

            if (filter.siteIds.isNotEmpty()) {
                // Firestore 'in' query limit is 10, so we need to handle larger lists differently
                if (filter.siteIds.size <= 10) {
                    query = query.whereIn("siteId", filter.siteIds)
                }
            }

            // Get total count for pagination
            val totalSnapshot = query.get().await()
            var allReadings = totalSnapshot.documents.mapNotNull { doc ->
                try {
                    doc.toObject(WaterReading::class.java)?.copy(id = doc.id)
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing reading: ${doc.id}", e)
                    null
                }
            }

            // Apply additional filters that can't be done in Firestore query
            allReadings = allReadings.filter { reading ->
                var matches = true

                // Filter by site IDs if more than 10
                if (filter.siteIds.size > 10) {
                    matches = matches && filter.siteIds.contains(reading.siteId)
                }

                // Filter by sync status
                if (filter.syncStatuses.isNotEmpty()) {
                    matches = matches && filter.syncStatuses.contains(reading.syncStatus)
                }

                // Filter by search query
                if (filter.searchQuery.isNotEmpty()) {
                    val query = filter.searchQuery.lowercase()
                    matches = matches && (
                        reading.siteName.lowercase().contains(query) ||
                        reading.userName.lowercase().contains(query) ||
                        reading.remarks?.lowercase()?.contains(query) == true ||
                        reading.notes?.lowercase()?.contains(query) == true
                    )
                }

                matches
            }

            val totalCount = allReadings.size
            val startIndex = page * pageSize
            val endIndex = minOf(startIndex + pageSize, totalCount)
            
            val pageReadings = if (startIndex < totalCount) {
                allReadings.subList(startIndex, endIndex)
            } else {
                emptyList()
            }

            val hasMore = endIndex < totalCount

            Log.d(TAG, "Loaded ${pageReadings.size} readings (page $page), total: $totalCount, hasMore: $hasMore")

            Result.success(
                HistoryPage(
                    readings = pageReadings,
                    hasMore = hasMore,
                    totalCount = totalCount
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error loading readings with filter", e)
            Result.failure(e)
        }
    }

    override fun observeReadingsWithFilter(
        filter: HistoryFilter,
        limit: Int
    ): Flow<List<WaterReading>> = callbackFlow {
        var query: Query = readingsCollection
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(limit.toLong())

        // Apply basic filters
        filter.userId?.let { userId ->
            query = query.whereEqualTo("userId", userId)
        }

        filter.startDate?.let { startDate ->
            query = query.whereGreaterThanOrEqualTo("timestamp", startDate)
        }

        filter.endDate?.let { endDate ->
            query = query.whereLessThanOrEqualTo("timestamp", endDate)
        }

        if (filter.siteIds.isNotEmpty() && filter.siteIds.size <= 10) {
            query = query.whereIn("siteId", filter.siteIds)
        }

        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error observing readings", error)
                return@addSnapshotListener
            }

            val readings = snapshot?.documents?.mapNotNull { doc ->
                try {
                    doc.toObject(WaterReading::class.java)?.copy(id = doc.id)
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing reading: ${doc.id}", e)
                    null
                }
            } ?: emptyList()

            // Apply additional client-side filters
            val filteredReadings = readings.filter { reading ->
                var matches = true

                if (filter.siteIds.size > 10) {
                    matches = matches && filter.siteIds.contains(reading.siteId)
                }

                if (filter.syncStatuses.isNotEmpty()) {
                    matches = matches && filter.syncStatuses.contains(reading.syncStatus)
                }

                if (filter.searchQuery.isNotEmpty()) {
                    val query = filter.searchQuery.lowercase()
                    matches = matches && (
                        reading.siteName.lowercase().contains(query) ||
                        reading.userName.lowercase().contains(query) ||
                        reading.remarks?.lowercase()?.contains(query) == true ||
                        reading.notes?.lowercase()?.contains(query) == true
                    )
                }

                matches
            }

            trySend(filteredReadings)
        }

        awaitClose { registration.remove() }
    }

    override suspend fun getReadingById(readingId: String): Result<WaterReading?> {
        return try {
            Log.d(TAG, "Fetching reading by ID: $readingId")
            
            val doc = readingsCollection.document(readingId).get().await()
            val reading = if (doc.exists()) {
                doc.toObject(WaterReading::class.java)?.copy(id = doc.id)
            } else {
                null
            }

            Log.d(TAG, "Reading found: ${reading != null}")
            Result.success(reading)
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching reading by ID", e)
            Result.failure(e)
        }
    }

    override suspend fun updateReading(reading: WaterReading): Result<Unit> {
        return try {
            Log.d(TAG, "Updating reading: ${reading.id}")
            
            val updateData = mapOf(
                "waterLevel" to reading.waterLevel,
                "flow" to reading.flow,
                "turbidity" to reading.turbidity,
                "temperature" to reading.temperature,
                "remarks" to reading.remarks,
                "notes" to reading.notes,
                "syncStatus" to reading.syncStatus.name,
                "updatedAt" to System.currentTimeMillis()
            )

            readingsCollection.document(reading.id).update(updateData).await()
            Log.d(TAG, "Reading updated successfully")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error updating reading", e)
            Result.failure(e)
        }
    }

    override suspend fun deleteReading(readingId: String): Result<Unit> {
        return try {
            Log.d(TAG, "Deleting reading: $readingId")
            
            readingsCollection.document(readingId).delete().await()
            Log.d(TAG, "Reading deleted successfully")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting reading", e)
            Result.failure(e)
        }
    }

    override suspend fun getAllSitesForFilter(): Result<List<MonitoringSite>> {
        return try {
            Log.d(TAG, "Fetching all sites for filter")
            
            val snapshot = sitesCollection.orderBy("name").get().await()
            val sites = snapshot.documents.mapNotNull { doc ->
                try {
                    doc.toObject(MonitoringSite::class.java)?.copy(id = doc.id)
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing site: ${doc.id}", e)
                    null
                }
            }

            Log.d(TAG, "Loaded ${sites.size} sites for filter")
            Result.success(sites)
        } catch (e: Exception) {
            Log.e(TAG, "Error loading sites for filter", e)
            Result.failure(e)
        }
    }

    override suspend fun exportToCSV(
        filter: HistoryFilter,
        outputFile: File
    ): Result<File> {
        return try {
            Log.d(TAG, "Exporting readings to CSV")
            
            // Get all readings matching the filter (no pagination for export)
            val result = getReadingsWithFilter(filter, page = 0, pageSize = Int.MAX_VALUE)
            val readings = result.getOrNull()?.readings ?: emptyList()

            FileWriter(outputFile).use { writer ->
                // Write CSV header
                writer.append("ID,Site Name,User Name,Water Level,Flow,Turbidity,Temperature,Timestamp,Sync Status,Latitude,Longitude,Remarks,Notes\n")

                // Write data rows
                readings.forEach { reading ->
                    val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                    val timestamp = dateFormat.format(Date(reading.timestamp))
                    
                    writer.append("${reading.id},")
                    writer.append("\"${reading.siteName}\",")
                    writer.append("\"${reading.userName}\",")
                    writer.append("${reading.waterLevel},")
                    writer.append("\"${reading.flow ?: ""}\",")
                    writer.append("\"${reading.turbidity ?: ""}\",")
                    writer.append("${reading.temperature ?: ""},")
                    writer.append("\"$timestamp\",")
                    writer.append("\"${reading.syncStatus.displayName}\",")
                    writer.append("${reading.latitude},")
                    writer.append("${reading.longitude},")
                    writer.append("\"${reading.remarks ?: ""}\",")
                    writer.append("\"${reading.notes ?: ""}\"\n")
                }
            }

            Log.d(TAG, "CSV export completed: ${outputFile.absolutePath}")
            Result.success(outputFile)
        } catch (e: Exception) {
            Log.e(TAG, "Error exporting to CSV", e)
            Result.failure(e)
        }
    }

    override suspend fun exportToPDF(
        filter: HistoryFilter,
        outputFile: File
    ): Result<File> {
        return try {
            Log.d(TAG, "Exporting readings to PDF")
            
            // For now, we'll create a simple text-based PDF export
            // In a real implementation, you'd use a PDF library like iText
            val result = getReadingsWithFilter(filter, page = 0, pageSize = Int.MAX_VALUE)
            val readings = result.getOrNull()?.readings ?: emptyList()

            FileWriter(outputFile).use { writer ->
                writer.append("WATER LEVEL READINGS REPORT\n")
                writer.append("Generated: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}\n")
                writer.append("Total Readings: ${readings.size}\n\n")

                readings.forEach { reading ->
                    val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                    val timestamp = dateFormat.format(Date(reading.timestamp))
                    
                    writer.append("Reading ID: ${reading.id}\n")
                    writer.append("Site: ${reading.siteName}\n")
                    writer.append("User: ${reading.userName}\n")
                    writer.append("Water Level: ${reading.waterLevel}m\n")
                    writer.append("Timestamp: $timestamp\n")
                    writer.append("Status: ${reading.syncStatus.displayName}\n")
                    reading.flow?.let { writer.append("Flow: $it\n") }
                    reading.turbidity?.let { writer.append("Turbidity: $it\n") }
                    reading.temperature?.let { writer.append("Temperature: ${it}°C\n") }
                    reading.remarks?.let { writer.append("Remarks: $it\n") }
                    writer.append("\n---\n\n")
                }
            }

            Log.d(TAG, "PDF export completed: ${outputFile.absolutePath}")
            Result.success(outputFile)
        } catch (e: Exception) {
            Log.e(TAG, "Error exporting to PDF", e)
            Result.failure(e)
        }
    }

    override suspend fun getReadingStats(filter: HistoryFilter): Result<ReadingStats> {
        return try {
            Log.d(TAG, "Calculating reading stats")
            
            val result = getReadingsWithFilter(filter, page = 0, pageSize = Int.MAX_VALUE)
            val readings = result.getOrNull()?.readings ?: emptyList()

            val syncedCount = readings.count { it.syncStatus == SyncStatus.SYNCED }
            val pendingCount = readings.count { it.syncStatus == SyncStatus.PENDING }
            val failedCount = readings.count { it.syncStatus == SyncStatus.FAILED }
            val offlineCount = readings.count { it.syncStatus == SyncStatus.OFFLINE }

            val waterLevels = readings.map { it.waterLevel }.filter { it > 0 }
            val averageWaterLevel = if (waterLevels.isNotEmpty()) waterLevels.average() else null
            val minWaterLevel = waterLevels.minOrNull()
            val maxWaterLevel = waterLevels.maxOrNull()

            val sitesCount = readings.map { it.siteId }.distinct().size
            val timestamps = readings.map { it.timestamp }.filter { it > 0 }
            val dateRange = if (timestamps.isNotEmpty()) {
                Pair(timestamps.minOrNull(), timestamps.maxOrNull())
            } else {
                Pair(null, null)
            }

            val stats = ReadingStats(
                totalReadings = readings.size,
                syncedReadings = syncedCount,
                pendingReadings = pendingCount,
                failedReadings = failedCount,
                offlineReadings = offlineCount,
                averageWaterLevel = averageWaterLevel,
                minWaterLevel = minWaterLevel,
                maxWaterLevel = maxWaterLevel,
                sitesCount = sitesCount,
                dateRange = dateRange
            )

            Log.d(TAG, "Stats calculated: $stats")
            Result.success(stats)
        } catch (e: Exception) {
            Log.e(TAG, "Error calculating reading stats", e)
            Result.failure(e)
        }
    }

    override suspend fun retrySyncForReadings(readingIds: List<String>): Result<Unit> {
        return try {
            Log.d(TAG, "Retrying sync for ${readingIds.size} readings")
            
            val batch = firestore.batch()
            readingIds.forEach { readingId ->
                val docRef = readingsCollection.document(readingId)
                batch.update(docRef, mapOf(
                    "syncStatus" to SyncStatus.PENDING.name,
                    "syncAttempts" to 0,
                    "syncError" to null,
                    "lastSyncAttempt" to System.currentTimeMillis()
                ))
            }
            
            batch.commit().await()
            Log.d(TAG, "Sync retry completed")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error retrying sync", e)
            Result.failure(e)
        }
    }
}