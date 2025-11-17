package eu.tutorials.waterlevelapp

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dagger.hilt.android.AndroidEntryPoint
import eu.tutorials.waterlevelapp.screens.AboutScreen
import eu.tutorials.waterlevelapp.screens.AddSiteScreen
import eu.tutorials.waterlevelapp.screens.AdminSiteAssignmentScreen
import eu.tutorials.waterlevelapp.screens.AdminSitesMapScreen
import eu.tutorials.waterlevelapp.screens.AllAssignmentsScreen
import eu.tutorials.waterlevelapp.screens.AssignedSitesMapScreen
import eu.tutorials.waterlevelapp.screens.CameraCaptureScreen
import eu.tutorials.waterlevelapp.screens.EditProfileScreen
import eu.tutorials.waterlevelapp.screens.EditSiteScreen
import eu.tutorials.waterlevelapp.screens.GeofenceValidationScreen
import eu.tutorials.waterlevelapp.screens.HomeScreen
import eu.tutorials.waterlevelapp.screens.ImagePreviewScreen
import eu.tutorials.waterlevelapp.screens.LocationMapScreen
import eu.tutorials.waterlevelapp.screens.LoginScreen
import eu.tutorials.waterlevelapp.screens.MyReadingsScreen
import eu.tutorials.waterlevelapp.screens.NotificationsScreen
import eu.tutorials.waterlevelapp.screens.OtpVerificationScreen
import eu.tutorials.waterlevelapp.screens.ProfileScreen
import eu.tutorials.waterlevelapp.screens.RegistrationScreen
import eu.tutorials.waterlevelapp.screens.SettingsScreen
import eu.tutorials.waterlevelapp.screens.SiteAssignmentScreen
import eu.tutorials.waterlevelapp.screens.SiteDetailScreen
import eu.tutorials.waterlevelapp.screens.SiteSelectionScreen
import eu.tutorials.waterlevelapp.screens.SplashScreen
import eu.tutorials.waterlevelapp.screens.SubmissionReviewScreen
import eu.tutorials.waterlevelapp.screens.SubmissionSuccessScreen
import eu.tutorials.waterlevelapp.screens.WaterLevelEntryScreen
import eu.tutorials.waterlevelapp.ui.theme.WaterLevelAppTheme
import eu.tutorials.waterlevelapp.screens.HistoryScreen
import eu.tutorials.waterlevelapp.screens.ReadingDetailScreen
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @RequiresApi(Build.VERSION_CODES.S)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color(0xFF1FA3D0).toArgb()
        window.navigationBarColor = Color(0xFF1FA3D0).toArgb()

        // Install splash screen and configure it
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { false }

        setContent {
            WaterLevelAppTheme {
                NavigationGraph()
            }
        }
    }
}

