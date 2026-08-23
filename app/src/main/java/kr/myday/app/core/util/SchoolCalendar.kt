package kr.myday.app.core.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

val YMD: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")

fun LocalDate.ymd(): String = format(YMD)
fun String.toLocalDateOrNull(): LocalDate? = runCatching { LocalDate.parse(this, YMD) }.getOrNull()

/** 월요일 기준 주 시작. 주말에는 다음 주 월요일을 보여준다. */
fun LocalDate.weekStart(): LocalDate = when (dayOfWeek) {
    DayOfWeek.SATURDAY -> plusDays(2)
    DayOfWeek.SUNDAY -> plusDays(1)
    else -> minusDays((dayOfWeek.value - 1).toLong())
}

fun LocalDate.isSchoolDay(): Boolean = dayOfWeek.value in 1..5

val DAY_KO = listOf("월", "화", "수", "목", "금", "토", "일")
fun LocalDate.dayKo(): String = DAY_KO[dayOfWeek.value - 1]

/**
 * 학기 추정. 3월~7월 = 1학기, 8월~2월 = 2학기.
 * 학교마다 경계가 달라서 응답이 비면 반대 학기로 한 번 재시도한다(NeisRepository).
 */
fun semesterOf(date: LocalDate): Int = if (date.monthValue in 3..7) 1 else 2

/** 학년도 — 1·2월은 전년도 학년도에 속한다. */
fun academicYearOf(date: LocalDate): Int =
    if (date.monthValue <= 2) date.year - 1 else date.year
