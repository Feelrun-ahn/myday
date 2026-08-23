package kr.myday.app.ui.guardian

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Motion
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.core.design.motionDuration
import kr.myday.app.domain.model.Routine
import kr.myday.app.ui.common.AppCard
import kr.myday.app.ui.common.ChipRow
import kr.myday.app.core.util.InviteLink
import kr.myday.app.ui.common.CodeShareCard
import kr.myday.app.ui.common.PrimaryButton
import kr.myday.app.ui.common.SectionHeader
import kr.myday.app.ui.common.SignInPromptScreen
import kr.myday.app.core.design.subjectColor
import kr.myday.app.core.util.hhmm
import kr.myday.app.ui.common.StaggeredItem
import kr.myday.app.ui.notice.NoticeBoard
import kr.myday.app.ui.notice.NoticeState
import kr.myday.app.ui.notice.NoticeViewModel

/**
 * 보호자 화면.
 *
 * 시간표와 급식은 보여주지 않는다 — 학교·학년·반은 자녀 기기에만 있고 서버로
 * 올리지 않기 때문이다(개인정보처리방침 2-2). 보호자가 보는 건 루틴과 준비물뿐이다.
 *
 * 완료 체크는 자녀만 할 수 있다. 보호자가 대신 체크할 수 있으면 그건 루틴이 아니라
 * 감시가 된다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuardianScreen(
    onSignIn: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: GuardianViewModel = hiltViewModel(),
    noticeViewModel: NoticeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val noticeState by noticeViewModel.state.collectAsStateWithLifecycle()

    when (state.stage) {
        GuardianStage.NEED_SIGN_IN -> SignInPromptScreen(
            screenTitle = "보호자",
            headline = "먼저 로그인해 주세요",
            description = "자녀와 연결하려면 계정이 필요해요. 자녀가 만든 6자리 코드를 " +
                "입력하면 오늘 루틴과 준비물을 함께 볼 수 있습니다.",
            onGoogle = onSignIn,
            onSignIn = onSignIn,
            onSignUp = onSignIn,
        )

        // 자녀가 없어도 대시보드를 보여준다. 코드 입력만 있는 화면을 먼저 띄우면
        // 앱을 열자마자 벽에 부딪히는 느낌이 든다.
        else -> ChildDashboard(state, viewModel, noticeState, noticeViewModel, onOpenSettings)
    }

    if (state.linkSheetOpen) {
        ModalBottomSheet(onDismissRequest = viewModel::closeLinkSheet) {
            LinkSheet(state, viewModel)
        }
    }
}

/**
 * 자녀 연결 화면.
 *
 * 코드를 **양방향**으로 쓸 수 있게 했다. 부모가 먼저 앱을 깔고 코드를 만들어
 * 자녀에게 알려주는 경우가 실제로 더 흔하기 때문이다.
 */
/**
 * 자녀 연결 시트.
 *
 * 보호자가 코드를 만들어 자녀에게 불러주는 쪽을 기본으로 둔다 —
 * 먼저 움직이는 사람이 보통 부모님이기 때문이다.
 * 자녀가 만든 코드를 받아 입력할 수도 있다.
 */
