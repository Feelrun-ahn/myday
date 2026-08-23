package kr.myday.app.ui.scan

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kr.myday.app.data.ocr.TimetableOcr
import kr.myday.app.data.repo.TimetableRepository
import javax.inject.Inject

enum class ScanStage { PICK, READING, REVIEW, DONE }

data class ScanState(
    val stage: ScanStage = ScanStage.PICK,
    /** [요일 1~5][교시 1~7] 격자. 빈 문자열은 공강. */
    val grid: List<List<String>> = blankGrid(),
    val periodCount: Int = 7,
    val warning: String? = null,
    val error: String? = null,
    val repeatWeekly: Boolean = true,
) {
    fun at(day: Int, period: Int): String =
        grid.getOrNull(day - 1)?.getOrNull(period - 1).orEmpty()

    val filledCount: Int get() = grid.sumOf { col -> col.count { it.isNotBlank() } }

    companion object {
        fun blankGrid(): List<List<String>> = List(5) { List(7) { "" } }
    }
}

/**
 * 시간표 사진 읽기.
 *
 * 읽은 결과를 바로 저장하지 않고 **반드시 확인 화면을 거친다.**
 * OCR 은 틀릴 수 있고, 틀린 시간표가 조용히 저장되면 없느니만 못하다.
 */
@HiltViewModel
class ScanViewModel @Inject constructor(
    private val ocr: TimetableOcr,
    private val timetable: TimetableRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ScanState())
    val state: StateFlow<ScanState> = _state.asStateFlow()

    fun read(uri: Uri) = viewModelScope.launch {
        _state.update { it.copy(stage = ScanStage.READING, error = null, warning = null) }

        val result = ocr.read(uri)
        val parsed = result.getOrNull()

        if (parsed == null || parsed.isEmpty) {
            _state.update {
                it.copy(
                    stage = ScanStage.PICK,
                    error = "사진에서 시간표를 읽지 못했어요. 표 전체가 나오게, 밝은 곳에서 똑바로 찍어보세요.",
                )
            }
            return@launch
        }

        val grid = MutableList(5) { MutableList(7) { "" } }
        var maxPeriod = 6
        parsed.cells.forEach { cell ->
            if (cell.dayIndex in 0..4 && cell.period in 1..7) {
                grid[cell.dayIndex][cell.period - 1] = cell.subject
                if (cell.period > maxPeriod) maxPeriod = cell.period
            }
        }

        _state.update {
            it.copy(
                stage = ScanStage.REVIEW,
                grid = grid.map { col -> col.toList() },
                periodCount = maxPeriod,
                warning = if (parsed.looksUnreliable) {
                    "일부를 제대로 못 읽었을 수 있어요. 저장하기 전에 확인해 주세요."
                } else null,
            )
        }
    }

    fun edit(day: Int, period: Int, value: String) = _state.update { s ->
        s.copy(
            grid = s.grid.mapIndexed { di, col ->
                if (di != day - 1) col
                else col.mapIndexed { pi, v -> if (pi == period - 1) value.take(12) else v }
            }
        )
    }

    fun setPeriodCount(value: Int) = _state.update { it.copy(periodCount = value.coerceIn(4, 7)) }
    fun setRepeatWeekly(value: Boolean) = _state.update { it.copy(repeatWeekly = value) }
    fun reset() { _state.value = ScanState() }
    fun clearError() = _state.update { it.copy(error = null) }

    fun save(onDone: () -> Unit) = viewModelScope.launch {
        val s = _state.value
        val entries = buildList {
            (1..5).forEach { day ->
                (1..s.periodCount).forEach { period ->
                    val subject = s.at(day, period)
                    if (subject.isNotBlank()) add(Triple(day, period, subject))
                }
            }
        }
        // 사진으로 넣는 건 보통 학기 시간표라 매주 반복이 기본이다.
        timetable.saveWeekly(entries, replaceAll = s.repeatWeekly)
        _state.update { it.copy(stage = ScanStage.DONE) }
        onDone()
    }
}
