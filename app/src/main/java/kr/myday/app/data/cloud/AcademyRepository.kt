package kr.myday.app.data.cloud

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kr.myday.app.data.auth.AuthRepository
import kr.myday.app.domain.model.Academy
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class AcademyRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: AuthRepository,
) {
    val academies: Flow<List<Academy>> = auth.authState.flatMapLatest { user ->
        if (user == null) flowOf(emptyList()) else observe(user.uid)
    }

    private fun observe(uid: String): Flow<List<Academy>> = callbackFlow {
        val reg = db.academies(uid).addSnapshotListener { snapshot, error ->
            if (error != null) return@addSnapshotListener
            trySend(
                snapshot?.documents.orEmpty().mapNotNull { doc ->
                    val start = doc.getString("startTime")
                        ?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
                        ?: return@mapNotNull null
                    Academy(
                        id = doc.id,
                        name = doc.getString("name").orEmpty(),
                        days = (doc.get("days") as? List<*>)
                            ?.mapNotNull { (it as? Number)?.toInt() } ?: emptyList(),
                        startTime = start,
                        endTime = doc.getString("endTime")
                            ?.let { runCatching { LocalTime.parse(it) }.getOrNull() },
                    )
                }.sortedBy { it.startTime }
            )
        }
        awaitClose { reg.remove() }
    }

    fun add(name: String, days: List<Int>, start: LocalTime, end: LocalTime?) {
        val uid = auth.currentUser?.uid ?: return
        db.academies(uid).add(
            mapOf(
                "name" to name,
                "days" to days,
                "startTime" to start.toString(),
                "endTime" to end?.toString(),
            )
        )
    }
}