@Composable
private fun LinkSheet(state: GuardianState, viewModel: GuardianViewModel) {
    val c = appColors()

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.screen)
            .padding(bottom = Space.x22),
    ) {
        Text("자녀 연결하기", style = AppType.screenTitle, color = c.ink)
        Spacer(Modifier.height(Space.x16))

        // 1) 코드 만들어 불러주기
        Text("코드를 불러주세요", style = AppType.cardTitle, color = c.ink)
        Spacer(Modifier.height(Space.x7))
        Text(
            "자녀 휴대폰에서 마이데이 → 설정 → 보호자 연동에 이 코드를 넣으면 연결됩니다.",
            style = AppType.caption,
            color = c.inkTertiary,
        )
        Spacer(Modifier.height(Space.x11))

        if (state.inviteCode != null) {
            CodeShareCard(
                code = state.inviteCode,
                link = InviteLink.guardian(state.inviteCode),
                shareText = "마이데이에서 보호자로 연결해요.\n" +
                    "아래 링크를 누르면 바로 연결됩니다.\n\n" +
                    InviteLink.guardian(state.inviteCode),
            )
            Spacer(Modifier.height(Space.x9))
            Text("24시간 동안 쓸 수 있어요", style = AppType.caption, color = c.inkTertiary)
        } else {
            PrimaryButton(
                text = if (state.busy) "만드는 중…" else "코드 만들기",
                enabled = !state.busy,
                onClick = viewModel::createCode,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            )
        }

        Spacer(Modifier.height(Space.x22))
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline))
        Spacer(Modifier.height(Space.x18))

        // 2) 자녀가 만든 코드를 입력
        Text("아니면 자녀가 만든 코드 입력", style = AppType.cardTitle, color = c.ink)
        Spacer(Modifier.height(Space.x11))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .clip(Shapes.input)
                    .background(c.surfaceAlt)
                    .padding(horizontal = Space.x16, vertical = Space.x13),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (state.codeDraft.isEmpty()) {
                    Text("6자리 코드", style = AppType.cardTitle, color = c.inkQuaternary)
                }
                BasicTextField(
                    value = state.codeDraft,
                    onValueChange = viewModel::setCode,
                    singleLine = true,
                    textStyle = AppType.cardTitle.copy(color = c.ink),
                    cursorBrush = SolidColor(c.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.width(Space.x9))
            Text(
                "연결",
                style = AppType.captionBold,
                color = if (state.codeDraft.length == 6) c.onAccent else c.inkQuaternary,
                modifier = Modifier
                    .clip(Shapes.pill)
                    .background(if (state.codeDraft.length == 6) c.accent else c.surfaceAlt)
                    .clickable(enabled = state.codeDraft.length == 6 && !state.busy) {
                        viewModel.submitCode()
                    }
                    .padding(horizontal = Space.x16, vertical = 14.dp),
            )
        }

        state.message?.let {
            Spacer(Modifier.height(Space.x11))
            Text(it, style = AppType.secondary, color = c.ink)
        }
    }
}

@Composable
private fun ChildDashboard(
    state: GuardianState,
    viewModel: GuardianViewModel,
    noticeState: NoticeState,
    noticeViewModel: NoticeViewModel,
    onOpenSettings: () -> Unit,
) {
    val c = appColors()

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .systemBarsPadding()
            .imePadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.screen)
                .padding(top = Space.x18, bottom = Space.x11),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("오늘", style = AppType.secondaryMedium, color = c.inkTertiary)
                Spacer(Modifier.height(2.dp))
                Text(
                    state.child?.let { "${it.displayName}의 하루" } ?: "보호자",
                    style = AppType.homeTitle,
                    color = c.ink,
                )
            }
            Text(
                "자녀 추가",
                style = AppType.caption,
                color = c.inkTertiary,
                modifier = Modifier
                    .clip(Shapes.pill)
                    .clickable { viewModel.openLinkSheet() }
                    .padding(horizontal = Space.x7, vertical = Space.x5),
            )
            Spacer(Modifier.width(Space.x5))
            Text(
                "설정",
                style = AppType.caption,
                color = c.inkTertiary,
                modifier = Modifier
                    .clip(Shapes.pill)
                    .clickable(onClick = onOpenSettings)
                    .padding(horizontal = Space.x7, vertical = Space.x5),
            )
        }

        // 자녀가 둘 이상이면 고를 수 있게
        if (state.children.size > 1) {
            ChipRow(
                items = state.children.map { it.displayName },
                selectedIndex = state.selectedIndex,
                onSelect = { index ->
                    viewModel.selectChild(index)
                    noticeViewModel.selectChild(state.children.getOrNull(index)?.uid)
                },
                modifier = Modifier.padding(horizontal = Space.screen),
            )
            Spacer(Modifier.height(Space.x11))
        }

        LazyColumn(
            contentPadding = PaddingValues(
                start = Space.screen, end = Space.screen, bottom = Space.x22,
            ),
            verticalArrangement = Arrangement.spacedBy(Space.x7),
        ) {
            // 안내 — 화면 맨 위. 자녀에게 알릴 것과 자녀가 알려온 것.
            item {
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
            }

            // 오늘 시간표 — 학생이 공유한 것. 학교 이름·학년·반은 오지 않는다.
            item {
                SectionHeader("오늘 일정")
                Spacer(Modifier.height(Space.x9))
                TodayScheduleCard(state)
                Spacer(Modifier.height(Space.x18))
                SectionHeader("루틴")
                Spacer(Modifier.height(Space.x9))
            }

            if (state.children.isEmpty()) {
                item { EmptyChildCard { viewModel.openLinkSheet() } }
            } else {
                item { ProgressCard(state) }
            }
            item { Spacer(Modifier.height(Space.x11)) }

            itemsIndexed(state.routines, key = { _, r -> r.id }) { index, routine ->
                StaggeredItem(index) { RoutineRow(routine) }
            }

            item {
                Spacer(Modifier.height(Space.x9))
                if (state.composerOpen) {
                    RoutineComposer(state, viewModel)
                } else {
                    AddRoutineButton(viewModel::openComposer)
                }
            }

            if (state.supplies.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(Space.x18))
                    SectionHeader("오늘 챙길 것")
                    Spacer(Modifier.height(Space.x9))
                }
                items(state.supplies, key = { "supply-" + it.id }) { supply ->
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
                                .size(5.dp)
                                .clip(Shapes.pill)
                                .background(c.ink)
                        )
                        Spacer(Modifier.width(Space.x9))
                        Text(supply.title, style = AppType.listTitle, color = c.ink)
                    }
                }
            }
        }
    }
}

