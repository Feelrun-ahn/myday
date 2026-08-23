package kr.myday.app.widget

import android.content.Context
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kr.myday.app.core.util.PeriodTimes
import kr.myday.app.core.util.dayKo
import kr.myday.app.core.util.isSchoolDay
import kr.myday.app.core.util.weekStart
import kr.myday.app.data.prefs.SettingsStore
import kr.myday.app.data.repo.MealRepository
import kr.myday.app.data.auth.AuthRepository
import kr.myday.app.data.cloud.NoticeRepository
import kr.myday.app.data.cloud.RoutineRepository
import kr.myday.app.data.cloud.TodoRepository
import kr.myday.app.data.repo.ScheduleRepository
import kr.myday.app.data.repo.TimetableRepository
import kr.myday.app.domain.model.Dish
import kr.myday.app.domain.model.Lesson
import kr.myday.app.domain.model.Routine
import kr.myday.app.domain.model.Notice
import kr.myday.app.domain.model.Todo
import kr.myday.app.domain.model.TodoKind
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime

/**
 * 위젯이 보는 스냅샷. **Room 캐시만 읽는다** — 위젯에서 네트워크를 치지 않는다 (WIDGETS.md).
 */
data class WidgetSnapshot(
    val date: LocalDate,
    val today: List<Lesson>,
    val week: List<Lesson>,
    val weekStart: LocalDate,
    val menu: List<String>,
    val dishes: List<Dish>,
    val kcal: String?,
    val allergenHits: Set<String>,
    val todos: List<Todo>,
    val routines: List<Routine>,
    val nextSchoolDay: LocalDate?,
    val times: PeriodTimes,
    val signedIn: Boolean,
    val notices: List<Notice>,
    val myUid: String?,
    /** 실제로 보여줄 날짜. 오늘 수업이 없으면 다음 등교일이 들어온다. */
    val displayDate: LocalDate,
    val displayLessons: List<Lesson>,
    val opacity: Int,
    val palette: WidgetPalette,
) {
    /** 오늘이 아니라 앞날을 보여주는 중인가. */
    val showingFutureDay: Boolean get() = displayDate != date

    /** "8.24 월" 같은 라벨. 오늘이면 "오늘". */
    val displayLabel: String
        get() = if (showingFutureDay) {
            "${displayDate.monthValue}.${displayDate.dayOfMonth} ${displayDate.dayKo()}"
        } else "오늘"

    /** 위젯 배지에 쓰는 안 읽은 안내 수. */
    val unreadNotices: Int get() = notices.count { !it.isReadBy(myUid) }
    val latestUnread: Notice? get() = notices.firstOrNull { !it.isReadBy(myUid) }

    val routinesDone: Int get() = routines.count { it.done }
    val routinesTotal: Int get() = routines.size

    /** 오늘 할 일 — 완료되지 않은 것 먼저. */
    val todayTodos: List<Todo>
        get() = todos
            .filter { it.kind != TodoKind.ASSESSMENT && (it.dueDate == null || it.dueDate == date) }
            .sortedWith(compareBy({ it.done }, { it.title }))

    val supplies: List<Todo>
        get() = todos.filter { it.kind == TodoKind.SUPPLY && !it.done }

    fun currentPeriod(now: LocalTime = LocalTime.now()): Int? =
        today.firstOrNull { times.isDuring(it.period, now) }?.period

    /**
     * 다음 수업.
     *
     * 오늘 남은 수업이 있으면 그것, 없으면 **다음 등교일의 첫 수업**을 준다.
     * 토요일에 "수업 없음" 만 띄우면 위젯이 이틀 동안 죽은 화면이 된다.
     */
    fun nextLesson(now: LocalTime = LocalTime.now()): Lesson? {
        val remainingToday = today
            .sortedBy { it.period }
            .firstOrNull { l -> times.end(l.period)?.isAfter(now) == true }
        if (remainingToday != null) return remainingToday
        return displayLessons.minByOrNull { it.period }
    }

    fun lessonAfter(period: Int): Lesson? =
        today.sortedBy { it.period }.firstOrNull { it.period > period }

    fun isPast(period: Int, now: LocalTime = LocalTime.now()): Boolean =
        times.isPast(period, now)

    fun at(dayOfWeek: Int, period: Int): Lesson? =
        week.firstOrNull { it.date.dayOfWeek.value == dayOfWeek && it.period == period }

    val maxPeriod: Int get() = (week.maxOfOrNull { it.period } ?: 6).coerceIn(6, 7)

    /** 주간 격자에 그릴 날짜들 — 주말은 자동으로 빠진다. */
    val weekDays: List<LocalDate> get() = (0..4).map { weekStart.plusDays(it.toLong()) }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun timetableRepository(): TimetableRepository
    fun mealRepository(): MealRepository
    fun scheduleRepository(): ScheduleRepository
    fun settingsStore(): SettingsStore
    fun todoRepository(): TodoRepository
    fun routineRepository(): RoutineRepository
    fun noticeRepository(): NoticeRepository
    fun wearSync(): kr.myday.app.data.wear.WearSync
    fun authRepository(): AuthRepository
    fun guardianRepository(): kr.myday.app.data.cloud.GuardianRepository
}

