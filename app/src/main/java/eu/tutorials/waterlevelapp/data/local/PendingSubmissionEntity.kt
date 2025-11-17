package eu.tutorials.waterlevelapp.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import eu.tutorials.waterlevelapp.model.SyncStatus

@Entity(tableName = "pending_submissions")
data class PendingSubmissionEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val type: SubmissionType = SubmissionType.READING,
    val siteId: String = "",
    val userId: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val payloadJson: String = "",
    val syncStatus: SyncStatus = SyncStatus.OFFLINE,
    val retryCount: Int = 0,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)