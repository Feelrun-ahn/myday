package kr.myday.app.domain.model

import java.time.LocalDate
import java.time.LocalTime

/**
 * 보호자에게 공유하는 하루치 일정.
 *
 * 학교 코드·학년·반은 올리지 않는다. 조회 결과만 올린다 —
 * 서버에는 "1교시 국어 09:00" 만 남고 어느 학교 누구인지는 알 수 없다.
 */
data class SharedLesson(
    val period: Int,
    val subject: String,
    val startTime: LocalTime?,
    val room: String? = null,
)

data class SharedAcademy(
    val name: String,
    val startTime: LocalTime,
    val endTime: LocalTime?,
)

data class SharedDay(
    val date: LocalDate,
    val lessons: List<SharedLesson>,
    val academies: List<SharedAcademy>,
    val mealSummary: String?,
    val updatedAt: Long,
) {
    val isEmpty: Boolean get() = lessons.isEmpty() && academies.isEmpty()
}

/**
 * 안내 (Notice).
 *
 * 대화가 아니라 **한 방향 안내**다. 답장이 없고, 받은 쪽은 "확인" 만 누른다.
 * 학생이 "스카에서 한 시간 더 있다 갈게" 를 보내거나,
 * 보호자가 "5시 보강 잊지 마" 를 보내는 용도.
 *
 * 채팅으로 만들지 않은 이유가 있다. 채팅이 되면 부모가 실시간 응답을 기대하게 되고,
 * 그때부터 앱이 감시 도구가 된다. 보내고 · 읽었는지만 아는 선에서 멈춘다.
 */
enum class NoticeFrom { STUDENT, GUARDIAN;
    val raw: String get() = name.lowercase()
    companion object {
        fun from(raw: String?) = if (raw == "guardian") GUARDIAN else STUDENT
    }
}

data class Notice(
    val id: String,
    val text: String,
    val from: NoticeFrom,
    val fromUid: String,
    val fromName: String,
    val createdAt: Long,
    val readBy: List<String>,
) {
    fun isReadBy(uid: String?): Boolean = uid != null && uid in readBy

    /** 보낸 사람이 아닌 쪽이 읽었는가 — "확인함" 표시에 쓴다. */
    fun readByOther(): Boolean = readBy.any { it != fromUid }
}
