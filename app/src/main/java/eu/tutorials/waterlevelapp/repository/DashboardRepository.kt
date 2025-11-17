package eu.tutorials.waterlevelapp.repository


import eu.tutorials.waterlevelapp.model.DashboardStats
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.WaterReading
import kotlinx.coroutines.flow.Flow

interface DashboardRepository {
    suspend fun getAllSites(): Result<List<MonitoringSite>>
    suspend fun getAssignedSites(userId: String): Result<List<MonitoringSite>>
    fun observeAssignedSites(userId: String): Flow<List<MonitoringSite>>
    suspend fun getNearbySites(latitude: Double, longitude: Double, radiusKm: Double): Result<List<MonitoringSite>>
    suspend fun getDashboardStats(userId: String): Result<DashboardStats>
    fun observeDashboardStats(userId: String): Flow<DashboardStats>
    suspend fun getRecentReadings(userId: String, limit: Int): Result<List<WaterReading>>
    fun observeRecentReadings(userId: String, limit: Int): Flow<List<WaterReading>>
    suspend fun getPendingSyncCount(): Int
    fun observePendingSyncCount(): Flow<Int>
    suspend fun syncPendingReadings(): Result<Unit>
    suspend fun refreshData(userId: String): Result<Unit>
    suspend fun assignSiteToUser(userId: String, siteId: String): Result<Unit>
}