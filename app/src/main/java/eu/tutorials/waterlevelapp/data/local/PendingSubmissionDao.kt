package eu.tutorials.waterlevelapp.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingSubmissionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(submission: PendingSubmissionEntity): Long

    @Query("SELECT * FROM pending_submissions WHERE syncStatus IN ('OFFLINE','PENDING','FAILED') ORDER BY createdAt ASC")
    suspend fun getQueued(): List<PendingSubmissionEntity>

    @Query("SELECT COUNT(*) FROM pending_submissions WHERE syncStatus IN ('OFFLINE','PENDING','FAILED')")
    fun observePendingCount(): Flow<Int>

    @Query("UPDATE pending_submissions SET syncStatus = :status, updatedAt = :updatedAt, retryCount = retryCount + 1, errorMessage = :error WHERE localId = :id")
    suspend fun updateStatus(id: Long, status: String, updatedAt: Long, error: String?)

    @Query("DELETE FROM pending_submissions WHERE localId = :id")
    suspend fun delete(id: Long)

    @Update
    suspend fun update(submission: PendingSubmissionEntity)
}