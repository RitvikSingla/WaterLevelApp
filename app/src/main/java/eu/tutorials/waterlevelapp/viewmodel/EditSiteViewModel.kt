package eu.tutorials.waterlevelapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.SiteLocation
import eu.tutorials.waterlevelapp.repository.SiteRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class EditSiteViewModel @Inject constructor(
    private val siteRepository: SiteRepository
) : ViewModel() {

    private val _state = MutableStateFlow(EditSiteState())
    val state = _state.asStateFlow()

    fun loadSite(siteId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            val result = siteRepository.getSiteById(siteId)
            result.fold(
                onSuccess = { site ->
                    _state.update {
                        it.copy(
                            siteId = site.id,
                            name = site.name,
                            description = site.description,
                            riverName = site.riverName,
                            latitudeText = site.location.latitude?.toString() ?: "",
                            longitudeText = site.location.longitude?.toString() ?: "",
                            address = site.location.address,
                            geofenceRadiusText = site.geofenceRadius.toString(),
                            supervisorName = site.supervisorName,
                            supervisorPhone = site.supervisorPhone,
                            isLoading = false
                        )
                    }
                },
                onFailure = { e ->
                    _state.update { it.copy(isLoading = false, errorMessage = "Failed to load site: ${e.message}") }
                }
            )
        }
    }

    fun onNameChange(name: String) { _state.update { it.copy(name = name) } }
    fun onDescriptionChange(description: String) { _state.update { it.copy(description = description) } }
    fun onRiverNameChange(riverName: String) { _state.update { it.copy(riverName = riverName) } }
    fun onLatitudeChange(value: String) { _state.update { it.copy(latitudeText = value, errorMessage = null) } }
    fun onLongitudeChange(value: String) { _state.update { it.copy(longitudeText = value, errorMessage = null) } }
    fun onAddressChange(value: String) { _state.update { it.copy(address = value) } }
    fun onGeofenceRadiusChange(value: String) { _state.update { it.copy(geofenceRadiusText = value) } }
    fun onSupervisorNameChange(value: String) { _state.update { it.copy(supervisorName = value) } }
    fun onSupervisorPhoneChange(value: String) { _state.update { it.copy(supervisorPhone = value) } }

    fun saveSite(onSuccess: (() -> Unit)? = null) {
        viewModelScope.launch {
            val lat = _state.value.latitudeText.toDoubleOrNull()
            val lon = _state.value.longitudeText.toDoubleOrNull()
            val geofenceRadius = _state.value.geofenceRadiusText.toDoubleOrNull() ?: 100.0

            if (lat == null || lon == null) {
                _state.update { it.copy(errorMessage = "Please enter valid latitude and longitude") }
                return@launch
            }

            val updated = MonitoringSite(
                id = _state.value.siteId,
                name = _state.value.name,
                description = _state.value.description,
                riverName = _state.value.riverName,
                location = SiteLocation(latitude = lat, longitude = lon, address = _state.value.address),
                geofenceRadius = geofenceRadius,
                supervisorName = _state.value.supervisorName,
                supervisorPhone = _state.value.supervisorPhone,
                updatedAt = System.currentTimeMillis()
            )

            _state.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            val result = siteRepository.updateSite(updated)
            result.fold(
                onSuccess = {
                    _state.update { it.copy(isLoading = false, successMessage = "Site updated successfully") }
                    onSuccess?.invoke()
                },
                onFailure = { e ->
                    _state.update { it.copy(isLoading = false, errorMessage = "Failed to update site: ${e.message}") }
                }
            )
        }
    }

    fun clearMessages() {
        _state.update { it.copy(errorMessage = null, successMessage = null) }
    }
}

data class EditSiteState(
    val siteId: String = "",
    val name: String = "",
    val description: String = "",
    val riverName: String = "",
    val latitudeText: String = "",
    val longitudeText: String = "",
    val address: String = "",
    val geofenceRadiusText: String = "",
    val supervisorName: String = "",
    val supervisorPhone: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)