package kr.myday.app.ui.todo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Motion
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.motionDuration
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.domain.model.Todo
import java.time.DayOfWeek
import java.time.LocalDate
import kr.myday.app.ui.common.AppCheckbox
import kr.myday.app.ui.common.AppToast
import kr.myday.app.ui.common.ChipRow
import kr.myday.app.ui.common.SectionHeader
import kr.myday.app.ui.common.SignInPromptScreen
import kr.myday.app.ui.common.StaggeredItem
import kr.myday.app.ui.common.SubjectTag

@Composable
fun TodoScreen(
    onSignIn: () -> Unit,
    viewModel: TodoViewModel = hiltViewModel(),
    routineViewModel: kr.myday.app.ui.routine.RoutineViewModel = hiltViewModel(),
    noticeViewModel: kr.myday.app.ui.notice.NoticeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val routineState by routineViewModel.state.collectAsStateWithLifecycle()
    val noticeState by noticeViewModel.state.collectAsStateWithLifecycle()

    if (!state.signedIn) {
        // README §4.6 — 그 탭 안에서만 유도한다. 모달로 앱을 막지 않는다.
        SignInPromptScreen(
            screenTitle = "할 일",
            headline = "할 일과 준비물은\n로그인하면 저장돼요",
            description = "기기를 바꿔도 남아 있고, 부모님과 루틴을 함께 볼 수 있어요. " +
                "시간표와 급식은 로그인 없이 계속 쓸 수 있습니다.",
            onGoogle = onSignIn,
            onSignIn = onSignIn,
            onSignUp = onSignIn,
        )
        return
    }

    SignedInTodo(state, viewModel, routineState, routineViewModel, noticeState, noticeViewModel)
}

@Composable
private fun SignedInTodo(
    state: TodoUiState,
    viewModel: TodoViewModel,
    routineState: kr.myday.app.ui.routine.RoutineUiState,
    routineViewModel: kr.myday.app.ui.routine.RoutineViewModel,
    noticeState: kr.myday.app.ui.notice.NoticeState,
    noticeViewModel: kr.myday.app.ui.notice.NoticeViewModel,
) {
    val c = appColors()

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .imePadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.screen)
                .padding(top = Space.x18, bottom = Space.x13),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("할 일", style = AppType.screenTitle, color = c.ink)
            Spacer(Modifier.weight(1f))
            // 지금 보고 있는 종류를 추가한다. 루틴을 보는 중이면 루틴이 추가된다.
            Box(
                Modifier
                    .size(32.dp)
                    .clip(Shapes.squareButton)
                    .background(c.accent)
                    .clickable {
                        if (state.filter == TodoFilter.ROUTINE) routineViewModel.openComposer()
                        else viewModel.openComposer()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("+", style = AppType.cardTitle, color = c.onAccent)
            }
        }

        ChipRow(
            items = TodoFilter.entries.map { it.label },
            selectedIndex = TodoFilter.entries.indexOf(state.filter),
            onSelect = { viewModel.setFilter(TodoFilter.entries[it]) },
            modifier = Modifier.padding(horizontal = Space.screen),
        )

        Spacer(Modifier.height(Space.x13))

        // 작성 칸이 툭 나타나면 놀란다. 위에서 펼쳐지듯 들어온다.
        AnimatedVisibility(
            visible = state.composerOpen,
            enter = expandVertically(tween(motionDuration(Motion.ITEM_MS))) +
                fadeIn(tween(motionDuration(Motion.ITEM_MS))),
            exit = shrinkVertically(tween(motionDuration(Motion.ITEM_MS))) +
                fadeOut(tween(motionDuration(Motion.ITEM_MS))),
        ) {
            Column {
                Composer(state, viewModel)
                Spacer(Modifier.height(Space.x11))
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(
                start = Space.screen, end = Space.screen, bottom = Space.x22,
            ),
            verticalArrangement = Arrangement.spacedBy(Space.x7),
        ) {
            if (state.visible.isEmpty() && !state.composerOpen) {
                item {
                    Text(
                        "아직 없어요. 오른쪽 위 + 로 추가해 보세요.",
                        style = AppType.body,
                        color = c.inkTertiary,
                        modifier = Modifier.padding(vertical = Space.x22),
                    )
                }
            }

            // 안내는 부모님과 주고받는 것이라 맨 위에 둔다
            if (noticeState.available && state.filter == TodoFilter.ALL) {
                item {
                    SectionHeader(
                        if (noticeState.unreadCount > 0) "안내 · 새 소식 ${noticeState.unreadCount}"
                        else "안내"
                    )
                    Spacer(Modifier.height(Space.x9))
                    kr.myday.app.ui.notice.NoticeBoard(
                        notices = noticeState.notices,
                        myUid = noticeState.myUid,
                        myRole = noticeState.myRole,
                        draft = noticeState.draft,
                        sending = noticeState.sending,
                        error = noticeState.error,
                        onDraftChange = noticeViewModel::setDraft,
                        onSend = noticeViewModel::send,
                        onAcknowledge = noticeViewModel::acknowledge,
                        onDelete = noticeViewModel::delete,
                    )
                    Spacer(Modifier.height(Space.x18))
                    SectionHeader("할 일")
                    Spacer(Modifier.height(Space.x9))
                }
            }

            // 루틴 필터를 고르면 루틴만 본다
            if (state.filter == TodoFilter.ROUTINE) {
                item { RoutineSection(routineState, routineViewModel) }
            }

            itemsIndexed(state.visible, key = { _, t -> t.id }) { index, todo ->
                StaggeredItem(index, modifier = Modifier.animateItem()) {
                    TodoCard(
                        todo = todo,
                        myUid = state.myUid,
                        dday = state.ddayLabel(todo),
                        onToggle = { viewModel.toggle(todo) },
                        onDelete = { viewModel.delete(todo) },
                    )
                }
            }

        }
    }

        AppToast(message = state.toast, onDismiss = viewModel::clearToast, bottomPadding = 84.dp)
    }
}

