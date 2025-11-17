package eu.tutorials.waterlevelapp.screens

import android.net.Uri
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import coil.compose.rememberAsyncImagePainter
import eu.tutorials.waterlevelapp.Screen
import eu.tutorials.waterlevelapp.viewmodel.SubmissionReviewViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubmissionReviewScreen(
    navController: NavController,
    siteId: String,
    viewModel: SubmissionReviewViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCancelDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }

    LaunchedEffect(siteId) {
        viewModel.loadSubmissionData(siteId)
    }

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    LaunchedEffect(state.submissionSuccess) {
        if (state.submissionSuccess) {
            navController.navigate(Screen.SubmissionSuccess.createRoute(state.submissionId ?: "")) {
                popUpTo(Screen.Home.route) { inclusive = false }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Review & Submit",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { showCancelDialog = true }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Cancel",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF1FA3D0)
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color(0xFFF5F9FA)
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (state.isLoading && state.site == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color(0xFF1FA3D0))
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    // Summary Content
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Site Information Card
                        state.site?.let { site ->
                            SiteInfoSummaryCard(
                                siteName = site.name,
                                riverName = site.riverName,
                                address = site.location.address
                            )
                        }

                        // Captured Image Card
                        state.imageUri?.let { uri ->
                            CapturedImageCard(
                                imageUri = uri,
                                onRetake = {
                                    navController.navigate(Screen.CameraCapture.createRoute(siteId)) {
                                        popUpTo(Screen.WaterLevelEntry.createRoute(siteId)) {
                                            inclusive = true
                                        }
                                    }
                                }
                            )
                        }

                        // Water Level Reading Card
                        WaterLevelReadingCard(
                            waterLevel = state.waterLevel,
                            detectionMethod = state.detectionMethod,
                            confidence = state.confidence,
                            onEdit = { showEditDialog = true }
                        )

                        // Additional Data Card
                        AdditionalDataCard(
                            flow = state.flow,
                            turbidity = state.turbidity,
                            temperature = state.temperature,
                            remarks = state.remarks
                        )

                        // Metadata Card
                        MetadataCard(
                            timestamp = state.timestamp,
                            latitude = state.latitude,
                            longitude = state.longitude,
                            accuracy = state.locationAccuracy,
                            distanceFromSite = state.distanceFromSite
                        )

                        Spacer(modifier = Modifier.height(80.dp))
                    }
                }

                // Bottom Action Buttons
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Submit Button
                    Button(
                        onClick = { viewModel.submitReading() },
                        enabled = !state.isSubmitting && state.waterLevel > 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF4CAF50),
                            disabledContainerColor = Color(0xFFCCCCCC)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (state.isSubmitting) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Submitting...")
                        } else {
                            Icon(
                                Icons.Default.CloudUpload,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                "Submit Reading",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Cancel Button
                    OutlinedButton(
                        onClick = { showCancelDialog = true },
                        enabled = !state.isSubmitting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color(0xFFE53935)
                        )
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Cancel Submission")
                    }
                }
            }
        }
    }

    // Cancel Dialog
    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = {
                Text(
                    "Cancel Submission?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text("All entered data will be lost. Are you sure you want to cancel?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCancelDialog = false
                        navController.navigate(Screen.Home.route) {
                            popUpTo(Screen.Home.route) { inclusive = true }
                        }
                    }
                ) {
                    Text("Yes, Cancel", color = Color(0xFFE53935))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) {
                    Text("Continue Editing")
                }
            }
        )
    }

    // Edit Dialog
    if (showEditDialog) {
        EditWaterLevelDialog(
            currentValue = state.waterLevel,
            onDismiss = { showEditDialog = false },
            onSave = { newValue ->
                viewModel.updateWaterLevel(newValue)
                showEditDialog = false
            }
        )
    }
}

