package kr.myday.app.data.cloud

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import kr.myday.app.core.util.ymd
import kr.myday.app.data.auth.AuthRepository
import kr.myday.app.domain.model.Routine
import kr.myday.app.domain.model.RoutineSlot
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class RoutineRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: AuthRepository,
    private val worker: WorkerApi,
) {
    private val scope = CoroutineScope(Dispatchers.IO)

    /** 오늘 요일에 해당하는 루틴 + 오늘 완료 기록을 합쳐서 흘린다. */
    fun routinesToday(date: LocalDate = LocalDate.now()): Flow<List<Routine>> =
        auth.authState.flatMapLatest { user ->
            if (user == null) return@flatMapLatest flowOf(emptyList())
            combine(
                observeRoutines(user.uid),
                observeLog(user.uid, date),
            ) { routines, completed ->
                routines
                    .filter { it.activeDays.isEmpty() || date.dayOfWeek.value in it.activeDays }
                    .map { it.copy(done = it.id in completed) }
                    .sortedBy { it.order }
            }
        }

    /** 위젯용 — Firestore 로컬 캐시에서만 읽는다. */
    suspend fun snapshotToday(date: LocalDate = LocalDate.now()): List<Routine> {
        val uid = auth.currentUser?.uid ?: return emptyList()
        return runCatching {
            val routines = db.routines(uid).get(Source.CACHE).await().documents.map { doc ->
                Routine(
                    id = doc.id,
                    title = doc.getString("title").orEmpty(),
                    slot = RoutineSlot.from(doc.getString("slot")),
                    order = (doc.getLong("order") ?: 0L).toInt(),
                    time = doc.getString("time")?.let { runCatching { LocalTime.parse(it) }.getOrNull() },
                    createdByGuardian = doc.getString("createdBy") != uid,
                    activeDays = (doc.get("activeDays") as? List<*>)
                        ?.mapNotNull { (it as? Number)?.toInt() } ?: emptyList(),
                )
            }
            val log = db.routineLogs(uid).document(date.ymd()).get(Source.CACHE).await()
            val completed = (log.get("completed") as? List<*>)?.mapNotNull { it as? String }?.toSet()
                ?: emptySet()
            routines
                .filter { it.activeDays.isEmpty() || date.dayOfWeek.value in it.activeDays }
                .map { it.copy(done = it.id in completed) }
                .sortedBy { it.order }
        }.getOrDefault(emptyList())
    }

    private fun observeRoutines(uid: String): Flow<List<Routine>> = callbackFlow {
        val reg = db.routines(uid)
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
                            time = doc.getString("time")?.let { runCatching { LocalTime.parse(it) }.getOrNull() },
                            createdByGuardian = doc.getString("createdBy") != uid,
                            activeDays = (doc.get("activeDays") as? List<*>)
                                ?.mapNotNull { (it as? Number)?.toInt() } ?: emptyList(),
                        )
                    }
                )
            }
        awaitClose { reg.remove() }
    }

    private fun observeLog(uid: String, date: LocalDate): Flow<Set<String>> = callbackFlow {
        val reg = db.routineLogs(uid).document(date.ymd())
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val ids = (snapshot?.get("completed") as? List<*>)
                    ?.mapNotNull { it as? String }?.toSet() ?: emptySet()
                trySend(ids)
            }
        awaitClose { reg.remove() }
    }

    /**
     * 완료 토글. 낙관적 업데이트라 화면이 먼저 바뀐다.
     *
     * Firestore 트리거가 없으므로(Workers 에는 onDocumentWritten 이 없다) 완료를 켤 때만
     * Worker 를 한 번 두드린다. Worker 는 이 말을 믿지 않고 Firestore 를 다시 읽어서
     * 정말 오늘 루틴이 전부 끝났을 때만 보호자에게 알림을 보낸다.
     */
    fun setDone(routine: Routine, done: Boolean, date: LocalDate = LocalDate.now()) {
        val uid = auth.currentUser?.uid ?: return
        db.routineLogs(uid).document(date.ymd()).set(
            mapOf(
                "completed" to if (done) FieldValue.arrayUnion(routine.id)
                else FieldValue.arrayRemove(routine.id),
                "updatedAt" to Timestamp.now(),
            ),
            SetOptions.merge(),
        ).addOnSuccessListener {
            if (done) notifyIfComplete(date)
        }
    }

    private fun notifyIfComplete(date: LocalDate) {
        if (!worker.isConfigured) return
        scope.launch {
            // 실패해도 조용히 넘어간다. 알림은 부가 기능이지 앱 동작의 전제가 아니다.
            runCatching {
                worker.post(
                    "/routine/completed",
                    org.json.JSONObject().put("day", date.ymd()),
                )
            }
        }
    }

    fun add(title: String, slot: RoutineSlot, order: Int, time: LocalTime?) {
        val uid = auth.currentUser?.uid ?: return
        db.routines(uid).add(
            mapOf(
                "title" to title,
                "slot" to slot.raw,
                "order" to order,
                "time" to time?.toString(),
                "createdBy" to uid,
                "activeDays" to listOf(1, 2, 3, 4, 5),
            )
        )
    }

    fun delete(routine: Routine) {
        val uid = auth.currentUser?.uid ?: return
        db.routines(uid).document(routine.id).delete()
    }
}
