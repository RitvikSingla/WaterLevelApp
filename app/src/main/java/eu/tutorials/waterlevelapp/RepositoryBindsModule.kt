
package eu.tutorials.waterlevelapp

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import eu.tutorials.waterlevelapp.data.datastore.DataStoreRepository
import eu.tutorials.waterlevelapp.data.datastore.DataStoreRepositoryImpl
import eu.tutorials.waterlevelapp.data.firestore.FirestoreRepository
import eu.tutorials.waterlevelapp.data.firestore.FirestoreRepositoryImpl
import eu.tutorials.waterlevelapp.repository.WaterReadingRepository
import eu.tutorials.waterlevelapp.repository.WaterReadingRepositoryImpl
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryBindsModule {

    @Binds
    @Singleton
    abstract fun bindWaterReadingRepository(
        impl: WaterReadingRepositoryImpl
    ): WaterReadingRepository

    @Binds
    @Singleton
    abstract fun bindFirestoreRepository(
        impl: FirestoreRepositoryImpl
    ): FirestoreRepository

    @Binds
    @Singleton
    abstract fun bindDataStoreRepository(
        impl: DataStoreRepositoryImpl
    ): DataStoreRepository
}
