package eu.tutorials.waterlevelapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.tutorials.waterlevelapp.repository.WaterReadingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SubmissionSuccessState(
    val submissionId: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val siteName: String? = null,
    val waterLevel: Double? = null,
    val isSynced: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class SubmissionSuccessViewModel @Inject constructor(
    private val waterReadingRepository: WaterReadingRepository
) : ViewModel() {

    private val _state = MutableStateFlow(SubmissionSuccessState())
    val state: StateFlow<SubmissionSuccessState> = _state.asStateFlow()

    fun loadSubmissionDetails(submissionId: String) {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    submissionId = submissionId,
                    isLoading = true
                )
            }

            // Load reading details
            val readingResult = waterReadingRepository.getReadingById(submissionId)
            readingResult.fold(
                onSuccess = { reading ->
                    if (reading != null) {
                        _state.update {
                            it.copy(
                                timestamp = reading.timestamp,
                                siteName = reading.siteName,
                                waterLevel = reading.waterLevel,
                                isSynced = reading.isSynced,
                                isLoading = false
                            )
                        }
                    } else {
                        _state.update {
                            it.copy(
                                isLoading = false,
                                error = "Submission not found"
                            )
                        }
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = "Failed to load submission: ${e.message}"
                        )
                    }
                }
            )
        }
    }
}