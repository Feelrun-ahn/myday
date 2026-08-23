package kr.myday.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kr.myday.app.core.util.PeriodTimes
import kr.myday.app.core.util.DayRollover
import kr.myday.app.core.util.isSchoolDay
import kr.myday.app.core.util.weekStart
import kr.myday.app.core.util.ymd
import kr.myday.app.data.auth.AuthRepository
import kr.myday.app.data.cloud.TodoRepository
import kr.myday.app.data.local.SupplyDao
import kr.myday.app.domain.model.TodoKind
import kr.myday.app.data.prefs.SettingsStore
import kr.myday.app.data.repo.MealRepository
import kr.myday.app.data.repo.RefreshCoordinator
import kr.myday.app.data.repo.ScheduleRepository
import kr.myday.app.data.repo.TimetableRepository
import kr.myday.app.domain.model.Lesson
import kr.myday.app.domain.model.Todo
import kr.myday.app.domain.model.Meal
import kr.myday.app.domain.model.ScheduleEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/** 로컬(Room)과 Firestore 준비물을 한 타입으로 합쳐 화면에 넘긴다. */
data class SupplyItem(
    val id: String,
    val title: String,
    val done: Boolean,
    val cloud: Boolean,
)

data class TodayState(
    val date: LocalDate = LocalDate.now(),
    val lessons: List<Lesson> = emptyList(),
    val meal: Meal? = null,
    val supplies: List<SupplyItem> = emptyList(),
    val dday: ScheduleEvent? = null,
    val nextSchoolDay: LocalDate? = null,
    val isHoliday: Boolean = false,
    val isVacation: Boolean = false,
    val refreshing: Boolean = false,
    val loggedIn: Boolean = false,
    val periodTimes: PeriodTimes = PeriodTimes.DEFAULT,
    /** 실제로 보여줄 날짜. 오늘 수업이 없거나 하교 후 30분이 지나면 다음 등교일. */
    val displayDate: LocalDate = LocalDate.now(),
    /** 오늘 수업을 왜 안 보여주는지 — "주말이에요" 처럼. */
    val emptyReason: String? = null,
    val assessments: List<Todo> = emptyList(),
    val todos: List<Todo> = emptyList(),
    val ddayLabel: String? = null,
    val ddayDate: LocalDate? = null,
) {
    val hasClasses: Boolean get() = lessons.isNotEmpty()

    /** 오늘이 아니라 앞날을 보여주는 중인가. */
    val showingFutureDay: Boolean get() = displayDate != date
    val periodCount: Int get() = lessons.maxOfOrNull { it.period } ?: 0

    /** 지금 진행 중인 교시. 없으면 null. */
    fun currentPeriod(now: LocalTime = LocalTime.now()): Int? =
        lessons.firstOrNull { periodTimes.isDuring(it.period, now) }?.period

    fun isPast(period: Int, now: LocalTime = LocalTime.now()): Boolean =
        periodTimes.isPast(period, now)

    /**
     * 디데이 칩.
     * 학사일정에서 짐작하지 않는다 — "고사" 라는 단어만 보고 중간고사라고 우기면
     * 사용자가 틀렸다고 느낀다. 직접 정한 것만 보여준다.
     */
    val ddayText: String?
        get() {
            val date = ddayDate ?: return null
            val label = ddayLabel ?: return null
            val days = ChronoUnit.DAYS.between(LocalDate.now(), date)
            return when {
                days == 0L -> "오늘 $label"
                days > 0 -> "D-$days $label"
                else -> null
            }
        }

    /**
     * 보여줄 주의 시작·끝. 주말이면 다음 주를 본다.
     * (displayDate 가 이미 다음 등교일이라 그 주를 잡으면 된다.)
     */
    private val weekFrom: LocalDate get() = displayDate.weekStart()
    private val weekTo: LocalDate get() = weekFrom.plusDays(6)

    private fun inThisWeek(d: LocalDate?) =
        d != null && !d.isBefore(weekFrom) && !d.isAfter(weekTo)

    /** 이번 주 할 일 — 날짜가 있는 것만. 날짜 없는 건 목록에서 본다. */
    val weekTodos: List<Todo>
        get() = todos.filter { !it.done && inThisWeek(it.dueDate) }
            .sortedBy { it.dueDate }

    /** 이번 주 수행평가. */
    val weekAssessments: List<Todo>
        get() = assessments.filter { !it.done && inThisWeek(it.dueDate) }
            .sortedWith(compareBy({ it.dueDate }, { it.period ?: 99 }))

    val hasWeekItems: Boolean get() = weekTodos.isNotEmpty() || weekAssessments.isNotEmpty()

    /** 그 날짜·교시에 수행평가가 있는지 — 시간표에 표시할 때 쓴다. */
    fun assessmentAt(date: LocalDate, period: Int): Todo? =
        assessments.firstOrNull { !it.done && it.dueDate == date && it.period == period }

    fun dateLabel(d: LocalDate?): String? =
        d?.let { "${it.monthValue}/${it.dayOfMonth}" }

    /** 오늘 마감인 수행평가. */
    val todayAssessments: List<Todo>
        get() = assessments.filter { it.dueDate == displayDate && !it.done }

    /** 다가오는 수행평가 — 보여주는 날 기준 그 주 안. */
    val upcomingAssessments: List<Todo>
        get() = assessments.filter { a ->
            val due = a.dueDate ?: return@filter false
            !a.done && due.isAfter(displayDate) && due.isBefore(displayDate.plusDays(8))
        }.sortedBy { it.dueDate }

    fun ddayOf(todo: Todo): String? = todo.dueDate?.let {
        when (val d = ChronoUnit.DAYS.between(displayDate, it)) {
            0L -> "오늘"
            in 1..999 -> "D-$d"
            else -> null
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel @Inject constructor(
    private val timetable: TimetableRepository,
    private val meals: MealRepository,
    private val schedule: ScheduleRepository,
    private val supplyDao: SupplyDao,
    private val todos: TodoRepository,
    private val auth: AuthRepository,
    private val refresh: RefreshCoordinator,
    private val settings: SettingsStore,
) : ViewModel() {

    private val today = MutableStateFlow(LocalDate.now())
    private val extras = MutableStateFlow(TodayExtras())

    private data class TodayExtras(
        val dday: ScheduleEvent? = null,
        val isHoliday: Boolean = false,
        val nextSchoolDay: LocalDate? = null,
        val refreshing: Boolean = false,
        val periodTimes: PeriodTimes = PeriodTimes.DEFAULT,
        val ddayLabel: String? = null,
        val ddayDate: LocalDate? = null,
    )

    /**
     * 로그인 상태면 Firestore 준비물을, 아니면 Room 준비물을 쓴다.
     * 로그인 직후 SupplyMigration 이 로컬 항목을 옮기므로 두 소스가 겹치지 않는다.
     */
    /** 준비물과 수행평가를 한 번에 뽑는다. 둘 다 같은 컬렉션에서 온다. */
    private data class TodoSlice(
        val supplies: List<SupplyItem> = emptyList(),
        val assessments: List<Todo> = emptyList(),
        val todos: List<Todo> = emptyList(),
    )

    private val supplyFlow = combine(
        auth.authState,
        todos.todos,
        today.flatMapLatest { supplyDao.observeDay(it.ymd()) },
    ) { user, cloudTodos, localSupplies ->
        if (user != null) {
            TodoSlice(
                supplies = cloudTodos
                    .filter { it.kind == TodoKind.SUPPLY && (it.dueDate == null || it.dueDate == LocalDate.now()) }
                    .map { SupplyItem(it.id, it.title, it.done, cloud = true) },
                assessments = cloudTodos.filter { it.kind == TodoKind.ASSESSMENT },
                todos = cloudTodos.filter { it.kind == TodoKind.TODO },
            )
        } else {
            TodoSlice(
                supplies = localSupplies.map { SupplyItem(it.id.toString(), it.title, it.done, cloud = false) },
            )
        }
    }

    val state: StateFlow<TodayState> = combine(
        today,
        // 오늘 수업이 없으면 앞으로 가장 가까운 수업일을 대신 본다.
        // 토요일에 "수업 없음" 만 띄우면 이틀 동안 쓸모가 없어진다.
        today.flatMapLatest { date ->
            timetable.observe(date, date.plusDays(9))
        },
        today.flatMapLatest { meals.observeDay(it) },
        supplyFlow,
        extras,
    ) { date, lessons, meal, slice, extra ->
        val todayLessons = lessons.filter { it.date == date }
        val lastEnd = todayLessons.maxOfOrNull { it.period }
            ?.let { extra.periodTimes.end(it) }

        // 하교하고 30분이 지났으면 오늘 대신 다음 등교일을 본다.
        val rollOver = DayRollover.shouldRollOver(lastEnd)
        val displayDate = if (!rollOver && todayLessons.isNotEmpty()) date
        else lessons.map { it.date }
            .filter { it.isAfter(date) || (!rollOver && it == date) }
            .minOrNull() ?: date

        TodayState(
            date = date,
            displayDate = displayDate,
            lessons = lessons.filter { it.date == displayDate }.sortedBy { it.period },
            emptyReason = if (displayDate != date) {
                DayRollover.emptyDayReason(date, extra.isHoliday)
            } else null,
            assessments = slice.assessments,
            todos = slice.todos,
            ddayLabel = extra.ddayLabel,
            ddayDate = extra.ddayDate,
            meal = meal,
            supplies = slice.supplies,
            loggedIn = auth.currentUser != null,
            periodTimes = extra.periodTimes,
            dday = extra.dday,
            nextSchoolDay = extra.nextSchoolDay,
            isHoliday = extra.isHoliday,
            isVacation = false,
            refreshing = extra.refreshing,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayState())

    init {
        viewModelScope.launch {
            settings.settings.collect { s ->
                extras.update {
                    it.copy(
                        periodTimes = s.periodTimes,
                        ddayLabel = s.ddayTitle.ifBlank { null },
                        ddayDate = s.ddayDate,
                    )
                }
            }
        }
        loadExtras()
        refreshNow()
    }

    private fun loadExtras() = viewModelScope.launch {
        val date = today.value
        val holiday = runCatching { schedule.isHoliday(date) }.getOrDefault(false)
        val dday = runCatching { schedule.nearestAssessment(date) }.getOrNull()
        extras.update {
            it.copy(dday = dday, isHoliday = holiday, nextSchoolDay = findNextSchoolDay(date))
        }
    }

    /** 다음 등교일 — 주말과 휴업일을 건너뛰고 최대 2주 앞까지 본다. */
    private suspend fun findNextSchoolDay(from: LocalDate): LocalDate? {
        var d = from.plusDays(1)
        repeat(14) {
            val holiday = runCatching { schedule.isHoliday(d) }.getOrDefault(false)
            if (d.isSchoolDay() && !holiday) return d
            d = d.plusDays(1)
        }
        return null
    }

    fun refreshNow() = viewModelScope.launch {
        extras.update { it.copy(refreshing = true) }
        runCatching { refresh.refreshAround(today.value) }
        loadExtras()
        extras.update { it.copy(refreshing = false) }
    }

    fun toggleSupply(item: SupplyItem) = viewModelScope.launch {
        if (item.cloud) {
            todos.todos.first()
                .firstOrNull { it.id == item.id }
                ?.let { todos.setDone(it, !it.done) }
        } else {
            item.id.toLongOrNull()?.let { supplyDao.setDone(it, !item.done) }
        }
    }
}
