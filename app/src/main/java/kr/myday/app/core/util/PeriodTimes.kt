package kr.myday.app.core.util

import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val HHMM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

fun LocalTime.hhmm(): String = format(HHMM)
fun String.toLocalTimeOrNull(): LocalTime? =
    runCatching { LocalTime.parse(trim(), HHMM) }.getOrNull()

/**
 * 교시 시각. 학교마다 다르므로 설정에서 바꾼다.
 *
 * 기본값은 Scriptable 프로토타입에 있던 목운중 기준이다. 문서에 규정이 없어서
 * 임시로 넣어 뒀던 값이라, 처음 실행하면 이 값으로 시작하고 사용자가 고칠 수 있다.
 */
data class PeriodTimes(
    val starts: List<LocalTime>,
    val lessonMinutes: Long,
    val lunchStart: LocalTime,
    val lunchEnd: LocalTime,
) {
    fun start(period: Int): LocalTime? = starts.getOrNull(period - 1)
    fun end(period: Int): LocalTime? = start(period)?.plusMinutes(lessonMinutes)
    fun label(period: Int): String = start(period)?.hhmm() ?: "--:--"

    fun isDuring(period: Int, now: LocalTime): Boolean {
        val s = start(period) ?: return false
        val e = end(period) ?: return false
        return !now.isBefore(s) && now.isBefore(e)
    }

    fun isPast(period: Int, now: LocalTime): Boolean =
        end(period)?.isBefore(now) == true

    /** DataStore 에 넣는 한 줄 표현: "09:00,09:55,…|45|12:30|13:30" */
    fun serialize(): String = listOf(
        starts.joinToString(",") { it.hhmm() },
        lessonMinutes.toString(),
        lunchStart.hhmm(),
        lunchEnd.hhmm(),
    ).joinToString("|")

    fun withStart(period: Int, time: LocalTime): PeriodTimes {
        val updated = starts.toMutableList()
        if (period - 1 in updated.indices) updated[period - 1] = time
        return copy(starts = updated)
    }

    fun addPeriod(): PeriodTimes {
        val last = starts.lastOrNull() ?: LocalTime.of(9, 0)
        return copy(starts = starts + last.plusMinutes(lessonMinutes + 10))
    }

    fun removeLastPeriod(): PeriodTimes =
        if (starts.size <= 1) this else copy(starts = starts.dropLast(1))

    companion object {
        val DEFAULT = PeriodTimes(
            starts = listOf(
                LocalTime.of(9, 0), LocalTime.of(9, 55), LocalTime.of(10, 50), LocalTime.of(11, 45),
                LocalTime.of(13, 30), LocalTime.of(14, 25), LocalTime.of(15, 20), LocalTime.of(16, 15),
            ),
            lessonMinutes = 45,
            lunchStart = LocalTime.of(12, 30),
            lunchEnd = LocalTime.of(13, 30),
        )

        fun parse(raw: String?): PeriodTimes {
            if (raw.isNullOrBlank()) return DEFAULT
            val parts = raw.split("|")
            if (parts.size < 4) return DEFAULT
            val starts = parts[0].split(",").mapNotNull { it.toLocalTimeOrNull() }
            if (starts.isEmpty()) return DEFAULT
            return PeriodTimes(
                starts = starts,
                lessonMinutes = parts[1].toLongOrNull() ?: DEFAULT.lessonMinutes,
                lunchStart = parts[2].toLocalTimeOrNull() ?: DEFAULT.lunchStart,
                lunchEnd = parts[3].toLocalTimeOrNull() ?: DEFAULT.lunchEnd,
            )
        }
    }
}
