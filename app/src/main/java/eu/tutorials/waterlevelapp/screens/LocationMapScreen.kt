package eu.tutorials.waterlevelapp.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import eu.tutorials.waterlevelapp.Screen
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.viewmodel.LocationMapState
import eu.tutorials.waterlevelapp.viewmodel.LocationMapViewModel
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationMapScreen(
    navController: NavController,
    siteId: String,
    viewModel: LocationMapViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var isFlashOn by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    var showCameraView by remember { mutableStateOf(false) }

    // Motion detection
    var motionDetected by remember { mutableStateOf(false) }
    var lastMotionTime by remember { mutableLongStateOf(0L) }

    // Camera setup
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(Unit) {
        viewModel.loadSiteDetails(siteId)
        if (hasLocationPermission) {
            viewModel.getCurrentLocation()
        }
    }

    // Permission launchers
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
        if (!isGranted) {
            showPermissionDialog = true
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasLocationPermission = isGranted
        if (isGranted) {
            viewModel.getCurrentLocation()
        }
    }

    // Motion detection sensor
    val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    val sensorEventListener = remember {
        object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event?.let {
                    val currentTime = System.currentTimeMillis()
                    if (currentTime - lastMotionTime > 1000) {
                        val x = it.values[0]
                        val y = it.values[1]
                        val z = it.values[2]
                        val acceleration = kotlin.math.sqrt((x * x + y * y + z * z).toDouble())

                        if (acceleration > 0.5) {
                            motionDetected = true
                            lastMotionTime = currentTime
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
    }

    LaunchedEffect(Unit) {
        if (!hasLocationPermission) {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        accelerometer?.let {
            sensorManager.registerListener(sensorEventListener, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            sensorManager.unregisterListener(sensorEventListener)
            cameraExecutor.shutdown()
        }
    }

    LaunchedEffect(state.error) {
        state.error?.let { error ->
            val result = snackbarHostState.showSnackbar(
                message = error,
                actionLabel = "Dismiss",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed || result == SnackbarResult.Dismissed) {
                viewModel.clearError()
            }
        }
    }

    LaunchedEffect(state.capturedImageUri) {
        state.capturedImageUri?.let { uri ->
            navController.navigate(Screen.ImagePreview.createRoute(siteId)) {
                popUpTo(Screen.LocationMap.createRoute(siteId)) {
                    inclusive = true
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.site?.name ?: "Site Location",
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
                    if (!showCameraView) {
                        IconButton(
                            onClick = {
                                if (hasCameraPermission) {
                                    showCameraView = true
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            }
                        ) {
                            Icon(
                                Icons.Default.PhotoCamera,
                                contentDescription = "Capture Image",
                                tint = Color.White
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF1FA3D0)
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (showCameraView) {
                // Camera View
                CameraView(
                    onCameraReady = { _, imageCaptureInstance, cameraInstance ->
                        imageCapture = imageCaptureInstance
                        camera = cameraInstance
                    },
                    isFlashOn = isFlashOn,
                    onFlashChanged = { flashOn ->
                        isFlashOn = flashOn
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Camera Controls Overlay
                CameraControlsOverlay(
                    isFlashOn = isFlashOn,
                    onToggleFlash = { isFlashOn = !isFlashOn },
                    onCapture = {
                        imageCapture?.let { capture ->
                            viewModel.captureImageWithLocation(
                                imageCapture = capture,
                                siteId = siteId,
                                motionDetected = motionDetected
                            )
                        }
                    },
                    onCloseCamera = { showCameraView = false },
                    motionDetected = motionDetected,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // Map View
                MapView(
                    site = state.site,
                    userLocation = state.userLocation,
                    isWithinGeofence = state.isWithinGeofence,
                    modifier = Modifier.fillMaxSize()
                )

                // Site Info Card
                state.site?.let { site ->
                    SiteInfoCard(
                        site = site,
                        state = state,
                        onCaptureClick = {
                            if (hasCameraPermission) {
                                showCameraView = true
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        onRefreshLocation = { viewModel.forceLocationUpdate() },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp)
                    )
                }

                // Loading indicator
                if (state.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.3f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = Color(0xFF1FA3D0),
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }
            }
        }
    }

    // Permission Dialog
    if (showPermissionDialog) {
        CameraPermissionDialog(
            onRequestPermission = {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                showPermissionDialog = false
            },
            onDismiss = {
                showPermissionDialog = false
            }
        )
    }
}

@Composable
private fun MapView(
    site: MonitoringSite?,
    userLocation: LatLng?,
    isWithinGeofence: Boolean,
    modifier: Modifier = Modifier
) {
    // Default position if no valid coordinates are available
    val defaultPosition = LatLng(30.3398, 76.3869)
    
    // Safely get site position if available
    val sitePosition = site?.let { 
        val lat = it.location.latitude
        val lon = it.location.longitude
        if (lat != null && lon != null) LatLng(lat, lon) else null
    }
    
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(
            sitePosition ?: userLocation ?: defaultPosition,
            15f
        )
    }

    LaunchedEffect(site, userLocation) {
        sitePosition?.let {
            cameraPositionState.position = CameraPosition.fromLatLngZoom(
                it,
                15f
            )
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
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE)
                )
            }

            // Site marker
            if (sitePosition != null && site != null) {
                val pos = sitePosition
                val siteData = site

                Marker(
                    state = MarkerState(position = pos),
                    title = siteData.name,
                    snippet = siteData.riverName,
                    icon = BitmapDescriptorFactory.defaultMarker(
                        if (isWithinGeofence)
                            BitmapDescriptorFactory.HUE_GREEN
                        else
                            BitmapDescriptorFactory.HUE_RED
                    )
                )

                // Geofence circle
                Circle(
                    center = pos,
                    radius = siteData.geofenceRadius,
                    fillColor = if (isWithinGeofence)
                        Color(0xFF4CAF50).copy(alpha = 0.3f)
                    else
                        Color(0xFFFF5722).copy(alpha = 0.3f),
                    strokeColor = if (isWithinGeofence)
                        Color(0xFF4CAF50)
                    else
                        Color(0xFFFF5722),
                    strokeWidth = 3f
                )
            }
        }
    }
}

@Composable
private fun SiteInfoCard(
    site: MonitoringSite,
    state: LocationMapState,
    onCaptureClick: () -> Unit,
    onRefreshLocation: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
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
                        color = Color(0xFF1a1a1a)
                    )
                    
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    Text(
                        text = site.riverName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF1FA3D0),
                        fontWeight = FontWeight.SemiBold
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text(
                        text = site.location.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF666666)
                    )
                }
                
                // Geofence status indicator
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(
                            if (state.isWithinGeofence) Color(0xFF4CAF50) else Color(0xFFFF5722),
                            CircleShape
                        )
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Enhanced Location status
            LocationStatusSection(
                state = state,
                onRefreshLocation = onRefreshLocation
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Enhanced Capture button
            Button(
                onClick = onCaptureClick,
                enabled = state.canCaptureImage && state.isWithinGeofence,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1FA3D0),
                    disabledContainerColor = Color(0xFFCCCCCC)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoCamera,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                
                Spacer(modifier = Modifier.width(8.dp))
                
                Text(
                    text = if (state.canCaptureImage) 
                        "Capture Water Level Reading" 
                    else 
                        "Location not ready for capture",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CameraView(
    onCameraReady: (ProcessCameraProvider, ImageCapture, Camera) -> Unit,
    isFlashOn: Boolean,
    onFlashChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

            cameraProviderFuture.addListener({
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build()
                    val imageCapture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                        .build()

                    val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                    cameraProvider.unbindAll()
                    val camera = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview,
                        imageCapture
                    )

                    camera.cameraControl.enableTorch(isFlashOn)
                    onFlashChanged(isFlashOn)

                    preview.surfaceProvider = previewView.surfaceProvider
                    onCameraReady(cameraProvider, imageCapture, camera)
                } catch (e: Exception) {
                    Log.e("CameraView", "Use case binding failed", e)
                }
            }, ContextCompat.getMainExecutor(ctx))

            previewView
        },
        modifier = modifier
    )
}

@Composable
private fun CameraControlsOverlay(
    isFlashOn: Boolean,
    onToggleFlash: () -> Unit,
    onCapture: () -> Unit,
    onCloseCamera: () -> Unit,
    motionDetected: Boolean,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        // Close camera button
        IconButton(
            onClick = onCloseCamera,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
                .background(
                    Color.Black.copy(alpha = 0.5f),
                    CircleShape
                )
        ) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Close Camera",
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }

        // Flash toggle
        IconButton(
            onClick = onToggleFlash,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .background(
                    Color.Black.copy(alpha = 0.5f),
                    CircleShape
                )
        ) {
            Icon(
                imageVector = if (isFlashOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                contentDescription = if (isFlashOn) "Turn off flash" else "Turn on flash",
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }

        // Motion indicator
        if (motionDetected) {
            Card(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF4CAF50).copy(alpha = 0.9f)
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "Motion Detected ✓",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // Guidelines overlay
        GuidelinesOverlay(
            modifier = Modifier.fillMaxSize()
        )

        // Capture button
        val animatedScale by animateFloatAsState(
            targetValue = 1f,
            animationSpec = tween(200),
            label = "capture_button_scale"
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp)
                .size(80.dp)
                .scale(animatedScale)
                .background(Color.White, CircleShape)
                .border(
                    width = 4.dp,
                    color = Color(0xFF1FA3D0),
                    shape = CircleShape
                )
                .clickable { onCapture() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.PhotoCamera,
                contentDescription = "Capture",
                tint = Color(0xFF1FA3D0),
                modifier = Modifier.size(32.dp)
            )
        }

        // Instructions
        Card(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color.Black.copy(alpha = 0.7f)
            ),
            shape = RoundedCornerShape(8.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp)
            ) {
                Text(
                    text = "Instructions:",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "• Align gauge with guidelines",
                    color = Color.White,
                    fontSize = 12.sp
                )
                Text(
                    text = "• Move device to detect motion",
                    color = Color.White,
                    fontSize = 12.sp
                )
                Text(
                    text = "• Tap capture when ready",
                    color = Color.White,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun GuidelinesOverlay(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val centerX = size.width / 2
        val centerY = size.height / 2
        val guidelineSize = 200f

        // Center crosshair
        drawLine(
            color = Color.White.copy(alpha = 0.8f),
            start = Offset(centerX - guidelineSize / 2, centerY),
            end = Offset(centerX + guidelineSize / 2, centerY),
            strokeWidth = 2f
        )
        drawLine(
            color = Color.White.copy(alpha = 0.8f),
            start = Offset(centerX, centerY - guidelineSize / 2),
            end = Offset(centerX, centerY + guidelineSize / 2),
            strokeWidth = 2f
        )

        // Corner brackets
        val bracketLength = 30f
        val bracketThickness = 3f

        // Top-left
        drawLine(
            color = Color.White.copy(alpha = 0.8f),
            start = Offset(centerX - guidelineSize / 2, centerY - guidelineSize / 2),
            end = Offset(centerX - guidelineSize / 2 + bracketLength, centerY - guidelineSize / 2),
            strokeWidth = bracketThickness
        )
        drawLine(
            color = Color.White.copy(alpha = 0.8f),
            start = Offset(centerX - guidelineSize / 2, centerY - guidelineSize / 2),
            end = Offset(centerX - guidelineSize / 2, centerY - guidelineSize / 2 + bracketLength),
            strokeWidth = bracketThickness
        )

        // Top-right
        drawLine(
            color = Color.White.copy(alpha = 0.8f),
            start = Offset(centerX + guidelineSize / 2, centerY - guidelineSize / 2),
            end = Offset(centerX + guidelineSize / 2 - bracketLength, centerY - guidelineSize / 2),
            strokeWidth = bracketThickness
        )
        drawLine(
            color = Color.White.copy(alpha = 0.8f),
            start = Offset(centerX + guidelineSize / 2, centerY - guidelineSize / 2),
            end = Offset(centerX + guidelineSize / 2, centerY - guidelineSize / 2 + bracketLength),
            strokeWidth = bracketThickness
        )

        // Bottom-left
        drawLine(
            color = Color.White.copy(alpha = 0.8f),
            start = Offset(centerX - guidelineSize / 2, centerY + guidelineSize / 2),
            end = Offset(centerX - guidelineSize / 2 + bracketLength, centerY + guidelineSize / 2),
            strokeWidth = bracketThickness
        )
        drawLine(
            color = Color.White.copy(alpha = 0.8f),
            start = Offset(centerX - guidelineSize / 2, centerY + guidelineSize / 2),
            end = Offset(centerX - guidelineSize / 2, centerY - guidelineSize / 2 - bracketLength),
            strokeWidth = bracketThickness
        )

        // Bottom-right
        drawLine(
            color = Color.White.copy(alpha = 0.8f),
            start = Offset(centerX + guidelineSize / 2, centerY + guidelineSize / 2),
            end = Offset(centerX + guidelineSize / 2 - bracketLength, centerY + guidelineSize / 2),
            strokeWidth = bracketThickness
        )
        drawLine(
            color = Color.White.copy(alpha = 0.8f),
            start = Offset(centerX + guidelineSize / 2, centerY + guidelineSize / 2),
            end = Offset(centerX + guidelineSize / 2, centerY + guidelineSize / 2 - bracketLength),
            strokeWidth = bracketThickness
        )
    }
}

@Composable
private fun CameraPermissionDialog(
    onRequestPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Camera Permission Required",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "This app needs camera access to:",
                    style = MaterialTheme.typography.bodyMedium
                )

                Text(
                    text = "• Capture live water level readings",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "• Ensure readings are taken in real-time",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "• Prevent use of pre-recorded images",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Text("Allow Camera Access")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        icon = {
            Icon(
                imageVector = Icons.Default.PhotoCamera,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            )
        }
    )
}

@SuppressLint("DefaultLocale")
@Composable
private fun LocationStatusSection(
    state: LocationMapState,
    onRefreshLocation: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Main status row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = if (state.isWithinGeofence) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (state.isWithinGeofence) Color(0xFF4CAF50) else Color(0xFFFF5722),
                modifier = Modifier.size(20.dp)
            )
            
            Spacer(modifier = Modifier.width(8.dp))
            
            Text(
                text = if (state.isWithinGeofence) 
                    "Within site area" 
                else 
                    "Outside site area",
                style = MaterialTheme.typography.bodyMedium,
                color = if (state.isWithinGeofence) Color(0xFF4CAF50) else Color(0xFFFF5722),
                fontWeight = FontWeight.Medium
            )
            
            Spacer(modifier = Modifier.weight(1f))
            
            IconButton(
                onClick = onRefreshLocation,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh Location",
                    tint = Color(0xFF1FA3D0),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        
        // Distance and accuracy info
        state.userLocation?.let { userLoc ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                state.distanceFromSite?.let { distance ->
                    Text(
                        text = "Distance: ${String.format("%.1f", distance)}m",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF666666)
                    )
                }
                
                state.locationAccuracy?.let { accuracy ->
                    Text(
                        text = "Accuracy: ${String.format("%.1f", accuracy)}m",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (accuracy <= 10) Color(0xFF4CAF50) else Color(0xFFFF5722)
                    )
                }
            }
        }
        
        // Location updates count
        if (state.locationUpdateCount > 0) {
            Text(
                text = "Location updates: ${state.locationUpdateCount}",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF999999)
            )
        }
    }
}
