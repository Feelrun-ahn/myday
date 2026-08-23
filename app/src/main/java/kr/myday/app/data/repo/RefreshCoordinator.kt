package kr.myday.app.data.repo

import kr.myday.app.core.util.weekStart
import kotlinx.coroutines.flow.first
import kr.myday.app.data.cloud.AcademyRepository
import kr.myday.app.data.cloud.ScheduleShareRepository
import kr.myday.app.data.prefs.SettingsStore
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 시간표·급식·학사일정을 한 번에 갱신한다.
 * 개별 실패를 삼키고 나머지를 계속 시도한다 — 하나가 죽어도 화면은 캐시로 돈다.
 */
@Singleton
class RefreshCoordinator @Inject constructor(
    private val timetable: TimetableRepository,
    private val meal: MealRepository,
    private val schedule: ScheduleRepository,
    private val shares: ScheduleShareRepository,
    private val academies: AcademyRepository,
    private val settings: SettingsStore,
) {
    data class Outcome(val timetableOk: Boolean, val mealOk: Boolean, val scheduleOk: Boolean) {
        val allOk get() = timetableOk && mealOk && scheduleOk
    }

    suspend fun refreshAround(today: LocalDate = LocalDate.now()): Outcome {
        if (!settings.current().isConfigured) return Outcome(false, false, false)

        val weekFrom = today.weekStart()
        val weekTo = weekFrom.plusDays(4)

        // 급식은 월 단위, 학사일정은 학기 단위로 넉넉히 받는다 (NEIS_API.md §5)
        val monthFrom = today.withDayOfMonth(1)
        val monthTo = today.withDayOfMonth(today.lengthOfMonth())
        val termFrom = today.minusMonths(1).withDayOfMonth(1)
        val termTo = today.plusMonths(4).let { it.withDayOfMonth(it.lengthOfMonth()) }

        // 이번 주 + 다음 주까지 미리 받아두면 주말에 다음 주를 봐도 비지 않는다.
        val tOk = timetable.refresh(weekFrom, weekTo.plusDays(7)).isSuccess
        val mOk = meal.refresh(monthFrom, monthTo).isSuccess
        val sOk = schedule.refresh(termFrom, termTo).isSuccess

        // 보호자가 연동돼 있으면 이번 주 일정을 공유한다.
        // 학교 코드가 아니라 과목명·시각만 올라간다 (ScheduleShareRepository 주석 참고).
        runCatching { publishToGuardians(weekFrom, weekTo) }

        return Outcome(tOk, mOk, sOk)
    }

    private suspend fun publishToGuardians(from: LocalDate, to: LocalDate) {
        val prefs = settings.current()
        if (prefs.isGuardian) return

        val days = generateSequence(from) { it.plusDays(1) }
            .takeWhile { !it.isAfter(to) }
            .toList()

        val lessons = timetable.snapshot(from, to).groupBy { it.date }
        val meals = meal.observe(from, to).first().associate { it.date to it.dishes.take(4).joinToString(" · ") { d -> d.name } }
        val academyList = runCatching { academies.academies.first() }.getOrDefault(emptyList())

        shares.publish(
            days = days,
            lessonsByDate = lessons,
            academies = academyList,
            times = prefs.periodTimes,
            mealByDate = meals,
        )
    }

    suspend fun refreshWeek(anyDayInWeek: LocalDate, fresh: Boolean = false): Result<Unit> {
        val from = anyDayInWeek.weekStart()
        return timetable.refresh(from = from, to = from.plusDays(4), fresh = fresh)
    }
}
