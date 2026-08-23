package kr.myday.app.data.cloud

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kr.myday.app.data.auth.AuthRepository
import kr.myday.app.domain.model.Notice
import kr.myday.app.domain.model.NoticeFrom
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 안내(Notice) — 학생 ↔ 보호자 한 방향 알림.
 *
 * 문서는 전부 **학생 문서 아래**(`users/{studentUid}/notices`)에 둔다.
 * 보호자가 여러 명이어도 한 곳만 보면 되고, 보안 규칙도 단순해진다.
 *
 * 읽음 표시는 `readBy` 배열에 uid 를 넣는 방식이라
 * 보호자가 둘이면 각각 읽었는지 따로 알 수 있다.
 */
@Singleton
class NoticeRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: AuthRepository,
    private val worker: WorkerApi,
) {
    private fun notices(studentUid: String) = db.user(studentUid).collection("notices")

    /** 최근 30개만 본다. 안내는 쌓아두는 게 목적이 아니다. */
    fun observe(studentUid: String): Flow<List<Notice>> = callbackFlow {
        val reg = notices(studentUid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(30)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                trySend(snapshot?.documents.orEmpty().map { it.toNotice() })
            }
        awaitClose { reg.remove() }
    }

    /** 위젯용 — 캐시에서만 읽는다. */
    suspend fun snapshot(studentUid: String): List<Notice> = runCatching {
        notices(studentUid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(10)
            .get(Source.CACHE).await()
            .documents.map { it.toNotice() }
    }.getOrDefault(emptyList())

    /**
     * 안내 보내기.
     *
     * Firestore 에 먼저 쓰고, 그다음 Worker 를 두드려 상대에게 FCM 을 보낸다.
     * 알림 발송이 실패해도 안내 자체는 남는다 — 앱을 열면 보인다.
     */
    suspend fun send(studentUid: String, text: String, from: NoticeFrom): Result<Unit> = runCatching {
        val user = auth.currentUser ?: error("로그인이 필요해요.")
        val trimmed = text.trim()
        if (trimmed.isEmpty()) error("내용을 입력해 주세요.")

        val doc = notices(studentUid).add(
            mapOf(
                "text" to trimmed.take(200),
                "from" to from.raw,
                "fromUid" to user.uid,
                "fromName" to (user.displayName ?: if (from == NoticeFrom.STUDENT) "자녀" else "보호자"),
                "createdAt" to Timestamp.now(),
                // 보낸 사람은 이미 읽은 것으로 친다
                "readBy" to listOf(user.uid),
            )
        ).await()

        if (worker.isConfigured) {
            runCatching {
                worker.post(
                    "/notice/send",
                    JSONObject()
                        .put("studentUid", studentUid)
                        .put("noticeId", doc.id),
                )
            }
        }
    }

    /** 확인 버튼 — 읽었다는 걸 보낸 사람에게 알린다. */
    fun markRead(studentUid: String, notice: Notice) {
        val uid = auth.currentUser?.uid ?: return
        if (uid in notice.readBy) return
        notices(studentUid).document(notice.id)
            .update("readBy", FieldValue.arrayUnion(uid))
    }

    fun delete(studentUid: String, notice: Notice) {
        notices(studentUid).document(notice.id).delete()
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.toNotice() = Notice(
        id = id,
        text = getString("text").orEmpty(),
        from = NoticeFrom.from(getString("from")),
        fromUid = getString("fromUid").orEmpty(),
        fromName = getString("fromName").orEmpty(),
        createdAt = getTimestamp("createdAt")?.toDate()?.time ?: 0L,
        readBy = (get("readBy") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
    )
}
