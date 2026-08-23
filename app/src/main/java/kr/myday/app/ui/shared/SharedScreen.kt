package kr.myday.app.ui.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.core.util.dayKo
import kr.myday.app.domain.model.CalendarItem
import kr.myday.app.domain.model.Room
import kr.myday.app.ui.common.AppToast
import kr.myday.app.ui.common.SignInPromptScreen
import kr.myday.app.ui.common.StaggeredItem
import java.time.LocalDate

/**
 * 공유 캘린더.
 *
 * 위에서부터 방 선택 → 필터 칩 → 달력 → 선택한 날의 목록.
 * 달력이 화면의 절반쯤을 쓰고 나머지가 목록이다 — 달력만 크면 내용을 보려고
 * 날짜를 계속 눌러야 하고, 목록만 크면 달력을 볼 이유가 없다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedScreen(
    onSignIn: () -> Unit,
    pendingCode: String? = null,
    onCodeConsumed: () -> Unit = {},
    viewModel: SharedViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = appColors()
    var roomSheet by remember { mutableStateOf(false) }
    var manageSheet by remember { mutableStateOf(false) }
    var prefillCode by remember { mutableStateOf<String?>(null) }

    // 링크나 QR 로 들어왔으면 방 시트를 열고 코드를 채워둔다.
    // 로그인 전이면 로그인 화면이 먼저 뜨고, 끝나면 여기로 돌아온다.
    LaunchedEffect(pendingCode, state.signedIn) {
        if (pendingCode != null && state.signedIn) {
            prefillCode = pendingCode
            roomSheet = true
            onCodeConsumed()
        }
    }

    if (!state.signedIn) {
        SignInPromptScreen(
            screenTitle = "공유",
            headline = "친구들과 일정을\n같이 볼 수 있어요",
            description = "같은 반 수행평가를 한 명만 올리면 모두가 봅니다. " +
                "모임 약속도 같이 관리할 수 있어요.",
            onGoogle = onSignIn,
            onSignIn = onSignIn,
            onSignUp = onSignIn,
        )
        return
    }

    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.fillMaxSize()) {
            Header(
                state = state,
                onPickRoom = { roomSheet = true },
                onManage = { manageSheet = true },
                onToday = viewModel::goToday,
                onPrev = { viewModel.shiftMonth(-1) },
                onNext = { viewModel.shiftMonth(1) },
                onAdd = viewModel::openComposer,
            )

            if (state.room == null) {
                EmptyRooms { roomSheet = true }
                return@Column
            }

            FilterChips(state, viewModel)

            CalendarGrid(
                anchor = state.anchor,
                selected = state.selectedDate,
                itemsOn = state::itemsOn,
                colorOf = { state.tagOf(it.tagId).color },
                onSelect = viewModel::selectDate,
                modifier = Modifier
                    .padding(horizontal = Space.x13)
                    .weight(1f),
            )

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .padding(horizontal = Space.screen)
                    .background(c.hairline)
            )

            DayList(state, viewModel, Modifier.weight(1f))
        }

        AppToast(
            message = state.toast ?: state.error,
            onDismiss = viewModel::clearToast,
            bottomPadding = 84.dp,
        )
    }

    if (roomSheet) {
        ModalBottomSheet(onDismissRequest = { roomSheet = false; prefillCode = null }) {
            RoomSheet(state, viewModel, prefillCode) { roomSheet = false; prefillCode = null }
        }
    }
    if (manageSheet && state.room != null) {
        ModalBottomSheet(onDismissRequest = { manageSheet = false }) {
            ManageSheet(state, viewModel)
        }
    }
    if (state.composerOpen) {
        ModalBottomSheet(onDismissRequest = viewModel::closeComposer) {
            ItemComposer(state, viewModel)
        }
    }
}

@Composable
private fun Header(
    state: SharedState,
    onPickRoom: () -> Unit,
    onManage: () -> Unit,
    onToday: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onAdd: () -> Unit,
) {
    val c = appColors()
    // RootScreen 이 이미 상태바 패딩을 준다. 여기서 또 주면 두 배가 되어
    // 이 화면만 제목이 아래로 내려간다.
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.screen)
            .padding(top = Space.x18, bottom = Space.x13)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .clip(Shapes.pill)
                    .clickable(onClick = onPickRoom)
                    .padding(end = Space.x5),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    state.room?.name ?: "공유",
                    style = AppType.screenTitle,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(Space.x5))
                Text("▾", style = AppType.secondary, color = c.inkTertiary)
            }

            Spacer(Modifier.weight(1f))

            if (state.room != null) {
                Text(
                    "설정",
                    style = AppType.caption,
                    color = c.inkTertiary,
                    modifier = Modifier
                        .clip(Shapes.pill)
                        .clickable(onClick = onManage)
                        .padding(horizontal = Space.x7, vertical = Space.x5),
                )
                Spacer(Modifier.width(Space.x5))
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(Shapes.squareButton)
                        .background(c.accent)
                        .clickable(onClick = onAdd),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("+", style = AppType.cardTitle, color = c.onAccent)
                }
            }
        }

        Spacer(Modifier.height(Space.x9))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${state.anchor.year}년 ${state.anchor.monthValue}월",
                style = AppType.cardTitle,
                color = c.ink,
            )
            Spacer(Modifier.weight(1f))
            listOf("‹" to onPrev, "오늘" to onToday, "›" to onNext).forEach { (label, action) ->
                Text(
                    label,
                    style = if (label == "오늘") AppType.caption else AppType.cardTitle,
                    color = c.inkSecondary,
                    modifier = Modifier
                        .clip(Shapes.pill)
                        .clickable(onClick = action)
                        .padding(horizontal = Space.x9, vertical = Space.x5),
                )
            }
        }
    }
}

/**
 * 필터 칩.
 * 태그와 "내 일정" 을 껐다 켤 수 있다. 끈 건 회색으로 남아서 뭘 숨겼는지 보인다.
 */
