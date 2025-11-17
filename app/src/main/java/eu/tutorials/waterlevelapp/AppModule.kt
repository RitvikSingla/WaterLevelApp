package eu.tutorials.waterlevelapp

import android.content.Context
import androidx.room.Room
import androidx.work.WorkManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import eu.tutorials.waterlevelapp.data.local.AppDatabase
import eu.tutorials.waterlevelapp.data.local.PendingSubmissionDao
import eu.tutorials.waterlevelapp.repository.AuthRepository
import eu.tutorials.waterlevelapp.repository.AuthRepositoryImpl
import eu.tutorials.waterlevelapp.repository.CapturedImageRepository
import eu.tutorials.waterlevelapp.repository.DashboardRepository
import eu.tutorials.waterlevelapp.repository.DashboardRepositoryImpl
import eu.tutorials.waterlevelapp.repository.HistoryRepository
import eu.tutorials.waterlevelapp.repository.HistoryRepositoryImpl
import eu.tutorials.waterlevelapp.repository.SiteAssignmentRepository
import eu.tutorials.waterlevelapp.repository.SiteRepository
import eu.tutorials.waterlevelapp.repository.SiteRepositoryImpl
import eu.tutorials.waterlevelapp.repository.UserRepository
import eu.tutorials.waterlevelapp.repository.UserRepositoryImpl
import eu.tutorials.waterlevelapp.sync.OfflineSyncManager
import eu.tutorials.waterlevelapp.utils.NetworkUtil
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import javax.inject.Singleton


@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides
    @Singleton
    fun provideFirebaseFirestore(): FirebaseFirestore = FirebaseFirestore.getInstance()

    @Provides
    @Singleton
    fun provideFirebaseStorage(): FirebaseStorage = FirebaseStorage.getInstance().apply {
        // Increase retry window to reduce terminated session errors on unstable networks
        maxUploadRetryTimeMillis = 60_000
        maxOperationRetryTimeMillis = 30_000
    }

    @Provides
    @Singleton
    fun provideKtorClient(): HttpClient {
        return HttpClient(Android) {
            install(ContentNegotiation) {
                json(Json {
                    ignoreUnknownKeys = true
                    prettyPrint = true
                    isLenient = true
                })
            }
            install(Logging) {
                level = LogLevel.INFO
            }
        }
    }

    @Provides
    @Singleton
    fun provideAuthRepositoryImpl(
        firebaseAuth: FirebaseAuth,
        firestore: FirebaseFirestore
    ): AuthRepositoryImpl = AuthRepositoryImpl(firebaseAuth, firestore)

    @Provides
    @Singleton
    fun provideAuthRepository(
        firebaseAuth: FirebaseAuth,
        firestore: FirebaseFirestore
    ): AuthRepository = AuthRepositoryImpl(firebaseAuth, firestore)

    @Provides
    @Singleton
    fun provideRoomDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "waterlevel-db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    @Singleton
    fun providePendingSubmissionDao(db: AppDatabase): PendingSubmissionDao = db.pendingSubmissionDao()

    @Provides
    @Singleton
    fun provideWorkManager(@ApplicationContext context: Context): WorkManager = WorkManager.getInstance(context)

    @Provides
    @Singleton
    fun provideOfflineSyncManager(
        @ApplicationContext context: Context,
        workManager: WorkManager,
        pendingDao: PendingSubmissionDao
    ): OfflineSyncManager = OfflineSyncManager(context, workManager, pendingDao)

    @Provides
    @Singleton
    fun provideDashboardRepository(
        firestore: FirebaseFirestore,
        pendingDao: PendingSubmissionDao
    ): DashboardRepository = DashboardRepositoryImpl(firestore, pendingDao)

    @Provides
    @Singleton
    fun provideSiteRepository(
        firestore: FirebaseFirestore
    ): SiteRepository = SiteRepositoryImpl(firestore)

    @Provides
    @Singleton
    fun provideUserRepository(
        firestore: FirebaseFirestore
    ): UserRepository = UserRepositoryImpl(firestore)

    @Provides
    @Singleton
    fun provideApplicationContext(@ApplicationContext context: Context): Context = context

    @Provides
    @Singleton
    fun provideSiteAssignmentRepository(
        firestore: FirebaseFirestore
    ): SiteAssignmentRepository = SiteAssignmentRepository(firestore)

    @Provides
    @Singleton
    fun provideCapturedImageRepository(
        firestore: FirebaseFirestore,
        storage: FirebaseStorage,
        offlineSyncManager: OfflineSyncManager,
        networkUtil: NetworkUtil
    ): CapturedImageRepository = CapturedImageRepository(firestore, storage, offlineSyncManager, networkUtil)

    @Provides
    @Singleton
    fun provideHistoryRepository(
        firestore: FirebaseFirestore
    ): HistoryRepository = HistoryRepositoryImpl(firestore)
}