package eu.tutorials.waterlevelapp.model

import kotlinx.serialization.Serializable

@Serializable
data class User(
    val uid: String = "",
    val phoneNumber: String = "",
    val name: String = "",
    val role: UserRole = UserRole.PUBLIC_USER,
    val assignedSites: List<String> = emptyList(),
    val employeeId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val isActive: Boolean = true
)

enum class UserRole(val displayName: String) {
    FIELD_PERSONNEL("Field Personnel"),
    SUPERVISOR("Supervisor"),
    ADMIN("Admin"),
    PUBLIC_USER("Public User");

    companion object {
        fun fromString(role: String?): UserRole {
            return values().find { it.name.equals(role, ignoreCase = true) } ?: PUBLIC_USER
        }
    }
}

@Serializable
enum class SyncStatus(val displayName: String) {
    SYNCED("Synced"),
    PENDING("Pending"),
    FAILED("Failed"),
    OFFLINE("Offline");

    companion object {
        fun fromString(status: String?): SyncStatus {
            return values().find { it.name.equals(status, ignoreCase = true) } ?: PENDING
        }
    }
}

@Serializable
data class MonitoringSite(
    val id: String = "",
    val name: String = "",
    val location: SiteLocation = SiteLocation(),
    val description: String = "",
    val riverName: String = "",
    val geofenceRadius: Double = 100.0,
    val siteImageUrl: String = "",
    val supervisorName: String = "",
    val supervisorPhone: String = "",
    val qrCode: String = "",
    val isActive: Boolean = true,
    val lastReading: WaterReading? = null,
    val lastReadingTime: Long? = null,
    val isCompletedToday: Boolean = false,
    val assignedUsers: List<String> = emptyList(), // List of user IDs
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

@Serializable
data class SiteLocation(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val address: String = ""
)

@Serializable
data class WaterReading(
    val id: String = "",
    val siteId: String = "",
    val siteName: String = "",
    val userId: String = "",
    val userName: String = "",
    val waterLevel: Double = 0.0,
    val detectionMethod: String = "Manual Entry",
    val confidence: Double? = null,
    val flow: String? = null,
    val turbidity: String? = null,
    val temperature: Double? = null,
    val remarks: String? = null,
    val photoUrl: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationAccuracy: Float = 0f,
    val distanceFromSite: Double = 0.0,
    val timestamp: Long = 0L,
    val isSynced: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val syncAttempts: Int = 0,
    val lastSyncAttempt: Long? = null,
    val syncError: String? = null,
    val isVerified: Boolean = false,
    val verifiedBy: String? = null,
    val verificationNotes: String? = null,
    val imageId: String? = null,
    val capturedBy: String? = null,
    val motionDetected: Boolean? = null,
    val notes: String? = null,

    // Legacy fields for backward compatibility
    @Deprecated("Use flow instead")
    val weatherCondition: String? = null,
    @Deprecated("Use flow string instead")
    val flowRate: Double? = null,
    @Deprecated("Use detectionMethod instead")
    val isMLDetected: Boolean? = null,
    @Deprecated("Use confidence Double instead")
    val mlConfidence: Float? = null,
    val verifiedAt: Long? = null
)

data class DashboardStats(
    val todayReadings: Int = 0,
    val weekReadings: Int = 0,
    val monthReadings: Int = 0,
    val pendingReadings: Int = 0,
    val totalSites: Int = 0,
    val completedSites: Int = 0
)