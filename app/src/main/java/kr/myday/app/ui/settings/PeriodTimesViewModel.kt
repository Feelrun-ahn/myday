package kr.myday.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kr.myday.app.core.util.PeriodTimes
import kr.myday.app.core.util.hhmm
import kr.myday.app.core.util.toLocalTimeOrNull
import kr.myday.app.data.prefs.SettingsStore
import kr.myday.app.widget.updateAllWidgets
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

data class PeriodTimesState(
    val times: PeriodTimes = PeriodTimes.DEFAULT,
    val draftStarts: List<String> = emptyList(),
    val draftLunchStart: String = "",
    val draftLunchEnd: String = "",
    val draftLength: String = "",
    val error: String? = null,
)

@HiltViewModel
class PeriodTimesViewModel @Inject constructor(
    private val settings: SettingsStore,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _state = MutableStateFlow(PeriodTimesState())
    val state: StateFlow<PeriodTimesState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val times = settings.current().periodTimes
            _state.value = times.toState()
        }
    }

    private fun PeriodTimes.toState() = PeriodTimesState(
        times = this,
        draftStarts = starts.map { it.hhmm() },
        draftLunchStart = lunchStart.hhmm(),
        draftLunchEnd = lunchEnd.hhmm(),
        draftLength = lessonMinutes.toString(),
    )

    /** 숫자만 입력해도 되게 "0900" → "09:00" 으로 다듬는다. */
    private fun normalize(raw: String): String {
        val digits = raw.filter { it.isDigit() }.take(4)
        return when {
            digits.length <= 2 -> digits
            else -> digits.substring(0, 2) + ":" + digits.substring(2)
        }
    }

    fun setStart(index: Int, raw: String) = _state.update { s ->
        val updated = s.draftStarts.toMutableList()
        if (index in updated.indices) updated[index] = normalize(raw)
        s.copy(draftStarts = updated, error = null)
    }

    fun setLunchStart(raw: String) = _state.update { it.copy(draftLunchStart = normalize(raw), error = null) }
    fun setLunchEnd(raw: String) = _state.update { it.copy(draftLunchEnd = normalize(raw), error = null) }
    fun setLength(raw: String) = _state.update {
        it.copy(draftLength = raw.filter { ch -> ch.isDigit() }.take(3), error = null)
    }

    fun addPeriod() = _state.update { s ->
        val next = s.times.addPeriod()
        s.copy(times = next, draftStarts = s.draftStarts + next.starts.last().hhmm())
    }

    fun removePeriod() = _state.update { s ->
        if (s.draftStarts.size <= 1) return@update s
        s.copy(
            times = s.times.removeLastPeriod(),
            draftStarts = s.draftStarts.dropLast(1),
        )
    }

    fun reset() = viewModelScope.launch {
        settings.resetPeriodTimes()
        _state.value = PeriodTimes.DEFAULT.toState()
        updateAllWidgets(context)
    }

    fun save(onSaved: () -> Unit) = viewModelScope.launch {
        val s = _state.value
        val starts = s.draftStarts.map { it.toLocalTimeOrNull() }
        val badIndex = starts.indexOfFirst { it == null }
        if (badIndex >= 0) {
            _state.update { it.copy(error = "${badIndex + 1}교시 시각을 HH:MM 으로 입력해 주세요.") }
            return@launch
        }
        val lunchStart = s.draftLunchStart.toLocalTimeOrNull()
        val lunchEnd = s.draftLunchEnd.toLocalTimeOrNull()
        if (lunchStart == null || lunchEnd == null) {
            _state.update { it.copy(error = "점심 시각을 HH:MM 으로 입력해 주세요.") }
            return@launch
        }
        val length = s.draftLength.toLongOrNull()
        if (length == null || length !in 20..120) {
            _state.update { it.copy(error = "수업 길이는 20~120분 사이로 넣어 주세요.") }
            return@launch
        }

        val next = PeriodTimes(
            starts = starts.filterNotNull(),
            lessonMinutes = length,
            lunchStart = lunchStart,
            lunchEnd = lunchEnd,
        )
        settings.setPeriodTimes(next)
        // 위젯의 "다음 수업"도 이 값을 쓰므로 바로 다시 그린다.
        updateAllWidgets(context)
        onSaved()
    }
}
