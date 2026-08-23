package kr.myday.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kr.myday.app.data.prefs.SettingsStore
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject

data class DdayState(
    val title: String = "",
    val year: String = "",
    val month: String = "",
    val day: String = "",
    val hasExisting: Boolean = false,
    val error: String? = null,
) {
    val date: LocalDate?
        get() = runCatching {
            LocalDate.of(year.toInt(), month.toInt(), day.toInt())
        }.getOrNull()

    val canSave: Boolean get() = title.isNotBlank() && date != null

    /** 저장 전에 며칠 남았는지 미리 보여준다. */
    val preview: String?
        get() {
            val d = date ?: return null
            val days = ChronoUnit.DAYS.between(LocalDate.now(), d)
            return when {
                days == 0L -> "오늘이에요"
                days > 0 -> "$days 일 남았어요"
                else -> "이미 지난 날짜예요"
            }
        }
}

@HiltViewModel
class DdayViewModel @Inject constructor(
    private val settings: SettingsStore,
) : ViewModel() {

    private val _state = MutableStateFlow(DdayState())
    val state: StateFlow<DdayState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val s = settings.current()
            val d = s.ddayDate
            _state.value = DdayState(
                title = s.ddayTitle,
                year = d?.year?.toString() ?: LocalDate.now().year.toString(),
                month = d?.monthValue?.toString().orEmpty(),
                day = d?.dayOfMonth?.toString().orEmpty(),
                hasExisting = s.hasDday,
            )
        }
    }

    fun setTitle(v: String) = _state.update { it.copy(title = v.take(20), error = null) }
    fun setYear(v: String) = _state.update { it.copy(year = digits(v, 4), error = null) }
    fun setMonth(v: String) = _state.update { it.copy(month = digits(v, 2), error = null) }
    fun setDay(v: String) = _state.update { it.copy(day = digits(v, 2), error = null) }

    private fun digits(v: String, max: Int) = v.filter { it.isDigit() }.take(max)

    fun save(onSaved: () -> Unit) = viewModelScope.launch {
        val s = _state.value
        val date = s.date
        if (date == null) {
            _state.update { it.copy(error = "날짜를 확인해 주세요.") }
            return@launch
        }
        settings.setDday(s.title, date)
        onSaved()
    }

    fun clear(onCleared: () -> Unit) = viewModelScope.launch {
        settings.setDday("", null)
        onCleared()
    }
}
