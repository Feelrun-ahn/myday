package kr.myday.app.ui.timetable

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kr.myday.app.core.util.PeriodTimes
import kr.myday.app.core.util.DAY_KO
import kr.myday.app.core.util.weekStart
import kr.myday.app.data.repo.RefreshCoordinator
import kr.myday.app.data.repo.TimetableRepository
import kr.myday.app.domain.model.Lesson
import kr.myday.app.domain.model.TodoKind
import java.time.LocalDate
import javax.inject.Inject

/** 직접 입력할 칸. */
data class EditTarget(
    val date: java.time.LocalDate,
    val period: Int,
    val draft: String = "",
)

data class WeekState(
    val weekStart: LocalDate = LocalDate.now().weekStart(),
    val lessons: List<Lesson> = emptyList(),
    val refreshing: Boolean = false,
    val selected: Lesson? = null,
    /** 직접 입력 중인 칸. null 이면 입력창이 닫혀 있다. */
    val editing: EditTarget? = null,
    val periodTimes: PeriodTimes = PeriodTimes.DEFAULT,
    val schoolLabel: String = "",
    /** 불러오기가 실패했는지. 빈 칸이 '수업 없음' 인지 '못 받아옴' 인지 구분해야 한다. */
    val loadFailed: Boolean = false,
    /** 이 주에 걸린 수행평가. 시간표 칸에 점으로 표시한다. */
    val assessments: List<kr.myday.app.domain.model.Todo> = emptyList(),
) {
    val weekEnd: LocalDate get() = weekStart.plusDays(4)
    val isCurrentWeek: Boolean get() = weekStart == LocalDate.now().weekStart()
    val maxPeriod: Int get() = (lessons.maxOfOrNull { it.period } ?: 6).coerceIn(6, 8)
    val hasChanges: Boolean get() = lessons.any { it.changed }

    /** 이 주에서 수업이 하나도 없는 평일. */
    val emptyDays: List<LocalDate>
        get() = (0..4).map { weekStart.plusDays(it.toLong()) }
            .filter { d -> lessons.none { it.date == d } }

    /**
     * 학교가 아직 안 올린 상태인지.
     *
     * 며칠은 채워져 있는데 나머지가 비었다면 학교가 순차로 입력하는 중이다.
     * 통째로 비었다면 방학이거나 조회 조건이 안 맞는 것이라 다른 안내가 맞다.
     */
    val partiallyEmpty: Boolean
        get() = !loadFailed && lessons.isNotEmpty() && emptyDays.isNotEmpty()

    /** "수·목·금" 처럼 읽어주기 위한 라벨. */
    val emptyDaysLabel: String
        get() = emptyDays.joinToString("·") { DAY_KO[it.dayOfWeek.value - 1] }

    /** 그 칸에 수행평가가 있는지. 시간표에서 점으로 표시한다. */
    fun assessmentAt(dayOfWeek: Int, period: Int): kr.myday.app.domain.model.Todo? {
        val date = dateOf(dayOfWeek)
        return assessments.firstOrNull { !it.done && it.dueDate == date && it.period == period }
    }

    fun at(dayOfWeek: Int, period: Int): Lesson? =
        lessons.firstOrNull { it.date.dayOfWeek.value == dayOfWeek && it.period == period }

    fun dateOf(dayOfWeek: Int): LocalDate = weekStart.plusDays((dayOfWeek - 1).toLong())
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TimetableViewModel @Inject constructor(
    private val repo: TimetableRepository,
    private val refresh: RefreshCoordinator,
    todos: kr.myday.app.data.cloud.TodoRepository,
    settings: kr.myday.app.data.prefs.SettingsStore,
) : ViewModel() {

    private val weekStart = MutableStateFlow(LocalDate.now().weekStart())
    private val refreshing = MutableStateFlow(false)
    /** 선택된 수업과 입력 중인 칸을 한 흐름에 담는다. 둘은 동시에 열리지 않는다. */
    private data class Selection(
        val lesson: Lesson? = null,
        val editing: EditTarget? = null,
    )

    private val selected = MutableStateFlow(Selection())
    private val loadFailed = MutableStateFlow(false)

    val state: StateFlow<WeekState> = combine(
        weekStart,
        weekStart.flatMapLatest { repo.observe(it, it.plusDays(4)) },
        refreshing,
        selected,
        // 설정·실패여부·수행평가를 한 묶음으로. combine 인자는 5개까지라 접어 넣는다.
        combine(settings.settings, loadFailed, todos.todos) { prefs, failed, all ->
            Triple(prefs, failed, all.filter { it.kind == TodoKind.ASSESSMENT && !it.done })
        },
    ) { start, lessons, isRefreshing, sel, (prefs, failed, assessments) ->
        WeekState(
            weekStart = start,
            lessons = lessons,
            refreshing = isRefreshing,
            selected = sel.lesson,
            editing = sel.editing,
            periodTimes = prefs.periodTimes,
            schoolLabel = listOfNotNull(
                prefs.schoolName.takeIf { it.isNotBlank() },
                "${prefs.grade}학년 ${prefs.classNum}반".takeIf { prefs.schoolName.isNotBlank() },
            ).joinToString(" · "),
            loadFailed = failed,
            assessments = assessments,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeekState())

    init { loadWeek(weekStart.value) }

    fun showWeek(start: LocalDate) {
        if (start == weekStart.value) return
        weekStart.value = start
        loadWeek(start)
    }

    fun goToToday() = showWeek(LocalDate.now().weekStart())

    /**
     * 사용자가 그 주를 보고 나갈 때 변경 플래그를 해제한다.
     * 화면에 들어오자마자 지우면 표시를 볼 새가 없다.
     */
    fun acknowledgeChanges(week: LocalDate) = viewModelScope.launch {
        repo.acknowledgeChanges(week, week.plusDays(4))
    }

    fun select(lesson: Lesson?) { selected.value = Selection(lesson = lesson) }

    /** 빈 칸을 눌러 직접 입력을 시작한다. */
    fun startEdit(date: LocalDate, period: Int, current: String = "") {
        selected.value = Selection(editing = EditTarget(date, period, current))
    }

    fun setEditDraft(value: String) = selected.update {
        it.copy(editing = it.editing?.copy(draft = value.take(12)))
    }

    fun cancelEdit() { selected.value = Selection() }

    fun saveEdit() = viewModelScope.launch {
        val target = selected.value.editing ?: return@launch
        repo.setManual(target.date, target.period, target.draft)
        selected.value = Selection()
    }

    /**
     * @param fresh 사용자가 직접 새로고침했는지.
     *   학교가 시간표를 나중에 채워 넣으면 서버 캐시(6시간) 때문에 옛 값이
     *   계속 나온다. 직접 새로고침할 때만 캐시를 건너뛴다.
     */
    private fun loadWeek(start: LocalDate, fresh: Boolean = false) = viewModelScope.launch {
        refreshing.value = true
        val result = runCatching { refresh.refreshWeek(start, fresh) }.getOrNull()
        loadFailed.value = result?.isFailure ?: true
        refreshing.value = false
    }

    /** 새로고침 — 캐시를 건너뛰고 다시 받는다. */
    fun refreshNow() = loadWeek(weekStart.value, fresh = true)
}
