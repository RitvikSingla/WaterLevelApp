
package eu.tutorials.waterlevelapp.repository

import eu.tutorials.waterlevelapp.model.WaterReading
import kotlinx.coroutines.flow.Flow

interface WaterReadingRepository {
    suspend fun submitReading(reading: WaterReading): Result<Unit>
    suspend fun getReadingById(id: String): Result<WaterReading?>
    fun getUnsyncedReadings(): Flow<List<WaterReading>>
    suspend fun markAsSynced(readingIds: List<String>): Result<Unit>
}
