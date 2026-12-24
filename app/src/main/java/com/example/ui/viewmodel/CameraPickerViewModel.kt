package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.ClassroomAiService
import com.example.data.ai.DetectedStudent
import com.example.data.local.PickHistoryRepository
import com.example.data.local.PickMode
import com.example.data.local.PickStatus
import com.example.data.local.UserPrefsRepository
import com.example.util.ImageUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

private const val TAG = "CameraPickerVM"

sealed interface CameraAiPhase {
    data object Viewfinder : CameraAiPhase
    data object Analyzing : CameraAiPhase
    data object Roulette : CameraAiPhase
    data object Result : CameraAiPhase
    data class EmptyDetection(val summary: String) : CameraAiPhase
    data class Error(val message: String) : CameraAiPhase
}

data class CameraPickerUiState(
    val phase: CameraAiPhase = CameraAiPhase.Viewfinder,
    val capturedBitmap: Bitmap? = null,
    val sceneSummary: String = "",
    val detectedStudents: List<DetectedStudent> = emptyList(),
    val calledStudentIds: Set<Int> = emptySet(),
    val highlightedStudentId: Int? = null,
    val selectedStudent: DetectedStudent? = null,
    val lastHistoryRecordId: Int? = null,
    val lastSavedStatus: PickStatus = PickStatus.PENDING,
    val isSheetDetected: Boolean = false,
    val pickMode: PickMode = PickMode.CAMERA_FAIR,
    val subject: String = "Chung",
    val tickCounter: Int = 0,
    val winPulseCounter: Int = 0,
    val infoBanner: String? = null
) {
    val remainingCount: Int
        get() = (detectedStudents.size - calledStudentIds.size).coerceAtLeast(0)
}

