package kr.myday.app.core.util

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * "지금 무슨 날을 보여줄까" 를 정하는 곳.
 *
 * 세 가지를 한 번에 처리한다.
 *  1. 하교하고 30분이 지나면 오늘 대신 **다음 등교일**을 보여준다.
 *     6교시가 끝난 오후에 오늘 시간표를 계속 띄우고 있으면 쓸모가 없다.
 *  2. 주말이면 다음 월요일.
 *  3. 방학이면 개학일.
 *
 * 여기서 날짜만 정하고, 그 날짜에 수업이 실제로 있는지는 데이터가 답한다.
 */
object DayRollover {

    /** 하교 후 이만큼 지나면 다음 날로 넘긴다. */
    const val ROLLOVER_MINUTES = 30L

    /**
     * 오늘 일정을 계속 보여줄지, 다음 날로 넘길지.
     *
     * @param todayLastPeriodEnd 오늘 마지막 교시가 끝나는 시각. 수업이 없으면 null.
     */
    fun shouldRollOver(
        todayLastPeriodEnd: LocalTime?,
        now: LocalDateTime = LocalDateTime.now(),
    ): Boolean {
        // 오늘 수업이 아예 없으면 (주말·방학) 바로 다음 날을 본다
        val end = todayLastPeriodEnd ?: return true
        return now.toLocalTime().isAfter(end.plusMinutes(ROLLOVER_MINUTES))
    }

    /**
     * 오늘이 어떤 날인지 한 줄로. 홈 화면 위쪽에 작게 띄운다.
     * "방학 중" 이라고 단정하지 않는다 — 주말인지 방학인지는 다른 문제다.
     */
    fun emptyDayReason(date: LocalDate, isHoliday: Boolean): String = when {
        date.dayOfWeek.value >= 6 -> "주말이에요"
        isHoliday -> "휴업일이에요"
        else -> "수업이 없는 날이에요"
    }
}
