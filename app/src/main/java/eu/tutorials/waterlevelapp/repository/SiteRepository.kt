package eu.tutorials.waterlevelapp.repository

import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.User
import eu.tutorials.waterlevelapp.model.WaterReading

interface SiteRepository {
    suspend fun getSiteById(siteId: String): Result<MonitoringSite>
    suspend fun getSiteReadings(siteId: String, days: Int): Result<List<WaterReading>>

    suspend fun getUserById(userId: String): Result<User?>

    suspend fun isWithinGeofence(siteId: String, currentLat: Double, currentLon: Double): Result<Boolean>
    suspend fun verifySiteQR(qrCode: String): Result<MonitoringSite?>
    suspend fun saveWaterReading(waterReading: WaterReading): Result<Unit>
    suspend fun getAllSites(): Result<List<MonitoringSite>>
    suspend fun searchSites(query: String): Result<List<MonitoringSite>>

    suspend fun createSite(site: MonitoringSite): Result<String>
    suspend fun updateSite(site: MonitoringSite): Result<Unit>
    suspend fun deleteSite(siteId: String): Result<Unit>
    suspend fun getSiteIdsByNames(siteNames: List<String>): Result<List<String>>
}