package kr.myday.app.data.cloud

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kr.myday.app.core.util.PeriodTimes
import kr.myday.app.core.util.toLocalDateOrNull
import kr.myday.app.core.util.toLocalTimeOrNull
import kr.myday.app.core.util.hhmm
import kr.myday.app.core.util.ymd
import kr.myday.app.data.auth.AuthRepository
import kr.myday.app.domain.model.Academy
import kr.myday.app.domain.model.Lesson
import kr.myday.app.domain.model.SharedAcademy
import kr.myday.app.domain.model.SharedDay
import kr.myday.app.domain.model.SharedLesson
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 학생 → 보호자 일정 공유.
 *
 * 공유하는 것: 교시·과목명·시각, 학원 일정, 급식 한 줄.
 * 공유하지 않는 것: 학교 코드, 학교 이름, 학년, 반.
 *
 * 학생이 시간표를 새로 받거나 학원을 고칠 때마다 그날치를 덮어쓴다.
 * 보호자 화면은 이 문서를 실시간 구독하므로 바뀌는 즉시 반영된다.
 */
@Singleton
class ScheduleShareRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: AuthRepository,
) {
    private fun sharedDays(uid: String) = db.user(uid).collection("sharedSchedule")

    /**
     * 학생 쪽에서 호출. 로그인하지 않았거나 보호자가 없으면 아무것도 하지 않는다 —
     * 볼 사람이 없는데 올릴 이유가 없다.
     */
    suspend fun publish(
        days: List<LocalDate>,
        lessonsByDate: Map<LocalDate, List<Lesson>>,
        academies: List<Academy>,
        times: PeriodTimes,
        mealByDate: Map<LocalDate, String?> = emptyMap(),
    ) {
        val uid = auth.currentUser?.uid ?: return
        val hasGuardian = runCatching {
            (db.user(uid).get().await().get("linkedGuardians") as? List<*>)?.isNotEmpty() == true
        }.getOrDefault(false)
        if (!hasGuardian) return

        days.forEach { date ->
            val lessons = lessonsByDate[date].orEmpty().sortedBy { it.period }
            val dayAcademies = academies.filter { date.dayOfWeek.value in it.days }

            val payload = mapOf(
                "lessons" to lessons.map { l ->
                    mapOf(
                        "period" to l.period,
                        "subject" to l.subject,
                        "startTime" to times.start(l.period)?.hhmm(),
                        "room" to l.room,
                    )
                },
                "academies" to dayAcademies.map { a ->
                    mapOf(
                        "name" to a.name,
                        "startTime" to a.startTime.hhmm(),
                        "endTime" to a.endTime?.hhmm(),
                    )
                },
                "meal" to mealByDate[date],
                "updatedAt" to Timestamp.now(),
            )
            runCatching { sharedDays(uid).document(date.ymd()).set(payload, SetOptions.merge()).await() }
        }
    }

    /** 보호자 쪽에서 호출 — 자녀의 특정 날짜 일정을 실시간으로 본다. */
    fun observeChildDay(childUid: String, date: LocalDate): Flow<SharedDay?> = callbackFlow {
        val reg = sharedDays(childUid).document(date.ymd())
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                if (snapshot == null || !snapshot.exists()) {
                    trySend(null); return@addSnapshotListener
                }
                trySend(snapshot.toSharedDay(date))
            }
        awaitClose { reg.remove() }
    }

    /** 보호자 쪽 — 이번 주 전체. */
    fun observeChildRange(childUid: String, from: LocalDate, to: LocalDate): Flow<List<SharedDay>> =
        callbackFlow {
            val reg = sharedDays(childUid)
                .whereGreaterThanOrEqualTo(com.google.firebase.firestore.FieldPath.documentId(), from.ymd())
                .whereLessThanOrEqualTo(com.google.firebase.firestore.FieldPath.documentId(), to.ymd())
                .addSnapshotListener { snapshot, error ->
                    if (error != null) return@addSnapshotListener
                    trySend(
                        snapshot?.documents.orEmpty().mapNotNull { doc ->
                            val d = doc.id.toLocalDateOrNull() ?: return@mapNotNull null
                            doc.toSharedDay(d)
                        }.sortedBy { it.date }
                    )
                }
            awaitClose { reg.remove() }
        }

    private fun com.google.firebase.firestore.DocumentSnapshot.toSharedDay(date: LocalDate): SharedDay {
        @Suppress("UNCHECKED_CAST")
        val rawLessons = (get("lessons") as? List<Map<String, Any?>>).orEmpty()
        @Suppress("UNCHECKED_CAST")
        val rawAcademies = (get("academies") as? List<Map<String, Any?>>).orEmpty()

        return SharedDay(
            date = date,
            lessons = rawLessons.mapNotNull { m ->
                val period = (m["period"] as? Number)?.toInt() ?: return@mapNotNull null
                SharedLesson(
                    period = period,
                    subject = m["subject"] as? String ?: return@mapNotNull null,
                    startTime = (m["startTime"] as? String)?.toLocalTimeOrNull(),
                    room = m["room"] as? String,
                )
            },
            academies = rawAcademies.mapNotNull { m ->
                SharedAcademy(
                    name = m["name"] as? String ?: return@mapNotNull null,
                    startTime = (m["startTime"] as? String)?.toLocalTimeOrNull() ?: return@mapNotNull null,
                    endTime = (m["endTime"] as? String)?.toLocalTimeOrNull(),
                )
            },
            mealSummary = getString("meal"),
            updatedAt = getTimestamp("updatedAt")?.toDate()?.time ?: 0L,
        )
    }
}
