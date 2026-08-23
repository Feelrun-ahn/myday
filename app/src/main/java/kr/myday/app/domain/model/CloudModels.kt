package kr.myday.app.domain.model

import java.time.LocalDate
import java.time.LocalTime

enum class TodoKind { TODO, SUPPLY, ASSESSMENT;
    val raw: String get() = name.lowercase()
    companion object {
        fun from(raw: String?) = when (raw) {
            "supply" -> SUPPLY
            "assessment" -> ASSESSMENT
            else -> TODO
        }
    }
}

data class Todo(
    val id: String,
    val title: String,
    val subject: String?,       // 과목 태그 (색 매핑용)
    val dueDate: LocalDate?,
    val kind: TodoKind,
    val done: Boolean,
    /** 수행평가가 몇 교시인지. 시간표에 표시할 때 쓴다. */
    val period: Int? = null,
    /** 누가 넣었는지. 부모님이 넣은 것과 내가 넣은 것을 구분한다. */
    val authorUid: String? = null,
    val authorNick: String? = null,
)

enum class RoutineSlot { MORNING, AFTERNOON, EVENING;
    val raw: String get() = name.lowercase()
    val label: String get() = when (this) {
        MORNING -> "아침 루틴"
        AFTERNOON -> "오후 루틴"
        EVENING -> "저녁 루틴"
    }
    companion object {
        fun from(raw: String?) = when (raw) {
            "afternoon" -> AFTERNOON
            "evening" -> EVENING
            else -> MORNING
        }
    }
}

data class Routine(
    val id: String,
    val title: String,
    val slot: RoutineSlot,
    val order: Int,
    val time: LocalTime?,
    val createdByGuardian: Boolean,
    val activeDays: List<Int>,
    val done: Boolean = false,
    val doneAt: LocalTime? = null,
)

data class Academy(
    val id: String,
    val name: String,
    val days: List<Int>,
    val startTime: LocalTime,
    val endTime: LocalTime?,
) {
    val daysLabel: String get() = days.sorted().joinToString(" · ") { DAY_LABELS.getOrElse(it - 1) { "" } }

    companion object {
        private val DAY_LABELS = listOf("월", "화", "수", "목", "금", "토", "일")
    }
}

data class GuardianLink(
    val linked: Boolean,
    val guardianLabel: String?,   // "어머니" 같은 표시 이름 한 줄만
)

/**
 * 앱을 쓰는 사람의 역할.
 *
 * 학생과 보호자가 같은 앱을 쓴다. 온보딩에서 한 번 고르고, 고른 뒤에는
 * 완전히 다른 화면을 본다 — 보호자에게 "몇 학년 몇 반인가요?"를 묻는 건 말이 안 된다.
 */
enum class UserRole {
    STUDENT, GUARDIAN;

    val raw: String get() = name.lowercase()

    companion object {
        fun from(raw: String?) = if (raw == "guardian") GUARDIAN else STUDENT
    }
}

/** 보호자가 보는 자녀 한 명. */
data class Child(
    val uid: String,
    val displayName: String,
)
