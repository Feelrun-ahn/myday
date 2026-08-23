package kr.myday.app.ui.routine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.stateIn
import kr.myday.app.data.auth.AuthRepository
import kr.myday.app.data.cloud.AcademyRepository
import kr.myday.app.data.cloud.GuardianRepository
import kr.myday.app.data.cloud.RoutineRepository
import kr.myday.app.domain.model.Academy
import kr.myday.app.domain.model.GuardianLink
import kr.myday.app.domain.model.Routine
import kr.myday.app.domain.model.RoutineSlot
import javax.inject.Inject

data class RoutineUiState(
    val signedIn: Boolean = false,
    val routines: List<Routine> = emptyList(),
    val academies: List<Academy> = emptyList(),
    val guardian: GuardianLink = GuardianLink(false, null),
    val composerOpen: Boolean = false,
    val draft: String = "",
    val toast: String? = null,
) {
    val slot: RoutineSlot get() = routines.firstOrNull()?.slot ?: RoutineSlot.MORNING
    val doneCount: Int get() = routines.count { it.done }
    val total: Int get() = routines.size
    val progress: Float get() = if (total == 0) 0f else doneCount.toFloat() / total

    /** 감시하는 느낌이 들지 않게 이 한 줄 이상 보호자 정보를 노출하지 않는다. */
    val linkLine: String?
        get() = if (!guardian.linked) null
        else "${guardian.guardianLabel ?: "보호자"}와 연동됨 · 완료하면 알림"
}

@HiltViewModel
class RoutineViewModel @Inject constructor(
    private val routines: RoutineRepository,
    academies: AcademyRepository,
    guardians: GuardianRepository,
    auth: AuthRepository,
) : ViewModel() {

    private val form = MutableStateFlow(FormState())

    private data class FormState(
        val open: Boolean = false,
        val draft: String = "",
        val toast: String? = null,
    )

    val state: StateFlow<RoutineUiState> = combine(
        auth.authState,
        routines.routinesToday(),
        academies.academies,
        guardians.link,
        form,
    ) { user, routineList, academyList, link, f ->
        RoutineUiState(
            signedIn = user != null,
            routines = routineList,
            academies = academyList,
            guardian = link,
            composerOpen = f.open,
            draft = f.draft,
            toast = f.toast,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RoutineUiState())

    fun toggle(routine: Routine) = routines.setDone(routine, !routine.done)

    fun openComposer() = form.update { FormState(open = true) }
    fun closeComposer() = form.update { FormState() }
    fun setDraft(v: String) = form.update { it.copy(draft = v) }
    fun clearToast() = form.update { it.copy(toast = null) }

    /** 학생이 자기 루틴을 직접 추가한다. 부모가 정해준 것만 하는 앱이면 안 쓴다. */
    fun addRoutine() {
        val title = form.value.draft.trim()
        if (title.isBlank()) return
        routines.add(title, RoutineSlot.MORNING, state.value.total, null)
        form.value = FormState(toast = "루틴을 추가했어요")
    }

    fun deleteRoutine(routine: Routine) {
        routines.delete(routine)
        form.update { it.copy(toast = "루틴을 지웠어요") }
    }
}
