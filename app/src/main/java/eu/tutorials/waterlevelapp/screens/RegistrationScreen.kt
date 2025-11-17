
package eu.tutorials.waterlevelapp.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import eu.tutorials.waterlevelapp.Screen
import eu.tutorials.waterlevelapp.model.UserRole
import eu.tutorials.waterlevelapp.viewmodel.RegistrationNavigationEvent
import eu.tutorials.waterlevelapp.viewmodel.RegistrationViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegistrationScreen(
    navController: NavController,
    phoneNumber: String,
    uid: String,
    viewModel: RegistrationViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.initialize(phoneNumber, uid)
    }

    LaunchedEffect(state.navigationEvent) {
        state.navigationEvent?.let { event ->
            android.util.Log.d("RegistrationScreen", "Navigation event received: $event")
            try {
                when (event) {
                    is RegistrationNavigationEvent.NavigateToHome -> {
                        android.util.Log.d("RegistrationScreen", "Navigating to home_screen")
                        // Clear back stack to prevent going back to registration
                        navController.navigate("home_screen") {
                            popUpTo(navController.graph.startDestinationId) { inclusive = true }
                        }
                        android.util.Log.d("RegistrationScreen", "Navigation completed")
                    }
                }
                viewModel.onNavigationComplete()
            } catch (e: Exception) {
                android.util.Log.e("RegistrationScreen", "Navigation error", e)
            }
        }
    }

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Complete Registration") }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Text(
                text = "Create Your Profile",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Please provide your details",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = state.phoneNumber,
                onValueChange = {},
                label = { Text("Phone Number") },
                modifier = Modifier.fillMaxWidth(),
                enabled = false,
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::onNameChange,
                label = { Text("Full Name *") },
                leadingIcon = {
                    Icon(Icons.Default.Person, contentDescription = null)
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading,
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            ExposedDropdownMenuBox(
                expanded = state.roleDropdownExpanded,
                onExpandedChange = viewModel::onRoleDropdownExpandedChange
            ) {
                OutlinedTextField(
                    value = state.selectedRole.displayName,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Role *") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = state.roleDropdownExpanded)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(),
                    enabled = !state.isLoading
                )

                ExposedDropdownMenu(
                    expanded = state.roleDropdownExpanded,
                    onDismissRequest = { viewModel.onRoleDropdownExpandedChange(false) }
                ) {
                    UserRole.entries.forEach { role ->
                        DropdownMenuItem(
                            text = { Text(role.displayName) },
                            onClick = {
                                viewModel.onRoleChange(role)
                                viewModel.onRoleDropdownExpandedChange(false)
                            }
                        )
                    }
                }
            }

            if (state.selectedRole == UserRole.FIELD_PERSONNEL) {
                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = state.assignedSitesText,
                    onValueChange = viewModel::onAssignedSitesChange,
                    label = { Text("Assigned Sites *") },
                    placeholder = { Text("e.g., Site A, Site B, Site C") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isLoading,
                    minLines = 2,
                    maxLines = 4,
                    supportingText = {
                        Text("Enter site names separated by commas")
                    }
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = viewModel::register,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                enabled = !state.isLoading && state.isFormValid
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text("Complete Registration", fontSize = 16.sp)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "* Required fields",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
