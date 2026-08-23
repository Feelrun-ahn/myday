package kr.myday.app.ui.routine

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Motion
import kr.myday.app.core.design.motionDuration
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.domain.model.Academy
import kr.myday.app.domain.model.Routine
import kr.myday.app.ui.common.AppCheckbox
import kr.myday.app.ui.common.AppToast
import kr.myday.app.ui.common.SectionHeader
import kr.myday.app.ui.common.SignInPromptScreen
import kr.myday.app.ui.common.StaggeredItem
import kr.myday.app.ui.notice.NoticeBoard
import kr.myday.app.ui.notice.NoticeState
import kr.myday.app.ui.notice.NoticeViewModel

@Composable
fun RoutineScreen(
    onSignIn: () -> Unit,
    viewModel: RoutineViewModel = hiltViewModel(),
    noticeViewModel: NoticeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val noticeState by noticeViewModel.state.collectAsStateWithLifecycle()

    if (!state.signedIn) {
        SignInPromptScreen(
            screenTitle = "루틴",
            headline = "아침 루틴을\n부모님과 함께 볼 수 있어요",
            description = "루틴을 만들고 완료하면 보호자에게 알림이 갑니다. " +
                "연동하지 않아도 시간표와 급식은 그대로 쓸 수 있어요.",
            onGoogle = onSignIn,
            onSignIn = onSignIn,
            onSignUp = onSignIn,
        )
        return
    }

    SignedInRoutine(state, viewModel, noticeState, noticeViewModel)
}

@Composable
private fun SignedInRoutine(
    state: RoutineUiState,
    viewModel: RoutineViewModel,
    noticeState: NoticeState,
    noticeViewModel: NoticeViewModel,
) {
    val c = appColors()

    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(c.bg),
        contentPadding = PaddingValues(
            start = Space.screen, end = Space.screen,
            top = Space.x18, bottom = Space.x22,
        ),
        verticalArrangement = Arrangement.spacedBy(Space.x7),
    ) {
        item {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("루틴", style = AppType.screenTitle, color = c.ink)
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(Shapes.squareButton)
                            .background(c.accent)
                            .clickable { viewModel.openComposer() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("+", style = AppType.cardTitle, color = c.onAccent)
                    }
                }
                state.linkLine?.let { line ->
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(Shapes.pill)
                                .background(c.linked)
                        )
                        Spacer(Modifier.width(Space.x7))
                        Text(line, style = AppType.secondary, color = c.inkTertiary)
                    }
                }
            }
        }

        // 안내 칸 — 부모님과 주고받는 한 방향 알림. 화면 맨 위에 둔다.
        if (noticeState.available) {
            item {
                Spacer(Modifier.height(Space.x13))
                SectionHeader(
                    if (noticeState.unreadCount > 0) "안내 · 새 소식 ${noticeState.unreadCount}"
                    else "안내"
                )
                Spacer(Modifier.height(Space.x9))
                NoticeBoard(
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
                SectionHeader("오늘 루틴")
            }
        }

        item { Spacer(Modifier.height(Space.x11)) }
        item { ProgressCard(state) }
        item { Spacer(Modifier.height(Space.x11)) }

        if (state.composerOpen) {
            item {
                RoutineComposer(state, viewModel)
                Spacer(Modifier.height(Space.x9))
            }
        }

        itemsIndexed(state.routines, key = { _, r -> r.id }) { index, routine ->
            StaggeredItem(index) {
                RoutineRow(
                    routine = routine,
                    onToggle = { viewModel.toggle(routine) },
                    onDelete = { viewModel.deleteRoutine(routine) },
                )
            }
        }

        if (state.academies.isNotEmpty()) {
            item {
                Spacer(Modifier.height(Space.x18))
                SectionHeader("학원")
                Spacer(Modifier.height(Space.x9))
            }
            items(state.academies, key = { it.id }) { academy ->
                AcademyRow(academy)
            }
        }
    }

        AppToast(
            message = state.toast ?: noticeState.error,
            onDismiss = { viewModel.clearToast(); },
            bottomPadding = 84.dp,
        )
    }
}

@Composable
private fun RoutineComposer(state: RoutineUiState, viewModel: RoutineViewModel) {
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
private fun ProgressCard(state: RoutineUiState) {
    val c = appColors()
    val progress by animateFloatAsState(
        targetValue = state.progress,
        animationSpec = tween(motionDuration(Motion.PROGRESS_MS)),
        label = "routineProgress",
    )

    Box(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.card)
            .background(c.accent)
            .padding(horizontal = Space.x16, vertical = 15.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    state.slot.label,
                    style = AppType.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                    color = c.onAccent,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "${state.doneCount} / ${state.total}",
                    style = AppType.secondary,
                    color = c.onAccent.copy(alpha = .6f),
                )
            }
            Spacer(Modifier.height(Space.x13))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(Shapes.pill)
                    .background(Color.White.copy(alpha = .18f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress)
                        .height(5.dp)
                        .clip(Shapes.pill)
                        .background(c.onAccent)
                )
            }
        }
    }
}

@Composable
private fun RoutineRow(routine: Routine, onToggle: () -> Unit, onDelete: () -> Unit) {
    val c = appColors()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.row)
            .background(c.surface)
            .padding(horizontal = Space.x13, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppCheckbox(checked = routine.done, onToggle = onToggle)
        Spacer(Modifier.width(Space.x3))
        Text(
            routine.title,
            style = AppType.listTitle,
            color = if (routine.done) c.inkQuaternary else c.ink,
            textDecoration = if (routine.done) TextDecoration.LineThrough else null,
            modifier = Modifier.weight(1f),
        )
        // 부모가 넣어준 루틴인지 표시. 안 그러면 "이건 내가 만든 건가?" 하고 헷갈린다.
        if (routine.createdByGuardian) {
            Text("보호자", style = AppType.labelSmall, color = c.inkQuaternary)
            Spacer(Modifier.width(Space.x7))
        }
        routine.time?.let {
            Text(it.toString(), style = AppType.mealChip, color = c.inkQuaternary)
            Spacer(Modifier.width(Space.x7))
        }
        Text(
            "×",
            style = AppType.cardTitle,
            color = c.inkQuaternary,
            modifier = Modifier
                .clip(Shapes.pill)
                .clickable(onClick = onDelete)
                .padding(horizontal = Space.x7, vertical = Space.x5),
        )
    }
}

@Composable
private fun AcademyRow(academy: Academy) {
    val c = appColors()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.row)
            .border(1.5.dp, c.hairline, Shapes.row)
            .padding(horizontal = 14.dp, vertical = Space.x13),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(width = 3.dp, height = 24.dp)
                .clip(Shapes.pill)
                .background(c.accent)
        )
        Spacer(Modifier.width(Space.x11))
        Column(Modifier.weight(1f)) {
            Text(academy.name, style = AppType.cardTitle, color = c.ink)
            Spacer(Modifier.height(2.dp))
            Text(academy.daysLabel, style = AppType.caption, color = c.inkTertiary)
        }
        Text(
            academy.startTime.toString(),
            style = AppType.secondaryMedium,
            color = c.inkSecondary,
        )
    }
}
