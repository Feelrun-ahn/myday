package kr.myday.app.domain.model

import java.time.LocalDate

data class School(
    val officeCode: String,   // ATPT_OFCDC_SC_CODE
    val schoolCode: String,   // SD_SCHUL_CODE
    val name: String,
    val kind: String,         // 초등학교 / 중학교 / 고등학교
    val address: String,
)

/** 시간표 엔드포인트는 학교 종류로 갈린다 (NEIS_API.md §2). */
fun timetableEndpoint(kind: String): String = when {
    kind.contains("초등") -> "elsTimetable"
    kind.contains("중학") -> "misTimetable"
    kind.contains("고등") -> "hisTimetable"
    kind.contains("특수") -> "spsTimetable"
    else -> "misTimetable"
}

data class Lesson(
    val date: LocalDate,
    val period: Int,
    val subject: String,      // 정리된 과목명
    val rawSubject: String,
    val changed: Boolean = false,
    val teacher: String? = null,   // NEIS 미제공 — 사용자가 입력
    val room: String? = null,
    val supply: String? = null,    // 준비물 태그
    /** 사용자가 직접 넣은 교시인지. 학교 데이터와 구분해서 표시한다. */
    val manual: Boolean = false,
)

data class Dish(val name: String, val allergens: List<Int>)

data class Meal(
    val date: LocalDate,
    val dishes: List<Dish>,
    val kcal: String?,
)

data class ScheduleEvent(
    val date: LocalDate,
    val name: String,
    val isHoliday: Boolean,
)

data class SubjectMeta(
    val subject: String,
    val teacher: String?,
    val room: String?,
)

/** 알레르기 번호 1~19 (NEIS_API.md §3) */
val ALLERGENS = listOf(
    "난류", "우유", "메밀", "땅콩", "대두", "밀", "고등어", "게", "새우", "돼지고기",
    "복숭아", "토마토", "아황산류", "호두", "닭고기", "소고기", "오징어", "조개류", "잣",
)

fun allergenName(n: Int): String = ALLERGENS.getOrNull(n - 1) ?: "기타"
