package eu.tutorials.waterlevelapp.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import eu.tutorials.waterlevelapp.Screen
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.User
import eu.tutorials.waterlevelapp.viewmodel.AdminSitesMapViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminSitesMapScreen(
    navController: NavController,
    viewModel: AdminSitesMapViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedSite by remember { mutableStateOf<MonitoringSite?>(null) }
    var showAssignmentDialog by remember { mutableStateOf(false) }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasLocationPermission = isGranted
        if (isGranted) {
            viewModel.getCurrentLocation()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadAllSites()
        if (hasLocationPermission) {
            viewModel.getCurrentLocation()
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    LaunchedEffect(state.successMessage) {
        state.successMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Site Management Map",
                        color = Color.White,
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
                actions = {
                    IconButton(onClick = { viewModel.loadAllSites() }) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Refresh",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF1FA3D0)
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            AdminMapView(
                sites = state.sites,
                userLocation = state.userLocation,
                selectedSite = selectedSite,
                onSiteClick = { site ->
                    selectedSite = site
                    viewModel.loadSitePersonnel(site.id)
                    showAssignmentDialog = true
                },
                modifier = Modifier.fillMaxSize()
            )

            // Loading indicator
            if (state.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(48.dp)
                    )
                }
            }

            // Map legend
            Card(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White.copy(alpha = 0.95f)
                ),
                elevation = CardDefaults.cardElevation(8.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        "Legend",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    LegendItem(
                        color = Color(0xFF4CAF50),
                        text = "Assigned (${state.sites.count { it.assignedUsers.isNotEmpty() }})"
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LegendItem(
                        color = Color(0xFFFF9800),
                        text = "Unassigned (${state.sites.count { it.assignedUsers.isEmpty() }})"
                    )
                }
            }

            // Stats card at bottom
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(8.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatItem(
                        label = "Total Sites",
                        value = state.sites.size.toString(),
                        icon = Icons.Default.LocationOn,
                        color = Color(0xFF1FA3D0)
                    )

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(50.dp)
                            .background(Color(0xFFE0E0E0))
                    )

                    StatItem(
                        label = "Assigned",
                        value = state.sites.count { it.assignedUsers.isNotEmpty() }.toString(),
                        icon = Icons.Default.CheckCircle,
                        color = Color(0xFF4CAF50)
                    )

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(50.dp)
                            .background(Color(0xFFE0E0E0))
                    )

                    StatItem(
                        label = "Personnel",
                        value = state.fieldPersonnel.size.toString(),
                        icon = Icons.Default.Person,
                        color = Color(0xFF2196F3)
                    )
                }
            }
        }
    }

    // Assignment Dialog
    if (showAssignmentDialog && selectedSite != null) {
        SiteAssignmentDialog(
            site = selectedSite!!,
            assignedUsers = state.assignedUsers,
            availablePersonnel = state.fieldPersonnel.filter { personnel ->
                !state.assignedUsers.any { it.uid == personnel.uid }
            },
            isLoading = state.isLoading,
            onAssign = { userId ->
                viewModel.assignUserToSite(selectedSite!!.id, userId)
            },
            onUnassign = { userId ->
                viewModel.unassignUserFromSite(selectedSite!!.id, userId)
            },
            onEdit = {
                val id = selectedSite!!.id
                showAssignmentDialog = false
                navController.navigate(Screen.EditSite.createRoute(id))
            },
            onDelete = {
                val id = selectedSite!!.id
                showAssignmentDialog = false
                selectedSite = null
                viewModel.deleteSite(id)
            },
            onDismiss = {
                showAssignmentDialog = false
                selectedSite = null
            }
        )
    }
}