@Composable
fun NavigationGraph() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Screen.Splash.route
    ) {
        composable(Screen.Splash.route) {
            SplashScreen(navController = navController)
        }

        composable(Screen.Login.route) {
            LoginScreen(navController = navController)
        }

        composable(
            route = Screen.OtpVerification.route,
            arguments = listOf(
                navArgument("phoneNumber") { type = NavType.StringType },
                navArgument("verificationId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val phoneNumber = backStackEntry.arguments?.getString("phoneNumber") ?: ""
            val verificationId = backStackEntry.arguments?.getString("verificationId") ?: ""
            OtpVerificationScreen(
                navController = navController,
                phoneNumber = phoneNumber,
                verificationId = verificationId
            )
        }

        composable(
            route = Screen.Registration.route,
            arguments = listOf(
                navArgument("phoneNumber") { type = NavType.StringType },
                navArgument("uid") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val phoneNumber = backStackEntry.arguments?.getString("phoneNumber") ?: ""
            val uid = backStackEntry.arguments?.getString("uid") ?: ""
            RegistrationScreen(
                navController = navController,
                phoneNumber = phoneNumber,
                uid = uid
            )
        }

        composable("home_screen") {
            HomeScreen(
                navController = navController
            )
        }

        composable(route = Screen.SiteSelection.route) {
            SiteSelectionScreen(navController = navController)
        }

        composable(
            route = Screen.SiteDetail.route,
            arguments = listOf(
                navArgument("siteId") {
                    type = NavType.StringType
                    nullable = false
                }
            )
        ) { backStackEntry ->
            val siteId = backStackEntry.arguments?.getString("siteId") ?: ""
            SiteDetailScreen(
                navController = navController,
                siteId = siteId
            )
        }

        composable(
            route = Screen.LocationMap.route,
            arguments = listOf(
                navArgument("siteId") {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val siteId = backStackEntry.arguments?.getString("siteId") ?: ""
            LocationMapScreen(
                navController = navController,
                siteId = siteId
            )
        }

        composable(
            route = Screen.WaterLevelEntry.route,
            arguments = listOf(
                navArgument("siteId") {
                    type = NavType.StringType
                    nullable = false
                }
            )
        ) { backStackEntry ->
            val siteId = backStackEntry.arguments?.getString("siteId") ?: ""
            WaterLevelEntryScreen(
                navController = navController,
                siteId = siteId
            )
        }

        composable(
            route = Screen.GeofenceValidation.route,
            arguments = listOf(
                navArgument("siteId") {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val siteId = backStackEntry.arguments?.getString("siteId") ?: ""
            GeofenceValidationScreen(
                navController = navController,
                siteId = siteId
            )
        }

        composable(route = Screen.Profile.route) {
            ProfileScreen(navController = navController)
        }

        composable(route = Screen.EditProfile.route) {
            EditProfileScreen(navController = navController)
        }

        composable(Screen.Settings.route) {
            SettingsScreen(navController = navController)
        }

        composable(Screen.Notifications.route) {
            NotificationsScreen(navController = navController)
        }

        composable(Screen.MyReadings.route) {
            MyReadingsScreen(navController = navController)
        }

        // History screen with optional siteId and onlyMine flag
        composable(
            route = Screen.History.route,
            arguments = listOf(
                navArgument("siteId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument("onlyMine") {
                    type = NavType.BoolType
                    defaultValue = false
                }
            )
        ) { backStackEntry ->
            val siteId = backStackEntry.arguments?.getString("siteId")
            val onlyMine = backStackEntry.arguments?.getBoolean("onlyMine") ?: false
            HistoryScreen(
                navController = navController,
                siteId = siteId,
                onlyMine = onlyMine
            )
        }

        composable(
            route = Screen.ReadingDetail.route,
            arguments = listOf(
                navArgument("readingId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val readingId = backStackEntry.arguments?.getString("readingId") ?: ""
            ReadingDetailScreen(
                navController = navController,
                readingId = readingId
            )
        }

        composable(Screen.About.route) {
            AboutScreen(navController = navController)
        }

        composable(
            route = Screen.CameraCapture.route,
            arguments = listOf(
                navArgument("siteId") {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val siteId = backStackEntry.arguments?.getString("siteId") ?: ""
            CameraCaptureScreen(
                navController = navController,
                siteId = siteId
            )
        }

        composable(
            route = Screen.ImagePreview.route,
            arguments = listOf(
                navArgument("siteId") {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val siteId = backStackEntry.arguments?.getString("siteId") ?: ""
            ImagePreviewScreen(
                navController = navController,
                siteId = siteId
            )
        }

        composable(Screen.AssignedSitesMap.route) {
            AssignedSitesMapScreen(navController = navController)
        }

        composable(
            route = Screen.SiteAssignment.route,
            arguments = listOf(
                navArgument("siteId") {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val siteId = backStackEntry.arguments?.getString("siteId") ?: ""
            SiteAssignmentScreen(
                navController = navController,
                siteId = siteId
            )
        }

        composable(Screen.AdminSitesMap.route) {
            AdminSitesMapScreen(navController = navController)
        }

        composable(Screen.AdminSiteAssignment.route) {
            AdminSiteAssignmentScreen(navController = navController)
        }

        composable(Screen.FieldPersonnelList.route) {
            eu.tutorials.waterlevelapp.screens.FieldPersonnelListScreen(navController = navController)
        }

        composable(Screen.AllAssignments.route) {
            AllAssignmentsScreen(navController = navController)
        }

        composable(
            route = Screen.SubmissionReview.route,
            arguments = listOf(
                navArgument("siteId") {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val siteId = backStackEntry.arguments?.getString("siteId") ?: ""
            SubmissionReviewScreen(
                navController = navController,
                siteId = siteId
            )
        }

        composable(
            route = Screen.SubmissionSuccess.route,
            arguments = listOf(
                navArgument("submissionId") {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val submissionId = backStackEntry.arguments?.getString("submissionId") ?: ""
            SubmissionSuccessScreen(
                navController = navController,
                submissionId = submissionId
            )
        }
        composable(Screen.AddSite.route) {
            AddSiteScreen(onSiteAdded = { navController.popBackStack() })
        }

        // New: Edit site screen
        composable(
            route = Screen.EditSite.route,
            arguments = listOf(
                navArgument("siteId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val siteId = backStackEntry.arguments?.getString("siteId") ?: ""
            EditSiteScreen(
                navController = navController,
                siteId = siteId
            )
        }
    }
}