package eu.tutorials.waterlevelapp.screens

import androidx.compose.animation.*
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import eu.tutorials.waterlevelapp.model.User
import eu.tutorials.waterlevelapp.viewmodel.PersonnelFilter
import eu.tutorials.waterlevelapp.viewmodel.SiteAssignmentViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteAssignmentScreen(
    navController: NavController,
    siteId: String,
    viewModel: SiteAssignmentViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val filteredPersonnel = viewModel.getFilteredPersonnel()

    var showUnassignDialog by remember { mutableStateOf<User?>(null) }
    var showBulkMenu by remember { mutableStateOf(false) }

    LaunchedEffect(siteId) {
        viewModel.loadSiteAndPersonnel(siteId)
    }

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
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
                    Column {
                        Text(
                            "Personnel Assignment",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        state.site?.let {
                            Text(
                                it.name,
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 13.sp
                            )
                        }
                    }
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
                    // Bulk Actions Menu
                    if (state.selectedUsers.isNotEmpty()) {
                        Box {
                            IconButton(onClick = { showBulkMenu = true }) {
                                Badge(
                                    containerColor = Color.White,
                                    contentColor = Color(0xFF1FA3D0)
                                ) {
                                    Text(
                                        state.selectedUsers.size.toString(),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showBulkMenu,
                                onDismissRequest = { showBulkMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.PersonAdd, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Assign Selected")
                                        }
                                    },
                                    onClick = {
                                        viewModel.bulkAssign(state.selectedUsers.toList())
                                        showBulkMenu = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.PersonRemove,
                                                contentDescription = null,
                                                tint = Color(0xFFE53935)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text("Unassign Selected", color = Color(0xFFE53935))
                                        }
                                    },
                                    onClick = {
                                        viewModel.bulkUnassign(state.selectedUsers.toList())
                                        showBulkMenu = false
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Clear, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Clear Selection")
                                        }
                                    },
                                    onClick = {
                                        viewModel.clearSelection()
                                        showBulkMenu = false
                                    }
                                )
                            }
                        }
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
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = Color(0xFF1FA3D0))
                    Spacer(Modifier.height(16.dp))
                    Text("Loading personnel...", color = Color.Gray)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Enhanced Site Header with Stats
                state.site?.let { site ->
                    EnhancedSiteHeader(
                        siteName = site.name,
                        riverName = site.riverName,
                        address = site.location.address,
                        assignedCount = state.assignedUsers.size,
                        totalPersonnel = state.fieldPersonnel.size
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Search Bar
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    placeholder = { Text("Search by name, phone, or ID...") },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF1FA3D0),
                        unfocusedContainerColor = Color.White
                    )
                )

                Spacer(Modifier.height(16.dp))

                // Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.filterType == PersonnelFilter.ALL,
                        onClick = { viewModel.setFilter(PersonnelFilter.ALL) },
                        label = { Text("All (${state.fieldPersonnel.size})") },
                        leadingIcon = {
                            Icon(
                                Icons.Default.People,
                                contentDescription = null,
                                Modifier.size(18.dp)
                            )
                        }
                    )
                    FilterChip(
                        selected = state.filterType == PersonnelFilter.ASSIGNED,
                        onClick = { viewModel.setFilter(PersonnelFilter.ASSIGNED) },
                        label = { Text("Assigned (${state.assignedUsers.size})") },
                        leadingIcon = {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                Modifier.size(18.dp)
                            )
                        }
                    )
                    FilterChip(
                        selected = state.filterType == PersonnelFilter.AVAILABLE,
                        onClick = { viewModel.setFilter(PersonnelFilter.AVAILABLE) },
                        label = {
                            Text(
                                "Available (${state.fieldPersonnel.size - state.assignedUsers.size})"
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.PersonAdd,
                                contentDescription = null,
                                Modifier.size(18.dp)
                            )
                        }
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Personnel List
                if (filteredPersonnel.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.PersonSearch,
                                contentDescription = null,
                                Modifier.size(64.dp),
                                tint = Color.Gray.copy(alpha = 0.5f)
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                "No personnel found",
                                color = Color.Gray,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredPersonnel) { user ->
                            val isAssigned = state.assignedUsers.any { it.uid == user.uid }
                            val isSelected = user.uid in state.selectedUsers

                            EnhancedPersonnelCard(
                                user = user,
                                isAssigned = isAssigned,
                                isSelected = isSelected,
                                isSaving = state.isSaving,
                                onToggleSelection = {
                                    viewModel.toggleUserSelection(user.uid)
                                },
                                onAction = {
                                    if (isAssigned) {
                                        showUnassignDialog = user
                                    } else {
                                        viewModel.assignUserToSite(user.uid)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Unassign Confirmation Dialog
    showUnassignDialog?.let { user ->
        AlertDialog(
            onDismissRequest = { showUnassignDialog = null },
            icon = {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = Color(0xFFFF9800),
                    modifier = Modifier.size(48.dp)
                )
            },
            title = {
                Text("Unassign Personnel?", fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Are you sure you want to unassign ${user.name} from ${state.site?.name}?",
                    textAlign = TextAlign.Center
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.unassignUserFromSite(user.uid)
                        showUnassignDialog = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE53935)
                    )
                ) {
                    Text("Unassign")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnassignDialog = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// ============================================
// ENHANCED COMPOSABLES (Add these below)
// ============================================

@Composable
private fun EnhancedSiteHeader(
    siteName: String,
    riverName: String,
    address: String,
    assignedCount: Int,
    totalPersonnel: Int
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(6.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF1FA3D0),
                                Color(0xFF00BCD4)
                            )
                        )
                    )
                    .padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Spacer(Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            siteName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 18.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Water,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                riverName,
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 14.sp
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Place,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                address,
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Assignment Stats Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF8F9FA))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        assignedCount.toString(),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF4CAF50),
                        fontSize = 24.sp
                    )
                    Text(
                        "Assigned",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(50.dp)
                        .background(Color(0xFFE0E0E0))
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        (totalPersonnel - assignedCount).toString(),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1FA3D0),
                        fontSize = 24.sp
                    )
                    Text(
                        "Available",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(50.dp)
                        .background(Color(0xFFE0E0E0))
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val percentage = if (totalPersonnel > 0)
                        (assignedCount.toFloat() / totalPersonnel * 100).toInt()
                    else 0

                    Text(
                        "$percentage%",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2196F3),
                        fontSize = 24.sp
                    )
                    Text(
                        "Coverage",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun EnhancedPersonnelCard(
    user: User,
    isAssigned: Boolean,
    isSelected: Boolean,
    isSaving: Boolean,
    onToggleSelection: () -> Unit,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isSaving) { onToggleSelection() },
        colors = CardDefaults.cardColors(
            containerColor = when {
                isSelected -> Color(0xFF2196F3).copy(alpha = 0.15f)
                isAssigned -> Color(0xFF4CAF50).copy(alpha = 0.1f)
                else -> Color.White
            }
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isSelected) 6.dp else 2.dp
        ),
        shape = RoundedCornerShape(12.dp),
        border = if (isSelected)
            androidx.compose.foundation.BorderStroke(2.dp, Color(0xFF2196F3))
        else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Selection Checkbox
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggleSelection() },
                enabled = !isSaving,
                colors = CheckboxDefaults.colors(
                    checkedColor = Color(0xFF2196F3)
                )
            )

            Spacer(modifier = Modifier.width(12.dp))

            // User Avatar
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isSelected -> Color(0xFF2196F3).copy(alpha = 0.2f)
                            isAssigned -> Color(0xFF4CAF50).copy(alpha = 0.2f)
                            else -> Color(0xFF1FA3D0).copy(alpha = 0.15f)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    tint = when {
                        isSelected -> Color(0xFF2196F3)
                        isAssigned -> Color(0xFF4CAF50)
                        else -> Color(0xFF1FA3D0)
                    },
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // User Info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Phone,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = Color.Gray
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = user.phoneNumber,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                        fontSize = 12.sp
                    )
                }
                user.employeeId?.let {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Badge,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = Color.Gray
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ID: $it",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Status Badge
                Surface(
                    color = if (isAssigned)
                        Color(0xFF4CAF50).copy(alpha = 0.15f)
                    else
                        Color(0xFF1FA3D0).copy(alpha = 0.15f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (isAssigned) "Assigned" else "Available",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isAssigned) Color(0xFF4CAF50) else Color(0xFF1FA3D0)
                    )
                }
            }

            // Action Button
            IconButton(
                onClick = onAction,
                enabled = !isSaving,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (isAssigned)
                            Color(0xFFE53935).copy(alpha = 0.1f)
                        else
                            Color(0xFF4CAF50).copy(alpha = 0.1f)
                    )
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color.Gray
                    )
                } else {
                    Icon(
                        if (isAssigned) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = if (isAssigned) "Unassign" else "Assign",
                        tint = if (isAssigned) Color(0xFFE53935) else Color(0xFF4CAF50),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}