@Composable
private fun AdminMapView(
    sites: List<MonitoringSite>,
    userLocation: LatLng?,
    selectedSite: MonitoringSite?,
    onSiteClick: (MonitoringSite) -> Unit,
    modifier: Modifier = Modifier
) {
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(
            userLocation ?: LatLng(30.3398, 76.3869),
            12f
        )
    }

    LaunchedEffect(userLocation) {
        userLocation?.let {
            cameraPositionState.position = CameraPosition.fromLatLngZoom(it, 12f)
        }
    }

    GoogleMap(
        modifier = modifier,
        cameraPositionState = cameraPositionState,
        properties = MapProperties(
            isMyLocationEnabled = userLocation != null,
            mapType = MapType.NORMAL
        ),
        uiSettings = MapUiSettings(
            zoomControlsEnabled = true,
            myLocationButtonEnabled = true
        )
    ) {
        // Site markers
        sites.forEach { site ->
            val lat = site.location.latitude
            val lon = site.location.longitude
            if (lat == null || lon == null) {
                // Skip sites with missing coordinates
                return@forEach
            }
            val sitePosition = LatLng(lat, lon)
            val isAssigned = site.assignedUsers.isNotEmpty()
            val isSelected = selectedSite?.id == site.id

            Marker(
                state = MarkerState(position = sitePosition),
                title = site.name,
                snippet = "${site.assignedUsers.size} personnel assigned",
                icon = BitmapDescriptorFactory.defaultMarker(
                    when {
                        isSelected -> BitmapDescriptorFactory.HUE_AZURE
                        isAssigned -> BitmapDescriptorFactory.HUE_GREEN
                        else -> BitmapDescriptorFactory.HUE_ORANGE
                    }
                ),
                onClick = {
                    onSiteClick(site)
                    true
                }
            )

            // Geofence circle
            Circle(
                center = sitePosition,
                radius = site.geofenceRadius,
                fillColor = if (isAssigned)
                    Color(0xFF4CAF50).copy(alpha = 0.15f)
                else
                    Color(0xFFFF9800).copy(alpha = 0.15f),
                strokeColor = if (isAssigned)
                    Color(0xFF4CAF50)
                else
                    Color(0xFFFF9800),
                strokeWidth = 2f
            )
        }
    }
}

@Composable
private fun SiteAssignmentDialog(
    site: MonitoringSite,
    assignedUsers: List<User>,
    availablePersonnel: List<User>,
    isLoading: Boolean,
    onAssign: (String) -> Unit,
    onUnassign: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1FA3D0))
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = site.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = site.riverName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }

                        Row {
                            IconButton(onClick = onEdit) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Edit Site",
                                    tint = Color.White
                                )
                            }
                            IconButton(onClick = onDelete) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete Site",
                                    tint = Color.White
                                )
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Close",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color(0xFF1FA3D0))
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Currently Assigned Section
                        if (assignedUsers.isNotEmpty()) {
                            item {
                                Text(
                                    "Currently Assigned (${assignedUsers.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF4CAF50),
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                            }

                            items(assignedUsers) { user ->
                                DialogUserCard(
                                    user = user,
                                    isAssigned = true,
                                    onAction = { onUnassign(user.uid) }
                                )
                            }
                        }

                        // Available Personnel Section
                        if (availablePersonnel.isNotEmpty()) {
                            item {
                                Text(
                                    "Available Personnel (${availablePersonnel.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = if (assignedUsers.isNotEmpty()) 8.dp else 0.dp, bottom = 8.dp)
                                )
                            }

                            items(availablePersonnel) { user ->
                                DialogUserCard(
                                    user = user,
                                    isAssigned = false,
                                    onAction = { onAssign(user.uid) }
                                )
                            }
                        }

                        if (assignedUsers.isEmpty() && availablePersonnel.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "No personnel available",
                                        color = Color.Gray
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogUserCard(
    user: User,
    isAssigned: Boolean,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isAssigned)
                Color(0xFF4CAF50).copy(alpha = 0.1f)
            else
                Color(0xFF1FA3D0).copy(alpha = 0.05f)
        ),
        elevation = CardDefaults.cardElevation(2.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onAction)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (isAssigned)
                            Color(0xFF4CAF50).copy(alpha = 0.2f)
                        else
                            Color(0xFF1FA3D0).copy(alpha = 0.15f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    tint = if (isAssigned) Color(0xFF4CAF50) else Color(0xFF1FA3D0),
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = user.phoneNumber,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    fontSize = 12.sp
                )
                user.employeeId?.let {
                    Text(
                        text = "ID: $it",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                }
            }

            Icon(
                imageVector = if (isAssigned) Icons.Default.Close else Icons.Default.Add,
                contentDescription = if (isAssigned) "Unassign" else "Assign",
                tint = if (isAssigned) Color(0xFFE53935) else Color(0xFF4CAF50),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun StatItem(
    label: String,
    value: String,
    icon: ImageVector,
    color: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = color,
            fontSize = 20.sp
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color.Gray,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun LegendItem(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 11.sp
        )
    }
}