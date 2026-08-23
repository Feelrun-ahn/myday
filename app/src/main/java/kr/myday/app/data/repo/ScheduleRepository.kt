package kr.myday.app.data.repo

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kr.myday.app.core.util.toLocalDateOrNull
import kr.myday.app.core.util.ymd
import kr.myday.app.data.local.ScheduleDao
import kr.myday.app.data.local.ScheduleEntity
import kr.myday.app.data.neis.NeisService
import kr.myday.app.data.prefs.SettingsStore
import kr.myday.app.domain.model.ScheduleEvent
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScheduleRepository @Inject constructor(
    private val neis: NeisService,
    private val dao: ScheduleDao,
    private val settings: SettingsStore,
) {
    fun observe(from: LocalDate, to: LocalDate): Flow<List<ScheduleEvent>> =
        dao.observeRange(from.ymd(), to.ymd()).map { list -> list.mapNotNull { it.toEvent() } }

    suspend fun eventsOn(date: LocalDate): List<ScheduleEvent> =
        dao.onDate(date.ymd()).mapNotNull { it.toEvent() }

    /** D-day 칩에 쓸 가장 가까운 시험·수행평가 하나. */
    suspend fun nearestAssessment(from: LocalDate): ScheduleEvent? =
        dao.upcoming(from.ymd(), 40)
            .mapNotNull { it.toEvent() }
            .firstOrNull { e ->
                !e.isHoliday && ASSESSMENT_KEYWORDS.any { e.name.contains(it) }
            }

    suspend fun isHoliday(date: LocalDate): Boolean =
        dao.onDate(date.ymd()).any { it.isHoliday }

    suspend fun refresh(from: LocalDate, to: LocalDate): Result<Unit> = runCatching {
        val s = settings.current()
        if (!s.isConfigured) return@runCatching

        val rows = neis.allRows(
            path = "SchoolSchedule",
            params = mapOf(
                "ATPT_OFCDC_SC_CODE" to s.officeCode,
                "SD_SCHUL_CODE" to s.schoolCode,
                "AA_FROM_YMD" to from.ymd(),
                "AA_TO_YMD" to to.ymd(),
            ),
            pSize = 300,
        )
        if (rows.isEmpty()) return@runCatching

        dao.upsert(
            rows.mapNotNull { r ->
                val date = r.optString("AA_YMD").toLocalDateOrNull() ?: return@mapNotNull null
                val name = r.optString("EVENT_NM").trim()
                if (name.isBlank()) return@mapNotNull null
                ScheduleEntity(
                    id = date.ymd() + "|" + name,
                    date = date.ymd(),
                    name = name,
                    isHoliday = r.optString("SBTR_DD_SC_NM").contains("휴업"),
                )
            }
        )
    }

    private fun ScheduleEntity.toEvent(): ScheduleEvent? {
        val d = date.toLocalDateOrNull() ?: return null
        return ScheduleEvent(date = d, name = name, isHoliday = isHoliday)
    }

    companion object {
        private val ASSESSMENT_KEYWORDS =
            listOf("고사", "시험", "수행", "평가", "지필")
    }
}