@Composable
private fun FilterChips(state: SharedState, viewModel: SharedViewModel) {
    val c = appColors()
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Space.screen)
            .padding(bottom = Space.x9),
        horizontalArrangement = Arrangement.spacedBy(Space.x5),
    ) {
        Chip(
            label = "내 일정",
            color = c.ink,
            active = state.showMine,
            onClick = viewModel::toggleMine,
        )
        state.tags.forEach { tag ->
            Chip(
                label = tag.name,
                color = tag.color,
                active = tag.id !in state.hiddenTags,
                onClick = { viewModel.toggleTag(tag.id) },
            )
        }
    }
}

@Composable
private fun Chip(label: String, color: Color, active: Boolean, onClick: () -> Unit) {
    val c = appColors()
    Row(
        Modifier
            .clip(Shapes.pill)
            .background(if (active) lerp(c.bg, color, 0.28f) else c.surfaceAlt)
            .clickable(onClick = onClick)
            .padding(horizontal = Space.x11, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(Shapes.pill)
                .background(if (active) color else c.inkQuaternary)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            style = AppType.label,
            color = if (active) c.ink else c.inkQuaternary,
        )
    }
}

@Composable
private fun DayList(state: SharedState, viewModel: SharedViewModel, modifier: Modifier) {
    val c = appColors()
    val date = state.selectedDate

    LazyColumn(
        modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = Space.screen, end = Space.screen,
            top = Space.x13, bottom = Space.x22,
        ),
        verticalArrangement = Arrangement.spacedBy(Space.x7),
    ) {
        item {
            Text(
                "${date.monthValue}월 ${date.dayOfMonth}일 ${date.dayKo()}요일",
                style = AppType.cardTitle,
                color = c.ink,
            )
        }

        if (state.selectedItems.isEmpty()) {
            item {
                Text(
                    "이 날은 일정이 없어요",
                    style = AppType.caption,
                    color = c.inkTertiary,
                    modifier = Modifier.padding(vertical = Space.x11),
                )
            }
        }

        itemsIndexedCompat(state.selectedItems) { index, item ->
            StaggeredItem(index) {
                ItemCard(
                    item = item,
                    tagColor = state.tagOf(item.tagId).color,
                    tagName = state.tagOf(item.tagId).name,
                    canDelete = item.authorUid == state.myUid || state.isOwner,
                    isMine = item.authorUid == state.myUid,
                    onDelete = { viewModel.delete(item) },
                    onCopy = { viewModel.copyToMine(item) },
                    onReport = { reason -> viewModel.report(item, reason) },
                )
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.itemsIndexedCompat(
    list: List<CalendarItem>,
    content: @Composable (Int, CalendarItem) -> Unit,
) = items(list, key = { it.id }) { item ->
    content(list.indexOf(item), item)
}

@Composable
private fun ItemCard(
    item: CalendarItem,
    tagColor: Color,
    tagName: String,
    canDelete: Boolean,
    isMine: Boolean,
    onDelete: () -> Unit,
    onCopy: () -> Unit,
    onReport: (String) -> Unit,
) {
    val c = appColors()
    var expanded by remember { mutableStateOf(false) }
    var reportOpen by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.row)
            .background(c.surface)
            .clickable { expanded = !expanded }
            .padding(horizontal = 14.dp, vertical = Space.x13),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(width = 3.dp, height = 30.dp)
                    .clip(Shapes.pill)
                    .background(tagColor)
            )
            Spacer(Modifier.width(Space.x11))
            Column(Modifier.weight(1f)) {
                Text(
                    item.title,
                    style = AppType.cardTitle,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "$tagName · ${item.authorNick}",
                    style = AppType.caption,
                    color = c.inkTertiary,
                )
            }
            Text(item.timeLabel, style = AppType.secondaryMedium, color = c.inkSecondary)
        }

        if (expanded) {
            if (item.memo.isNotBlank()) {
                Spacer(Modifier.height(Space.x11))
                Text(item.memo, style = AppType.body, color = c.inkSecondary)
            }
            Spacer(Modifier.height(Space.x11))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.x7)) {
                Text(
                    "내 목록에 담기",
                    style = AppType.captionBold,
                    color = c.onAccent,
                    modifier = Modifier
                        .clip(Shapes.pill)
                        .background(c.accent)
                        .clickable(onClick = onCopy)
                        .padding(horizontal = Space.x13, vertical = 7.dp),
                )
                if (canDelete) {
                    Text(
                        "삭제",
                        style = AppType.caption,
                        color = c.inkTertiary,
                        modifier = Modifier
                            .clip(Shapes.pill)
                            .border(1.5.dp, c.border, Shapes.pill)
                            .clickable(onClick = onDelete)
                            .padding(horizontal = Space.x13, vertical = 7.dp),
                    )
                }
                // 내가 쓴 건 신고할 이유가 없다
                if (!isMine) {
                    Text(
                        "신고",
                        style = AppType.caption,
                        color = c.inkTertiary,
                        modifier = Modifier
                            .clip(Shapes.pill)
                            .border(1.5.dp, c.border, Shapes.pill)
                            .clickable { reportOpen = true }
                            .padding(horizontal = Space.x13, vertical = 7.dp),
                    )
                }
            }

            if (reportOpen) {
                Spacer(Modifier.height(Space.x13))
                ReportPicker(
                    onPick = { reason -> reportOpen = false; onReport(reason) },
                    onCancel = { reportOpen = false },
                )
            }
        }
    }
}

