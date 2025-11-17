package eu.tutorials.waterlevelapp.screens

import android.Manifest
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
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoCamera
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
import eu.tutorials.waterlevelapp.Screen
import eu.tutorials.waterlevelapp.viewmodel.CameraCaptureViewModel
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executors
import kotlin.math.sqrt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraCaptureScreen(
    navController: NavController,
    siteId: String,
    viewModel: CameraCaptureViewModel = hiltViewModel()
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

    var isFlashOn by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }

    // Motion detection
    var motionDetected by remember { mutableStateOf(false) }
    var lastMotionTime by remember { androidx.compose.runtime.mutableLongStateOf(0L) }

    // Camera setup
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }

    // Update flash when state changes
    LaunchedEffect(isFlashOn, camera) {
        camera?.let {
            if (it.cameraInfo.hasFlashUnit()) {
                it.cameraControl.enableTorch(isFlashOn)
            }
        }
    }

    // Permission launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
        if (!isGranted) {
            showPermissionDialog = true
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
                    if (currentTime - lastMotionTime > 1000) { // Check every second
                        val x = it.values[0]
                        val y = it.values[1]
                        val z = it.values[2]
                        val acceleration = sqrt((x * x + y * y + z * z).toDouble())

                        if (acceleration > 0.5) { // Threshold for motion detection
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
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(Unit) {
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

    LaunchedEffect(state.capturedImageUri) {
        state.capturedImageUri?.let { uri ->
            navController.navigate(Screen.ImagePreview.createRoute(siteId)) {
                popUpTo(Screen.CameraCapture.createRoute(siteId)) { inclusive = true }
            }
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

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Capture Reading",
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black
                )
            )
        },
        containerColor = Color.Black
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (hasCameraPermission) {
                // Camera Preview
                CameraPreview(
                    onCameraReady = { _, imageCaptureInstance, cameraInstance ->
                        imageCapture = imageCaptureInstance
                        camera = cameraInstance
                        Log.d("CameraCaptureScreen", "ImageCapture and Camera instance created.")
                    },
                    isFlashOn = isFlashOn,
                    onFlashChanged = { flashOn ->
                        isFlashOn = flashOn
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Guidelines Overlay
                GuidelinesOverlay(
                    modifier = Modifier.fillMaxSize()
                )

                // Motion Detection Indicator
                if (motionDetected) {
                    MotionIndicator(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 16.dp)
                    )
                }

                // Timestamp Watermark
                TimestampWatermark(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp)
                )

                // Flash Toggle
                FlashToggle(
                    isFlashOn = isFlashOn,
                    onToggle = { isFlashOn = !isFlashOn },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                )

                // Capture Button
                CaptureButton(
                    onCapture = {
                        if (imageCapture == null) {
                            Log.e("CameraCaptureScreen", "imageCapture is null, cannot capture image.")
                            return@CaptureButton
                        }
                        imageCapture?.let { capture ->
                            viewModel.captureImage(
                                imageCapture = capture,
                                siteId = siteId,
                                motionDetected = motionDetected
                            )
                        }
                    },
                    isEnabled = imageCapture != null,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 32.dp)
                )

                // Instructions
                InstructionsText(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                )
            } else {
                // Permission denied state
                PermissionDeniedContent(
                    onRequestPermission = {
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    // Permission Dialog
    if (showPermissionDialog) {
        CameraPermissionDialog(
            onRequestPermission = {
                permissionLauncher.launch(Manifest.permission.CAMERA)
                showPermissionDialog = false
            },
            onDismiss = {
                showPermissionDialog = false
                navController.navigateUp()
            }
        )
    }
}

@Composable
private fun CameraPreview(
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

                    // Set flash mode
                    camera.cameraControl.enableTorch(isFlashOn)
                    onFlashChanged(isFlashOn)

                    preview.surfaceProvider = previewView.surfaceProvider
                    onCameraReady(cameraProvider, imageCapture, camera)
                } catch (e: Exception) {
                    Log.e("CameraPreview", "Use case binding failed", e)
                }
            }, ContextCompat.getMainExecutor(ctx))

            previewView
        },
        modifier = modifier
    )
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
private fun MotionIndicator(
    modifier: Modifier = Modifier
) {
    var isVisible by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(2000)
        isVisible = false
    }

    if (isVisible) {
        Card(
            modifier = modifier,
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
}

@Composable
private fun TimestampWatermark(
    modifier: Modifier = Modifier
) {
    val timestamp = remember {
        SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
            .format(Date())
    }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = Color.Black.copy(alpha = 0.7f)
        ),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = timestamp,
            color = Color.White,
            fontSize = 12.sp,
            modifier = Modifier.padding(8.dp)
        )
    }
}

@Composable
private fun FlashToggle(
    isFlashOn: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onToggle,
        modifier = modifier
            .size(48.dp)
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
}

@Composable
private fun CaptureButton(
    onCapture: () -> Unit,
    isEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val animatedScale by animateFloatAsState(
        targetValue = if (isEnabled) 1f else 0.8f,
        animationSpec = tween(200),
        label = "capture_button_scale"
    )

    Box(
        modifier = modifier
            .size(80.dp)
            .scale(animatedScale)
            .background(
                if (isEnabled) Color.White else Color.Gray,
                CircleShape
            )
            .border(
                width = 4.dp,
                color = if (isEnabled) Color(0xFF1FA3D0) else Color.Gray,
                shape = CircleShape
            )
            .clickable(enabled = isEnabled) { onCapture() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.PhotoCamera,
            contentDescription = "Capture",
            tint = if (isEnabled) Color(0xFF1FA3D0) else Color.Gray,
            modifier = Modifier.size(32.dp)
        )
    }
}

@Composable
private fun InstructionsText(
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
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

@Composable
private fun PermissionDeniedContent(
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.PhotoCamera,
            contentDescription = null,
            modifier = Modifier.size(80.dp),
            tint = Color.Gray
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Camera Permission Required",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "This app needs camera access to capture water level readings with anti-spoofing protection.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = Color.Gray
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onRequestPermission,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF1FA3D0)
            )
        ) {
            Text("Grant Camera Permission")
        }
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