/**
 * 자녀가 공유한 오늘 시간표와 학원 일정.
 *
 * 학생이 시간표를 새로 받거나 학원을 고치면 Firestore 가 즉시 밀어주므로
 * 이 카드는 따로 새로고침할 필요가 없다.
 */
@Composable
private fun TodayScheduleCard(state: GuardianState) {
    val c = appColors()
    val day = state.today

    Column(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.card)
            .background(c.surface)
            .padding(horizontal = 15.dp, vertical = 14.dp)
    ) {
        if (day == null || day.isEmpty) {
            Text(
                "아직 공유된 일정이 없어요",
                style = AppType.cardTitle,
                color = c.ink,
            )
            Spacer(Modifier.height(Space.x7))
            Text(
                "자녀가 앱에서 학교를 설정하면 시간표가 여기 나타납니다.",
                style = AppType.caption,
                color = c.inkTertiary,
            )
            return@Column
        }

        day.lessons.forEach { lesson ->
            Row(
                Modifier.padding(bottom = Space.x9),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(width = 3.dp, height = 17.dp)
                        .clip(Shapes.pill)
                        .background(subjectColor(lesson.subject))
                )
                Spacer(Modifier.width(Space.x9))
                Text(
                    lesson.startTime?.hhmm() ?: "${lesson.period}교시",
                    style = AppType.captionMedium,
                    color = c.inkTertiary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.width(46.dp),
                )
                Text(lesson.subject, style = AppType.listTitle, color = c.ink)
                lesson.room?.let {
                    Spacer(Modifier.width(Space.x7))
                    Text(it, style = AppType.caption, color = c.inkQuaternary)
                }
            }
        }

        if (day.academies.isNotEmpty()) {
            Spacer(Modifier.height(Space.x5))
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline))
            Spacer(Modifier.height(Space.x11))
            day.academies.forEach { academy ->
                Row(
                    Modifier.padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        academy.startTime.hhmm(),
                        style = AppType.captionMedium,
                        color = c.inkTertiary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.width(46.dp),
                    )
                    Spacer(Modifier.width(Space.x9))
                    Text(academy.name, style = AppType.listTitle, color = c.ink)
                    academy.endTime?.let {
                        Spacer(Modifier.width(Space.x7))
                        Text("~ ${it.hhmm()}", style = AppType.caption, color = c.inkQuaternary)
                    }
                }
            }
        }

        day.mealSummary?.takeIf { it.isNotBlank() }?.let { meal ->
            Spacer(Modifier.height(Space.x9))
            Text("점심 · $meal", style = AppType.caption, color = c.inkTertiary, maxLines = 2)
        }
    }
}

