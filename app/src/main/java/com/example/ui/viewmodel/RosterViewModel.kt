package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.ClassroomAiService
import com.example.data.local.PickHistoryRepository
import com.example.data.local.PickMode
import com.example.data.local.PickStatus
import com.example.data.local.RosterRepository
import com.example.data.local.StudentEntry
import com.example.data.local.UserPrefsRepository
import com.example.util.ImageUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

private const val TAG = "RosterVM"

data class RosterPickState(
    val isSpinning: Boolean = false,
    val tickerName: String? = null,
    val winner: StudentEntry? = null,
    val aiCallout: String? = null,
    val aiQuestion: String? = null,
    val isLoadingAiNote: Boolean = false,
    val isScanningSheet: Boolean = false,
    val lastRecordId: Int? = null,
    val lastStatus: PickStatus = PickStatus.PENDING,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null,
    val subject: String = "Chung"
)

class RosterViewModel(
    private val rosterRepository: RosterRepository,
    private val historyRepository: PickHistoryRepository,
    private val aiService: ClassroomAiService,
    private val prefsRepository: UserPrefsRepository
) : ViewModel() {

    val students: StateFlow<List<StudentEntry>> = rosterRepository.allStudents
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _pickState = MutableStateFlow(RosterPickState())
    val pickState: StateFlow<RosterPickState> = _pickState.asStateFlow()

    private var spinJob: Job? = null

    init {
        viewModelScope.launch {
            prefsRepository.selectedSubject.collect { subject ->
                _pickState.update { it.copy(subject = subject) }
            }
        }
    }

    fun clearMessages() {
        _pickState.update { it.copy(feedbackMessage = null, errorMessage = null) }
    }

    fun addSingleStudent(name: String) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            rosterRepository.addStudent(cleaned)
            _pickState.update { it.copy(feedbackMessage = "Đã thêm \"$cleaned\"") }
        }
    }

    fun addBulkStudents(rawText: String) {
        val names = rawText
            .split('\n', ',', ';')
            .map { line ->
                line.replace(Regex("^\\s*\\d+[.)\\s-]+"), "").trim()
            }
            .filter { it.isNotEmpty() }

        if (names.isEmpty()) return
        viewModelScope.launch {
            rosterRepository.addStudents(names)
            _pickState.update { it.copy(feedbackMessage = "Đã thêm ${names.size} học sinh vào danh sách.") }
        }
    }

    fun scanRosterFromPhotoUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _pickState.update {
                it.copy(isScanningSheet = true, errorMessage = null, feedbackMessage = null)
            }
            try {
                val bitmap = ImageUtils.loadScaledBitmapFromUri(context, uri)
                if (bitmap == null) {
                    _pickState.update {
                        it.copy(
                            isScanningSheet = false,
                            errorMessage = "Không thể đọc ảnh đã chọn."
                        )
                    }
                    return@launch
                }
                val result = aiService.extractNamesFromSheet(bitmap)
                if (result.names.isEmpty()) {
                    _pickState.update {
                        it.copy(
                            isScanningSheet = false,
                            errorMessage = result.note.ifBlank {
                                "Không tìm thấy tên học sinh rõ ràng trong ảnh."
                            }
                        )
                    }
                    return@launch
                }
                rosterRepository.addStudents(result.names)
                _pickState.update {
                    it.copy(
                        isScanningSheet = false,
                        feedbackMessage = "AI đã trích xuất và thêm ${result.names.size} học sinh!"
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Sheet scan timed out", e)
                _pickState.update {
                    it.copy(
                        isScanningSheet = false,
                        errorMessage = "Quá thời gian quét ảnh AI. Vui lòng thử lại."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to scan roster sheet", e)
                _pickState.update {
                    it.copy(
                        isScanningSheet = false,
                        errorMessage = e.localizedMessage ?: "Quét danh sách thất bại."
                    )
                }
            }
        }
    }

    fun spinRandomStudent() {
        val currentList = students.value
        val eligible = currentList.filter { !it.isCalled && !it.isAbsent }
        if (currentList.isEmpty()) {
            _pickState.update { it.copy(errorMessage = "Hãy thêm hoặc quét danh sách học sinh trước.") }
            return
        }
        if (eligible.isEmpty()) {
            _pickState.update {
                it.copy(errorMessage = "Tất cả học sinh có mặt đều đã được gọi! Hãy đặt lại lượt.")
            }
            return
        }

        spinJob?.cancel()
        spinJob = viewModelScope.launch {
            val winner = eligible[Random.nextInt(eligible.size)]
            _pickState.update {
                it.copy(
                    isSpinning = true,
                    winner = null,
                    aiCallout = null,
                    aiQuestion = null,
                    lastRecordId = null,
                    lastStatus = PickStatus.PENDING,
                    errorMessage = null
                )
            }

            val steps = if (eligible.size == 1) 5 else 15
            var prevName: String? = null
            for (i in 0 until steps) {
                val display = if (eligible.size > 1) {
                    eligible.filterNot { it.name == prevName }.random(Random).name
                } else {
                    winner.name
                }
                prevName = display
                _pickState.update { it.copy(tickerName = display) }
                delay((55L + i * 11L).coerceAtMost(210L))
            }

            rosterRepository.markCalled(winner.id, true)
            val recordId = historyRepository.recordPick(
                label = winner.name,
                positionHint = "Chọn ngẫu nhiên từ danh sách",
                subject = _pickState.value.subject,
                mode = PickMode.ROSTER,
                callout = "Mời ${winner.name} lên trả bài!",
                question = "",
                status = PickStatus.PENDING
            )

            _pickState.update {
                it.copy(
                    isSpinning = false,
                    tickerName = winner.name,
                    winner = winner.copy(isCalled = true),
                    lastRecordId = recordId,
                    lastStatus = PickStatus.PENDING
                )
            }
        }
    }

    fun requestAiCalloutForWinner() {
        val currentWinner = _pickState.value.winner ?: return
        val currentSubject = _pickState.value.subject
        viewModelScope.launch {
            _pickState.update { it.copy(isLoadingAiNote = true, errorMessage = null) }
            try {
                val result = aiService.generateCallout(currentWinner.name, currentSubject)
                _pickState.update {
                    it.copy(
                        isLoadingAiNote = false,
                        aiCallout = result.callout,
                        aiQuestion = result.question
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Callout generation timed out", e)
                _pickState.update {
                    it.copy(
                        isLoadingAiNote = false,
                        errorMessage = "Quá thời gian tạo câu hỏi AI."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Callout generation failed", e)
                _pickState.update {
                    it.copy(
                        isLoadingAiNote = false,
                        errorMessage = e.localizedMessage ?: "Không thể tạo lời gọi từ AI."
                    )
                }
            }
        }
    }

    fun updateWinnerStatus(status: PickStatus) {
        val recordId = _pickState.value.lastRecordId ?: return
        _pickState.update { it.copy(lastStatus = status) }
        viewModelScope.launch {
            historyRepository.updateStatus(recordId, status)
        }
    }

    fun toggleCalled(student: StudentEntry) {
        viewModelScope.launch {
            rosterRepository.markCalled(student.id, !student.isCalled)
        }
    }

    fun toggleAbsent(student: StudentEntry) {
        viewModelScope.launch {
            rosterRepository.markAbsent(student.id, !student.isAbsent)
        }
    }

    fun deleteStudent(student: StudentEntry) {
        viewModelScope.launch {
            rosterRepository.delete(student.id)
        }
    }

    fun resetRound() {
        viewModelScope.launch {
            rosterRepository.resetRound()
            _pickState.update {
                it.copy(
                    winner = null,
                    tickerName = null,
                    aiCallout = null,
                    aiQuestion = null,
                    feedbackMessage = "Đã đặt lại trạng thái cho toàn bộ lớp!"
                )
            }
        }
    }

    fun clearAllStudents() {
        viewModelScope.launch {
            rosterRepository.clearAll()
            _pickState.update {
                it.copy(
                    winner = null,
                    tickerName = null,
                    aiCallout = null,
                    aiQuestion = null
                )
            }
        }
    }

    override fun onCleared() {
        spinJob?.cancel()
        super.onCleared()
    }
}