/**
 * 신고 사유 고르기.
 *
 * 별도 화면으로 빼지 않고 카드 안에서 펼친다 — 신고는 순간적으로 하는 행동이라
 * 화면을 옮겨가며 하게 만들면 도중에 그만둔다.
 */
@Composable
private fun ReportPicker(onPick: (String) -> Unit, onCancel: () -> Unit) {
    val c = appColors()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.row)
            .background(c.bg)
            .padding(Space.x13),
    ) {
        Text("무엇이 문제인가요?", style = AppType.cardTitle, color = c.ink)
        Spacer(Modifier.height(Space.x9))
        Text(
            "신고하면 이 사람이 올린 글이 나에게 더 이상 보이지 않아요.",
            style = AppType.caption,
            color = c.inkTertiary,
        )
        Spacer(Modifier.height(Space.x11))

        listOf(
            "욕설이나 비방",
            "괴롭힘",
            "선정적인 내용",
            "광고나 도배",
            "그 밖의 문제",
        ).forEach { reason ->
            Text(
                reason,
                style = AppType.listTitle,
                color = c.ink,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(Shapes.listRow)
                    .clickable { onPick(reason) }
                    .padding(horizontal = Space.x9, vertical = Space.x11),
            )
        }

        Spacer(Modifier.height(Space.x7))
        Text(
            "취소",
            style = AppType.secondary,
            color = c.inkTertiary,
            modifier = Modifier
                .fillMaxWidth()
                .clip(Shapes.pill)
                .clickable(onClick = onCancel)
                .padding(vertical = Space.x9),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun EmptyRooms(onCreate: () -> Unit) {
    val c = appColors()
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = Space.screen),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("아직 참여한 방이 없어요", style = AppType.signInTitle, color = c.ink)
        Spacer(Modifier.height(Space.x9))
        Text(
            "방을 만들어 코드를 친구에게 알려주거나,\n받은 코드로 들어가면 됩니다.",
            style = AppType.body,
            color = c.inkTertiary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(Space.x18))
        Text(
            "방 만들기 / 들어가기",
            style = AppType.cardTitle,
            color = c.onAccent,
            modifier = Modifier
                .clip(Shapes.button)
                .background(c.accent)
                .clickable(onClick = onCreate)
                .padding(horizontal = Space.x22, vertical = 14.dp),
        )
    }
}
