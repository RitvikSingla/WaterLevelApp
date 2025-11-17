
package eu.tutorials.waterlevelapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.tutorials.waterlevelapp.data.datastore.DataStoreRepository
import eu.tutorials.waterlevelapp.data.firestore.FirestoreRepository
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.SiteLocation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AddSiteViewModel @Inject constructor(
    private val firestoreRepository: FirestoreRepository,
    private val dataStoreRepository: DataStoreRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AddSiteState())
    val state = _state.asStateFlow()

    fun onNameChange(name: String) {
        _state.value = _state.value.copy(name = name)
    }

    fun onDescriptionChange(description: String) {
        _state.value = _state.value.copy(description = description)
    }

    fun onRiverNameChange(riverName: String) {
        _state.value = _state.value.copy(riverName = riverName)
    }

    fun onLatitudeChange(value: String) {
        _state.value = _state.value.copy(latitudeText = value, errorMessage = null)
    }

    fun onLongitudeChange(value: String) {
        _state.value = _state.value.copy(longitudeText = value, errorMessage = null)
    }

    fun onLocationChange(latitude: Double, longitude: Double) {
        _state.value = _state.value.copy(
            latitudeText = latitude.toString(),
            longitudeText = longitude.toString()
        )
    }

    fun onAddressChange(value: String) {
        _state.value = _state.value.copy(address = value)
    }

    fun addSite(onSuccess: (() -> Unit)? = null) {
        viewModelScope.launch {
            val lat = _state.value.latitudeText.toDoubleOrNull()
            val lon = _state.value.longitudeText.toDoubleOrNull()

            if (lat == null || lon == null) {
                _state.value = _state.value.copy(errorMessage = "Please enter valid latitude and longitude")
                return@launch
            }

            val newSite = MonitoringSite(
                name = _state.value.name,
                description = _state.value.description,
                riverName = _state.value.riverName,
                location = SiteLocation(latitude = lat, longitude = lon, address = _state.value.address),
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            firestoreRepository.addSite(newSite)
            onSuccess?.invoke()
        }
    }
}

data class AddSiteState(
    val name: String = "",
    val description: String = "",
    val riverName: String = "",
    val latitudeText: String = "",
    val longitudeText: String = "",
    val address: String = "",
    val errorMessage: String? = null
)
