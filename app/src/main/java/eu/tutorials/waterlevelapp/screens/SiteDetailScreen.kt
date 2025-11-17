package eu.tutorials.waterlevelapp.screens


import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import android.Manifest
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import eu.tutorials.waterlevelapp.Screen
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.WaterReading
import eu.tutorials.waterlevelapp.viewmodel.SiteDetailViewModel
import java.text.SimpleDateFormat
import java.util.Locale


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteDetailScreen(
    navController: NavController,
    siteId: String,
    viewModel: SiteDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var showPermissionDialog by remember { mutableStateOf(false) }

    // Permission launcher
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        when {
            permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true -> {
                viewModel.requestLocationPermission()
            }
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true -> {
                viewModel.requestLocationPermission()
            }
            else -> {
                // Permission denied, show dialog
                showPermissionDialog = true
            }
        }
    }

    // Always reload site details when screen is shown
    LaunchedEffect(key1 = siteId) {
        viewModel.loadSiteDetails(siteId)
    }

    // Refresh site details when the screen resumes (avoid duplicate initial load)
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, siteId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.loadSiteDetails(siteId)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    // Check if location permission is needed
    LaunchedEffect(Unit) {
        if (!viewModel.hasLocationPermission(context)) {
            showPermissionDialog = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Site Details",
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
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        // Permission Dialog
        if (showPermissionDialog) {
            LocationPermissionDialog(
                onRequestPermission = {
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                    showPermissionDialog = false
                },
                onDismiss = {
                    showPermissionDialog = false
                }
            )
        }
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = Color(0xFF1FA3D0),
                    modifier = Modifier.size(48.dp)
                )
            }
        } else {
            state.site?.let { site ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .background(Color(0xFFF5F9FA))
                        .verticalScroll(rememberScrollState())
                ) {
                    // Hero Image Section
                    if (site.siteImageUrl.isNotEmpty()) {
                        AsyncImage(
                            model = site.siteImageUrl,
                            contentDescription = "Site Image",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .background(
                                    Color(0xFF1FA3D0).copy(alpha = 0.15f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.WaterDrop,
                                contentDescription = null,
                                modifier = Modifier.size(80.dp),
                                tint = Color(0xFF1FA3D0)
                            )
                        }
                    }

                    Column(modifier = Modifier.padding(16.dp)) {
                        // Header Card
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
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = site.name,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 22.sp,
                                        color = Color(0xFF1a1a1a)
                                    )

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Text(
                                        text = site.riverName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color(0xFF1FA3D0),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp
                                    )

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Text(
                                        text = "Site ID: ${site.id}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF666666),
                                        fontSize = 12.sp
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (state.isWithinGeofence)
                                                Color(0xFF4CAF50).copy(alpha = 0.15f)
                                            else
                                                Color(0xFFFF9800).copy(alpha = 0.15f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (state.isWithinGeofence)
                                            Icons.Default.CheckCircle
                                        else
                                            Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = if (state.isWithinGeofence)
                                            Color(0xFF4CAF50)
                                        else
                                            Color(0xFFFF9800),
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Warning Card
                        if (!state.isWithinGeofence) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .shadow(elevation = 4.dp, shape = RoundedCornerShape(14.dp)),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color(0xFFFFF3E0)
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = Color(0xFFFF9800),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "You must be within ${site.geofenceRadius.toInt()}m of this site to submit readings",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFE65100),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        // Site Information Card
                        val latText = site.location.latitude?.let { String.format(java.util.Locale.getDefault(), "%.6f", it) } ?: "—"
                        val lonText = site.location.longitude?.let { String.format(java.util.Locale.getDefault(), "%.6f", it) } ?: "—"
                        val createdDate = if (site.createdAt > 0) formatDateTime(site.createdAt) else "—"
                        val updatedDate = if (site.updatedAt > 0) formatDateTime(site.updatedAt) else "—"
                        val lastReadingDate = site.lastReadingTime?.let { formatDateTime(it) } ?: "—"
                        
                        InfoSection(
                            title = "Site Information",
                            items = listOf(
                                InfoItem("Site ID", site.id),
                                InfoItem("River Name", site.riverName),
                                InfoItem("Description", site.description.ifEmpty { "—" }),
                                InfoItem("Status", if (site.isActive) "Active" else "Inactive"),
                                InfoItem("Assigned Users", "${site.assignedUsers.size} personnel"),
                                InfoItem("Completed Today", if (site.isCompletedToday) "Yes" else "No"),
                                InfoItem("QR Code", if (site.qrCode.isNotEmpty()) "Available" else "Not generated"),
                                InfoItem("Created", createdDate),
                                InfoItem("Last Updated", updatedDate),
                                InfoItem("Last Reading", lastReadingDate)
                            )
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Site Image Section
                        if (site.siteImageUrl.isNotEmpty()) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .shadow(elevation = 6.dp, shape = RoundedCornerShape(16.dp)),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Text(
                                        text = "Site Image",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = Color(0xFF1a1a1a)
                                    )
                                    
                                    Spacer(modifier = Modifier.height(12.dp))
                                    
                                    AsyncImage(
                                        model = site.siteImageUrl,
                                        contentDescription = "Site Image",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(200.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        // Location Details Card
                        InfoSection(
                            title = "Location Details",
                            items = listOf(
                                InfoItem("Address", site.location.address.ifEmpty { "—" }),
                                InfoItem("Coordinates", "$latText, $lonText"),
                                InfoItem("Geofence Radius", "${site.geofenceRadius.toInt()} meters")
                            )
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        GeofenceMapSection(site = site, userLocation = state.userLocation)

                        Spacer(modifier = Modifier.height(16.dp))

                        if (site.supervisorName.isNotEmpty()) {
                            InfoSection(
                                title = "Site Supervisor",
                                items = listOf(
                                    InfoItem("Name", site.supervisorName),
                                    InfoItem("Phone", site.supervisorPhone.ifEmpty { "—" }),
                                    InfoItem("Contact Available", if (site.supervisorPhone.isNotEmpty()) "Yes" else "No")
                                )
                            )

                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        // Latest Reading Details (fallback to site's lastReading if readings list is empty)
                        val latestReading = state.readings.maxByOrNull { it.timestamp }
                            ?: site.lastReading
                        if (latestReading != null) {
                            val latestItems = listOf(
                                InfoItem("Recorded by", latestReading.userName.ifEmpty { "—" }),
                                InfoItem("Timestamp", formatDateTime(latestReading.timestamp)),
                                InfoItem("Water Level", "${latestReading.waterLevel} m"),
                                InfoItem("Method", latestReading.detectionMethod.ifEmpty { "—" }),
                                InfoItem("Confidence", latestReading.confidence?.let { "%.2f".format(it) } ?: "—"),
                                InfoItem("Flow", latestReading.flow ?: "—"),
                                InfoItem("Turbidity", latestReading.turbidity ?: "—"),
                                InfoItem("Temperature", latestReading.temperature?.let { "${it}°C" } ?: "—"),
                                InfoItem("Remarks", latestReading.remarks ?: "—"),
                                InfoItem("Notes", latestReading.notes ?: "—"),
                                InfoItem("Motion detected", latestReading.motionDetected?.let { if (it) "Yes" else "No" } ?: "—"),
                                InfoItem("Status", latestReading.syncStatus.displayName),
                                InfoItem("Verified", if (latestReading.isVerified) "Yes" else "No"),
                                InfoItem("Verified by", latestReading.verifiedBy ?: "—"),
                                InfoItem(
                                    "Location",
                                    if (latestReading.latitude != 0.0 || latestReading.longitude != 0.0)
                                        "${latestReading.latitude}, ${latestReading.longitude}"
                                    else
                                        "—"
                                ),
                                InfoItem(
                                    "Distance from site",
                                    if (latestReading.distanceFromSite > 0) "${"%.0f".format(latestReading.distanceFromSite)} m" else "—"
                                )
                            )
                            InfoSection(title = "Latest Reading", items = latestItems)
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        if (state.readings.isNotEmpty()) {
                            HistoricalReadingsSection(readings = state.readings, onReadingClick = { reading -> navController.navigate(Screen.ReadingDetail.createRoute(reading.id)) })

                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        ActionButtons(
                            isWithinGeofence = state.isWithinGeofence,
                            onStartReading = {
                                navController.navigate(Screen.WaterLevelEntry.createRoute(site.id))
                            },
                            onViewHistory = {
                                navController.navigate(Screen.History.createRoute(site.id))
                            },
                            onReportIssue = { /* TODO: Report issue */ }
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoSection(title: String, items: List<InfoItem>) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = 6.dp, shape = RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = Color(0xFF1a1a1a)
            )

            Spacer(modifier = Modifier.height(14.dp))

            items.forEachIndexed { index, item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF555555),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(0.4f)
                    )

                    Text(
                        text = item.value,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1a1a1a),
                        fontSize = 13.sp,
                        modifier = Modifier.weight(0.6f)
                    )
                }

                if (index < items.size - 1) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(
                        modifier = Modifier.fillMaxWidth(),
                        thickness = 1.dp,
                        color = Color(0xFFE8E8E8)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun GeofenceMapSection(
    site: MonitoringSite,
    userLocation: LatLng?
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = 6.dp, shape = RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column {
            Text(
                text = "Geofence Boundary",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = Color(0xFF1a1a1a),
                modifier = Modifier.padding(16.dp)
            )

            val lat = site.location.latitude
            val lon = site.location.longitude
            
            if (lat == null || lon == null) {
                // Handle missing coordinates
                Box(modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .background(Color.White)) {
                    Text(
                        text = "Site coordinates unavailable",
                        modifier = Modifier.align(Alignment.Center),
                        color = Color.Red
                    )
                }
                return@Card
            }
            
            val siteLocation = LatLng(lat, lon)
            val cameraPositionState = rememberCameraPositionState {
                position = CameraPosition.fromLatLngZoom(siteLocation, 15f)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
            ) {
                GoogleMap(
                    modifier = Modifier.fillMaxSize(),
                    cameraPositionState = cameraPositionState,
                    uiSettings = com.google.maps.android.compose.MapUiSettings(
                        zoomControlsEnabled = false
                    )
                ) {
                    Marker(
                        state = MarkerState(position = siteLocation),
                        title = site.name
                    )

                    Circle(
                        center = siteLocation,
                        radius = site.geofenceRadius,
                        fillColor = Color(0x3300BCD4),
                        strokeColor = Color(0xFF00BCD4),
                        strokeWidth = 2f
                    )

                    userLocation?.let {
                        Marker(
                            state = MarkerState(position = it),
                            title = "Your Location"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SupervisorSection(name: String, phone: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = 6.dp, shape = RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1FA3D0).copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = null,
                    tint = Color(0xFF1FA3D0),
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Site Supervisor",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF666666),
                    fontSize = 12.sp
                )
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1a1a1a),
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = phone,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF1FA3D0),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun HistoricalReadingsSection(readings: List<WaterReading>, onReadingClick: (WaterReading) -> Unit) {
    if (readings.isNotEmpty()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Historical Readings",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF0F4C5C)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                readings.forEach { reading ->
                    ReadingItem(reading = reading, onClick = onReadingClick)
                }
            }
        }
    }
}

@Composable
private fun ReadingItem(reading: WaterReading, onClick: (WaterReading) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFF5F9FA))
            .clickable { onClick(reading) }
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            if (reading.photoUrl.isNotEmpty()) {
                AsyncImage(
                    model = reading.photoUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatDateTime(reading.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF555555),
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "By: ${reading.userName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666666),
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Method: ${reading.detectionMethod}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666666),
                    fontSize = 12.sp
                )
                val extra = buildString {
                    reading.confidence?.let { append("Confidence: ${"%.2f".format(it)}  ") }
                    append("Status: ${reading.syncStatus.displayName}")
                    if (reading.isVerified) append("  • Verified")
                }
                if (extra.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = extra,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF777777),
                        fontSize = 12.sp
                    )
                }
                // Additional parameters
                reading.flow?.let {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Flow: $it",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF666666),
                        fontSize = 12.sp
                    )
                }
                reading.turbidity?.let {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Turbidity: $it",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF666666),
                        fontSize = 12.sp
                    )
                }
                reading.temperature?.let {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Temperature: ${it}°C",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF666666),
                        fontSize = 12.sp
                    )
                }
                reading.remarks?.let {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Remarks: $it",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF666666),
                        fontSize = 12.sp
                    )
                }
                reading.notes?.let {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Notes: $it",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF666666),
                        fontSize = 12.sp
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "${reading.waterLevel} m",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1FA3D0),
                fontSize = 16.sp
            )
            if (reading.distanceFromSite > 0) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${"%.0f".format(reading.distanceFromSite)} m away",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF888888),
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun ActionButtons(
    isWithinGeofence: Boolean,
    onStartReading: () -> Unit,
    onViewHistory: () -> Unit,
    onReportIssue: () -> Unit
) {
    Column {
        Button(
            onClick = onStartReading,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            enabled = isWithinGeofence,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF1FA3D0),
                disabledContainerColor = Color(0xFFCCCCCC)
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.WaterDrop, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (isWithinGeofence) "Start Reading" else "Move Closer to Site",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onViewHistory,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Color(0xFF1FA3D0)
                )
            ) {
                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("History", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }

            OutlinedButton(
                onClick = onReportIssue,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Color(0xFFE53935)
                )
            ) {
                Icon(Icons.Default.Report, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Report", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFFE53935))
            }
        }
    }
}

private data class InfoItem(val label: String, val value: String)

private fun formatDateTime(timestamp: Long?): String {
    if (timestamp == null || timestamp == 0L) return "N/A"
    val dateFormat = SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault())
    return dateFormat.format(java.util.Date(timestamp))
}

@Composable
private fun LocationPermissionDialog(
    onRequestPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Location Permission Required",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Color(0xFF1a1a1a)
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "This app needs location access to:",
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 14.sp,
                    color = Color(0xFF333333),
                    fontWeight = FontWeight.Medium
                )

                Text(
                    text = "• Show your current location on the map",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF555555),
                    fontSize = 13.sp
                )

                Text(
                    text = "• Verify you're within the site's geofence area",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF555555),
                    fontSize = 13.sp
                )

                Text(
                    text = "• Enable accurate water level monitoring",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF555555),
                    fontSize = 13.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1FA3D0)
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Allow Location Access", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    "Not Now",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color(0xFF1FA3D0)
                )
            }
        },
        icon = {
            Icon(
                imageVector = Icons.Default.LocationOff,
                contentDescription = null,
                tint = Color(0xFF1FA3D0),
                modifier = Modifier.size(48.dp)
            )
        }
    )
}