package eu.tutorials.waterlevelapp.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import eu.tutorials.waterlevelapp.util.getFormattedTimestamp
import eu.tutorials.waterlevelapp.viewmodel.HistoryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingDetailScreen(
    navController: NavController,
    readingId: String,
    viewModel: HistoryViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(readingId) {
        viewModel.loadReadingById(readingId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Reading Detail") },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.closeReadingDetail()
                        navController.navigateUp()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        state.selectedReading?.let { viewModel.shareReading(it) }
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "Share")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        if (state.selectedReading == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else {
            val reading = state.selectedReading!!

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(Color(0xFFF5F9FA))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    AsyncImage(
                        model = reading.photoUrl,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                    )
                }

                Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Site: ${reading.siteName}", fontWeight = FontWeight.SemiBold)
                        Text("Water Level: ${reading.waterLevel} m")
                        Text("Recorded by: ${reading.userName}")
                        Text("Timestamp: ${getFormattedTimestamp(reading.timestamp)}")
                        Text("Status: ${reading.syncStatus.displayName}")
                        reading.flow?.let { Text("Flow: $it") }
                        reading.turbidity?.let { Text("Turbidity: $it") }
                        reading.temperature?.let { Text("Temperature: ${it}°C") }
                        reading.remarks?.let { Text("Remarks: $it") }
                        Text("Location: ${reading.latitude}, ${reading.longitude}")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (state.canEdit) {
                        FilledTonalButton(onClick = { viewModel.startEditing() }) {
                            Icon(Icons.Default.Edit, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Edit")
                        }
                    }
                    OutlinedButton(onClick = { viewModel.showDeleteConfirmation(reading.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Delete")
                    }
                    OutlinedButton(onClick = { viewModel.shareReading(reading) }) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Share")
                    }
                }

                if (state.isEditing && state.editingReading != null) {
                    EditSection(
                        waterLevel = state.editingReading!!.waterLevel.toString(),
                        onWaterLevelChange = { wl ->
                            val current = state.editingReading!!
                            val r = current.copy(
                                waterLevel = wl.toDoubleOrNull() ?: current.waterLevel
                            )
                            viewModel.updateEditingReading(r)
                        },
                        onSave = { viewModel.saveEditedReading() },
                        onCancel = { viewModel.cancelEditing() }
                    )
                }

                if (state.showDeleteConfirmation) {
                    AlertDialog(
                        onDismissRequest = { viewModel.hideDeleteConfirmation() },
                        title = { Text("Delete Reading") },
                        text = { Text("Are you sure you want to delete this reading? This action cannot be undone.") },
                        confirmButton = {
                            TextButton(onClick = {
                                viewModel.deleteReading()
                                navController.navigateUp()
                            }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                        },
                        dismissButton = {
                            TextButton(onClick = { viewModel.hideDeleteConfirmation() }) { Text("Cancel") }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EditSection(
    waterLevel: String,
    onWaterLevelChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = waterLevel,
                onValueChange = onWaterLevelChange,
                label = { Text("Water Level (m)") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onSave) { Text("Save") }
                OutlinedButton(onClick = onCancel) { Text("Cancel") }
            }
        }
    }
}