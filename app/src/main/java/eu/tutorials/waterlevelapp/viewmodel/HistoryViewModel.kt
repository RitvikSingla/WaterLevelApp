package eu.tutorials.waterlevelapp.viewmodel

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.SyncStatus
import eu.tutorials.waterlevelapp.model.WaterReading
import eu.tutorials.waterlevelapp.repository.AuthRepository
import eu.tutorials.waterlevelapp.repository.HistoryFilter
import eu.tutorials.waterlevelapp.repository.HistoryRepository
import eu.tutorials.waterlevelapp.repository.ReadingStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

data class HistoryState(
    val readings: List<WaterReading> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val hasMore: Boolean = true,
    val currentPage: Int = 0,
    val totalCount: Int = 0,
    
    // Filter state
    val filter: HistoryFilter = HistoryFilter(),
    val availableSites: List<MonitoringSite> = emptyList(),
    val isFilterExpanded: Boolean = false,
    
    // Search state
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    
    // Export state
    val isExporting: Boolean = false,
    val exportProgress: String = "",
    
    // Stats
    val stats: ReadingStats? = null,
    
    // Selection state for bulk operations
    val selectedReadings: Set<String> = emptySet(),
    val isSelectionMode: Boolean = false,
    
    // Detail view state
    val selectedReading: WaterReading? = null,
    val isDetailViewOpen: Boolean = false,
    
    // Edit state
    val isEditing: Boolean = false,
    val editingReading: WaterReading? = null,
    val canEdit: Boolean = false,
    
    // Delete confirmation
    val showDeleteConfirmation: Boolean = false,
    val readingToDelete: String? = null
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val historyRepository: HistoryRepository,
    private val authRepository: AuthRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _state = MutableStateFlow(HistoryState())
    val state: StateFlow<HistoryState> = _state.asStateFlow()

    companion object {
        private const val TAG = "HistoryViewModel"
        private const val PAGE_SIZE = 20
        private const val EDIT_TIME_LIMIT_HOURS = 24
    }

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            
            // Load available sites for filter
            loadAvailableSites()
            
            // Set default filter to current user
            val uid = authRepository.getCurrentUserId()
            val defaultFilter = HistoryFilter(userId = uid)
            _state.value = _state.value.copy(filter = defaultFilter)
            
            // Load initial readings
            loadReadings(refresh = true)
            
            // Load stats
            loadStats()
        }
    }

    fun restrictToCurrentUser() {
        viewModelScope.launch {
            val uid = authRepository.getCurrentUserId()
            val current = _state.value.filter
            val newFilter = current.copy(userId = uid)
            _state.value = _state.value.copy(filter = newFilter)
            loadReadings(refresh = true)
            loadStats()
        }
    }

    private suspend fun loadAvailableSites() {
        historyRepository.getAllSitesForFilter().fold(
            onSuccess = { sites ->
                _state.value = _state.value.copy(availableSites = sites)
            },
            onFailure = { error ->
                Log.e(TAG, "Error loading sites for filter", error)
            }
        )
    }

    fun loadReadings(refresh: Boolean = false) {
        viewModelScope.launch {
            if (refresh) {
                _state.value = _state.value.copy(
                    isLoading = true,
                    currentPage = 0,
                    readings = emptyList(),
                    hasMore = true,
                    error = null
                )
            } else {
                _state.value = _state.value.copy(isLoadingMore = true)
            }

            val currentState = _state.value
            val page = if (refresh) 0 else currentState.currentPage

            historyRepository.getReadingsWithFilter(
                filter = currentState.filter.copy(searchQuery = currentState.searchQuery),
                page = page,
                pageSize = PAGE_SIZE
            ).fold(
                onSuccess = { historyPage ->
                    val newReadings = if (refresh) {
                        historyPage.readings
                    } else {
                        currentState.readings + historyPage.readings
                    }

                    _state.value = _state.value.copy(
                        readings = newReadings,
                        isLoading = false,
                        isLoadingMore = false,
                        hasMore = historyPage.hasMore,
                        currentPage = page + 1,
                        totalCount = historyPage.totalCount,
                        error = null
                    )
                },
                onFailure = { error ->
                    Log.e(TAG, "Error loading readings", error)
                    _state.value = _state.value.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        error = error.message ?: "Failed to load readings"
                    )
                }
            )
        }
    }

    fun loadMoreReadings() {
        if (_state.value.hasMore && !_state.value.isLoadingMore) {
            loadReadings(refresh = false)
        }
    }

    fun updateFilter(newFilter: HistoryFilter) {
        _state.value = _state.value.copy(filter = newFilter)
        loadReadings(refresh = true)
        loadStats()
    }

    fun updateSearchQuery(query: String) {
        _state.value = _state.value.copy(searchQuery = query)
        if (query.length >= 2 || query.isEmpty()) {
            loadReadings(refresh = true)
        }
    }

    fun toggleSearchActive() {
        val isActive = !_state.value.isSearchActive
        _state.value = _state.value.copy(
            isSearchActive = isActive,
            searchQuery = if (!isActive) "" else _state.value.searchQuery
        )
        if (!isActive) {
            loadReadings(refresh = true)
        }
    }

    fun toggleFilterExpanded() {
        _state.value = _state.value.copy(isFilterExpanded = !_state.value.isFilterExpanded)
    }

    private fun loadStats() {
        viewModelScope.launch {
            val currentState = _state.value
            historyRepository.getReadingStats(
                currentState.filter.copy(searchQuery = currentState.searchQuery)
            ).fold(
                onSuccess = { stats ->
                    _state.value = _state.value.copy(stats = stats)
                },
                onFailure = { error ->
                    Log.e(TAG, "Error loading stats", error)
                }
            )
        }
    }

    fun exportToCSV() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isExporting = true, exportProgress = "Preparing CSV export...")
            
            try {
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                val fileName = "water_readings_$timestamp.csv"
                val outputFile = File(context.getExternalFilesDir(null), fileName)
                
                _state.value = _state.value.copy(exportProgress = "Generating CSV file...")
                
                val currentState = _state.value
                historyRepository.exportToCSV(
                    currentState.filter.copy(searchQuery = currentState.searchQuery),
                    outputFile
                ).fold(
                    onSuccess = { file ->
                        _state.value = _state.value.copy(
                            isExporting = false,
                            exportProgress = ""
                        )
                        shareFile(file, "text/csv")
                    },
                    onFailure = { error ->
                        Log.e(TAG, "Error exporting to CSV", error)
                        _state.value = _state.value.copy(
                            isExporting = false,
                            exportProgress = "",
                            error = "Failed to export CSV: ${error.message}"
                        )
                    }
                )
            } catch (e: Exception) {
                Log.e(TAG, "Error during CSV export", e)
                _state.value = _state.value.copy(
                    isExporting = false,
                    exportProgress = "",
                    error = "Failed to export CSV: ${e.message}"
                )
            }
        }
    }

    fun exportToPDF() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isExporting = true, exportProgress = "Preparing PDF export...")
            
            try {
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                val fileName = "water_readings_report_$timestamp.txt"
                val outputFile = File(context.getExternalFilesDir(null), fileName)
                
                _state.value = _state.value.copy(exportProgress = "Generating PDF report...")
                
                val currentState = _state.value
                historyRepository.exportToPDF(
                    currentState.filter.copy(searchQuery = currentState.searchQuery),
                    outputFile
                ).fold(
                    onSuccess = { file ->
                        _state.value = _state.value.copy(
                            isExporting = false,
                            exportProgress = ""
                        )
                        shareFile(file, "text/plain")
                    },
                    onFailure = { error ->
                        Log.e(TAG, "Error exporting to PDF", error)
                        _state.value = _state.value.copy(
                            isExporting = false,
                            exportProgress = "",
                            error = "Failed to export PDF: ${error.message}"
                        )
                    }
                )
            } catch (e: Exception) {
                Log.e(TAG, "Error during PDF export", e)
                _state.value = _state.value.copy(
                    isExporting = false,
                    exportProgress = "",
                    error = "Failed to export PDF: ${e.message}"
                )
            }
        }
    }

    private fun shareFile(file: File, mimeType: String) {
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            
            val shareIntent = Intent().apply {
                action = Intent.ACTION_SEND
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            
            val chooserIntent = Intent.createChooser(shareIntent, "Share Water Readings Report")
            chooserIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooserIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Error sharing file", e)
            _state.value = _state.value.copy(
                error = "Failed to share file: ${e.message}"
            )
        }
    }

    fun openReadingDetail(reading: WaterReading) {
        val canEdit = canEditReading(reading)
        _state.value = _state.value.copy(
            selectedReading = reading,
            isDetailViewOpen = true,
            canEdit = canEdit
        )
    }

    fun closeReadingDetail() {
        _state.value = _state.value.copy(
            selectedReading = null,
            isDetailViewOpen = false,
            isEditing = false,
            editingReading = null,
            canEdit = false
        )
    }

    fun startEditing() {
        val reading = _state.value.selectedReading
        if (reading != null && canEditReading(reading)) {
            _state.value = _state.value.copy(
                isEditing = true,
                editingReading = reading
            )
        }
    }

    fun cancelEditing() {
        _state.value = _state.value.copy(
            isEditing = false,
            editingReading = null
        )
    }

    fun updateEditingReading(reading: WaterReading) {
        _state.value = _state.value.copy(editingReading = reading)
    }

    fun saveEditedReading() {
        val editingReading = _state.value.editingReading ?: return
        
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            
            historyRepository.updateReading(editingReading).fold(
                onSuccess = {
                    _state.value = _state.value.copy(
                        isLoading = false,
                        isEditing = false,
                        editingReading = null,
                        selectedReading = editingReading
                    )
                    loadReadings(refresh = true)
                },
                onFailure = { error ->
                    Log.e(TAG, "Error updating reading", error)
                    _state.value = _state.value.copy(
                        isLoading = false,
                        error = "Failed to update reading: ${error.message}"
                    )
                }
            )
        }
    }

    fun showDeleteConfirmation(readingId: String) {
        _state.value = _state.value.copy(
            showDeleteConfirmation = true,
            readingToDelete = readingId
        )
    }

    fun hideDeleteConfirmation() {
        _state.value = _state.value.copy(
            showDeleteConfirmation = false,
            readingToDelete = null
        )
    }

    fun deleteReading() {
        val readingId = _state.value.readingToDelete ?: return
        
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            
            historyRepository.deleteReading(readingId).fold(
                onSuccess = {
                    _state.value = _state.value.copy(
                        isLoading = false,
                        showDeleteConfirmation = false,
                        readingToDelete = null,
                        isDetailViewOpen = false,
                        selectedReading = null
                    )
                    loadReadings(refresh = true)
                },
                onFailure = { error ->
                    Log.e(TAG, "Error deleting reading", error)
                    _state.value = _state.value.copy(
                        isLoading = false,
                        error = "Failed to delete reading: ${error.message}"
                    )
                }
            )
        }
    }

    fun toggleSelection(readingId: String) {
        val currentSelection = _state.value.selectedReadings
        val newSelection = if (currentSelection.contains(readingId)) {
            currentSelection - readingId
        } else {
            currentSelection + readingId
        }
        
        _state.value = _state.value.copy(
            selectedReadings = newSelection,
            isSelectionMode = newSelection.isNotEmpty()
        )
    }

    fun clearSelection() {
        _state.value = _state.value.copy(
            selectedReadings = emptySet(),
            isSelectionMode = false
        )
    }

    fun retrySyncForSelected() {
        val selectedIds = _state.value.selectedReadings.toList()
        if (selectedIds.isEmpty()) return
        
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            
            historyRepository.retrySyncForReadings(selectedIds).fold(
                onSuccess = {
                    _state.value = _state.value.copy(
                        isLoading = false,
                        selectedReadings = emptySet(),
                        isSelectionMode = false
                    )
                    loadReadings(refresh = true)
                },
                onFailure = { error ->
                    Log.e(TAG, "Error retrying sync", error)
                    _state.value = _state.value.copy(
                        isLoading = false,
                        error = "Failed to retry sync: ${error.message}"
                    )
                }
            )
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    private fun canEditReading(reading: WaterReading): Boolean {
        val currentTime = System.currentTimeMillis()
        val readingTime = reading.timestamp
        val timeDifference = currentTime - readingTime
        val hoursDifference = timeDifference / (1000 * 60 * 60)
        
        return hoursDifference <= EDIT_TIME_LIMIT_HOURS && 
               reading.syncStatus != SyncStatus.SYNCED
    }

    fun shareReading(reading: WaterReading) {
        try {
            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            val timestamp = dateFormat.format(Date(reading.timestamp))
            
            val shareText = buildString {
                appendLine("Water Level Reading Report")
                appendLine("========================")
                appendLine("Site: ${reading.siteName}")
                appendLine("Water Level: ${reading.waterLevel}m")
                appendLine("Recorded by: ${reading.userName}")
                appendLine("Date & Time: $timestamp")
                appendLine("Status: ${reading.syncStatus.displayName}")
                reading.flow?.let { appendLine("Flow: $it") }
                reading.turbidity?.let { appendLine("Turbidity: $it") }
                reading.temperature?.let { appendLine("Temperature: ${it}°C") }
                reading.remarks?.let { appendLine("Remarks: $it") }
                appendLine()
                appendLine("Location: ${reading.latitude}, ${reading.longitude}")
            }
            
            val shareIntent = Intent().apply {
                action = Intent.ACTION_SEND
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
                putExtra(Intent.EXTRA_SUBJECT, "Water Level Reading - ${reading.siteName}")
            }
            
            val chooserIntent = Intent.createChooser(shareIntent, "Share Reading")
            chooserIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooserIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Error sharing reading", e)
            _state.value = _state.value.copy(
                error = "Failed to share reading: ${e.message}"
            )
        }
    }

    fun loadReadingById(readingId: String) {
        viewModelScope.launch {
            try {
                historyRepository.getReadingById(readingId).fold(
                    onSuccess = { reading ->
                        reading?.let { openReadingDetail(it) }
                            ?: run {
                                _state.value = _state.value.copy(
                                    error = "Reading not found",
                                    isDetailViewOpen = false
                                )
                            }
                    },
                    onFailure = { error ->
                        _state.value = _state.value.copy(
                            error = "Failed to load reading: ${error.message}",
                            isDetailViewOpen = false
                        )
                    }
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    error = "Failed to load reading: ${e.message}",
                    isDetailViewOpen = false
                )
            }
        }
    }
}