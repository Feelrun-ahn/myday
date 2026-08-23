package kr.myday.app.data.cloud

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.tasks.await
import kr.myday.app.data.auth.AuthRepository
import kr.myday.app.domain.model.Todo
import kr.myday.app.domain.model.TodoKind
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class TodoRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: AuthRepository,
) {
    /**
     * 로그아웃 상태에서는 빈 리스트를 흘린다.
     * Firestore 오프라인 지속성이 켜져 있어 비행기 모드에서도 캐시가 나온다.
     */
    val todos: Flow<List<Todo>> = auth.authState.flatMapLatest { user ->
        if (user == null) flowOf(emptyList()) else observe(user.uid)
    }

    private fun observe(uid: String): Flow<List<Todo>> = callbackFlow {
        val registration = db.todos(uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val items = snapshot?.documents.orEmpty().map { doc ->
                    Todo(
                        id = doc.id,
                        title = doc.getString("title").orEmpty(),
                        subject = doc.getString("subject"),
                        dueDate = doc.getTimestamp("dueDate")?.toLocalDate(),
                        kind = TodoKind.from(doc.getString("kind")),
                        done = doc.getBoolean("done") ?: false,
                    )
                }
                trySend(items)
            }
        awaitClose { registration.remove() }
    }

    /** 위젯용 — Firestore 로컬 캐시에서만 읽는다. 네트워크를 치지 않는다. */
    suspend fun snapshot(): List<Todo> {
        val uid = auth.currentUser?.uid ?: return emptyList()
        return runCatching {
            db.todos(uid).get(Source.CACHE).await().documents.map { doc ->
                Todo(
                    id = doc.id,
                    title = doc.getString("title").orEmpty(),
                    subject = doc.getString("subject"),
                    dueDate = doc.getTimestamp("dueDate")?.toLocalDate(),
                    kind = TodoKind.from(doc.getString("kind")),
                    done = doc.getBoolean("done") ?: false,
                    period = doc.getLong("period")?.toInt(),
                    authorUid = doc.getString("authorUid"),
                    authorNick = doc.getString("authorNick"),
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun add(
        title: String,
        subject: String?,
        dueDate: LocalDate?,
        kind: TodoKind,
        period: Int? = null,
    ) {
        val uid = auth.currentUser?.uid ?: return
        db.todos(uid).add(
            mapOf(
                "title" to title,
                "subject" to subject,
                "dueDate" to dueDate?.toTimestamp(),
                "kind" to kind.raw,
                "period" to period,
                "authorUid" to uid,
                "authorNick" to (auth.currentUser?.displayName ?: "나"),
                "done" to false,
                "doneAt" to null,
                "createdAt" to Timestamp.now(),
            )
        ).await()
    }

    /** 낙관적 업데이트 — 화면은 즉시 바뀌고 Firestore 가 뒤따라온다. */
    fun setDone(todo: Todo, done: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        db.todos(uid).document(todo.id).update(
            mapOf(
                "done" to done,
                "doneAt" to if (done) Timestamp.now() else null,
            )
        )
    }

    fun delete(todo: Todo) {
        val uid = auth.currentUser?.uid ?: return
        db.todos(uid).document(todo.id).delete()
    }
}

internal fun Timestamp.toLocalDate(): LocalDate =
    toDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate()

internal fun LocalDate.toTimestamp(): Timestamp =
    Timestamp(java.util.Date.from(atStartOfDay(ZoneId.systemDefault()).toInstant()))
