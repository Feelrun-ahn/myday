package kr.myday.app.data.cloud

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kr.myday.app.data.auth.AuthRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.Query
import kr.myday.app.core.util.ymd
import kr.myday.app.domain.model.Child
import kr.myday.app.domain.model.GuardianLink
import kr.myday.app.domain.model.Routine
import kr.myday.app.domain.model.UserRole
import kr.myday.app.domain.model.RoutineSlot
import kr.myday.app.domain.model.Todo
import kr.myday.app.domain.model.TodoKind
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 보호자 연동.
 * 코드 생성·소모는 반드시 Worker 를 거친다 — 클라이언트가 invites 를 코드로 조회할 수
 * 있으면 6자리를 무작위로 돌려 남의 코드를 긁을 수 있기 때문 (DATA_MODEL.md §보안 규칙).
 * 그래서 Firestore 규칙에서 invites 는 읽기·쓰기를 전부 막아 뒀다.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class GuardianRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val worker: WorkerApi,
    private val auth: AuthRepository,
) {
    /**
     * 감시받는 느낌이 들지 않게 이 한 줄 이상 보호자 정보를 노출하지 않는다 (README §4.8).
     */
    val link: Flow<GuardianLink> = auth.authState.flatMapLatest { user ->
        if (user == null) return@flatMapLatest flowOf(GuardianLink(false, null))
        callbackFlow {
            val reg = db.user(user.uid).addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val guardians = (snapshot?.get("linkedGuardians") as? List<*>).orEmpty()
                trySend(
                    GuardianLink(
                        linked = guardians.isNotEmpty(),
                        guardianLabel = snapshot?.getString("guardianLabel") ?: "보호자",
                    )
                )
            }
            awaitClose { reg.remove() }
        }
    }

    /**
     * 연동된 자녀 목록.
     * 보안 규칙상 보호자는 자기 문서의 linkedChildren 만 읽을 수 있고,
     * 그 자녀 문서는 isGuardianOf 로 열린다.
     */
    val children: Flow<List<Child>> = auth.authState.flatMapLatest { user ->
        if (user == null) return@flatMapLatest flowOf(emptyList())
        callbackFlow {
            val reg = db.user(user.uid).addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val uids = (snapshot?.get("linkedChildren") as? List<*>)
                    ?.mapNotNull { it as? String }.orEmpty()
                if (uids.isEmpty()) { trySend(emptyList()); return@addSnapshotListener }

                // 이름을 얻으려면 자녀 문서를 각각 읽어야 한다.
                // 보통 1~2명이라 한 번씩 읽어도 부담이 없다.
                launch {
                    val list = uids.map { uid ->
                        val name = runCatching {
                            db.user(uid).get().await().getString("displayName")
                        }.getOrNull()
                        Child(uid = uid, displayName = name ?: "자녀")
                    }
                    trySend(list)
                }
            }
            awaitClose { reg.remove() }
        }
    }

    /** 자녀의 오늘 루틴 + 완료 기록. */
    fun childRoutines(childUid: String, date: LocalDate = LocalDate.now()): Flow<List<Routine>> =
        combine(
            observeChildRoutines(childUid),
            observeChildLog(childUid, date),
        ) { routines, completed ->
            routines
                .filter { it.activeDays.isEmpty() || date.dayOfWeek.value in it.activeDays }
                .map { it.copy(done = it.id in completed) }
                .sortedBy { it.order }
        }

    private fun observeChildRoutines(childUid: String): Flow<List<Routine>> = callbackFlow {
        val reg = db.routines(childUid)
            .orderBy("order", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                trySend(
                    snapshot?.documents.orEmpty().map { doc ->
                        Routine(
                            id = doc.id,
                            title = doc.getString("title").orEmpty(),
                            slot = RoutineSlot.from(doc.getString("slot")),
                            order = (doc.getLong("order") ?: 0L).toInt(),
                            time = doc.getString("time")
                                ?.let { runCatching { LocalTime.parse(it) }.getOrNull() },
                            createdByGuardian = doc.getString("createdBy") != childUid,
                            activeDays = (doc.get("activeDays") as? List<*>)
                                ?.mapNotNull { (it as? Number)?.toInt() } ?: emptyList(),
                        )
                    }
                )
            }
        awaitClose { reg.remove() }
    }

    private fun observeChildLog(childUid: String, date: LocalDate): Flow<Set<String>> = callbackFlow {
        val reg = db.routineLogs(childUid).document(date.ymd())
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                trySend(
                    (snapshot?.get("completed") as? List<*>)
                        ?.mapNotNull { it as? String }?.toSet() ?: emptySet()
                )
            }
        awaitClose { reg.remove() }
    }

    /** 자녀의 할 일 — 보호자는 읽기만 된다 (보안 규칙). */
    fun childTodos(childUid: String): Flow<List<Todo>> = callbackFlow {
        val reg = db.todos(childUid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                trySend(
                    snapshot?.documents.orEmpty().map { doc ->
                        Todo(
                            id = doc.id,
                            title = doc.getString("title").orEmpty(),
                            subject = doc.getString("subject"),
                            dueDate = doc.getTimestamp("dueDate")?.toLocalDate(),
                            kind = TodoKind.from(doc.getString("kind")),
                            done = doc.getBoolean("done") ?: false,
                        )
                    }
                )
            }
        awaitClose { reg.remove() }
    }

    /**
     * 보호자가 자녀 할 일을 추가한다.
     * 완료 체크는 자녀만 한다 — 부모가 대신 체크하면 그건 확인이 아니라 통제다.
     */
    fun addTodoForChild(childUid: String, title: String, dueDate: java.time.LocalDate?) {
        val uid = auth.currentUser?.uid ?: return
        val name = auth.currentUser?.displayName ?: "보호자"
        db.todos(childUid).add(
            mapOf(
                "title" to title.trim().take(60),
                "subject" to null,
                "dueDate" to dueDate?.let {
                    Timestamp(java.util.Date.from(
                        it.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant()
                    ))
                },
                "kind" to "todo",
                "done" to false,
                "doneAt" to null,
                "authorUid" to uid,
                "authorNick" to name,
                "createdAt" to Timestamp.now(),
            )
        )
    }

    /** 보호자가 자녀 루틴을 추가한다. 완료 체크는 자녀만 할 수 있다. */
    fun addRoutineForChild(childUid: String, title: String, order: Int) {
        val uid = auth.currentUser?.uid ?: return
        db.routines(childUid).add(
            mapOf(
                "title" to title,
                "slot" to RoutineSlot.MORNING.raw,
                "order" to order,
                "time" to null,
                "createdBy" to uid,
                "activeDays" to listOf(1, 2, 3, 4, 5),
                "createdAt" to Timestamp.now(),
            )
        )
    }

    /**
     * 이 계정이 안내를 주고받을 학생의 uid.
     * 학생이면 자기 자신, 보호자면 연동된 첫 자녀.
     */
    fun noticeTargetUid(role: kr.myday.app.domain.model.UserRole, selectedChild: String?): String? =
        when (role) {
            kr.myday.app.domain.model.UserRole.STUDENT -> auth.currentUser?.uid
            kr.myday.app.domain.model.UserRole.GUARDIAN -> selectedChild
        }

    /**
     * 6자리 코드 생성. 24시간 유효.
     *
     * 만든 사람의 역할을 같이 보낸다 — 보호자가 만들면 자녀가 입력하고,
     * 학생이 만들면 보호자가 입력한다. 어느 쪽이 먼저 시작하든 된다.
     */
    suspend fun createInviteCode(role: UserRole): Result<String> = runCatching {
        worker.post("/invite/create", org.json.JSONObject().put("role", role.raw))
            .getString("code")
    }

    /** 보호자 앱에서 코드를 입력할 때 쓴다. */
    suspend fun redeemInviteCode(code: String): Result<Unit> = runCatching {
        worker.post(
            "/invite/redeem",
            org.json.JSONObject().put("code", code.trim().uppercase()),
        )
        Unit
    }
}
