package eu.tutorials.waterlevelapp.repository

import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import eu.tutorials.waterlevelapp.model.User
import eu.tutorials.waterlevelapp.model.UserRole
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SiteAssignmentRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    private val sitesCollection = firestore.collection("monitoring_sites")
    private val usersCollection = firestore.collection("users")
    private val assignmentsCollection = firestore.collection("site_assignments")

    /**
     * Assigns a site to a user with complete audit trail
     */
    suspend fun assignSiteToUser(siteId: String, userId: String): Result<Unit> {
        return try {
            val batch = firestore.batch()

            // Update site's assignedUsers array
            val siteRef = sitesCollection.document(siteId)
            batch.update(
                siteRef,
                mapOf(
                    "assignedUsers" to FieldValue.arrayUnion(userId),
                    "updatedAt" to System.currentTimeMillis()
                )
            )

            // Update user's assignedSites array
            val userRef = usersCollection.document(userId)
            batch.update(
                userRef,
                mapOf(
                    "assignedSites" to FieldValue.arrayUnion(siteId),
                    "updatedAt" to System.currentTimeMillis()
                )
            )

            // Create assignment record for audit trail
            val assignmentRef = assignmentsCollection.document()
            batch.set(
                assignmentRef,
                hashMapOf(
                    "id" to assignmentRef.id,
                    "siteId" to siteId,
                    "userId" to userId,
                    "assignedAt" to System.currentTimeMillis(),
                    "assignedBy" to "admin", // You can get current admin ID
                    "status" to "active"
                )
            )

            batch.commit().await()
            Log.d("SiteAssignment", "Successfully assigned site $siteId to user $userId")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("SiteAssignment", "Error assigning site", e)
            Result.failure(e)
        }
    }

    /**
     * Unassigns a site from a user
     */
    suspend fun unassignSiteFromUser(siteId: String, userId: String): Result<Unit> {
        return try {
            val batch = firestore.batch()

            // Remove user from site's assignedUsers array
            val siteRef = sitesCollection.document(siteId)
            batch.update(
                siteRef,
                mapOf(
                    "assignedUsers" to FieldValue.arrayRemove(userId),
                    "updatedAt" to System.currentTimeMillis()
                )
            )

            // Remove site from user's assignedSites array
            val userRef = usersCollection.document(userId)
            batch.update(
                userRef,
                mapOf(
                    "assignedSites" to FieldValue.arrayRemove(siteId),
                    "updatedAt" to System.currentTimeMillis()
                )
            )

            // Update assignment record status
            val assignmentQuery = assignmentsCollection
                .whereEqualTo("siteId", siteId)
                .whereEqualTo("userId", userId)
                .whereEqualTo("status", "active")
                .get()
                .await()

            assignmentQuery.documents.forEach { doc ->
                batch.update(
                    doc.reference,
                    mapOf(
                        "status" to "inactive",
                        "unassignedAt" to System.currentTimeMillis()
                    )
                )
            }

            batch.commit().await()
            Log.d("SiteAssignment", "Successfully unassigned site $siteId from user $userId")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("SiteAssignment", "Error unassigning site", e)
            Result.failure(e)
        }
    }

    /**
     * Bulk assign multiple sites to a user
     */
    suspend fun bulkAssignSitesToUser(siteIds: List<String>, userId: String): Result<Int> {
        return try {
            var successCount = 0

            siteIds.forEach { siteId ->
                val result = assignSiteToUser(siteId, userId)
                if (result.isSuccess) successCount++
            }

            Result.success(successCount)
        } catch (e: Exception) {
            Log.e("SiteAssignment", "Error in bulk assignment", e)
            Result.failure(e)
        }
    }

    /**
     * Bulk unassign multiple sites from a user
     */
    suspend fun bulkUnassignSitesFromUser(siteIds: List<String>, userId: String): Result<Int> {
        return try {
            var successCount = 0

            siteIds.forEach { siteId ->
                val result = unassignSiteFromUser(siteId, userId)
                if (result.isSuccess) successCount++
            }

            Result.success(successCount)
        } catch (e: Exception) {
            Log.e("SiteAssignment", "Error in bulk unassignment", e)
            Result.failure(e)
        }
    }

    /**
     * Get all field personnel
     */
    suspend fun getFieldPersonnel(): Result<List<User>> {
        return try {
            // Try matching enum name first; fallback to displayName for legacy docs
            val enumSnapshot = usersCollection
                .whereEqualTo("role", UserRole.FIELD_PERSONNEL.name)
                .get()
                .await()

            val displaySnapshot = if (enumSnapshot.isEmpty) {
                usersCollection
                    .whereEqualTo("role", UserRole.FIELD_PERSONNEL.displayName)
                    .get()
                    .await()
            } else null

            val docs = if (!enumSnapshot.isEmpty) enumSnapshot.documents else (displaySnapshot?.documents ?: emptyList())

            val users = docs.mapNotNull { doc ->
                try {
                    doc.toObject(User::class.java)?.copy(uid = doc.id)
                } catch (e: Exception) {
                    Log.e("SiteAssignment", "Error parsing user", e)
                    null
                }
            }.sortedBy { it.name }

            Log.d("SiteAssignment", "Loaded ${users.size} field personnel")
            Result.success(users)
        } catch (e: Exception) {
            Log.e("SiteAssignment", "Error loading field personnel", e)
            Result.failure(e)
        }
    }

    /**
     * Get assigned users for a specific site
     */
    suspend fun getAssignedUsersForSite(siteId: String): Result<List<User>> {
        return try {
            val siteDoc = sitesCollection.document(siteId).get().await()
            val assignedUserIds = siteDoc.get("assignedUsers") as? List<String> ?: emptyList()

            if (assignedUserIds.isEmpty()) {
                return Result.success(emptyList())
            }

            // Fetch all users in batches of 10 (Firestore limit for 'in' queries)
            val users = mutableListOf<User>()
            assignedUserIds.chunked(10).forEach { chunk ->
                val snapshot = usersCollection
                    .whereIn(com.google.firebase.firestore.FieldPath.documentId(), chunk)
                    .get()
                    .await()

                users.addAll(
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(User::class.java)?.copy(uid = doc.id)
                    }
                )
            }

            Log.d("SiteAssignment", "Loaded ${users.size} assigned users for site $siteId")
            Result.success(users)
        } catch (e: Exception) {
            Log.e("SiteAssignment", "Error loading assigned users", e)
            Result.failure(e)
        }
    }

    /**
     * Get assignment history for a site
     */
    suspend fun getAssignmentHistory(siteId: String): Result<List<AssignmentRecord>> {
        return try {
            val snapshot = assignmentsCollection
                .whereEqualTo("siteId", siteId)
                .orderBy("assignedAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .get()
                .await()

            val records = snapshot.documents.mapNotNull { doc ->
                try {
                    AssignmentRecord(
                        id = doc.getString("id") ?: "",
                        siteId = doc.getString("siteId") ?: "",
                        userId = doc.getString("userId") ?: "",
                        assignedAt = doc.getLong("assignedAt") ?: 0L,
                        assignedBy = doc.getString("assignedBy") ?: "",
                        status = doc.getString("status") ?: "",
                        unassignedAt = doc.getLong("unassignedAt")
                    )
                } catch (e: Exception) {
                    null
                }
            }

            Result.success(records)
        } catch (e: Exception) {
            Log.e("SiteAssignment", "Error loading assignment history", e)
            Result.failure(e)
        }
    }

    /**
     * Get user workload (number of assigned sites)
     */
    suspend fun getUserWorkload(userId: String): Result<Int> {
        return try {
            val userDoc = usersCollection.document(userId).get().await()
            val assignedSites = userDoc.get("assignedSites") as? List<String> ?: emptyList()
            Result.success(assignedSites.size)
        } catch (e: Exception) {
            Log.e("SiteAssignment", "Error getting user workload", e)
            Result.failure(e)
        }
    }

    /**
     * Get assigned site IDs for a specific user
     */
    suspend fun getAssignedSitesForUser(userId: String): Result<List<String>> {
        return try {
            val userDoc = usersCollection.document(userId).get().await()
            val assignedSites = userDoc.get("assignedSites") as? List<String> ?: emptyList()
            Result.success(assignedSites)
        } catch (e: Exception) {
            Log.e("SiteAssignment", "Error getting assigned sites for user", e)
            Result.failure(e)
        }
    }

    /**
     * Get all users with their workload
     */
    suspend fun getAllUsersWithWorkload(): Result<List<UserWorkload>> {
        return try {
            val users = getFieldPersonnel().getOrNull() ?: emptyList()

            val workloads = users.map { user ->
                val workload = getUserWorkload(user.uid).getOrNull() ?: 0
                UserWorkload(
                    user = user,
                    assignedSitesCount = workload
                )
            }.sortedByDescending { it.assignedSitesCount }

            Result.success(workloads)
        } catch (e: Exception) {
            Log.e("SiteAssignment", "Error getting users with workload", e)
            Result.failure(e)
        }
    }
}

data class AssignmentRecord(
    val id: String,
    val siteId: String,
    val userId: String,
    val assignedAt: Long,
    val assignedBy: String,
    val status: String,
    val unassignedAt: Long? = null
)

data class UserWorkload(
    val user: User,
    val assignedSitesCount: Int
)