@Composable
private fun SiteInfoSummaryCard(
    siteName: String,
    riverName: String,
    address: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(4.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF1FA3D0),
                                Color(0xFF00BCD4)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column {
                Text(
                    text = siteName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1a1a1a)
                )
                Text(
                    text = riverName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF1FA3D0),
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = address,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun CapturedImageCard(
    imageUri: Uri,
    onRetake: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(4.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Captured Image",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                TextButton(onClick = onRetake) {
                    Icon(
                        Icons.Default.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Retake")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Image(
                painter = rememberAsyncImagePainter(imageUri),
                contentDescription = "Captured water level",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(
                        width = 2.dp,
                        color = Color(0xFF1FA3D0),
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Composable
private fun WaterLevelReadingCard(
    waterLevel: Double,
    detectionMethod: String,
    confidence: Double?,
    onEdit: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF4CAF50).copy(alpha = 0.1f)
        ),
        elevation = CardDefaults.cardElevation(4.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Water Level Reading",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Edit",
                        tint = Color(0xFF1FA3D0),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = String.format("%.2f", waterLevel),
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF4CAF50),
                    fontSize = 56.sp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "cm",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color(0xFF4CAF50),
                    modifier = Modifier.align(Alignment.Bottom).padding(bottom = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                InfoChip(
                    icon = Icons.Default.AutoAwesome,
                    label = detectionMethod,
                    color = Color(0xFF2196F3)
                )

                confidence?.let {
                    InfoChip(
                        icon = Icons.Default.VerifiedUser,
                        label = "${(it * 100).toInt()}% confidence",
                        color = Color(0xFF4CAF50)
                    )
                }
            }
        }
    }
}

@Composable
private fun AdditionalDataCard(
    flow: String?,
    turbidity: String?,
    temperature: Double?,
    remarks: String?
) {
    if (flow == null && turbidity == null && temperature == null && remarks == null) return

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(4.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "Additional Data",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            flow?.let {
                DataRow(icon = Icons.Default.Waves, label = "Flow", value = it)
            }

            turbidity?.let {
                DataRow(icon = Icons.Default.WaterDrop, label = "Turbidity", value = it)
            }

            temperature?.let {
                DataRow(
                    icon = Icons.Default.Thermostat,
                    label = "Temperature",
                    value = "$it°C"
                )
            }

            remarks?.let {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Notes,
                            contentDescription = null,
                            tint = Color(0xFF1FA3D0),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Remarks:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray,
                        modifier = Modifier.padding(start = 28.dp, top = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MetadataCard(
    timestamp: Long,
    latitude: Double?,
    longitude: Double?,
    accuracy: Float?,
    distanceFromSite: Double?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(4.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "Metadata",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            DataRow(
                icon = Icons.Default.Schedule,
                label = "Timestamp",
                value = SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault())
                    .format(Date(timestamp))
            )

            latitude?.let { lat ->
                longitude?.let { lon ->
                    DataRow(
                        icon = Icons.Default.GpsFixed,
                        label = "GPS Coordinates",
                        value = String.format("%.6f, %.6f", lat, lon)
                    )
                }
            }

            accuracy?.let {
                DataRow(
                    icon = Icons.Default.MyLocation,
                    label = "Location Accuracy",
                    value = String.format("±%.1f meters", it)
                )
            }

            distanceFromSite?.let {
                DataRow(
                    icon = Icons.Default.Place,
                    label = "Distance from Site",
                    value = String.format("%.1f meters", it)
                )
            }
        }
    }
}

@Composable
private fun DataRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = Color(0xFF1FA3D0),
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray,
                fontSize = 12.sp
            )
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun InfoChip(
    icon: ImageVector,
    label: String,
    color: Color
) {
    Surface(
        color = color.copy(alpha = 0.1f),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                label,
                color = color,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun EditWaterLevelDialog(
    currentValue: Double,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var value by remember { mutableStateOf(currentValue.toString()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Edit Water Level",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = value,
                    onValueChange = {
                        value = it
                        error = null
                    },
                    label = { Text("Water Level (cm)") },
                    suffix = { Text("cm") },
                    isError = error != null,
                    supportingText = error?.let { { Text(it, color = Color.Red) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val newValue = value.toDoubleOrNull()
                    when {
                        newValue == null -> error = "Invalid number"
                        newValue <= 0 -> error = "Must be greater than 0"
                        newValue > 1000 -> error = "Value too large"
                        else -> onSave(newValue)
                    }
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}