/**
 * 루틴 구역.
 * 탭을 차지할 만큼 자주 오가지 않아 할 일 안으로 들어왔다.
 */
@Composable
private fun RoutineSection(
    state: kr.myday.app.ui.routine.RoutineUiState,
    viewModel: kr.myday.app.ui.routine.RoutineViewModel,
) {
    val c = appColors()
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${state.slot.label} ${state.doneCount}/${state.total}",
                style = AppType.cardTitle,
                color = c.ink,
            )
        }

        // 입력창이 여기 없으면 '추가' 를 눌러도 아무 일도 안 일어난다.
        // (루틴 탭을 없애면서 원래 있던 입력창이 같이 사라졌었다)
        if (state.composerOpen) {
            Spacer(Modifier.height(Space.x11))
            RoutineComposer(state, viewModel)
        }

        if (state.routines.isEmpty() && !state.composerOpen) {
            Spacer(Modifier.height(Space.x11))
            Text("아직 루틴이 없어요", style = AppType.caption, color = c.inkTertiary)
        }

        state.routines.forEach { routine ->
            Spacer(Modifier.height(Space.x7))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(Shapes.row)
                    .background(c.surface)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppCheckbox(routine.done, { viewModel.toggle(routine) })
                Spacer(Modifier.width(Space.x3))
                Text(
                    routine.title,
                    style = AppType.listTitle,
                    color = if (routine.done) c.inkQuaternary else c.ink,
                    textDecoration = if (routine.done) TextDecoration.LineThrough else null,
                    modifier = Modifier.weight(1f),
                )
                if (routine.createdByGuardian) {
                    Text("보호자", style = AppType.labelSmall, color = c.inkQuaternary)
                }
            }
        }
    }
}

@Composable
private fun RoutineComposer(
    state: kr.myday.app.ui.routine.RoutineUiState,
    viewModel: kr.myday.app.ui.routine.RoutineViewModel,
) {
    val c = appColors()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(Shapes.input)
                .background(c.surfaceAlt)
                .padding(horizontal = 15.dp, vertical = Space.x13),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (state.draft.isEmpty()) {
                Text("예) 가방 챙기기", style = AppType.cardTitle, color = c.inkTertiary)
            }
            BasicTextField(
                value = state.draft,
                onValueChange = viewModel::setDraft,
                singleLine = true,
                textStyle = AppType.cardTitle.copy(color = c.ink),
                cursorBrush = SolidColor(c.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.width(Space.x9))
        Text(
            "추가",
            style = AppType.captionBold,
            color = if (state.draft.isBlank()) c.inkQuaternary else c.onAccent,
            modifier = Modifier
                .clip(Shapes.pill)
                .background(if (state.draft.isBlank()) c.surfaceAlt else c.accent)
                .clickable(enabled = state.draft.isNotBlank()) { viewModel.addRoutine() }
                .padding(horizontal = Space.x13, vertical = 10.dp),
        )
    }
}

