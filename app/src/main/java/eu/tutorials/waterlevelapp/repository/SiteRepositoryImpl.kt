package eu.tutorials.waterlevelapp.repository

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.User
import eu.tutorials.waterlevelapp.model.WaterReading
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SiteRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : SiteRepository {
    private val sitesCollection = firestore.collection("monitoring_sites")
    private val usersCollection = firestore.collection("users")
    private val readingsCollection = firestore.collection("water_readings")

    /**
     * Get a site by its ID
     */
    override suspend fun getSiteById(siteId: String): Result<MonitoringSite> {
        return try {
            val doc = sitesCollection.document(siteId).get().await()
            val site = doc.toObject(MonitoringSite::class.java)
            if (site != null) {
                // Sanitize fields to avoid showing literal "null" or blanks in UI
                Result.success(sanitizeSite(site.copy(id = doc.id)))
            } else {
                Result.failure(Exception("Site not found"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get all water readings for a site in the last X days
     */
    override suspend fun getSiteReadings(siteId: String, days: Int): Result<List<WaterReading>> {
        return try {
            val query = if (days > 0) {
                val since = System.currentTimeMillis() - (days.toLong() * 24 * 60 * 60 * 1000)
                readingsCollection
                    .whereEqualTo("siteId", siteId)
                    .whereGreaterThanOrEqualTo("timestamp", since)
                    .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            } else {
                // If days is 0 or negative, return all readings for the site
                readingsCollection
                    .whereEqualTo("siteId", siteId)
                    .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            }

            val snapshot = query.get().await()

            val readings = snapshot.documents.mapNotNull { doc ->
                doc.toObject(WaterReading::class.java)?.let { reading ->
                    sanitizeWaterReading(reading)
                }
            }

            Log.d("SiteRepo", "Loaded ${readings.size} readings for site $siteId")
            if (readings.isNotEmpty()) {
                Log.d("SiteRepo", "Latest reading: ${readings.first().let {
                    "flow=${it.flow}, turbidity=${it.turbidity}, temp=${it.temperature}, remarks=${it.remarks}"
                }}")
            }

            Result.success(readings)
        } catch (e: Exception) {
            Log.e("SiteRepo", "Error getting site readings", e)
            Result.failure(e)
        }
    }

    /**
     * Get a user by their ID
     */
    override suspend fun getUserById(userId: String): Result<User?> {
        return try {
            val doc = usersCollection.document(userId).get().await()
            val user = doc.toObject(User::class.java)
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Check if the user is within the geofence of a site
     */
    override suspend fun isWithinGeofence(
        siteId: String,
        currentLat: Double,
        currentLon: Double
    ): Result<Boolean> {
        return try {
            val site = getSiteById(siteId).getOrThrow()
            val lat = site.location.latitude
            val lon = site.location.longitude
            if (lat == null || lon == null) {
                // Cannot compute distance without site coordinates
                return Result.success(false)
            }
            val distance = calculateDistance(
                lat,
                lon,
                currentLat,
                currentLon
            )
            Result.success(distance <= site.geofenceRadius)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Calculate distance between two points (Haversine formula)
     */
    private fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371 // Radius of Earth in kilometers
        val latDistance = Math.toRadians(lat2 - lat1)
        val lonDistance = Math.toRadians(lon2 - lon1)
        val a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                Math.sin(lonDistance / 2) * Math.sin(lonDistance / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        return r * c * 1000 // Convert to meters
    }

    /**
     * Ensure string fields are not the literal "null" and trim blanks.
     */
    private fun sanitize(value: String?): String {
        val v = value?.trim()
        return if (v.isNullOrEmpty() || v.equals("null", ignoreCase = true)) "" else v
    }

    /**
     * Sanitize WaterReading object to handle null values properly
     */
    private fun sanitizeWaterReading(reading: WaterReading): WaterReading {
        return reading.copy(
            flow = when {
                reading.flow == null -> null
                reading.flow == "null" || reading.flow.isBlank() -> null
                else -> reading.flow
            },
            turbidity = when {
                reading.turbidity == null -> null
                reading.turbidity == "null" || reading.turbidity.isBlank() -> null
                else -> reading.turbidity
            },
            temperature = when {
                reading.temperature == null -> null
                reading.temperature == 0.0 -> null
                else -> reading.temperature
            },
            remarks = when {
                reading.remarks == null -> null
                reading.remarks == "null" || reading.remarks.isBlank() -> null
                else -> reading.remarks
            },
            notes = when {
                reading.notes == null -> null
                reading.notes == "null" || reading.notes.isBlank() -> null
                else -> reading.notes
            }
        )
    }

    private fun sanitizeSite(site: MonitoringSite): MonitoringSite {
        // Sanitize the lastReading if it exists
        val sanitizedLastReading = site.lastReading?.let { reading ->
            sanitizeWaterReading(reading)
        }

        return site.copy(
            name = sanitize(site.name),
            description = sanitize(site.description),
            riverName = sanitize(site.riverName),
            siteImageUrl = sanitize(site.siteImageUrl),
            supervisorName = sanitize(site.supervisorName),
            supervisorPhone = sanitize(site.supervisorPhone),
            qrCode = sanitize(site.qrCode),
            location = site.location.copy(
                address = sanitize(site.location.address)
            ),
            lastReading = sanitizedLastReading
        )
    }

    /**
     * Verify QR code and return the site details
     */
    override suspend fun verifySiteQR(qrCode: String): Result<MonitoringSite?> {
        return try {
            val snapshot = sitesCollection.whereEqualTo("qrCode", qrCode).limit(1).get().await()
            if (snapshot.isEmpty) {
                return Result.success(null)
            }
            val doc = snapshot.documents[0]
            val site = doc.toObject(MonitoringSite::class.java)?.copy(id = doc.id)
            Result.success(site?.let { sanitizeSite(it) })
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Save a new water reading
     */
    override suspend fun saveWaterReading(waterReading: WaterReading): Result<Unit> {
        return try {
            readingsCollection.document(waterReading.id).set(waterReading).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get all sites
     */
    override suspend fun getAllSites(): Result<List<MonitoringSite>> {
        return try {
            val snapshot = sitesCollection.orderBy("name").get().await()
            val sites = snapshot.documents.mapNotNull { doc ->
                doc.toObject(MonitoringSite::class.java)?.copy(id = doc.id)?.let {
                    sanitizeSite(it)
                }
            }
            Result.success(sites)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Search for sites by name or river
     */
    override suspend fun searchSites(query: String): Result<List<MonitoringSite>> {
        return try {
            val lowerQuery = query.lowercase()
            val snapshot = sitesCollection.orderBy("name_lowercase").startAt(lowerQuery).endAt(lowerQuery + "\uf8ff").get().await()
            val sites = snapshot.documents.mapNotNull {
                it.toObject(MonitoringSite::class.java)?.let { site ->
                    sanitizeSite(site)
                }
            }
            Result.success(sites)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Create a new site
     */
    override suspend fun createSite(site: MonitoringSite): Result<String> {
        return try {
            val newId = sitesCollection.document().id
            val finalSite = site.copy(id = newId)
            sitesCollection.document(newId).set(finalSite).await()
            Result.success(newId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Update an existing site
     */
    override suspend fun updateSite(site: MonitoringSite): Result<Unit> {
        return try {
            sitesCollection.document(site.id).set(site).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Delete a site
     */
    override suspend fun deleteSite(siteId: String): Result<Unit> {
        return try {
            sitesCollection.document(siteId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get site IDs from a list of site names
     */
    override suspend fun getSiteIdsByNames(siteNames: List<String>): Result<List<String>> {
        return try {
            if (siteNames.isEmpty()) {
                return Result.success(emptyList())
            }

            val lowerCaseNames = siteNames.map { it.lowercase() }
            val snapshot = sitesCollection
                .whereIn("name_lowercase", lowerCaseNames)
                .get()
                .await()

            val ids = snapshot.documents.mapNotNull { it.id }
            Log.d("SiteRepo", "Found ${ids.size} IDs for names: $siteNames")
            Result.success(ids)
        } catch (e: Exception) {
            Log.e("SiteRepo", "Error getting site IDs by names", e)
            Result.failure(e)
        }
    }
}