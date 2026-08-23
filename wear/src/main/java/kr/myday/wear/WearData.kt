package kr.myday.wear

import org.json.JSONObject

/**
 * 폰이 밀어준 JSON 을 워치가 쓰기 좋은 모양으로 바꾼 것.
 *
 * 워치는 계산을 하지 않는다. "지금 몇 교시" 같은 판단도 폰이 이미 해서 넘겨준다 —
 * 워치에서 다시 계산하면 폰과 화면이 어긋날 수 있다.
 */
data class WearLesson(
    val period: Int,
    val subject: String,
    val time: String,
    val past: Boolean,
)

data class WearNotice(
    val id: String,
    val text: String,
    val from: String,
)

data class WearToday(
    val lessons: List<WearLesson> = emptyList(),
    val nextSubject: String? = null,
    val nextTime: String? = null,
    val meal: List<String> = emptyList(),
    val routinesDone: Int = 0,
    val routinesTotal: Int = 0,
    val todoCount: Int = 0,
    val notice: WearNotice? = null,
    val unreadNotices: Int = 0,
    val loaded: Boolean = false,
) {
    companion object {
        fun parse(json: String): WearToday = runCatching {
            val o = JSONObject(json)

            val lessons = o.optJSONArray("lessons")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    arr.optJSONObject(i)?.let { l ->
                        WearLesson(
                            period = l.optInt("period"),
                            subject = l.optString("subject"),
                            time = l.optString("time"),
                            past = l.optBoolean("past"),
                        )
                    }
                }
            }.orEmpty()

            val meal = o.optJSONArray("meal")?.let { arr ->
                (0 until arr.length()).map { arr.optString(it) }
            }.orEmpty()

            WearToday(
                lessons = lessons,
                nextSubject = o.optJSONObject("next")?.optString("subject"),
                nextTime = o.optJSONObject("next")?.optString("time"),
                meal = meal,
                routinesDone = o.optInt("routinesDone"),
                routinesTotal = o.optInt("routinesTotal"),
                todoCount = o.optInt("todoCount"),
                notice = o.optJSONObject("notice")?.let { n ->
                    WearNotice(
                        id = n.optString("id"),
                        text = n.optString("text"),
                        from = n.optString("from"),
                    )
                },
                unreadNotices = o.optInt("unreadNotices"),
                loaded = true,
            )
        }.getOrDefault(WearToday(loaded = true))
    }
}
