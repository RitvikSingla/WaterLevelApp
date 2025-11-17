package eu.tutorials.waterlevelapp.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.location.Location
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import eu.tutorials.waterlevelapp.Screen
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.viewmodel.GeofenceState
import eu.tutorials.waterlevelapp.viewmodel.GeofenceViewModel

enum class ValidationStatus {
    CHECKING,
    INSIDE_GEOFENCE,
    OUTSIDE_GEOFENCE,
    GPS_DISABLED,
    PERMISSION_DENIED
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeofenceValidationScreen(
    navController: NavController,
    siteId: String,
    viewModel: GeofenceViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    var permissionsGranted by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineLocationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseLocationGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

        if (fineLocationGranted || coarseLocationGranted) {
            permissionsGranted = true
            viewModel.startLocationUpdates()
        } else {
            viewModel.onPermissionDenied()
        }
    }

    // Check if permissions are already granted
    LaunchedEffect(Unit) {
        val hasFineLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val hasCoarseLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        permissionsGranted = hasFineLocation || hasCoarseLocation
    }

    LaunchedEffect(siteId) {
        viewModel.loadSite(siteId)
    }

    // Wait for site to load before starting location updates
    LaunchedEffect(state.site, permissionsGranted) {
        if (state.site != null && permissionsGranted) {
            viewModel.startLocationUpdates()
        }
    }

    LaunchedEffect(permissionsGranted) {
        if (permissionsGranted) {
            viewModel.startLocationUpdates()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Location Verification",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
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
                    containerColor = Color(0xFF1FA3D0)
                ),
                modifier = Modifier.shadow(elevation = 8.dp)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color(0xFFF5F9FA))
        ) {
            state.site?.let { site ->
                GeofenceMapView(
                    site = site,
                    userLocation = state.userLocation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }

            GeofenceStatusCard(
                state = state,
                onRefresh = {
                    if (permissionsGranted) {
                        viewModel.refreshLocation()
                    } else {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                },
                onProceed = {
                    navController.navigate(Screen.WaterLevelEntry.createRoute(siteId))
                },
                onRequestOverride = { viewModel.requestOverride() }
            )
        }
    }
}

@Composable
private fun GeofenceMapView(
    site: MonitoringSite,
    userLocation: Location?,
    modifier: Modifier = Modifier
) {
    val lat = site.location.latitude
    val lon = site.location.longitude
    
    if (lat == null || lon == null) {
        // Handle missing coordinates
        Box(modifier = modifier.background(Color.White)) {
            Text(
                text = "Site coordinates unavailable",
                modifier = Modifier.align(Alignment.Center),
                color = Color.Red
            )
        }
        return
    }
    
    val siteLocation = LatLng(lat, lon)
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(siteLocation, 16f)
    }

    LaunchedEffect(userLocation) {
        userLocation?.let {
            val userLatLng = LatLng(it.latitude, it.longitude)
            cameraPositionState.position = CameraPosition.fromLatLngZoom(userLatLng, 17f)
        }
    }

    Box(modifier = modifier.background(Color.White)) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = MapProperties(isMyLocationEnabled = false),
            uiSettings = MapUiSettings(
                zoomControlsEnabled = false,
                myLocationButtonEnabled = false
            )
        ) {
            Marker(
                state = MarkerState(position = siteLocation),
                title = site.name,
                icon = com.google.android.gms.maps.model.BitmapDescriptorFactory.defaultMarker(
                    com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_BLUE
                )
            )

            Circle(
                center = siteLocation,
                radius = site.geofenceRadius,
                fillColor = Color(0x2200BCD4),
                strokeColor = Color(0xFF00BCD4),
                strokeWidth = 3f
            )

            userLocation?.let {
                val userLatLng = LatLng(it.latitude, it.longitude)
                Marker(
                    state = MarkerState(position = userLatLng),
                    title = "Your Location",
                    icon = com.google.android.gms.maps.model.BitmapDescriptorFactory.defaultMarker(
                        com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_GREEN
                    )
                )

                Circle(
                    center = userLatLng,
                    radius = it.accuracy.toDouble(),
                    fillColor = Color(0x2200FF00),
                    strokeColor = Color(0xFF00FF00),
                    strokeWidth = 1f
                )
            }
        }

        Card(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .shadow(elevation = 6.dp, shape = RoundedCornerShape(12.dp)),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color.White
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                LegendItem(color = Color(0xFF00BCD4), text = "Geofence Area")
                Spacer(modifier = Modifier.height(8.dp))
                LegendItem(color = Color(0xFF2196F3), text = "Site Location")
                Spacer(modifier = Modifier.height(8.dp))
                LegendItem(color = Color(0xFF4CAF50), text = "Your Location")
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 12.sp,
            color = Color(0xFF333333),
            fontWeight = FontWeight.Medium
        )
    }
}