/** 아직 연결된 자녀가 없을 때. 막다른 화면 대신 다음 할 일을 보여준다. */
@Composable
private fun EmptyChildCard(onLink: () -> Unit) {
    val c = appColors()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.card)
            .background(c.surface)
            .clickable(onClick = onLink)
            .padding(horizontal = Space.x16, vertical = 18.dp)
    ) {
        Text("아직 연결된 자녀가 없어요", style = AppType.cardTitle, color = c.ink)
        Spacer(Modifier.height(Space.x7))
        Text(
            "코드를 만들어 자녀에게 불러주면 연결됩니다. 자녀가 만든 코드를 입력해도 돼요.",
            style = AppType.caption,
            color = c.inkTertiary,
        )
        Spacer(Modifier.height(Space.x13))
        Text(
            "자녀 연결하기",
            style = AppType.captionBold,
            color = c.onAccent,
            modifier = Modifier
                .clip(Shapes.pill)
                .background(c.accent)
                .padding(horizontal = Space.x13, vertical = 9.dp),
        )
    }
}

@Composable
private fun ProgressCard(state: GuardianState) {
    val c = appColors()
    val progress by animateFloatAsState(
        targetValue = state.progress,
        animationSpec = tween(motionDuration(Motion.PROGRESS_MS)),
        label = "guardianProgress",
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
                    if (state.total == 0) "아직 루틴이 없어요" else "오늘 루틴",
                    style = AppType.body.copy(
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                    ),
                    color = c.onAccent,
                )
                Spacer(Modifier.weight(1f))
                if (state.total > 0) {
                    Text(
                        "${state.doneCount} / ${state.total}",
                        style = AppType.secondary,
                        color = c.onAccent.copy(alpha = .6f),
                    )
                }
            }
            if (state.total > 0) {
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
}

/** 완료 표시는 읽기 전용이다. 보호자가 대신 체크할 수 없다. */
@Composable
private fun RoutineRow(routine: Routine) {
    val c = appColors()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.row)
            .background(c.surface)
            .padding(horizontal = 14.dp, vertical = Space.x13),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(19.dp)
                .clip(Shapes.checkbox)
                .then(
                    if (routine.done) Modifier.background(c.accent)
                    else Modifier.border(1.5.dp, c.border, Shapes.checkbox)
                )
        )
        Spacer(Modifier.width(Space.x11))
        Text(
            routine.title,
            style = AppType.listTitle,
            color = if (routine.done) c.inkQuaternary else c.ink,
            textDecoration = if (routine.done) TextDecoration.LineThrough else null,
            modifier = Modifier.weight(1f),
        )
        if (routine.createdByGuardian) {
            Text("내가 추가", style = AppType.labelSmall, color = c.inkQuaternary)
        }
    }
}

@Composable
private fun AddRoutineButton(onClick: () -> Unit) {
    val c = appColors()
    Box(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.row)
            .border(1.5.dp, c.border, Shapes.row)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("루틴 추가", style = AppType.secondaryMedium, color = c.ink)
    }
}

@Composable
private fun RoutineComposer(state: GuardianState, viewModel: GuardianViewModel) {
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
            if (state.routineDraft.isEmpty()) {
                Text("예) 가방 챙기기", style = AppType.cardTitle, color = c.inkTertiary)
            }
            BasicTextField(
                value = state.routineDraft,
                onValueChange = viewModel::setRoutineDraft,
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
            color = c.onAccent,
            modifier = Modifier
                .clip(Shapes.pill)
                .background(c.accent)
                .clickable { viewModel.submitRoutine() }
                .padding(horizontal = Space.x13, vertical = 10.dp),
        )
    }
}
