package kr.myday.app.data.cloud

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import kr.myday.app.data.auth.AuthRepository
import kr.myday.app.domain.model.CalendarItem
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 신고와 차단.
 *
 * 신고하면 두 가지가 동시에 일어난다.
 *   1. 신고한 사람에게는 그 사람 글이 **즉시** 안 보인다 (차단)
 *   2. 관리자에게 검토 대기로 쌓인다
 *
 * 즉시 안 보이게 하는 게 중요하다. 검토를 기다리는 동안에도 계속 보이면
 * 신고한 의미가 없다.
 *
 * 신고할 때 **내용을 복사해서 저장한다.** 원본이 지워지면 무엇을 신고했는지
 * 알 수 없어서 판단할 수가 없다.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class ReportRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: AuthRepository,
) {
    /** 내가 차단한 사람들. 목록에서 걸러낼 때 쓴다. */
    val blockedUids: Flow<Set<String>> = auth.authState.flatMapLatest { user ->
        if (user == null) return@flatMapLatest flowOf(emptySet())
        callbackFlow {
            trySend(emptySet())
            val reg = db.user(user.uid).addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                trySend(
                    (snapshot?.get("blockedUids") as? List<*>)
                        ?.mapNotNull { it as? String }?.toSet() ?: emptySet()
                )
            }
            awaitClose { reg.remove() }
        }
    }

    suspend fun reportCalendarItem(
        roomId: String,
        roomName: String,
        item: CalendarItem,
        reason: String,
    ): Result<Unit> = runCatching {
        val uid = auth.currentUser?.uid ?: error("로그인이 필요해요.")

        db.collection("reports").add(
            mapOf(
                "type" to "calendar_item",
                "roomId" to roomId,
                "roomName" to roomName,
                "itemId" to item.id,
                // 원본이 지워져도 남도록 내용을 복사해 둔다
                "contentTitle" to item.title,
                "contentMemo" to item.memo,
                "contentDate" to item.date.toString(),
                "authorUid" to item.authorUid,
                "authorNick" to item.authorNick,
                "reporterUid" to uid,
                "reason" to reason,
                "status" to "pending",
                "createdAt" to Timestamp.now(),
            )
        ).await()

        block(item.authorUid)
    }

    /** 차단 — 그 사람 글이 나한테만 안 보인다. 상대는 모른다. */
    suspend fun block(targetUid: String) {
        val uid = auth.currentUser?.uid ?: return
        if (targetUid == uid || targetUid.isBlank()) return
        db.user(uid).update("blockedUids", FieldValue.arrayUnion(targetUid)).await()
    }

    suspend fun unblock(targetUid: String) {
        val uid = auth.currentUser?.uid ?: return
        db.user(uid).update("blockedUids", FieldValue.arrayRemove(targetUid)).await()
    }
}