@SuppressLint("DefaultLocale")
@Composable
private fun GeofenceStatusCard(
    state: GeofenceState,
    onRefresh: () -> Unit,
    onProceed: () -> Unit,
    onRequestOverride: () -> Unit
) {
    val context = LocalContext.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = 8.dp, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            StatusIndicator(status = state.validationStatus)

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = when (state.validationStatus) {
                    ValidationStatus.INSIDE_GEOFENCE -> "Inside Geofence"
                    ValidationStatus.OUTSIDE_GEOFENCE -> "Outside Geofence"
                    ValidationStatus.GPS_DISABLED -> "GPS Disabled"
                    ValidationStatus.CHECKING -> "Checking Location..."
                    ValidationStatus.PERMISSION_DENIED -> "Permission Denied"
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = Color(0xFF1a1a1a)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = state.statusMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF555555),
                fontSize = 14.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            if (state.validationStatus == ValidationStatus.OUTSIDE_GEOFENCE && state.distanceToSite > 0) {
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFFF9800).copy(alpha = 0.1f))
                        .padding(12.dp)
                ) {
                    Text(
                        text = "Currently ${String.format("%.0f", state.distanceToSite)}m away",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFF9800),
                        fontSize = 15.sp
                    )
                }
            }

            state.userLocation?.let { location ->
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFEEEEEE))
                        .padding(12.dp, 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.GpsFixed,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = when {
                            location.accuracy < 10 -> Color(0xFF4CAF50)
                            location.accuracy < 30 -> Color(0xFFFF9800)
                            else -> Color(0xFFF44336)
                        }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Accuracy: ${String.format("%.1f", location.accuracy)}m",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF555555),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            when (state.validationStatus) {
                ValidationStatus.INSIDE_GEOFENCE -> {
                    Button(
                        onClick = onProceed,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .shadow(elevation = 6.dp, shape = RoundedCornerShape(12.dp)),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF00BCD4)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Proceed to Reading Entry", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }

                ValidationStatus.OUTSIDE_GEOFENCE -> {
                    Column {
                        OutlinedButton(
                            onClick = onRefresh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .shadow(elevation = 4.dp, shape = RoundedCornerShape(12.dp)),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = Color(0xFF1FA3D0)
                            )
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Refresh Location", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }

                        if (state.canRequestOverride) {
                            Spacer(modifier = Modifier.height(12.dp))
                            TextButton(
                                onClick = onRequestOverride,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Request Override", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF9800))
                            }
                        }
                    }
                }

                ValidationStatus.GPS_DISABLED -> {
                    Button(
                        onClick = {
                            val intent = android.content.Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                            context.startActivity(intent)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .shadow(elevation = 6.dp, shape = RoundedCornerShape(12.dp)),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFF44336)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Enable Location Services", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }

                ValidationStatus.PERMISSION_DENIED -> {
                    Button(
                        onClick = {
                            val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = android.net.Uri.fromParts("package", context.packageName, null)
                            }
                            context.startActivity(intent)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .shadow(elevation = 6.dp, shape = RoundedCornerShape(12.dp)),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFF44336)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Grant Location Permission", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }

                ValidationStatus.CHECKING -> {
                    CircularProgressIndicator(
                        color = Color(0xFF1FA3D0),
                        modifier = Modifier.size(48.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusIndicator(status: ValidationStatus) {
    val infiniteTransition = rememberInfiniteTransition(label = "status_indicator")

    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (status == ValidationStatus.CHECKING) 1.2f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale_animation"
    )

    val color by animateColorAsState(
        targetValue = when (status) {
            ValidationStatus.INSIDE_GEOFENCE -> Color(0xFF4CAF50)
            ValidationStatus.OUTSIDE_GEOFENCE -> Color(0xFFFF9800)
            ValidationStatus.GPS_DISABLED, ValidationStatus.PERMISSION_DENIED -> Color(0xFFF44336)
            ValidationStatus.CHECKING -> Color(0xFF2196F3)
        },
        label = "color_animation"
    )

    Box(
        modifier = Modifier
            .size(110.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = when (status) {
                ValidationStatus.INSIDE_GEOFENCE -> Icons.Default.CheckCircle
                ValidationStatus.OUTSIDE_GEOFENCE -> Icons.Default.Warning
                ValidationStatus.GPS_DISABLED, ValidationStatus.PERMISSION_DENIED -> Icons.Default.Error
                ValidationStatus.CHECKING -> Icons.Default.MyLocation
            },
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = color
        )
    }
}