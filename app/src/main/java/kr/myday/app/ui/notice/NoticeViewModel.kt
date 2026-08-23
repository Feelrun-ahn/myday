package kr.myday.app.ui.notice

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
import kr.myday.app.data.cloud.NoticeRepository
import kr.myday.app.data.prefs.SettingsStore
import kr.myday.app.domain.model.Notice
import kr.myday.app.domain.model.NoticeFrom
import kr.myday.app.domain.model.UserRole
import javax.inject.Inject

data class NoticeState(
    val notices: List<Notice> = emptyList(),
    val myUid: String? = null,
    val myRole: NoticeFrom = NoticeFrom.STUDENT,
    val studentUid: String? = null,
    val draft: String = "",
    val sending: Boolean = false,
    val error: String? = null,
) {
    val unreadCount: Int get() = notices.count { !it.isReadBy(myUid) }
    val available: Boolean get() = studentUid != null
}

/**
 * 안내 화면 상태.
 *
 * 학생이면 자기 문서 아래를, 보호자면 선택한 자녀 문서 아래를 본다.
 * 어느 쪽이든 같은 컬렉션이라 화면 코드는 하나만 있으면 된다.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NoticeViewModel @Inject constructor(
    private val repo: NoticeRepository,
    private val auth: AuthRepository,
    guardians: GuardianRepository,
    settings: SettingsStore,
) : ViewModel() {

    private val form = MutableStateFlow(FormState())
    private val selectedChild = MutableStateFlow<String?>(null)

    private data class FormState(
        val draft: String = "",
        val sending: Boolean = false,
        val error: String? = null,
    )

    private val target = combine(
        auth.authState,
        settings.settings,
        guardians.children,
        selectedChild,
    ) { user, prefs, children, chosen ->
        val uid = user?.uid
        val role = if (prefs.isGuardian) NoticeFrom.GUARDIAN else NoticeFrom.STUDENT
        val studentUid = when {
            uid == null -> null
            role == NoticeFrom.STUDENT -> uid
            else -> chosen ?: children.firstOrNull()?.uid
        }
        Triple(uid, role, studentUid)
    }

    val state: StateFlow<NoticeState> = combine(
        target,
        target.flatMapLatest { (_, _, studentUid) ->
            if (studentUid == null) flowOf(emptyList()) else repo.observe(studentUid)
        },
        form,
    ) { (uid, role, studentUid), notices, f ->
        NoticeState(
            notices = notices,
            myUid = uid,
            myRole = role,
            studentUid = studentUid,
            draft = f.draft,
            sending = f.sending,
            error = f.error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NoticeState())

    fun selectChild(uid: String?) { selectedChild.value = uid }

    fun setDraft(value: String) = form.update { it.copy(draft = value, error = null) }

    fun send() = viewModelScope.launch {
        val s = state.value
        val studentUid = s.studentUid ?: return@launch
        if (s.draft.isBlank()) return@launch

        form.update { it.copy(sending = true, error = null) }
        val result = repo.send(studentUid, s.draft, s.myRole)
        form.update {
            if (result.isSuccess) FormState()
            else it.copy(
                sending = false,
                error = result.exceptionOrNull()?.message ?: "보내지 못했어요.",
            )
        }
    }

    fun acknowledge(notice: Notice) {
        val studentUid = state.value.studentUid ?: return
        repo.markRead(studentUid, notice)
    }

    fun delete(notice: Notice) {
        val studentUid = state.value.studentUid ?: return
        repo.delete(studentUid, notice)
    }
}
