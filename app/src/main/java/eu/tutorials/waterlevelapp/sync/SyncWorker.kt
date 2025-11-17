package eu.tutorials.waterlevelapp.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import eu.tutorials.waterlevelapp.data.local.PendingSubmissionDao
import eu.tutorials.waterlevelapp.data.local.PendingSubmissionEntity
import eu.tutorials.waterlevelapp.data.local.SubmissionType
import eu.tutorials.waterlevelapp.model.SyncStatus
import eu.tutorials.waterlevelapp.model.WaterReading
import eu.tutorials.waterlevelapp.repository.CapturedImageRepository
import eu.tutorials.waterlevelapp.repository.WaterReadingRepositoryImpl
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val pendingDao: PendingSubmissionDao,
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val waterReadingRepository: WaterReadingRepositoryImpl,
    private val capturedImageRepository: CapturedImageRepository
) : CoroutineWorker(context, params) {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun doWork(): Result {
        return try {
            val queued = pendingDao.getQueued()
            if (queued.isEmpty()) return Result.success()

            for (item in queued) {
                processItem(item)
            }

            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    private suspend fun processItem(item: PendingSubmissionEntity) {
        try {
            when (item.type) {
                SubmissionType.READING -> {
                    val reading = json.decodeFromString<WaterReading>(item.payloadJson)
                    val submit = waterReadingRepository.submitReading(
                        reading.copy(isSynced = false, syncStatus = SyncStatus.PENDING)
                    )
                    if (submit.isSuccess) {
                        pendingDao.delete(item.localId)
                    } else {
                        pendingDao.updateStatus(
                            item.localId,
                            SyncStatus.FAILED.name,
                            System.currentTimeMillis(),
                            submit.exceptionOrNull()?.message
                        )
                    }
                }
                SubmissionType.CAPTURED_IMAGE -> {
                    // Not used currently; kept for future extension
                    pendingDao.delete(item.localId)
                }
                SubmissionType.COMPOSITE_IMAGE_AND_READING -> {
                    val compositeSubmission = json.decodeFromString<CompositeSubmission>(item.payloadJson)
                    val readingResult = capturedImageRepository.createWaterReadingFromImage(
                        capturedImageData = compositeSubmission.capturedImageData,
                        waterLevel = compositeSubmission.waterLevel,
                        notes = compositeSubmission.notes,
                        userId = compositeSubmission.userId,
                        weatherCondition = compositeSubmission.weatherCondition,
                        flowRate = compositeSubmission.flowRate,
                        readingId = compositeSubmission.readingId
                    )

                    if (readingResult.isSuccess) {
                        pendingDao.delete(item.localId)
                    } else {
                        pendingDao.updateStatus(
                            item.localId,
                            SyncStatus.FAILED.name,
                            System.currentTimeMillis(),
                            readingResult.exceptionOrNull()?.message
                        )
                    }
                }
            }
        } catch (e: Exception) {
            pendingDao.updateStatus(
                item.localId,
                SyncStatus.FAILED.name,
                System.currentTimeMillis(),
                e.message
            )
        }
    }
}