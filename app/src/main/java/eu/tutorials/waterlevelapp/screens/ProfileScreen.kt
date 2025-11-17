package eu.tutorials.waterlevelapp.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import eu.tutorials.waterlevelapp.Screen
import eu.tutorials.waterlevelapp.model.UserRole
import eu.tutorials.waterlevelapp.viewmodel.ProfileViewModel
import android.content.Intent
import android.net.Uri
import android.content.ActivityNotFoundException

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    navController: NavController,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    var showLogoutDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.loadUserProfile()
    }

    LaunchedEffect(state.shouldNavigateToLogin) {
        if (state.shouldNavigateToLogin) {
            navController.navigate(Screen.Login.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Profile",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF1FA3D0),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                modifier = Modifier.shadow(elevation = 8.dp)
            )
        }
    ) { padding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFF3F4F6))
                    .verticalScroll(rememberScrollState())
                    .padding(padding)
            ) {
                val user = state.user
                if (user != null) {
                    ProfileHeader(
                        name = user.name,
                        phoneNumber = user.phoneNumber,
                        role = user.role,
                        employeeId = user.employeeId,
                        onEditClick = {
                            navController.navigate(Screen.EditProfile.route)
                        }
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    if (user.role == UserRole.FIELD_PERSONNEL) {
                        StatsCard(
                            todayReadings = state.stats.todayReadings,
                            totalReadings = state.stats.monthReadings,
                            assignedSites = user.assignedSites.size
                        )

                        Spacer(modifier = Modifier.height(20.dp))
                    }

                    if (user.role == UserRole.ADMIN) {
                        Spacer(modifier = Modifier.height(20.dp))

                        MenuSection(
                            title = "Management",
                            items = listOf(
                                MenuItem(
                                    icon = Icons.Default.Map,
                                    title = "Site Assignment Map",
                                    subtitle = "View and assign sites on map",
                                    onClick = { navController.navigate(Screen.AdminSitesMap.route) }
                                ),
                                MenuItem(
                                    icon = Icons.AutoMirrored.Filled.Assignment,
                                    title = "All Site Assignments",
                                    subtitle = "View detailed assignments",
                                    onClick = { navController.navigate(Screen.AllAssignments.route) }
                                ),
                                MenuItem(
                                    icon = Icons.Default.Group,
                                    title = "Field Personnel",
                                    subtitle = "Manage field workers",
                                    onClick = { navController.navigate(Screen.FieldPersonnelList.route) }
                                )
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    MenuSection(
                        title = "Account",
                        items = listOf(
                            MenuItem(
                                icon = Icons.Default.History,
                                title = "History & Logs",
                                subtitle = "Browse readings with filters & export",
                                onClick = { navController.navigate(Screen.History.createRoute()) }
                            ),
                            MenuItem(
                                icon = Icons.Default.History,
                                title = "My Readings",
                                subtitle = "View your submission history",
                                onClick = { navController.navigate(Screen.History.createRoute(onlyMine = true)) }
                            ),
                            MenuItem(
                                icon = Icons.Default.Notifications,
                                title = "Notifications",
                                subtitle = "Manage notification settings",
                                onClick = { navController.navigate(Screen.Notifications.route) }
                            ),
                            MenuItem(
                                icon = Icons.Default.Settings,
                                title = "Settings",
                                subtitle = "App preferences",
                                onClick = { navController.navigate(Screen.Settings.route) }
                            )
                        )
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    MenuSection(
                        title = "Support",
                        items = listOf(
                            MenuItem(
                                icon = Icons.Default.Info,
                                title = "About",
                                subtitle = "App version and info",
                                onClick = { navController.navigate(Screen.About.route) }
                            ),
                            MenuItem(
                                icon = Icons.Default.Share,
                                title = "Share App",
                                subtitle = "Invite others to use the app",
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "WaterLevel App")
                                        val playStoreUrl = "https://play.google.com/store/apps/details?id=${context.packageName}"
                                        putExtra(Intent.EXTRA_TEXT, "Check out WaterLevel App: $playStoreUrl")
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share via"))
                                }
                            ),
                            MenuItem(
                                icon = Icons.Default.Star,
                                title = "Rate Us",
                                subtitle = "Rate on Play Store",
                                onClick = {
                                    val uri = Uri.parse("market://details?id=${context.packageName}")
                                    val goToMarket = Intent(Intent.ACTION_VIEW, uri).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY or Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                                    }
                                    try {
                                        context.startActivity(goToMarket)
                                    } catch (e: ActivityNotFoundException) {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}")))
                                    }
                                }
                            )
                        )
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    MenuSection(
                        title = "Security",
                        items = listOf(
                            MenuItem(
                                icon = Icons.Default.Shield,
                                title = "Privacy Policy",
                                subtitle = "How we protect your data",
                                onClick = { /* TODO: Privacy policy */ }
                            ),
                            MenuItem(
                                icon = Icons.AutoMirrored.Filled.Logout,
                                title = "Logout",
                                subtitle = "Sign out of your account",
                                onClick = { showLogoutDialog = true },
                                isDestructive = true
                            )
                        )
                    )

                    Spacer(modifier = Modifier.height(32.dp))

                    Text(
                        text = "Version 1.0.0",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF999999),
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = {
                Text(
                    "Logout",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1a1a1a)
                )
            },
            text = {
                Text(
                    "Are you sure you want to logout?",
                    fontSize = 14.sp,
                    color = Color(0xFF555555)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        viewModel.logout()
                    }
                ) {
                    Text(
                        "Logout",
                        color = Color(0xFFE53935),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(
                        "Cancel",
                        color = Color(0xFF1FA3D0),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }
}

@Composable
private fun ProfileHeader(
    name: String,
    phoneNumber: String,
    role: UserRole,
    employeeId: String?,
    onEditClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .shadow(elevation = 8.dp, shape = RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(CircleShape)
                    .background(
                        Color(0xFF1FA3D0).copy(alpha = 0.15f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    modifier = Modifier.size(54.dp),
                    tint = Color(0xFF1FA3D0)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = name,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = Color(0xFF1a1a1a)
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = phoneNumber,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF555555),
                fontSize = 14.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1FA3D0))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = role.displayName,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }

            employeeId?.let {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Employee ID: $it",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666666),
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onEditClick)
                    .background(Color(0xFF1FA3D0).copy(alpha = 0.1f))
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = Color(0xFF1FA3D0)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Edit Profile",
                    color = Color(0xFF1FA3D0),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
private fun StatsCard(
    todayReadings: Int,
    totalReadings: Int,
    assignedSites: Int
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .shadow(elevation = 6.dp, shape = RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            StatItem(
                label = "Today",
                value = todayReadings.toString(),
                color = Color(0xFF4CAF50)
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(50.dp)
                    .background(Color(0xFFE0E0E0))
            )
            StatItem(
                label = "Total",
                value = totalReadings.toString(),
                color = Color(0xFF2196F3)
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(50.dp)
                    .background(Color(0xFFE0E0E0))
            )
            StatItem(
                label = "Sites",
                value = assignedSites.toString(),
                color = Color(0xFF1FA3D0)
            )
        }
    }
}

@Composable
private fun StatItem(
    label: String,
    value: String,
    color: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            color = color
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF666666),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun MenuSection(
    title: String,
    items: List<MenuItem>
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1a1a1a),
            fontSize = 14.sp,
            modifier = Modifier.padding(bottom = 12.dp, start = 4.dp)
        )

        Card(
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.shadow(elevation = 6.dp, shape = RoundedCornerShape(16.dp))
        ) {
            Column {
                items.forEachIndexed { index, item ->
                    MenuItemRow(item)
                    if (index < items.size - 1) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 1.dp,
                            color = Color(0xFFE8E8E8)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuItemRow(item: MenuItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = item.onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(
                    if (item.isDestructive)
                        Color(0xFFE53935).copy(alpha = 0.12f)
                    else
                        Color(0xFF1FA3D0).copy(alpha = 0.12f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = if (item.isDestructive)
                    Color(0xFFE53935)
                else
                    Color(0xFF1FA3D0),
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = if (item.isDestructive)
                    Color(0xFFE53935)
                else
                    Color(0xFF1a1a1a),
                fontSize = 15.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF666666),
                fontSize = 13.sp
            )
        }

        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = Color(0xFFCCCCCC),
            modifier = Modifier.size(22.dp)
        )
    }
}

private data class MenuItem(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit,
    val isDestructive: Boolean = false
)