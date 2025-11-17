package eu.tutorials.waterlevelapp.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLocation
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import eu.tutorials.waterlevelapp.Screen
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.UserRole
import eu.tutorials.waterlevelapp.model.WaterReading
import eu.tutorials.waterlevelapp.viewmodel.HomeState
import eu.tutorials.waterlevelapp.viewmodel.HomeViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    navController: NavController,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val navBackStackEntry by navController.currentBackStackEntryAsState()

    LaunchedEffect(navBackStackEntry) {
        viewModel.loadDashboardData()
    }

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    LaunchedEffect(state.shouldNavigateToRegistration) {
        if (state.shouldNavigateToRegistration) {
            navController.navigate(Screen.Login.route) {
                popUpTo("home_screen") { inclusive = true }
            }
            viewModel.clearNavigationToRegistration()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.WaterDrop,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Dashboard",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            )
                            state.currentUser?.let {
                                Text(
                                    text = it.role.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (state.pendingSyncCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge {
                                    Text(state.pendingSyncCount.toString())
                                }
                            },
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = "Pending Sync",
                                tint = Color.White
                            )
                        }
                    }

                    IconButton(onClick = { navController.navigate(Screen.Profile.route) }) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Profile",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF1FA3D0),
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                modifier = Modifier.shadow(elevation = 8.dp)
            )
        },
        floatingActionButton = {
            if (state.currentUser?.role == UserRole.PUBLIC_USER) {
                FloatingActionButton(
                    onClick = { navController.navigate(Screen.SiteSelection.route) },
                    containerColor = Color(0xFF00BCD4),
                    contentColor = Color.White,
                    modifier = Modifier.shadow(elevation = 12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Upload Reading", modifier = Modifier.size(28.dp))
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color(0xFFF5F9FA))
        ) {
            if (state.isLoading && state.sites.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = Color(0xFF1FA3D0),
                        modifier = Modifier.size(48.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (state.currentUser == null) {
                        item {
                            RegistrationPromptCard(navController = navController)
                        }
                    }

                    item {
                        StatsSection(state)
                    }

                    if (state.currentUser == null) {
                        item {
                            SectionHeader(
                                title = "Sample Monitoring Sites",
                                subtitle = "Register to access your assigned sites",
                                icon = Icons.Default.LocationOn
                            )
                        }

                        items(state.sites) { site ->
                            PublicSiteCard(site = site, onClick = {
                                navController.navigate(Screen.SiteDetail.createRoute(site.id))
                            })
                        }

                        if (state.recentReadings.isNotEmpty()) {
                            item {
                                SectionHeader(
                                    title = "Sample Recent Readings",
                                    subtitle = "Register to see your submissions",
                                    icon = Icons.Default.Assessment
                                )
                            }

                            items(state.recentReadings) { reading ->
                                ReadingCard(reading = reading)
                            }
                        }
                    } else {
                        if (state.currentUser!!.role == UserRole.FIELD_PERSONNEL) {
                            item {
                                AssignedSitesHeader(
                                    title = "Assigned Sites",
                                    subtitle = "${state.stats.completedSites}/${state.stats.totalSites} completed today",
                                    onMapViewClick = {
                                        navController.navigate(Screen.AssignedSitesMap.route)
                                    }
                                )
                            }

                            items(state.sites) { site ->
                                SiteCard(site = site, onClick = {
                                    if (site.lastReading == null) {
                                        // Pending site - navigate to camera capture
                                        navController.navigate(Screen.CameraCapture.createRoute(site.id))
                                    } else {
                                        // Completed site - navigate to details
                                        navController.navigate(Screen.SiteDetail.createRoute(site.id))
                                    }
                                })
                            }
                        }

                        if (state.currentUser!!.role == UserRole.ADMIN) {
                            item {
                                AdminActions(navController)
                            }
                            item {
                                AdminSitesHeader(
                                    title = "All Monitoring Sites",
                                    subtitle = "Manage site assignments",
                                    onMapViewClick = {
                                        navController.navigate(Screen.AdminSitesMap.route)
                                    }
                                )
                            }

                            items(state.sites) { site ->
                                SiteCard(
                                    site = site,
                                    onClick = {
                                        navController.navigate(Screen.SiteDetail.createRoute(site.id))
                                    },
                                    isAdmin = true,
                                    onAssignClick = { siteId ->
                                        navController.navigate(Screen.SiteAssignment.createRoute(siteId))
                                    },
                                    onEditClick = { siteId ->
                                        navController.navigate(Screen.EditSite.createRoute(siteId))
                                    },
                                    onDeleteClick = { siteId ->
                                        viewModel.deleteSite(siteId)
                                    }
                                )
                            }
                        }

                        if (state.currentUser!!.role == UserRole.PUBLIC_USER) {
                            item {
                                SectionHeader(
                                    title = "Nearby Monitoring Sites",
                                    subtitle = "Within 50km radius",
                                    icon = Icons.Default.LocationOn
                                )
                            }

                            items(state.sites) { site ->
                                PublicSiteCard(site = site, onClick = {
                                    navController.navigate(Screen.SiteDetail.createRoute(site.id))
                                })
                            }
                        }

                        if (state.recentReadings.isNotEmpty()) {
                            item {
                                SectionHeader(
                                    title = "Recent Submissions",
                                    subtitle = "Last ${state.recentReadings.size} readings",
                                    icon = Icons.Default.Assessment
                                )
                            }

                            items(state.recentReadings) { reading: WaterReading ->
                                ReadingCard(reading = reading)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminActions(navController: NavController) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Admin Tools",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1a1a1a)
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(4.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1FA3D0).copy(alpha = 0.08f))
                        .clickable { navController.navigate(Screen.FieldPersonnelList.route) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1FA3D0).copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Group, contentDescription = null, tint = Color(0xFF1FA3D0))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Manage Field Personnel", fontWeight = FontWeight.SemiBold)
                        Text("View, search and manage workers", color = Color.Gray, fontSize = 12.sp)
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color(0xFFCCCCCC))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF4CAF50).copy(alpha = 0.08f))
                        .clickable { navController.navigate(Screen.AdminSiteAssignment.route) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF4CAF50).copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Assignment, contentDescription = null, tint = Color(0xFF4CAF50))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Assign Sites to Employees", fontWeight = FontWeight.SemiBold)
                        Text("Search and toggle site assignments", color = Color.Gray, fontSize = 12.sp)
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color(0xFFCCCCCC))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF00BCD4).copy(alpha = 0.08f))
                        .clickable { navController.navigate(Screen.AddSite.route) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00BCD4).copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AddLocation, contentDescription = null, tint = Color(0xFF00BCD4))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Add New Site", fontWeight = FontWeight.SemiBold)
                        Text("Create and configure monitoring site", color = Color.Gray, fontSize = 12.sp)
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color(0xFFCCCCCC))
                }
            }
        }
    }
}