suspend fun loadWidgetSnapshot(context: Context): WidgetSnapshot {
    val entry = EntryPointAccessors.fromApplication(
        context.applicationContext,
        WidgetEntryPoint::class.java,
    )
    val today = LocalDate.now()
    val start = today.weekStart()

    val week = runCatching { entry.timetableRepository().snapshot(start, start.plusDays(4)) }
        .getOrDefault(emptyList())
    // 오늘 수업이 없으면 앞으로 가장 가까운 '수업이 있는 날' 을 찾는다.
    // week 은 이미 다음 주까지 담고 있어서(토·일이면 weekStart 가 다음 월요일) 여기서 바로 찾힌다.
    val todayLessons = week.filter { it.date == today }
    val displayDate = if (todayLessons.isNotEmpty()) today
    else week.map { it.date }.filter { !it.isBefore(today) }.minOrNull() ?: today
    val displayLessons = week.filter { it.date == displayDate }.sortedBy { it.period }

    // 급식도 보여줄 날짜 기준으로
    val meal = runCatching { entry.mealRepository().snapshotDay(displayDate) }.getOrNull()
    val settings = runCatching { entry.settingsStore().current() }.getOrNull()
    val times = settings?.periodTimes ?: PeriodTimes.DEFAULT
    val allergens = settings?.myAllergens ?: emptySet()

    val todos = runCatching { entry.todoRepository().snapshot() }.getOrDefault(emptyList())
    val routines = runCatching { entry.routineRepository().snapshotToday() }.getOrDefault(emptyList())

    // 안내는 학생 문서 아래에 있다. 학생이면 자기 uid, 보호자면 첫 자녀.
    val me = runCatching { entry.authRepository().currentUser }.getOrNull()
    val noticeOwner = when {
        me == null -> null
        settings?.isGuardian == true ->
            runCatching { entry.guardianRepository().children.first().firstOrNull()?.uid }.getOrNull()
        else -> me.uid
    }
    val notices = noticeOwner
        ?.let { runCatching { entry.noticeRepository().snapshot(it) }.getOrDefault(emptyList()) }
        .orEmpty()

    var next: LocalDate? = null
    var probe = today.plusDays(1)
    repeat(10) {
        val holiday = runCatching { entry.scheduleRepository().isHoliday(probe) }.getOrDefault(false)
        if (next == null && probe.isSchoolDay() && !holiday) next = probe
        probe = probe.plusDays(1)
    }

    return WidgetSnapshot(
        date = today,
        today = week.filter { it.date == today }.sortedBy { it.period },
        week = week,
        weekStart = start,
        menu = meal?.dishes?.map { it.name } ?: emptyList(),
        dishes = meal?.dishes ?: emptyList(),
        kcal = meal?.kcal,
        allergenHits = meal?.dishes.orEmpty()
            .filter { d -> d.allergens.any { it in allergens } }
            .map { it.name }
            .toSet(),
        todos = todos,
        routines = routines,
        nextSchoolDay = next,
        times = times,
        signedIn = me != null,
        notices = notices,
        myUid = me?.uid,
        displayDate = displayDate,
        displayLessons = displayLessons,
        opacity = settings?.widgetOpacity ?: 100,
        palette = WidgetPalette.of(context, settings?.widgetOpacity ?: 100),
    )
}
