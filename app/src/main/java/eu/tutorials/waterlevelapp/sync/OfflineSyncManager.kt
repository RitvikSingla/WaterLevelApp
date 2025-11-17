package eu.tutorials.waterlevelapp.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import eu.tutorials.waterlevelapp.data.local.PendingSubmissionDao
import eu.tutorials.waterlevelapp.data.local.PendingSubmissionEntity
import eu.tutorials.waterlevelapp.data.local.SubmissionType
import eu.tutorials.waterlevelapp.model.SyncStatus
import eu.tutorials.waterlevelapp.model.WaterReading
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OfflineSyncManager @Inject constructor(
    private val context: Context,
    private val workManager: WorkManager,
    private val pendingDao: PendingSubmissionDao
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun enqueueWaterReading(reading: WaterReading) {
        val entity = PendingSubmissionEntity(
            type = SubmissionType.READING,
            siteId = reading.siteId,
            userId = reading.userId,
            timestamp = reading.timestamp,
            payloadJson = json.encodeToString(reading),
            syncStatus = SyncStatus.OFFLINE
        )
        pendingDao.insert(entity)
        scheduleSyncWork()
    }

    suspend fun enqueueCompositeSubmission(submission: CompositeSubmission) {
        val entity = PendingSubmissionEntity(
            type = SubmissionType.COMPOSITE_IMAGE_AND_READING,
            siteId = submission.capturedImageData.siteId,
            userId = submission.userId,
            timestamp = submission.capturedImageData.timestamp,
            payloadJson = json.encodeToString(submission),
            syncStatus = SyncStatus.OFFLINE
        )
        pendingDao.insert(entity)
        scheduleSyncWork()
    }

    private fun scheduleSyncWork() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        workManager.enqueue(request)
    }
}