@Composable
private fun StatsSection(state: HomeState) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Quick Stats",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = Color(0xFF1a1a1a),
            modifier = Modifier.padding(start = 4.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatCard(
                icon = Icons.Default.CheckCircle,
                label = "Today",
                value = state.stats.todayReadings.toString(),
                color = Color(0xFF4CAF50),
                modifier = Modifier.weight(1f)
            )

            StatCard(
                icon = Icons.Default.Assessment,
                label = "This Week",
                value = state.stats.weekReadings.toString(),
                color = Color(0xFF2196F3),
                modifier = Modifier.weight(1f)
            )

            StatCard(
                icon = Icons.Default.Warning,
                label = "Pending",
                value = state.stats.pendingReadings.toString(),
                color = Color(0xFFFF9800),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StatCard(
    icon: ImageVector,
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.shadow(elevation = 4.dp, shape = RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = Color(0xFF1a1a1a)
            )

            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF333333),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String,
    icon: ImageVector? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        icon?.let {
            Icon(
                imageVector = it,
                contentDescription = null,
                tint = Color(0xFF1FA3D0),
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Color(0xFF1a1a1a)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF555555),
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SiteCard(
    site: MonitoringSite,
    onClick: () -> Unit,
    isAdmin: Boolean = false,
    onAssignClick: ((String) -> Unit)? = null,
    onEditClick: ((String) -> Unit)? = null,
    onDeleteClick: ((String) -> Unit)? = null
) {
    if (isAdmin && (onEditClick != null || onDeleteClick != null)) {
        var showActions by remember { mutableStateOf(false) }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = {
                        if (!showActions) onClick()
                    },
                    onLongClick = { showActions = !showActions }
                )
                .shadow(elevation = 6.dp, shape = RoundedCornerShape(20.dp)),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .padding(18.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF1FA3D0).copy(alpha = 0.2f),
                                        Color(0xFF00BCD4).copy(alpha = 0.2f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = Color(0xFF1FA3D0),
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = site.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = Color(0xFF1a1a1a),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = site.location.address.ifEmpty { "No address" },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF444444),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${site.assignedUsers.size} personnel assigned",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF1FA3D0),
                                fontSize = 12.sp
                            )
                        }

                        site.lastReadingTime?.let {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Last: ${formatTime(it)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF666666),
                                fontSize = 12.sp
                            )
                        }
                    }

                    if (onAssignClick != null) {
                        IconButton(
                            onClick = { onAssignClick(site.id) },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1FA3D0).copy(alpha = 0.12f))
                        ) {
                            Icon(
                                Icons.Default.PersonAdd,
                                contentDescription = "Assign Personnel",
                                tint = Color(0xFF1FA3D0),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    if (site.lastReading != null) Color(0xFF4CAF50).copy(alpha = 0.12f)
                                    else Color(0xFFFF9800).copy(alpha = 0.12f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (site.lastReading != null) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (site.lastReading != null) Color(0xFF4CAF50) else Color(0xFFFF9800),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                // Show action buttons when long pressed
                if (showActions) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF5F5F5))
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        if (onEditClick != null) {
                            Button(
                                onClick = {
                                    onEditClick(site.id)
                                    showActions = false
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF1FA3D0)
                                ),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Edit",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Edit", fontSize = 13.sp)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        if (onDeleteClick != null) {
                            Button(
                                onClick = {
                                    onDeleteClick(site.id)
                                    showActions = false
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFFF5252)
                                ),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Delete", fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    } else {
        // Original non-swipeable card for non-admin or when actions not provided
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onClick
                )
                .shadow(elevation = 6.dp, shape = RoundedCornerShape(20.dp)),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(
                modifier = Modifier
                    .padding(18.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF1FA3D0).copy(alpha = 0.2f),
                                    Color(0xFF00BCD4).copy(alpha = 0.2f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = Color(0xFF1FA3D0),
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = site.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = Color(0xFF1a1a1a),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = site.location.address.ifEmpty { "No address" },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF444444),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (isAdmin) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${site.assignedUsers.size} personnel assigned",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF1FA3D0),
                            fontSize = 12.sp
                        )
                    }

                    site.lastReadingTime?.let {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Last: ${formatTime(it)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF666666),
                            fontSize = 12.sp
                        )
                    }
                }

                if (isAdmin && onAssignClick != null) {
                    IconButton(
                        onClick = { onAssignClick(site.id) },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1FA3D0).copy(alpha = 0.12f))
                    ) {
                        Icon(
                            Icons.Default.PersonAdd,
                            contentDescription = "Assign Personnel",
                            tint = Color(0xFF1FA3D0),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (site.lastReading != null) Color(0xFF4CAF50).copy(alpha = 0.12f)
                                else Color(0xFFFF9800).copy(alpha = 0.12f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (site.lastReading != null) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (site.lastReading != null) Color(0xFF4CAF50) else Color(0xFFFF9800),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PublicSiteCard(site: MonitoringSite, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            )
            .shadow(elevation = 6.dp, shape = RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1FA3D0).copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = Color(0xFF1FA3D0),
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = site.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color(0xFF1a1a1a),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = site.location.address.ifEmpty { "Location not available" },
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF444444),
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal
            )

            site.lastReading?.let { reading ->
                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1FA3D0).copy(alpha = 0.1f))
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Last Level:",
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 14.sp,
                            color = Color(0xFF333333),
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${reading.waterLevel} m",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1FA3D0),
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSitesHeader(
    title: String,
    subtitle: String,
    onMapViewClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Color(0xFF1a1a1a)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF555555),
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal
            )
        }

        Button(
            onClick = onMapViewClick,
            modifier = Modifier.height(36.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF1FA3D0)
            ),
            shape = RoundedCornerShape(18.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Map,
                contentDescription = "Map View",
                modifier = Modifier.size(16.dp),
                tint = Color.White
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Map View",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White
            )
        }
    }
}

