package kr.myday.app.data.wear

import android.content.Context
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.tasks.await
import kr.myday.app.widget.WidgetSnapshot
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 폰 → 워치 동기화.
 *
 * 워치가 직접 Firebase 나 NEIS 를 치게 하지 않는다. 이유는 세 가지다.
 *  1. 워치에서 로그인을 다시 하게 만들면 아무도 안 쓴다
 *  2. 배터리 — 워치가 따로 네트워크를 켤 이유가 없다
 *  3. NEIS 호출이 두 배가 된다
 *
 * 대신 폰이 이미 갖고 있는 데이터를 작은 JSON 으로 눌러 담아 Data Layer 로 밀어준다.
 * 워치는 그걸 그리기만 한다.
 */
@Singleton
class WearSync @Inject constructor(
    private val context: Context,
) {
    companion object {
        const val PATH_TODAY = "/myday/today"
        const val PATH_NOTICE_ACK = "/myday/notice-ack"
        const val KEY_PAYLOAD = "payload"
        const val KEY_UPDATED_AT = "updatedAt"
    }

    /** 위젯을 갱신할 때 같이 부른다. 워치가 없으면 조용히 실패하고 끝난다. */
    suspend fun publish(data: WidgetSnapshot) {
        val payload = JSONObject().apply {
            put("date", data.date.toString())

            put("lessons", JSONArray().apply {
                data.today.forEach { lesson ->
                    put(
                        JSONObject()
                            .put("period", lesson.period)
                            .put("subject", lesson.subject)
                            .put("time", data.times.label(lesson.period))
                            .put("past", data.isPast(lesson.period))
                    )
                }
            })

            data.nextLesson()?.let { next ->
                put(
                    "next",
                    JSONObject()
                        .put("subject", next.subject)
                        .put("time", data.times.label(next.period))
                        .put("period", next.period)
                )
            }

            put("meal", JSONArray(data.menu.take(6)))
            put("routinesDone", data.routinesDone)
            put("routinesTotal", data.routinesTotal)
            put("todoCount", data.todayTodos.count { !it.done })

            data.latestUnread?.let { notice ->
                put(
                    "notice",
                    JSONObject()
                        .put("id", notice.id)
                        .put("text", notice.text)
                        .put("from", notice.fromName)
                )
            }
            put("unreadNotices", data.unreadNotices)
        }

        runCatching {
            val request = PutDataMapRequest.create(PATH_TODAY).apply {
                dataMap.putString(KEY_PAYLOAD, payload.toString())
                // 내용이 같아도 갱신되도록 타임스탬프를 넣는다
                dataMap.putLong(KEY_UPDATED_AT, System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()

            Wearable.getDataClient(context).putDataItem(request).await()
        }
    }
}
