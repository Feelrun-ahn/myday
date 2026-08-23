package kr.myday.app.data.cloud

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kr.myday.app.data.auth.AuthRepository
import kr.myday.app.domain.model.Room
import kr.myday.app.domain.model.RoomMember
import kr.myday.app.domain.model.RoomTag
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 공유 캘린더 방 관리.
 *
 * 방 만들기·들어가기는 Worker 를 거친다. 클라이언트가 코드로 방을 조회할 수 있으면
 * 4자리를 전부 돌려서 남의 방에 들어갈 수 있기 때문이다 (보호자 코드와 같은 이유).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class RoomRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: AuthRepository,
    private val worker: WorkerApi,
) {
    private fun rooms() = db.collection("rooms")
    private fun members(roomId: String) = rooms().document(roomId).collection("members")

    /** 내가 들어가 있는 방 목록. */
    val myRooms: Flow<List<Room>> = auth.authState.flatMapLatest { user ->
        if (user == null) return@flatMapLatest flowOf(emptyList())
        callbackFlow {
            // 규칙 문제나 네트워크 문제로 실패해도 빈 목록이라도 내보낸다.
            // 아무것도 안 내보내면 이 흐름을 묶은 combine 이 통째로 멈추고,
            // 화면은 "로그인해 주세요" 상태에서 영원히 안 넘어간다.
            trySend(emptyList())
            val reg = rooms()
                .whereArrayContains("memberUids", user.uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(emptyList()); return@addSnapshotListener
                    }
                    trySend(snapshot?.documents.orEmpty().map { it.toRoom() })
                }
            awaitClose { reg.remove() }
        }
    }

    fun observeMembers(roomId: String): Flow<List<RoomMember>> = callbackFlow {
        trySend(emptyList())
        val ownerUid = runCatching { rooms().document(roomId).get().await().getString("ownerUid") }
            .getOrNull()
        val reg = members(roomId).addSnapshotListener { snapshot, error ->
            if (error != null) return@addSnapshotListener
            trySend(
                snapshot?.documents.orEmpty().map { doc ->
                    RoomMember(
                        uid = doc.id,
                        nickname = doc.getString("nickname").orEmpty(),
                        notifyOnAdd = doc.getBoolean("notifyOnAdd") ?: true,
                        notifyMorning = doc.getBoolean("notifyMorning") ?: true,
                        isOwner = doc.id == ownerUid,
                    )
                }.sortedByDescending { it.isOwner }
            )
        }
        awaitClose { reg.remove() }
    }

    /** 내 닉네임 — 방마다 다르다. */
    fun observeMyNickname(roomId: String): Flow<String> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) { trySend(""); awaitClose { }; return@callbackFlow }
        trySend("")
        val reg = members(roomId).document(uid).addSnapshotListener { snapshot, error ->
            if (error != null) return@addSnapshotListener
            trySend(snapshot?.getString("nickname").orEmpty())
        }
        awaitClose { reg.remove() }
    }

    suspend fun create(name: String, nickname: String): Result<String> = runCatching {
        worker.post(
            "/room/create",
            JSONObject().put("name", name.trim()).put("nickname", nickname.trim()),
        ).getString("roomId")
    }

    suspend fun join(code: String, nickname: String): Result<String> = runCatching {
        worker.post(
            "/room/join",
            JSONObject()
                .put("code", code.filter { it.isDigit() })
                .put("nickname", nickname.trim()),
        ).getString("roomId")
    }

    suspend fun leave(roomId: String): Result<Unit> = runCatching {
        worker.post("/room/leave", JSONObject().put("roomId", roomId))
        Unit
    }

    /**
     * 방장이 내보내기.
     * @param ban true 면 다시 못 들어온다. false 면 코드로 재입장 가능.
     */
    suspend fun kick(roomId: String, targetUid: String, ban: Boolean): Result<Unit> = runCatching {
        worker.post(
            "/room/kick",
            JSONObject().put("roomId", roomId).put("targetUid", targetUid).put("ban", ban),
        )
        Unit
    }

    /** 알림 설정은 내 멤버 문서에만 쓰므로 Worker 없이 직접 쓴다. */
    fun setNotify(roomId: String, onAdd: Boolean, morning: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        members(roomId).document(uid).set(
            mapOf("notifyOnAdd" to onAdd, "notifyMorning" to morning),
            SetOptions.merge(),
        )
    }

    fun setNickname(roomId: String, nickname: String) {
        val uid = auth.currentUser?.uid ?: return
        members(roomId).document(uid)
            .set(mapOf("nickname" to nickname.trim().take(12)), SetOptions.merge())
    }

    /** 태그 추가·수정은 방장만. 규칙에서도 막혀 있다. */
    fun saveTags(roomId: String, tags: List<RoomTag>) {
        rooms().document(roomId).update(
            "tags",
            tags.map { mapOf("id" to it.id, "name" to it.name, "color" to it.colorHex) },
        )
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.toRoom(): Room {
        @Suppress("UNCHECKED_CAST")
        val rawTags = (get("tags") as? List<Map<String, Any?>>).orEmpty()
        return Room(
            id = id,
            name = getString("name").orEmpty(),
            code = getString("code").orEmpty(),
            ownerUid = getString("ownerUid").orEmpty(),
            memberCount = (get("memberUids") as? List<*>)?.size ?: 0,
            tags = rawTags.mapNotNull { m ->
                RoomTag(
                    id = m["id"] as? String ?: return@mapNotNull null,
                    name = m["name"] as? String ?: return@mapNotNull null,
                    colorHex = m["color"] as? String ?: "#9A9A92",
                )
            }.ifEmpty { RoomTag.DEFAULTS },
        )
    }
}
