package kr.myday.app.ui.todo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kr.myday.app.data.auth.AuthRepository
import kr.myday.app.data.cloud.TodoRepository
import kr.myday.app.domain.model.Todo
import kr.myday.app.domain.model.TodoKind
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/**
 * 할 일 필터.
 *
 * 날짜로 나누던 걸(오늘/이번 주) 종류로 바꿨다. 날짜는 각 항목에 이미 붙어 있고,
 * 정작 사용자가 나눠 보고 싶은 건 "할 일인가 수행평가인가" 다.
 */
enum class TodoFilter(val label: String) {
    ALL("전체"), TODO("할 일"), ASSESSMENT("수행평가"), ROUTINE("루틴")
}

data class TodoUiState(
    val signedIn: Boolean = false,
    val myUid: String? = null,
    val filter: TodoFilter = TodoFilter.ALL,
    val all: List<Todo> = emptyList(),
    val composerOpen: Boolean = false,
    val draftTitle: String = "",
    /** 마감일 입력. 비워두면 날짜 없는 할 일이 된다. */
    val draftMonth: String = "",
    val draftDay: String = "",
    /** 수행평가가 몇 교시인지. 비워둬도 된다. */
    val draftPeriod: String = "",
    /** 방금 저장했다는 짧은 알림. */
    val toast: String? = null,
) {
    val isAssessment: Boolean get() = filter == TodoFilter.ASSESSMENT

    /** 입력한 월·일로 만든 날짜. 올해 기준이되 이미 지났으면 내년으로 본다. */
    val draftDue: LocalDate?
        get() {
            val m = draftMonth.toIntOrNull() ?: return null
            val d = draftDay.toIntOrNull() ?: return null
            val today = LocalDate.now()
            val candidate = runCatching { LocalDate.of(today.year, m, d) }.getOrNull() ?: return null
            return if (candidate.isBefore(today.minusDays(30))) candidate.plusYears(1) else candidate
        }

    val draftDueLabel: String?
        get() = draftDue?.let { "${it.monthValue}월 ${it.dayOfMonth}일" }

    private val today: LocalDate get() = LocalDate.now()

    val visible: List<Todo>
        get() = when (filter) {
            // 전체에는 루틴을 넣지 않는다. 매일 반복되는 5개가 목록 위를 늘 차지하면
            // 정작 오늘 할 일이 안 보인다. 루틴은 따로 골라서 본다.
            TodoFilter.ALL -> all
            TodoFilter.TODO -> all.filter { it.kind != TodoKind.ASSESSMENT }
            TodoFilter.ASSESSMENT -> all.filter { it.kind == TodoKind.ASSESSMENT }
            TodoFilter.ROUTINE -> emptyList()
        }.sortedWith(
            compareBy({ it.done }, { it.dueDate ?: LocalDate.MAX }, { it.period ?: 99 })
        )

    fun ddayLabel(todo: Todo): String? = todo.dueDate?.let {
        when (val days = ChronoUnit.DAYS.between(today, it)) {
            0L -> "오늘"
            in 1..999 -> "D-$days"
            else -> null
        }
    }
}

@HiltViewModel
class TodoViewModel @Inject constructor(
    private val repo: TodoRepository,
    private val reminders: kr.myday.app.work.AssessmentReminders,
    auth: AuthRepository,
) : ViewModel() {

    private val filter = MutableStateFlow(TodoFilter.ALL)
    private val composer = MutableStateFlow(ComposerState())

    private data class ComposerState(
        val open: Boolean = false,
        val title: String = "",
        val month: String = "",
        val day: String = "",
        val period: String = "",
        val toast: String? = null,
    )

    val state: StateFlow<TodoUiState> = combine(
        auth.authState,
        repo.todos,
        filter,
        composer,
    ) { user, todos, f, composerState ->
        TodoUiState(
            signedIn = user != null,
            myUid = user?.uid,
            filter = f,
            all = todos,
            composerOpen = composerState.open,
            draftTitle = composerState.title,
            draftMonth = composerState.month,
            draftDay = composerState.day,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodoUiState())

    fun setFilter(value: TodoFilter) { filter.value = value }

    fun openComposer() = composer.update { ComposerState(open = true) }

    fun closeComposer() = composer.update { ComposerState() }
    fun setDraft(v: String) = composer.update { it.copy(title = v) }
    fun setDraftMonth(v: String) = composer.update {
        it.copy(month = v.filter { ch -> ch.isDigit() }.take(2))
    }
    fun setDraftDay(v: String) = composer.update {
        it.copy(day = v.filter { ch -> ch.isDigit() }.take(2))
    }
    fun setDraftPeriod(v: String) = composer.update {
        it.copy(period = v.filter { ch -> ch.isDigit() }.take(1))
    }

    fun clearToast() = composer.update { it.copy(toast = null) }

    fun submitDraft() = viewModelScope.launch {
        val c = composer.value
        if (c.title.isBlank()) return@launch
        val kind = if (filter.value == TodoFilter.ASSESSMENT) TodoKind.ASSESSMENT else TodoKind.TODO
        val due = state.value.draftDue
        repo.add(
            title = c.title.trim(),
            subject = null,
            dueDate = due,
            kind = kind,
            period = c.period.toIntOrNull(),
        )
        // 수행평가는 날짜가 있으면 일주일 전·전날 저녁 8시에 알림을 잡아 둔다
        if (kind == TodoKind.ASSESSMENT && due != null) {
            reminders.schedule(c.title.trim(), due)
        }
        composer.value = ComposerState(
            toast = if (kind == TodoKind.ASSESSMENT) "수행평가를 추가했어요" else "할 일을 추가했어요"
        )
    }

    fun toggle(todo: Todo) = repo.setDone(todo, !todo.done)
    fun delete(todo: Todo) = repo.delete(todo)
}