@Composable
private fun Composer(state: TodoUiState, viewModel: TodoViewModel) {
    val c = appColors()
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.screen)) {
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(Shapes.input)
                .background(c.surfaceAlt)
                .padding(horizontal = 15.dp, vertical = Space.x13),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (state.draftTitle.isEmpty()) {
                Text(
                    if (state.filter == TodoFilter.ASSESSMENT) "무슨 수행평가인가요?" else "무엇을 해야 하나요?",
                    style = AppType.cardTitle,
                    color = c.inkTertiary,
                )
            }
            BasicTextField(
                value = state.draftTitle,
                onValueChange = viewModel::setDraft,
                singleLine = true,
                textStyle = AppType.cardTitle.copy(color = c.ink),
                cursorBrush = SolidColor(c.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(Space.x7))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (state.filter == TodoFilter.ASSESSMENT) "언제" else "언제까지",
                style = AppType.caption,
                color = c.inkTertiary,
            )
            Spacer(Modifier.width(Space.x9))
            DateField(state.draftMonth, viewModel::setDraftMonth, "월")
            Spacer(Modifier.width(Space.x5))
            DateField(state.draftDay, viewModel::setDraftDay, "일")
            if (state.isAssessment) {
                Spacer(Modifier.width(Space.x5))
                DateField(state.draftPeriod, viewModel::setDraftPeriod, "교시")
            }

            Spacer(Modifier.width(Space.x9))
            Text(
                state.draftDueLabel ?: "날짜 없음",
                style = AppType.caption,
                color = c.inkQuaternary,
            )

            Spacer(Modifier.weight(1f))
            Text(
                "추가",
                style = AppType.captionBold,
                color = if (state.draftTitle.isBlank()) c.inkQuaternary else c.onAccent,
                modifier = Modifier
                    .clip(Shapes.pill)
                    .background(if (state.draftTitle.isBlank()) c.surfaceAlt else c.accent)
                    .clickable(enabled = state.draftTitle.isNotBlank()) { viewModel.submitDraft() }
                    .padding(horizontal = Space.x13, vertical = 9.dp),
            )
        }
    }
}

@Composable
private fun DateField(value: String, onValueChange: (String) -> Unit, hint: String) {
    val c = appColors()
    Box(
        Modifier
            .width(44.dp)
            .clip(Shapes.input)
            .background(c.surfaceAlt)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (value.isEmpty()) {
            Text(hint, style = AppType.caption, color = c.inkQuaternary)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = AppType.secondaryMedium.copy(color = c.ink, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TodoCard(
    todo: Todo,
    myUid: String?,
    dday: String?,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = appColors()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.row)
            .background(c.surface)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        AppCheckbox(checked = todo.done, onToggle = onToggle)
        Spacer(Modifier.width(Space.x3))
        Column(
            Modifier
                .weight(1f)
                .padding(top = 13.dp, bottom = Space.x13),
        ) {
            Text(
                todo.title,
                style = AppType.listTitle,
                color = if (todo.done) c.inkQuaternary else c.ink,
                textDecoration = if (todo.done) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // 부모님이 넣은 것과 내가 넣은 것을 구분한다
            todo.authorNick?.takeIf { todo.authorUid != null && todo.authorUid != myUid }?.let {
                Spacer(Modifier.height(3.dp))
                Text("$it 님이 추가", style = AppType.labelSmall, color = c.inkQuaternary)
            }

            if (todo.subject != null || dday != null) {
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.x5),
                ) {
                    todo.subject?.let { SubjectTag(it) }
                    dday?.let { Text(it, style = AppType.caption, color = c.inkTertiary) }
                }
            }
        }
        Text(
            "×",
            style = AppType.cardTitle,
            color = c.inkQuaternary,
            modifier = Modifier
                .clip(Shapes.pill)
                .clickable(onClick = onDelete)
                .padding(horizontal = Space.x9, vertical = Space.x13),
        )
    }
}

@Composable
private fun AssessmentRow(todo: Todo, dday: String?) {
    val c = appColors()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.row)
            .border(1.5.dp, c.hairline, Shapes.row)
            .padding(horizontal = 14.dp, vertical = Space.x13),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(todo.title, style = AppType.cardTitle, color = c.ink)
            todo.dueDate?.let {
                Spacer(Modifier.height(2.dp))
                Text(
                    "${it.monthValue}월 ${it.dayOfMonth}일",
                    style = AppType.caption,
                    color = c.inkTertiary,
                )
            }
        }
        dday?.let {
            Text(it, style = AppType.captionBold, color = c.ink)
        }
    }
}