class CameraPickerViewModel(
    private val aiService: ClassroomAiService,
    private val historyRepository: PickHistoryRepository,
    private val prefsRepository: UserPrefsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CameraPickerUiState())
    val uiState: StateFlow<CameraPickerUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null

    init {
        viewModelScope.launch {
            prefsRepository.selectedSubject.collect { subject ->
                _uiState.update { it.copy(subject = subject) }
            }
        }
        viewModelScope.launch {
            prefsRepository.selectedMode.collect { mode ->
                if (mode == PickMode.CAMERA_FAIR || mode == PickMode.CAMERA_BACK_ROW) {
                    _uiState.update { it.copy(pickMode = mode) }
                }
            }
        }
    }

    fun setSubject(subject: String) {
        val cleaned = subject.trim().ifBlank { "Chung" }
        _uiState.update { it.copy(subject = cleaned) }
        viewModelScope.launch { prefsRepository.setSubject(cleaned) }
    }

    fun setPickMode(mode: PickMode) {
        _uiState.update { it.copy(pickMode = mode) }
        viewModelScope.launch { prefsRepository.setMode(mode) }
    }

    fun clearInfoBanner() {
        _uiState.update { it.copy(infoBanner = null) }
    }

    fun onPhotoFileCaptured(path: String) {
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val bitmap = ImageUtils.loadScaledBitmapFromFile(path)
            if (bitmap == null) {
                _uiState.update {
                    it.copy(phase = CameraAiPhase.Error("Không thể đọc ảnh vừa chụp. Vui lòng thử lại."))
                }
                return@launch
            }
            analyzeBitmap(bitmap)
        }
    }

    fun onPhotoUriSelected(context: Context, uri: Uri) {
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val bitmap = ImageUtils.loadScaledBitmapFromUri(context, uri)
            if (bitmap == null) {
                _uiState.update {
                    it.copy(phase = CameraAiPhase.Error("Không thể tải ảnh đã chọn. Hãy chọn ảnh JPG/PNG khác."))
                }
                return@launch
            }
            analyzeBitmap(bitmap)
        }
    }

    fun retryAnalysis() {
        val bitmap = _uiState.value.capturedBitmap ?: return
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            analyzeBitmap(bitmap)
        }
    }

    private suspend fun analyzeBitmap(bitmap: Bitmap) {
        val currentSubject = _uiState.value.subject
        _uiState.update {
            it.copy(
                phase = CameraAiPhase.Analyzing,
                capturedBitmap = bitmap,
                detectedStudents = emptyList(),
                calledStudentIds = emptySet(),
                highlightedStudentId = null,
                selectedStudent = null,
                lastHistoryRecordId = null,
                lastSavedStatus = PickStatus.PENDING,
                sceneSummary = "",
                isSheetDetected = false,
                infoBanner = null
            )
        }

        try {
            val result = aiService.analyzeClassroomPhoto(bitmap, currentSubject)
            if (result.students.isEmpty()) {
                _uiState.update {
                    it.copy(
                        phase = CameraAiPhase.EmptyDetection(
                            result.sceneSummary.ifBlank {
                                "Chưa nhận diện được học sinh rõ ràng trong ảnh. Hãy thử chụp gần và đủ sáng hơn nhé!"
                            }
                        )
                    )
                }
                return
            }

            _uiState.update {
                it.copy(
                    detectedStudents = result.students,
                    sceneSummary = result.sceneSummary,
                    isSheetDetected = result.isSheetDetected
                )
            }
            spinAmongAvailable(result.students, emptySet())
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI analysis timed out", e)
            _uiState.update {
                it.copy(
                    phase = CameraAiPhase.Error("Quá thời gian kết nối AI. Vui lòng kiểm tra mạng và thử lại.")
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI classroom analysis failed", e)
            _uiState.update {
                it.copy(
                    phase = CameraAiPhase.Error(
                        e.localizedMessage ?: "Không thể phân tích ảnh bằng AI. Vui lòng thử lại."
                    )
                )
            }
        }
    }

    fun spinNextFromSamePhoto() {
        val state = _uiState.value
        val all = state.detectedStudents
        if (all.isEmpty()) return

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val available = all.filterNot { it.id in state.calledStudentIds }
            if (available.isEmpty()) {
                _uiState.update {
                    it.copy(
                        calledStudentIds = emptySet(),
                        infoBanner = "Đã gọi hết cả nhóm! Bắt đầu lượt quay mới."
                    )
                }
                spinAmongAvailable(all, emptySet())
            } else {
                spinAmongAvailable(all, state.calledStudentIds)
            }
        }
    }

    private suspend fun spinAmongAvailable(
        allStudents: List<DetectedStudent>,
        alreadyCalled: Set<Int>
    ) {
        val pool = allStudents.filterNot { it.id in alreadyCalled }
        if (pool.isEmpty()) return

        val winner = pickFairly(pool, _uiState.value.pickMode)

        _uiState.update {
            it.copy(
                phase = CameraAiPhase.Roulette,
                selectedStudent = null,
                lastHistoryRecordId = null,
                lastSavedStatus = PickStatus.PENDING
            )
        }

        // Animated spotlight roulette hopping across detected students
        val hops = when {
            pool.size <= 1 -> 4
            pool.size <= 3 -> 10
            else -> 14
        }
        var lastId: Int? = null
        for (step in 0 until hops) {
            val candidate = if (pool.size > 1) {
                pool.filterNot { it.id == lastId }.random(Random)
            } else {
                pool.first()
            }
            lastId = candidate.id
            _uiState.update {
                it.copy(
                    highlightedStudentId = candidate.id,
                    tickCounter = it.tickCounter + 1
                )
            }
            val delayMs = (60L + (step * step * 1.4).toLong()).coerceAtMost(240L)
            delay(delayMs)
        }

        val state = _uiState.value
        val modeUsed = if (state.isSheetDetected) PickMode.SHEET_AI else state.pickMode
        val newRecordId = historyRepository.recordPick(
            label = winner.label,
            positionHint = winner.description,
            subject = state.subject,
            mode = modeUsed,
            callout = winner.callout,
            question = winner.question,
            status = PickStatus.PENDING
        )

        _uiState.update {
            it.copy(
                phase = CameraAiPhase.Result,
                highlightedStudentId = winner.id,
                selectedStudent = winner,
                calledStudentIds = alreadyCalled + winner.id,
                lastHistoryRecordId = newRecordId,
                lastSavedStatus = PickStatus.PENDING,
                winPulseCounter = it.winPulseCounter + 1
            )
        }
    }

    private fun pickFairly(
        pool: List<DetectedStudent>,
        mode: PickMode
    ): DetectedStudent {
        if (pool.size == 1) return pool.first()
        if (mode == PickMode.CAMERA_BACK_ROW) {
            val weighted = buildList {
                pool.forEach { student ->
                    val weight = when (student.rowZone) {
                        "BACK" -> 3
                        "MIDDLE" -> 2
                        else -> 1
                    }
                    repeat(weight) { add(student) }
                }
            }
            return weighted[Random.nextInt(weighted.size)]
        }
        return pool[Random.nextInt(pool.size)]
    }

    fun updateWinnerStatus(status: PickStatus) {
        val recordId = _uiState.value.lastHistoryRecordId ?: return
        _uiState.update { it.copy(lastSavedStatus = status) }
        viewModelScope.launch {
            historyRepository.updateStatus(recordId, status)
        }
    }

    fun returnToViewfinder() {
        activeJob?.cancel()
        _uiState.update {
            it.copy(
                phase = CameraAiPhase.Viewfinder,
                capturedBitmap = null,
                detectedStudents = emptyList(),
                calledStudentIds = emptySet(),
                highlightedStudentId = null,
                selectedStudent = null,
                lastHistoryRecordId = null,
                lastSavedStatus = PickStatus.PENDING,
                sceneSummary = "",
                isSheetDetected = false,
                infoBanner = null
            )
        }
    }

    override fun onCleared() {
        activeJob?.cancel()
        super.onCleared()
    }
}
