package eu.tutorials.waterlevelapp.repository

import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import eu.tutorials.waterlevelapp.data.local.PendingSubmissionDao
import eu.tutorials.waterlevelapp.model.DashboardStats
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.User
import eu.tutorials.waterlevelapp.model.WaterReading
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.*

@Singleton
class DashboardRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val pendingDao: PendingSubmissionDao
) : DashboardRepository {

    private val sitesCollection = firestore.collection("monitoring_sites")
    private val readingsCollection = firestore.collection("water_readings")
    private val usersCollection = firestore.collection("users")

    // SharedFlows for data synchronization across screens
    private val _assignedSitesFlow = MutableSharedFlow<Map<String, List<MonitoringSite>>>(replay = 1)
    private val _singleUserAssignedSitesFlow = MutableSharedFlow<Map<String, List<MonitoringSite>>>(replay = 1)

    private val _dashboardStatsFlow = MutableSharedFlow<Map<String, DashboardStats>>(replay = 1)
    private val _singleUserDashboardStatsFlow = MutableSharedFlow<Map<String, DashboardStats>>(replay = 1)

    private val _recentReadingsFlow = MutableSharedFlow<Map<String, List<WaterReading>>>(replay = 1)

    // Cache for assigned sites and dashboard stats
    private val assignedSitesCache = mutableMapOf<String, List<MonitoringSite>>()
    private val dashboardStatsCache = mutableMapOf<String, DashboardStats>()
    private val recentReadingsCache = mutableMapOf<String, List<WaterReading>>()

    override suspend fun getAllSites(): Result<List<MonitoringSite>> {
        return try {
            Log.d("DashboardRepo", "Fetching all sites")

            val sites = sitesCollection
                .orderBy("name")
                .get()
                .await()
                .documents
                .mapNotNull { doc ->
                    try {
                        doc.toObject(MonitoringSite::class.java)?.copy(id = doc.id)
                    } catch (e: Exception) {
                        Log.e("DashboardRepo", "Error parsing site: ${doc.id}", e)
                        null
                    }
                }

            Log.d("DashboardRepo", "Loaded ${sites.size} total sites")
            Result.success(sites)
        } catch (e: Exception) {
            Log.e("DashboardRepo", "Error loading all sites", e)
            Result.failure(e)
        }
    }

    override suspend fun getAssignedSites(userId: String): Result<List<MonitoringSite>> {
        return try {
            Log.d("DashboardRepo", "Fetching assigned sites for user: $userId")

            // Check cache first
            assignedSitesCache[userId]?.let {
                Log.d("DashboardRepo", "Returning cached assigned sites for user: $userId")
                return Result.success(it)
            }

            // Get user's assigned site IDs from their profile
            val userDoc = usersCollection.document(userId).get().await()
            val assignedSiteIds = userDoc.get("assignedSites") as? List<*> ?: emptyList<String>()

            Log.d("DashboardRepo", "User has ${assignedSiteIds.size} assigned site IDs: $assignedSiteIds")

            if (assignedSiteIds.isEmpty()) {
                Log.d("DashboardRepo", "No assigned sites found for user")
                val emptySites = emptyList<MonitoringSite>()

                // Update cache and emit to flow
                assignedSitesCache[userId] = emptySites
                _assignedSitesFlow.emit(assignedSitesCache.toMap())
                _singleUserAssignedSitesFlow.emit(mapOf(userId to emptySites))

                return Result.success(emptySites)
            }

            // Fetch sites in batches (Firestore 'in' query limit is 10)
            val sites = mutableListOf<MonitoringSite>()

            (assignedSiteIds as List<String>).chunked(10).forEach { chunk ->
                try {
                    val snapshot = sitesCollection
                        .whereIn(com.google.firebase.firestore.FieldPath.documentId(), chunk)
                        .get()
                        .await()

                    val batchSites = snapshot.documents.mapNotNull { doc ->
                        try {
                            val site = doc.toObject(MonitoringSite::class.java)?.copy(id = doc.id)
                            Log.d("DashboardRepo", "Loaded site: ${site?.name} (${doc.id})")
                            site
                        } catch (e: Exception) {
                            Log.e("DashboardRepo", "Error parsing site: ${doc.id}", e)
                            null
                        }
                    }

                    sites.addAll(batchSites)
                } catch (e: Exception) {
                    Log.e("DashboardRepo", "Error fetching batch of sites", e)
                }
            }

            val sortedSites = sites.sortedBy { it.name }
            Log.d("DashboardRepo", "Successfully loaded ${sortedSites.size} assigned sites")

            // Update cache and emit to flow
            assignedSitesCache[userId] = sortedSites
            _assignedSitesFlow.emit(assignedSitesCache.toMap())
            _singleUserAssignedSitesFlow.emit(mapOf(userId to sortedSites))

            Result.success(sortedSites)
        } catch (e: Exception) {
            Log.e("DashboardRepo", "Error loading assigned sites", e)
            Result.failure(e)
        }
    }

    override fun observeAssignedSites(userId: String): Flow<List<MonitoringSite>> = callbackFlow {
        // Send cached data first if available
        assignedSitesCache[userId]?.let { trySend(it) }

        // Real-time listener on user's document to react to assignedSites changes
        val registration = usersCollection.document(userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("DashboardRepo", "Error observing assigned sites", error)
                    return@addSnapshotListener
                }
                val assignedSiteIds = snapshot?.get("assignedSites") as? List<String> ?: emptyList()

                // Fetch sites for current assigned IDs
                launch {
                    val sites = getSitesByIds(assignedSiteIds).sortedBy { it.name }
                    assignedSitesCache[userId] = sites
                    trySend(sites)
                }
            }

        awaitClose { registration.remove() }
    }

    override suspend fun getNearbySites(
        latitude: Double,
        longitude: Double,
        radiusKm: Double
    ): Result<List<MonitoringSite>> {
        return try {
            Log.d("DashboardRepo", "Fetching nearby sites within ${radiusKm}km of ($latitude, $longitude)")

            val allSites = sitesCollection
                .get()
                .await()
                .documents
                .mapNotNull { doc ->
                    try {
                        doc.toObject(MonitoringSite::class.java)?.copy(id = doc.id)
                    } catch (e: Exception) {
                        Log.e("DashboardRepo", "Error parsing site", e)
                        null
                    }
                }

            val nearbySites = allSites.filter { site ->
                val lat = site.location.latitude
                val lon = site.location.longitude
                if (lat == null || lon == null) {
                    false
                } else {
                    val distance = calculateDistance(
                        latitude, longitude,
                        lat, lon
                    )
                    distance <= radiusKm
                }
            }.sortedBy { site ->
                val lat = site.location.latitude
                val lon = site.location.longitude
                if (lat == null || lon == null) {
                    Double.MAX_VALUE
                } else {
                    calculateDistance(
                        latitude, longitude,
                        lat, lon
                    )
                }
            }

            Log.d("DashboardRepo", "Found ${nearbySites.size} nearby sites")
            Result.success(nearbySites)
        } catch (e: Exception) {
            Log.e("DashboardRepo", "Error loading nearby sites", e)
            Result.failure(e)
        }
    }

    override suspend fun getDashboardStats(userId: String): Result<DashboardStats> {
        return try {
            Log.d("DashboardRepo", "Fetching dashboard stats for user: $userId")

            // Check cache first
            dashboardStatsCache[userId]?.let { return Result.success(it) }

            val calendar = Calendar.getInstance()
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            val todayStart = calendar.timeInMillis

            // Week's readings
            calendar.add(Calendar.DAY_OF_MONTH, -7)
            val weekStart = calendar.timeInMillis

            // Month's readings
            calendar.time = Calendar.getInstance().time
            calendar.set(Calendar.DAY_OF_MONTH, 1)
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            val monthStart = calendar.timeInMillis

            val todayReadings = readingsCollection
                .whereEqualTo("userId", userId)
                .whereGreaterThanOrEqualTo("timestamp", todayStart)
                .get()
                .await()
                .size()

            val weekReadings = readingsCollection
                .whereEqualTo("userId", userId)
                .whereGreaterThanOrEqualTo("timestamp", weekStart)
                .get()
                .await()
                .size()

            val monthReadings = readingsCollection
                .whereEqualTo("userId", userId)
                .whereGreaterThanOrEqualTo("timestamp", monthStart)
                .get()
                .await()
                .size()

            val assignedSites = getAssignedSites(userId).getOrNull() ?: emptyList()
            val completedSites = assignedSites.count { site ->
                site.lastReadingTime != null && site.lastReadingTime >= todayStart
            }
            val pendingSites = assignedSites.size - completedSites

            val stats = DashboardStats(
                todayReadings = todayReadings,
                weekReadings = weekReadings,
                monthReadings = monthReadings,
                pendingReadings = pendingSites,
                totalSites = assignedSites.size,
                completedSites = completedSites
            )

            dashboardStatsCache[userId] = stats
            _singleUserDashboardStatsFlow.emit(mapOf(userId to stats))
            Log.d("DashboardRepo", "Stats loaded: $stats")
            Result.success(stats)
        } catch (e: Exception) {
            Log.e("DashboardRepo", "Error loading dashboard stats", e)
            Result.failure(e)
        }
    }

    override fun observeDashboardStats(userId: String): Flow<DashboardStats> = callbackFlow {
        // Emit cached stats first
        dashboardStatsCache[userId]?.let { trySend(it) }

        // Listen to user's readings changes and recompute stats
        val registration = readingsCollection
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("DashboardRepo", "Error observing dashboard stats", error)
                    return@addSnapshotListener
                }
                launch {
                    // Recompute stats on every change
                    val result = getDashboardStats(userId)
                    result.getOrNull()?.let { trySend(it) }
                }
            }

        awaitClose { registration.remove() }
    }

    override suspend fun getRecentReadings(userId: String, limit: Int): Result<List<WaterReading>> {
        return try {
            Log.d("DashboardRepo", "Fetching recent readings for user: $userId (limit: $limit)")

            val readings = readingsCollection
                .whereEqualTo("userId", userId)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .get()
                .await()
                .documents
                .mapNotNull { doc ->
                    try {
                        doc.toObject(WaterReading::class.java)?.copy(id = doc.id)
                    } catch (e: Exception) {
                        Log.e("DashboardRepo", "Error parsing reading", e)
                        null
                    }
                }

            Log.d("DashboardRepo", "Loaded ${readings.size} recent readings")
            // Update cache and emit
            recentReadingsCache[userId] = readings
            _recentReadingsFlow.emit(mapOf(userId to readings))
            Result.success(readings)
        } catch (e: Exception) {
            Log.e("DashboardRepo", "Error loading recent readings", e)
            Result.failure(e)
        }
    }

    override suspend fun getPendingSyncCount(): Int {
        return try {
            // Use local pending submissions count for offline-first
            var count = 0
            pendingDao.observePendingCount().collect { value ->
                count = value
                return@collect
            }
            count
        } catch (e: Exception) {
            Log.e("DashboardRepo", "Error getting pending sync count", e)
            0
        }
    }

    override fun observePendingSyncCount(): Flow<Int> {
        // Count local pending submissions
        return pendingDao.observePendingCount()
    }

    override fun observeRecentReadings(userId: String, limit: Int): Flow<List<WaterReading>> = callbackFlow {
        // Send cached readings first if available
        recentReadingsCache[userId]?.let { trySend(it.take(limit)) }

        val registration = readingsCollection
            .whereEqualTo("userId", userId)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(limit.toLong())
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("DashboardRepo", "Error observing recent readings", error)
                    return@addSnapshotListener
                }
                launch {
                    val result = getRecentReadings(userId, limit)
                    result.getOrNull()?.let { trySend(it) }
                }
            }

        awaitClose { registration.remove() }
    }

    override suspend fun syncPendingReadings(): Result<Unit> {
        return try {
            Log.d("DashboardRepo", "Syncing pending readings")

            val snapshot = readingsCollection
                .whereEqualTo("isSynced", false)
                .get()
                .await()

            if (snapshot.isEmpty) {
                Log.d("DashboardRepo", "No pending readings to sync")
                return Result.success(Unit)
            }

            var totalUpdated = 0
            // Firestore batch limit is 500 operations; commit in chunks
            snapshot.documents.chunked(500).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { doc ->
                    batch.update(doc.reference, "isSynced", true)
                }
                batch.commit().await()
                totalUpdated += chunk.size
            }

            Log.d("DashboardRepo", "Successfully synced $totalUpdated readings")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("DashboardRepo", "Error syncing pending readings", e)
            Result.failure(e)
        }
    }

    override suspend fun refreshData(userId: String): Result<Unit> {
        return try {
            Log.d("DashboardRepo", "Refreshing dashboard data for user: $userId")
            val assigned = getAssignedSites(userId)
            val stats = getDashboardStats(userId)
            val recent = getRecentReadings(userId, limit = 20)

            if (assigned.isSuccess && stats.isSuccess && recent.isSuccess) {
                Result.success(Unit)
            } else {
                Result.failure(Exception("Failed to refresh some data segments"))
            }
        } catch (e: Exception) {
            Log.e("DashboardRepo", "Error refreshing data", e)
            Result.failure(e)
        }
    }

    override suspend fun assignSiteToUser(userId: String, siteId: String): Result<Unit> {
        return try {
            firestore.runTransaction { transaction ->
                val userRef = usersCollection.document(userId)
                val siteRef = sitesCollection.document(siteId)

                // Add site to user's assignedSites
                transaction.update(userRef, "assignedSites", FieldValue.arrayUnion(siteId))

                // Add user to site's assignedUsers
                transaction.update(siteRef, "assignedUsers", FieldValue.arrayUnion(userId))
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("DashboardRepo", "Error assigning site to user", e)
            Result.failure(e)
        }
    }

    private fun calculateDistance(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val earthRadius = 6371.0 // Earth radius in kilometers

        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)

        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)

        val c = 2 * atan2(sqrt(a), sqrt(1 - a))

        return earthRadius * c
    }

    /**
     * Helper function to check if timestamp is today
     */
    private fun isToday(timestamp: Long): Boolean {
        val today = Calendar.getInstance()
        val date = Calendar.getInstance().apply {
            timeInMillis = timestamp
        }
        return today.get(Calendar.YEAR) == date.get(Calendar.YEAR) &&
                today.get(Calendar.DAY_OF_YEAR) == date.get(Calendar.DAY_OF_YEAR)
    }

    /**
     * Helper function to get start of day timestamp
     */
    private fun getStartOfDayTimestamp(daysAgo: Int = 0): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (daysAgo > 0) {
                add(Calendar.DAY_OF_MONTH, -daysAgo)
            }
        }.timeInMillis
    }

    /**
     * Get sites by IDs (helper method for batch fetching)
     */
    private suspend fun getSitesByIds(siteIds: List<String>): List<MonitoringSite> {
        val sites = mutableListOf<MonitoringSite>()

        siteIds.chunked(10).forEach { chunk ->
            try {
                val snapshot = sitesCollection
                    .whereIn(com.google.firebase.firestore.FieldPath.documentId(), chunk)
                    .get()
                    .await()

                sites.addAll(
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(MonitoringSite::class.java)?.copy(id = doc.id)
                    }
                )
            } catch (e: Exception) {
                Log.e("DashboardRepo", "Error fetching sites batch", e)
            }
        }

        return sites
    }

    /**
     * Update site's last reading time
     */
    suspend fun updateSiteLastReading(siteId: String, timestamp: Long, waterLevel: Double) {
        try {
            sitesCollection.document(siteId)
                .update(
                    mapOf(
                        "lastReadingTime" to timestamp,
                        "lastWaterLevel" to waterLevel,
                        "updatedAt" to System.currentTimeMillis()
                    )
                )
                .await()

            Log.d("DashboardRepo", "Updated last reading for site: $siteId")
        } catch (e: Exception) {
            Log.e("DashboardRepo", "Error updating site last reading", e)
        }
    }

    /**
     * Get sites with filters
     */
    suspend fun getSitesWithFilter(
        userId: String? = null,
        isAssigned: Boolean? = null,
        hasRecentReading: Boolean? = null
    ): Result<List<MonitoringSite>> {
        return try {
            val query = sitesCollection.orderBy("name")

            // Apply filters
            val sites = query.get()
                .await()
                .documents
                .mapNotNull { doc ->
                    doc.toObject(MonitoringSite::class.java)?.copy(id = doc.id)
                }
                .filter { site ->
                    var matches = true

                    if (isAssigned != null) {
                        matches = matches && (site.assignedUsers.isNotEmpty() == isAssigned)
                    }

                    if (hasRecentReading != null && hasRecentReading) {
                        val oneDayAgo = System.currentTimeMillis() - (24 * 60 * 60 * 1000)
                        matches = matches && (site.lastReadingTime ?: 0) >= oneDayAgo
                    }

                    matches
                }

            Result.success(sites)
        } catch (e: Exception) {
            Log.e("DashboardRepo", "Error loading filtered sites", e)
            Result.failure(e)
        }
    }
}