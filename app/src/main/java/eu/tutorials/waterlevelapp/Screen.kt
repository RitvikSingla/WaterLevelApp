package eu.tutorials.waterlevelapp

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object Login : Screen("login")
    object OtpVerification : Screen("otp_verification/{phoneNumber}/{verificationId}") {
        fun createRoute(phoneNumber: String, verificationId: String) =
            "otp_verification/$phoneNumber/$verificationId"
    }
    object Registration : Screen("registration/{phoneNumber}/{uid}") {
        fun createRoute(phoneNumber: String, uid: String) =
            "registration/$phoneNumber/$uid"
    }
    object Home : Screen("home")

    object SiteSelection : Screen("site_selection")
    object SiteDetail : Screen("site_detail/{siteId}") {
        fun createRoute(siteId: String) = "site_detail/$siteId"
    }

    object WaterLevelEntry : Screen("water_level_entry/{siteId}") {
        fun createRoute(siteId: String) = "water_level_entry/$siteId"
    }

    object Profile : Screen("profile")
    object EditProfile : Screen("edit_profile")
    object Settings : Screen("settings")
    object Notifications : Screen("notifications")
    object MyReadings : Screen("my_readings")
    object History : Screen("history?siteId={siteId}&onlyMine={onlyMine}") {
        fun createRoute(siteId: String? = null, onlyMine: Boolean = false): String =
            when {
                siteId != null -> "history?siteId=$siteId&onlyMine=$onlyMine"
                else -> "history?onlyMine=$onlyMine"
            }
    }
    object ReadingDetail : Screen("reading_detail/{readingId}") {
        fun createRoute(readingId: String) = "reading_detail/$readingId"
    }
    object About : Screen("about")
    object GeofenceValidation : Screen("geofence_validation/{siteId}") {
        fun createRoute(siteId: String) = "geofence_validation/$siteId"
    }
    object CameraCapture : Screen("camera_capture/{siteId}") {
        fun createRoute(siteId: String) = "camera_capture/$siteId"
    }
    object ImagePreview : Screen("image_preview/{siteId}") {
        fun createRoute(siteId: String) = "image_preview/$siteId"
    }
    object LocationMap : Screen("location_map/{siteId}") {
        fun createRoute(siteId: String) = "location_map/$siteId"
    }
    object AssignedSitesMap : Screen("assigned_sites_map")

    object SiteAssignment : Screen("site_assignment/{siteId}") {
        fun createRoute(siteId: String) = "site_assignment/$siteId"
    }
    object AdminSitesMap : Screen("admin_sites_map")

    object AllAssignments : Screen("all_assignments")
    object FieldPersonnelList : Screen("field_personnel_list")
    
    object AdminSiteAssignment : Screen("admin_site_assignment")

    object SubmissionReview : Screen("submission_review/{siteId}") {
        fun createRoute(siteId: String) = "submission_review/$siteId"
    }

    object SubmissionSuccess : Screen("submission_success/{submissionId}") {
        fun createRoute(submissionId: String) = "submission_success/$submissionId"
    }

    object AddSite : Screen("add_site")

    // New: Edit site route
    object EditSite : Screen("edit_site/{siteId}") {
        fun createRoute(siteId: String) = "edit_site/$siteId"
    }
}