@Composable
private fun ReadingCard(reading: WaterReading) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = 6.dp, shape = RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(18.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF00BCD4).copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.WaterDrop,
                    contentDescription = null,
                    tint = Color(0xFF00BCD4),
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = reading.siteName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color(0xFF1a1a1a),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Reading: ${reading.waterLevel} cm",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF1FA3D0),
                    fontSize = 14.sp
                )
                Text(
                    text = "On ${reading.timestamp.toFormattedDateString()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666666),
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (reading.isSynced) Color(0xFF4CAF50).copy(alpha = 0.12f)
                        else Color(0xFFFF9800).copy(alpha = 0.12f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (reading.isSynced) Icons.Default.CheckCircle else Icons.Default.CloudOff,
                    contentDescription = if (reading.isSynced) "Synced" else "Pending Sync",
                    tint = if (reading.isSynced) Color(0xFF4CAF50) else Color(0xFFFF9800),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

fun Long.toFormattedDateString(): String {
    val date = Date(this)
    val sdf = SimpleDateFormat("MMM dd, yyyy, hh:mm a", Locale.getDefault())
    return sdf.format(date)
}

private fun formatTime(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

@Composable
private fun RegistrationPromptCard(navController: NavController) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = 8.dp, shape = RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF1FA3D0)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(28.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(70.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Login,
                    contentDescription = "Login",
                    modifier = Modifier.size(38.dp),
                    tint = Color.White
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Welcome to Water Level Monitor",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                fontSize = 20.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Register or login to access your assigned monitoring sites and submit water level readings.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.95f),
                modifier = Modifier.fillMaxWidth(),
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal
            )

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = { navController.navigate(Screen.Login.route) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Login,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = Color(0xFF1FA3D0)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    "Login / Register",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1FA3D0),
                    fontSize = 15.sp
                )
            }
        }
    }
}

@Composable
private fun AssignedSitesHeader(
    title: String,
    subtitle: String,
    onMapViewClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Color(0xFF1a1a1a)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF555555),
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal
            )
        }

        Button(
            onClick = onMapViewClick,
            modifier = Modifier.height(36.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF1FA3D0)
            ),
            shape = RoundedCornerShape(18.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Map,
                contentDescription = "Map View",
                modifier = Modifier.size(16.dp),
                tint = Color.White
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Map",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White
            )
        }
    }
}