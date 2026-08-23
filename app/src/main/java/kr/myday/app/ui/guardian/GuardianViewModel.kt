package kr.myday.app.ui.guardian

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kr.myday.app.data.auth.AuthRepository
import kr.myday.app.data.cloud.GuardianRepository
import kr.myday.app.data.cloud.ScheduleShareRepository
import kr.myday.app.domain.model.SharedDay
import java.time.LocalDate
import kr.myday.app.domain.model.Child
import kr.myday.app.domain.model.Routine
import kr.myday.app.domain.model.Todo
import kr.myday.app.domain.model.UserRole
import kr.myday.app.domain.model.TodoKind
import javax.inject.Inject

/**
 * 보호자 모드는 세 상태만 있다.
 *  - 로그인 안 됨 → 로그인부터
 *  - 로그인은 됐지만 연동된 자녀 없음 → 코드 입력
 *  - 연동됨 → 자녀의 오늘
 */
enum class GuardianStage { NEED_SIGN_IN, NEED_CODE, LINKED }

data class GuardianState(
    val stage: GuardianStage = GuardianStage.NEED_SIGN_IN,
    val children: List<Child> = emptyList(),
    val selectedIndex: Int = 0,
    val routines: List<Routine> = emptyList(),
    val todos: List<Todo> = emptyList(),
    val codeDraft: String = "",
    val busy: Boolean = false,
    val message: String? = null,
    val composerOpen: Boolean = false,
    val routineDraft: String = "",
    /** 보호자가 만든 초대 코드. 자녀가 이걸 입력하면 연결된다. */
    val inviteCode: String? = null,
    val linkSheetOpen: Boolean = false,
    val today: SharedDay? = null,
) {
    val child: Child? get() = children.getOrNull(selectedIndex)
    val doneCount: Int get() = routines.count { it.done }
    val total: Int get() = routines.size
    val progress: Float get() = if (total == 0) 0f else doneCount.toFloat() / total

    /** 자녀가 오늘 챙겨야 할 준비물. 보호자가 가장 궁금해하는 값이다. */
    val supplies: List<Todo>
        get() = todos.filter { it.kind == TodoKind.SUPPLY && !it.done }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GuardianViewModel @Inject constructor(
    private val guardians: GuardianRepository,
    private val shares: ScheduleShareRepository,
    private val auth: AuthRepository,
) : ViewModel() {

    private val selected = MutableStateFlow(0)
    private val form = MutableStateFlow(FormState())

    private data class FormState(
        val code: String = "",
        val busy: Boolean = false,
        val message: String? = null,
        val composerOpen: Boolean = false,
        val routineDraft: String = "",
        /** 보호자가 만든 초대 코드. 자녀가 이걸 입력하면 연결된다. */
        val inviteCode: String? = null,
        val linkSheetOpen: Boolean = false,
    )

    private data class ChildData(
        val routines: List<Routine> = emptyList(),
        val todos: List<Todo> = emptyList(),
        val today: SharedDay? = null,
    )

    private val childData = combine(guardians.children, selected) { children, index ->
        children.getOrNull(index)
    }.flatMapLatest { child ->
        if (child == null) flowOf(ChildData())
        else combine(
            guardians.childRoutines(child.uid),
            guardians.childTodos(child.uid),
            shares.observeChildDay(child.uid, LocalDate.now()),
        ) { routines, todos, today -> ChildData(routines, todos, today) }
    }

    val state: StateFlow<GuardianState> = combine(
        auth.authState,
        guardians.children,
        selected,
        childData,
        form,
    ) { user, children, index, data, f ->
        GuardianState(
            stage = when {
                user == null -> GuardianStage.NEED_SIGN_IN
                children.isEmpty() -> GuardianStage.NEED_CODE
                else -> GuardianStage.LINKED
            },
            children = children,
            selectedIndex = index.coerceIn(0, (children.size - 1).coerceAtLeast(0)),
            routines = data.routines,
            todos = data.todos,
            today = data.today,
            codeDraft = f.code,
            busy = f.busy,
            message = f.message,
            composerOpen = f.composerOpen,
            routineDraft = f.routineDraft,
            inviteCode = f.inviteCode,
            linkSheetOpen = f.linkSheetOpen,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GuardianState())

    fun selectChild(index: Int) { selected.value = index }

    fun openLinkSheet() = form.update { it.copy(linkSheetOpen = true, message = null) }
    fun closeLinkSheet() = form.update { it.copy(linkSheetOpen = false, code = "", message = null) }

    /**
     * 보호자가 코드를 만들어 자녀에게 불러준다.
     * 자녀는 설정 → 보호자 연동에서 그 코드를 넣는다.
     */
    fun createCode() = viewModelScope.launch {
        form.update { it.copy(busy = true, message = null, inviteCode = null) }
        val result = guardians.createInviteCode(UserRole.GUARDIAN)
        form.update {
            it.copy(
                busy = false,
                inviteCode = result.getOrNull(),
                message = if (result.isSuccess) null else "코드를 만들지 못했어요.",
            )
        }
    }

    fun setCode(value: String) = form.update {
        it.copy(
            code = value.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(6),
            message = null,
        )
    }

    fun submitCode() = viewModelScope.launch {
        val code = form.value.code
        if (code.length != 6) {
            form.update { it.copy(message = "6자리 코드를 입력해 주세요.") }
            return@launch
        }
        form.update { it.copy(busy = true, message = null) }
        val result = guardians.redeemInviteCode(code)
        form.update {
            it.copy(
                busy = false,
                code = if (result.isSuccess) "" else it.code,
                message = if (result.isSuccess) null
                else result.exceptionOrNull()?.message ?: "연결하지 못했어요.",
            )
        }
    }


    fun openComposer() = form.update { it.copy(composerOpen = true, routineDraft = "") }
    fun closeComposer() = form.update { it.copy(composerOpen = false, routineDraft = "") }
    fun setRoutineDraft(value: String) = form.update { it.copy(routineDraft = value) }

    fun submitRoutine() {
        val child = state.value.child ?: return
        val title = form.value.routineDraft.trim()
        if (title.isBlank()) return
        guardians.addRoutineForChild(child.uid, title, state.value.total)
        closeComposer()
    }

    fun signOut() = auth.signOut()
}
