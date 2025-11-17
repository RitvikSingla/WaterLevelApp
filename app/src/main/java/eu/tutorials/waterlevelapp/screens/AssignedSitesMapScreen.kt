package eu.tutorials.waterlevelapp.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.viewmodel.AssignedSitesMapViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignedSitesMapScreen(
    navController: NavController,
    viewModel: AssignedSitesMapViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.loadAssignedSites()
        viewModel.getCurrentLocation()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Assigned Sites Map",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF1FA3D0)
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (state.isLoading) {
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
                // Map View
                AssignedSitesMapView(
                    sites = state.sites,
                    userLocation = state.userLocation,
                    onSiteClick = { site ->
                        if (site.lastReadingTime == null) {
                            // Pending site - navigate to location map with camera
                            navController.navigate("location_map/${site.id}")
                        } else {
                            // Completed site - navigate to details
                            navController.navigate("site_detail/${site.id}")
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Legend
            Card(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Legend",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color(0xFF1a1a1a)
                    )
                    
                    LegendItem(
                        color = Color(0xFF4CAF50),
                        text = "Completed (${state.sites.count { it.lastReadingTime != null }})"
                    )
                    
                    LegendItem(
                        color = Color(0xFFF44336),
                        text = "Pending (${state.sites.count { it.lastReadingTime == null }})"
                    )
                    
                    LegendItem(
                        color = Color(0xFF2196F3),
                        text = "Your Location"
                    )
                }
            }

            // Stats Card
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatItem(
                        title = "Total Sites",
                        value = state.sites.size.toString(),
                        icon = Icons.Default.LocationOn
                    )
                    
                    StatItem(
                        title = "Completed",
                        value = state.sites.count { it.lastReadingTime != null }.toString(),
                        icon = Icons.Default.LocationOn,
                        color = Color(0xFF4CAF50)
                    )
                    
                    StatItem(
                        title = "Pending",
                        value = state.sites.count { it.lastReadingTime == null }.toString(),
                        icon = Icons.Default.LocationOn,
                        color = Color(0xFFF44336)
                    )
                }
            }

            // Error message
            state.error?.let { error ->
                LaunchedEffect(error) {
                    // Show snackbar or handle error
                }
            }
        }
    }
}

@Composable
private fun AssignedSitesMapView(
    sites: List<MonitoringSite>,
    userLocation: LatLng?,
    onSiteClick: (MonitoringSite) -> Unit,
    modifier: Modifier = Modifier
) {
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(
            userLocation ?: LatLng(30.3398, 76.3869),
            10f
        )
    }

    LaunchedEffect(userLocation) {
        userLocation?.let {
            cameraPositionState.position = CameraPosition.fromLatLngZoom(it, 12f)
        }
    }

    Box(modifier = modifier) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = MapProperties(
                isMyLocationEnabled = userLocation != null,
                mapType = MapType.NORMAL
            )
        ) {
            // User location marker
            userLocation?.let {
                Marker(
                    state = MarkerState(position = it),
                    title = "Your Location",
                    snippet = "Current position",
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE)
                )
            }

            // Site markers
            sites.forEach { site ->
                val lat = site.location.latitude
                val lon = site.location.longitude
                if (lat == null || lon == null) {
                    // Skip sites with missing coordinates
                    return@forEach
                }
                val position = LatLng(lat, lon)
                val isCompleted = site.lastReadingTime != null
                
                Marker(
                    state = MarkerState(position = position),
                    title = site.name,
                    snippet = if (isCompleted) "Completed" else "Pending",
                    onClick = {
                        onSiteClick(site)
                        true
                    },
                    icon = BitmapDescriptorFactory.defaultMarker(
                        if (isCompleted) 
                            BitmapDescriptorFactory.HUE_GREEN 
                        else 
                            BitmapDescriptorFactory.HUE_RED
                    )
                )

                // Geofence circle for each site
                Circle(
                    center = position,
                    radius = site.geofenceRadius,
                    fillColor = if (isCompleted) 
                        Color(0x224CAF50) 
                    else 
                        Color(0x22F44336),
                    strokeColor = if (isCompleted) 
                        Color(0xFF4CAF50) 
                    else 
                        Color(0xFFF44336),
                    strokeWidth = 2f
                )
            }
        }
    }
}

@Composable
private fun LegendItem(
    color: Color,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(color, shape = RoundedCornerShape(6.dp))
        )
        
        Spacer(modifier = Modifier.width(8.dp))
        
        Text(
            text = text,
            fontSize = 12.sp,
            color = Color(0xFF555555)
        )
    }
}

@Composable
private fun StatItem(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color = Color(0xFF1FA3D0)
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(20.dp)
        )
        
        Text(
            text = value,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = Color(0xFF1a1a1a)
        )
        
        Text(
            text = title,
            fontSize = 12.sp,
            color = Color(0xFF555555)
        )
    }
}
