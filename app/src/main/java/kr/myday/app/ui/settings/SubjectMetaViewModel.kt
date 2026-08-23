package kr.myday.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kr.myday.app.core.util.weekStart
import kr.myday.app.data.local.SubjectMetaDao
import kr.myday.app.data.local.SubjectMetaEntity
import kr.myday.app.data.repo.TimetableRepository
import java.time.LocalDate
import javax.inject.Inject

data class SubjectMetaState(
    val subjects: List<String> = emptyList(),
    val drafts: Map<String, Pair<String, String>> = emptyMap(),   // 과목 → (선생님, 교실)
) {
    fun teacherOf(subject: String) = drafts[subject]?.first.orEmpty()
    fun roomOf(subject: String) = drafts[subject]?.second.orEmpty()
}

@HiltViewModel
class SubjectMetaViewModel @Inject constructor(
    private val dao: SubjectMetaDao,
    timetable: TimetableRepository,
) : ViewModel() {

    private val edits = MutableStateFlow<Map<String, Pair<String, String>>>(emptyMap())
    private var saveJob: Job? = null

    val state: StateFlow<SubjectMetaState> = combine(
        // 이번 주와 다음 주에 등장하는 과목을 모은다
        timetable.observe(LocalDate.now().weekStart(), LocalDate.now().weekStart().plusDays(11)),
        dao.observeAll(),
        edits,
    ) { lessons, saved, pending ->
        val subjects = lessons.map { it.subject }.distinct().sorted()
        val base = saved.associate { it.subject to (it.teacher.orEmpty() to it.room.orEmpty()) }
        SubjectMetaState(subjects = subjects, drafts = base + pending)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SubjectMetaState())

    fun setTeacher(subject: String, value: String) = update(subject) { value to it.second }
    fun setRoom(subject: String, value: String) = update(subject) { it.first to value }

    private fun update(subject: String, transform: (Pair<String, String>) -> Pair<String, String>) {
        edits.update { current ->
            val existing = current[subject] ?: state.value.drafts[subject] ?: ("" to "")
            current + (subject to transform(existing))
        }
        scheduleSave()
    }

    /** 타이핑할 때마다 쓰지 않고 잠깐 멈추면 저장한다. */
    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(500)
            edits.value.forEach { (subject, pair) ->
                dao.upsert(
                    SubjectMetaEntity(
                        subject = subject,
                        teacher = pair.first.ifBlank { null },
                        room = pair.second.ifBlank { null },
                    )
                )
            }
        }
    }
}
