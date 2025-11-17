package eu.tutorials.waterlevelapp.repository

import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.SyncStatus
import eu.tutorials.waterlevelapp.model.WaterReading
import kotlinx.coroutines.flow.Flow
import java.io.File

data class HistoryFilter(
    val startDate: Long? = null,
    val endDate: Long? = null,
    val siteIds: List<String> = emptyList(),
    val syncStatuses: List<SyncStatus> = emptyList(),
    val searchQuery: String = "",
    val userId: String? = null
)

data class HistoryPage(
    val readings: List<WaterReading>,
    val hasMore: Boolean,
    val totalCount: Int
)

interface HistoryRepository {
    /**
     * Get paginated water readings with filters
     */
    suspend fun getReadingsWithFilter(
        filter: HistoryFilter,
        page: Int = 0,
        pageSize: Int = 20
    ): Result<HistoryPage>

    /**
     * Observe real-time updates to readings with filters
     */
    fun observeReadingsWithFilter(
        filter: HistoryFilter,
        limit: Int = 50
    ): Flow<List<WaterReading>>

    /**
     * Get a specific reading by ID
     */
    suspend fun getReadingById(readingId: String): Result<WaterReading?>

    /**
     * Update a water reading (for edit functionality)
     */
    suspend fun updateReading(reading: WaterReading): Result<Unit>

    /**
     * Delete a water reading
     */
    suspend fun deleteReading(readingId: String): Result<Unit>

    /**
     * Get all sites for filter dropdown
     */
    suspend fun getAllSitesForFilter(): Result<List<MonitoringSite>>

    /**
     * Export readings to CSV format
     */
    suspend fun exportToCSV(
        filter: HistoryFilter,
        outputFile: File
    ): Result<File>

    /**
     * Export readings to PDF format
     */
    suspend fun exportToPDF(
        filter: HistoryFilter,
        outputFile: File
    ): Result<File>

    /**
     * Get reading statistics for the filter
     */
    suspend fun getReadingStats(filter: HistoryFilter): Result<ReadingStats>

    /**
     * Retry failed sync for specific readings
     */
    suspend fun retrySyncForReadings(readingIds: List<String>): Result<Unit>
}

data class ReadingStats(
    val totalReadings: Int,
    val syncedReadings: Int,
    val pendingReadings: Int,
    val failedReadings: Int,
    val offlineReadings: Int,
    val averageWaterLevel: Double?,
    val minWaterLevel: Double?,
    val maxWaterLevel: Double?,
    val sitesCount: Int,
    val dateRange: Pair<Long?, Long?>
)