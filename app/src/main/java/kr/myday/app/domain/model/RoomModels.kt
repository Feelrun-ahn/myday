package kr.myday.app.domain.model

import androidx.compose.ui.graphics.Color
import java.time.LocalDate
import java.time.LocalTime

/**
 * 공유 캘린더 방.
 *
 * 보호자 연동과는 완전히 다른 체계다. 코드 형식부터 다르게 뒀다 —
 * 보호자는 영숫자 6자리(A7K2M9), 방은 숫자 4자리(#4821).
 * 모양이 달라서 어디에 넣는 코드인지 보면 안다.
 */
data class Room(
    val id: String,
    val name: String,
    val code: String,
    val ownerUid: String,
    val memberCount: Int,
    val tags: List<RoomTag>,
) {
    fun isOwner(uid: String?) = uid != null && uid == ownerUid

    companion object {
        const val MAX_MEMBERS = 50
        const val CODE_LENGTH = 4

        /** 코드를 보여줄 때 항상 # 를 붙인다. 보호자 코드와 눈으로 구분되게. */
        fun displayCode(code: String) = "#$code"
    }
}

data class RoomMember(
    val uid: String,
    val nickname: String,
    val notifyOnAdd: Boolean = true,
    val notifyMorning: Boolean = true,
    val isOwner: Boolean = false,
)

/**
 * 일정 태그. 방마다 따로 만든다 — 반마다 쓰는 말이 다르다.
 * 기본 넷으로 시작하고 방장이 더 만들 수 있다.
 */
data class RoomTag(
    val id: String,
    val name: String,
    val colorHex: String,
) {
    val color: Color get() = runCatching {
        Color(android.graphics.Color.parseColor(colorHex))
    }.getOrDefault(Color(0xFF9A9A92))

    companion object {
        val DEFAULTS = listOf(
            RoomTag("assessment", "수행평가", "#FF9E80"),
            RoomTag("exam", "시험", "#FFD75E"),
            RoomTag("meetup", "모임", "#7BD88F"),
            RoomTag("etc", "기타", "#8BA4FF"),
        )

        /** 태그를 새로 만들 때 고를 수 있는 색. 과목 팔레트와 같은 계열로 맞춘다. */
        val PALETTE = listOf(
            "#FF9E80", "#FFD75E", "#FFB570", "#7BD88F", "#4ECDB4",
            "#66D9E8", "#6FB8F5", "#8BA4FF", "#B8A6FF", "#F58BA8",
        )
    }
}

/** 일정의 시각 표현 방식. */
enum class TimeType { PERIOD, CLOCK, ALLDAY;
    val raw: String get() = name.lowercase()
    companion object {
        fun from(raw: String?) = when (raw) {
            "period" -> PERIOD
            "clock" -> CLOCK
            else -> ALLDAY
        }
    }
}

data class CalendarItem(
    val id: String,
    val title: String,
    val date: LocalDate,
    val timeType: TimeType,
    val period: Int? = null,
    val time: LocalTime? = null,
    val tagId: String,
    val memo: String = "",
    val authorUid: String,
    val authorNick: String,
    val createdAt: Long = 0L,
) {
    /** "3교시" / "19:00" / "하루 종일" */
    val timeLabel: String
        get() = when (timeType) {
            TimeType.PERIOD -> period?.let { "${it}교시" } ?: "하루 종일"
            TimeType.CLOCK -> time?.let { String.format("%02d:%02d", it.hour, it.minute) } ?: "하루 종일"
            TimeType.ALLDAY -> "하루 종일"
        }

    /** 정렬용 — 하루 종일이 맨 위, 그다음 교시·시각 순. */
    val sortKey: Int
        get() = when (timeType) {
            TimeType.ALLDAY -> 0
            TimeType.PERIOD -> 100 + (period ?: 0)
            TimeType.CLOCK -> 1000 + (time?.hour ?: 0) * 60 + (time?.minute ?: 0)
        }
}
