package kr.myday.app.data.repo

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kr.myday.app.core.util.academicYearOf
import kr.myday.app.core.util.semesterOf
import kr.myday.app.core.util.toLocalDateOrNull
import kr.myday.app.core.util.ymd
import kr.myday.app.data.local.BaselineEntity
import kr.myday.app.data.local.SubjectMetaDao
import kr.myday.app.data.local.TimetableDao
import kr.myday.app.data.local.TimetableEntity
import kr.myday.app.data.neis.NeisService
import kr.myday.app.data.neis.cleanSubject
import kr.myday.app.data.prefs.SettingsStore
import kr.myday.app.domain.model.Lesson
import kr.myday.app.domain.model.timetableEndpoint
import org.json.JSONObject
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TimetableRepository @Inject constructor(
    private val neis: NeisService,
    private val dao: TimetableDao,
    private val metaDao: SubjectMetaDao,
    private val manualDao: kr.myday.app.data.local.ManualLessonDao,
    private val weeklyDao: kr.myday.app.data.local.WeeklyLessonDao,
    private val settings: SettingsStore,
) {
    /**
     * 학교 시간표 + 사용자가 직접 넣은 것.
     *
     * 학교 데이터가 있으면 그게 우선이다. 직접 넣은 건 빈 자리만 메운다 —
     * 학교가 나중에 올렸는데 옛날에 손으로 넣은 값이 계속 보이면 더 헷갈린다.
     */
    fun observe(from: LocalDate, to: LocalDate): Flow<List<Lesson>> =
        combine(
            dao.observeRange(from.ymd(), to.ymd()),
            metaDao.observeAll(),
            manualDao.observeRange(from.ymd(), to.ymd()),
            weeklyDao.observeAll(),
        ) { rows, metas, manuals, weeklies ->
            val bySubject = metas.associateBy { it.subject }
            val fromSchool = rows.map { it.date to it.period }.toSet()

            fun lessonOf(date: LocalDate, period: Int, subject: String): Lesson {
                val meta = bySubject[subject]
                return Lesson(
                    date = date,
                    period = period,
                    subject = subject,
                    rawSubject = subject,
                    teacher = meta?.teacher?.take(2),
                    room = meta?.room,
                    manual = true,
                )
            }

            // 우선순위: 학교 > 그날만 직접 입력 > 매주 반복
            val manualKeys = manuals.map { it.date to it.period }.toSet()

            val manualLessons = manuals
                .filter { (it.date to it.period) !in fromSchool }
                .mapNotNull { e ->
                    val date = e.date.toLocalDateOrNull() ?: return@mapNotNull null
                    lessonOf(date, e.period, e.subject)
                }

            val weeklyLessons = generateSequence(from) { it.plusDays(1) }
                .takeWhile { !it.isAfter(to) }
                .flatMap { date ->
                    weeklies
                        .filter { it.dayOfWeek == date.dayOfWeek.value }
                        .filter { (date.ymd() to it.period) !in fromSchool }
                        .filter { (date.ymd() to it.period) !in manualKeys }
                        .map { lessonOf(date, it.period, it.subject) }
                        .asSequence()
                }
                .toList()

            manualLessons + weeklyLessons + rows.mapNotNull { e ->
                val date = e.date.toLocalDateOrNull() ?: return@mapNotNull null
                val meta = bySubject[e.subject]
                Lesson(
                    date = date,
                    period = e.period,
                    subject = e.subject,
                    rawSubject = e.rawSubject,
                    changed = e.changed,
                    teacher = meta?.teacher?.take(2),
                    room = meta?.room,
                )
            }
        }

    /** 직접 입력 — 과목명이 비면 지운다. */
    suspend fun setManual(date: LocalDate, period: Int, subject: String) {
        val trimmed = subject.trim()
        if (trimmed.isBlank()) {
            manualDao.delete(date.ymd(), period)
        } else {
            manualDao.upsert(
                kr.myday.app.data.local.ManualLessonEntity(
                    date = date.ymd(),
                    period = period,
                    subject = trimmed.take(12),
                    editedAt = System.currentTimeMillis(),
                )
            )
        }
    }

    suspend fun clearManualDay(date: LocalDate) = manualDao.clearDay(date.ymd())

    /** 매주 반복으로 저장. 사진에서 읽은 시간표는 보통 이쪽이다. */
    suspend fun saveWeekly(entries: List<Triple<Int, Int, String>>, replaceAll: Boolean) {
        if (replaceAll) weeklyDao.clear()
        weeklyDao.upsertAll(
            entries
                .filter { it.third.isNotBlank() }
                .map { (dow, period, subject) ->
                    kr.myday.app.data.local.WeeklyLessonEntity(
                        dayOfWeek = dow,
                        period = period,
                        subject = subject.trim().take(12),
                        editedAt = System.currentTimeMillis(),
                    )
                }
        )
    }

    suspend fun setWeekly(dayOfWeek: Int, period: Int, subject: String) {
        if (subject.isBlank()) weeklyDao.delete(dayOfWeek, period)
        else weeklyDao.upsert(
            kr.myday.app.data.local.WeeklyLessonEntity(
                dayOfWeek, period, subject.trim().take(12), System.currentTimeMillis()
            )
        )
    }

    fun observeDay(date: LocalDate): Flow<List<Lesson>> = observe(date, date)

    suspend fun snapshot(from: LocalDate, to: LocalDate): List<Lesson> {
        val metas = metaDao.all().associateBy { it.subject }
        return dao.getRange(from.ymd(), to.ymd()).mapNotNull { e ->
            val date = e.date.toLocalDateOrNull() ?: return@mapNotNull null
            Lesson(
                date = date,
                period = e.period,
                subject = e.subject,
                rawSubject = e.rawSubject,
                changed = e.changed,
                teacher = metas[e.subject]?.teacher?.take(2),
                room = metas[e.subject]?.room,
            )
        }
    }

    /** 사용자가 그 주를 열어 확인하면 변경 플래그를 해제한다. */
    suspend fun acknowledgeChanges(from: LocalDate, to: LocalDate) =
        dao.acknowledgeChanges(from.ymd(), to.ymd())

    /**
     * 주간 범위를 한 번에 받아온다 (호출 5회 → 1회).
     * 실패해도 예외를 밖으로 던지지 않고 캐시를 유지한다.
     */
    suspend fun refresh(from: LocalDate, to: LocalDate, fresh: Boolean = false): Result<Unit> = runCatching {
        val s = settings.current()
        if (!s.isConfigured) return@runCatching

        val path = timetableEndpoint(s.schoolKind)
        val year = academicYearOf(from)
        val guessedSem = if (s.semester in 1..2) s.semester else semesterOf(from)

        // 학기와 반 표기(15 / 015)가 학교마다 달라 조합을 순서대로 시도한다.
        val semCandidates = listOf(guessedSem, if (guessedSem == 1) 2 else 1)
        val classCandidates = classVariants(s.classNum)

        var rows: List<JSONObject> = emptyList()
        var usedSem = guessedSem
        outer@ for (sem in semCandidates) {
            for (cls in classCandidates) {
                rows = neis.allRows(
                    path = path,
                    params = mapOf(
                        "ATPT_OFCDC_SC_CODE" to s.officeCode,
                        "SD_SCHUL_CODE" to s.schoolCode,
                        "AY" to year.toString(),
                        "SEM" to sem.toString(),
                        "GRADE" to s.grade.toString(),
                        "CLASS_NM" to cls,
                        "TI_FROM_YMD" to from.ymd(),
                        "TI_TO_YMD" to to.ymd(),
                    ),
                    pSize = 200,
                    fresh = fresh,
                )
                if (rows.isNotEmpty()) {
                    usedSem = sem
                    break@outer
                }
            }
        }

        // 수업이 없는 주(방학·주말)는 정상이다. 캐시를 비우기만 한다.
        if (rows.isEmpty()) {
            dao.replaceRange(from.ymd(), to.ymd(), emptyList())
            return@runCatching
        }
        if (usedSem != s.semester) settings.setSemester(usedSem)

        val now = System.currentTimeMillis()
        val baseline = dao.baseline().associateBy { it.dayOfWeek to it.period }

        val fresh = rows.mapNotNull { r ->
            val date = r.optString("ALL_TI_YMD").toLocalDateOrNull() ?: return@mapNotNull null
            val period = r.optString("PERIO").trim().toIntOrNull() ?: return@mapNotNull null
            val raw = r.optString("ITRT_CNTNT")
            // NEIS 가 과목을 null 이나 "null" 로 주는 날이 있다. 그건 수업이 없는 날이지
            // 과목명이 "null" 인 게 아니다. 그대로 두면 시간표에 null 이 찍힌다.
            if (raw.isBlank() || raw.equals("null", ignoreCase = true)) return@mapNotNull null
            if (raw.isBlank()) return@mapNotNull null
            val subject = cleanSubject(raw)
            val prev = baseline[date.dayOfWeek.value to period]
            TimetableEntity(
                date = date.ymd(),
                period = period,
                subject = subject,
                rawSubject = raw,
                changed = prev != null && prev.subject != subject,
                fetchedAt = now,
            )
        }.distinctBy { it.date to it.period }

        dao.replaceRange(from.ymd(), to.ymd(), fresh)

        // 기준값 갱신 — 다음 비교의 바탕이 된다.
        dao.upsertBaseline(
            fresh.mapNotNull { e ->
                val d = e.date.toLocalDateOrNull() ?: return@mapNotNull null
                if (d.dayOfWeek.value !in 1..5) return@mapNotNull null
                BaselineEntity(
                    dayOfWeek = d.dayOfWeek.value,
                    period = e.period,
                    subject = e.subject,
                    date = e.date,
                )
            }
        )
    }

    /** "15" 와 "015" 를 모두 시도 (NEIS_API.md §2 주의). */
    private fun classVariants(classNum: String): List<String> {
        val trimmed = classNum.trimStart('0').ifBlank { classNum }
        return listOf(trimmed, trimmed.padStart(2, '0'), trimmed.padStart(3, '0')).distinct()
    }
}
