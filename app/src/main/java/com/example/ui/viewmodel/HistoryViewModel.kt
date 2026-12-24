package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PickHistoryRepository
import com.example.data.local.PickMode
import com.example.data.local.PickRecord
import com.example.data.local.PickStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HistoryUiState(
    val allRecords: List<PickRecord> = emptyList(),
    val filteredRecords: List<PickRecord> = emptyList(),
    val selectedFilter: PickStatus? = null,
    val totalCount: Int = 0,
    val passedCount: Int = 0,
    val aiScanCount: Int = 0
)

class HistoryViewModel(
    private val repository: PickHistoryRepository
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow<PickStatus?>(null)
    val selectedFilter: StateFlow<PickStatus?> = _selectedFilter.asStateFlow()

    val uiState: StateFlow<HistoryUiState> = combine(
        repository.allRecords,
        _selectedFilter
    ) { records, filter ->
        val filtered = if (filter == null) {
            records
        } else {
            records.filter { PickStatus.fromDb(it.status) == filter }
        }
        HistoryUiState(
            allRecords = records,
            filteredRecords = filtered,
            selectedFilter = filter,
            totalCount = records.size,
            passedCount = records.count { PickStatus.fromDb(it.status) == PickStatus.PASSED },
            aiScanCount = records.count {
                val m = PickMode.fromDb(it.mode)
                m == PickMode.CAMERA_FAIR || m == PickMode.CAMERA_BACK_ROW || m == PickMode.SHEET_AI
            }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HistoryUiState()
    )

    fun setFilter(status: PickStatus?) {
        _selectedFilter.value = status
    }

    fun updateStatus(id: Int, status: PickStatus) {
        viewModelScope.launch {
            repository.updateStatus(id, status)
        }
    }

    fun deleteRecord(id: Int) {
        viewModelScope.launch {
            repository.delete(id)
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            repository.clearAll()
        }
    }
}
