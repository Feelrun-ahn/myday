package kr.myday.app.data.cloud

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kr.myday.app.core.util.toLocalDateOrNull
import kr.myday.app.core.util.toLocalTimeOrNull
import kr.myday.app.core.util.ymd
import kr.myday.app.data.auth.AuthRepository
import kr.myday.app.domain.model.CalendarItem
import kr.myday.app.domain.model.TimeType
import org.json.JSONObject
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 공유 캘린더 일정.
 *
 * 한 달치만 구독한다. 방 하나에 1년치가 쌓여도 화면에 보이는 건 한 달이라
 * 전부 받아올 이유가 없다.
 */
@Singleton
class CalendarRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: AuthRepository,
    private val worker: WorkerApi,
) {
    private fun items(roomId: String) =
        db.collection("rooms").document(roomId).collection("items")

    fun observeMonth(roomId: String, anchor: LocalDate): Flow<List<CalendarItem>> = callbackFlow {
        trySend(emptyList())
        val from = anchor.withDayOfMonth(1).minusDays(7)
        val to = anchor.withDayOfMonth(anchor.lengthOfMonth()).plusDays(7)

        val reg = items(roomId)
            .whereGreaterThanOrEqualTo("date", from.ymd())
            .whereLessThanOrEqualTo("date", to.ymd())
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                trySend(snapshot?.documents.orEmpty().mapNotNull { it.toItem() })
            }
        awaitClose { reg.remove() }
    }

    suspend fun add(
        roomId: String,
        nickname: String,
        title: String,
        date: LocalDate,
        timeType: TimeType,
        period: Int?,
        time: String?,
        tagId: String,
        memo: String,
    ): Result<Unit> = runCatching {
        val user = auth.currentUser ?: error("로그인이 필요해요.")

        val doc = items(roomId).add(
            mapOf(
                "title" to title.trim().take(60),
                "date" to date.ymd(),
                "timeType" to timeType.raw,
                "period" to period,
                "time" to time,
                "tagId" to tagId,
                "memo" to memo.trim().take(300),
                "authorUid" to user.uid,
                "authorNick" to nickname.ifBlank { "익명" },
                "createdAt" to Timestamp.now(),
            )
        ).await()

        // 방 사람들에게 알림. 실패해도 일정은 남는다.
        if (worker.isConfigured) {
            runCatching {
                worker.post(
                    "/room/notify",
                    JSONObject().put("roomId", roomId).put("itemId", doc.id),
                )
            }
        }
    }

    /** 지우기는 만든 사람과 방장만. 규칙에서도 막혀 있다. */
    fun delete(roomId: String, item: CalendarItem) {
        items(roomId).document(item.id).delete()
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.toItem(): CalendarItem? {
        val date = getString("date")?.toLocalDateOrNull() ?: return null
        return CalendarItem(
            id = id,
            title = getString("title").orEmpty(),
            date = date,
            timeType = TimeType.from(getString("timeType")),
            period = getLong("period")?.toInt(),
            time = getString("time")?.toLocalTimeOrNull(),
            tagId = getString("tagId").orEmpty(),
            memo = getString("memo").orEmpty(),
            authorUid = getString("authorUid").orEmpty(),
            authorNick = getString("authorNick").orEmpty(),
            createdAt = getTimestamp("createdAt")?.toDate()?.time ?: 0L,
        )
    }
}
