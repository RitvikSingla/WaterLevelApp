package eu.tutorials.waterlevelapp.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [PendingSubmissionEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun pendingSubmissionDao(): PendingSubmissionDao
}