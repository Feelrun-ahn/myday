package kr.myday.app.ui.timetable

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.SolidColor
import kr.myday.app.ui.common.PrimaryButton
import kr.myday.app.core.util.dayKo
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.core.design.cellBackground
import kr.myday.app.core.design.subjectColor
import kr.myday.app.core.util.DAY_KO
import kr.myday.app.core.util.PeriodTimes
import kr.myday.app.core.util.weekStart
import kr.myday.app.data.neis.shortSubject
import kr.myday.app.domain.model.Lesson
import java.time.LocalDate

/**
 * 좌우 스와이프로 주를 옮긴다.
 * 바깥 탭 페이저와 제스처가 겹치므로 페이저 범위를 ±26주로 한정해
 * 양 끝에서는 탭 전환으로 넘어가게 둔다.
 */
/**
 * 이번 주부터 앞으로만 본다.
 * 지난 주 시간표는 볼 이유가 거의 없고, 실수로 왼쪽으로 넘겨서
 * "왜 빈칸이지?" 하는 일만 생긴다.
 */
private const val WEEKS_AHEAD = 8
private const val PAGE_COUNT = WEEKS_AHEAD + 1

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableScreen(
    onOpenScan: () -> Unit,
    onOpenShared: () -> Unit,viewModel: TimetableViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = appColors()
    val baseWeek = remember { LocalDate.now().weekStart() }
    val pagerState = rememberPagerState(initialPage = 0) { PAGE_COUNT }
    val scope = rememberCoroutineScope()
    var addSheet by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            viewModel.showWeek(baseWeek.plusWeeks(page.toLong()))
        }
    }
    // 변경 표시를 본 뒤에 지운다. 바로 지우면 사용자가 볼 새가 없다.
    DisposableEffect(state.weekStart) {
        onDispose { viewModel.acknowledgeChanges(state.weekStart) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .padding(horizontal = Space.screenTimetable),
    ) {
        // 화면마다 제목 높이를 맞춘다
        Spacer(Modifier.height(Space.x18))
        WeekHeader(
            state = state,
            onToday = {
                // 상태만 바꾸면 페이저는 그대로라 화면이 안 움직인다.
                scope.launch { pagerState.animateScrollToPage(0) }
            },
            onRefresh = viewModel::refreshNow,
        )
        Spacer(Modifier.height(Space.x13))

        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            val start = baseWeek.plusWeeks(page.toLong())
            // 표시 중인 페이지만 실제 데이터를 가진다. 나머지는 빈 격자로 그린다.
            val weekState = if (start == state.weekStart) state else WeekState(weekStart = start)
            WeekGrid(
                state = weekState,
                onSelect = viewModel::select,
                onEditEmpty = viewModel::startEdit,
                onAddTimetable = { addSheet = true },
            )
        }

        if (state.loadFailed) {
            Spacer(Modifier.height(Space.x9))
            Text(
                "시간표를 불러오지 못했어요. 네트워크를 확인해 주세요.",
                style = AppType.caption,
                color = c.inkTertiary,
            )
        } else if (state.hasChanges) {
            Spacer(Modifier.height(Space.x9))
            ChangeLegend()
        }
        Spacer(Modifier.height(Space.x13))
    }

    if (addSheet) {
        ModalBottomSheet(onDismissRequest = { addSheet = false }) {
            AddTimetableSheet(
                onManual = { addSheet = false },
                onScan = { addSheet = false; onOpenScan() },
                onFromRoom = { addSheet = false; onOpenShared() },
            )
        }
    }

    // 직접 입력 시트
    state.editing?.let { target ->
        ModalBottomSheet(onDismissRequest = viewModel::cancelEdit) {
            ManualEditSheet(target, viewModel)
        }
    }

    state.selected?.let { lesson ->
        ModalBottomSheet(onDismissRequest = { viewModel.select(null) }) {
            LessonSheet(lesson, state.periodTimes)
        }
    }
}

/**
 * 학교가 아직 안 올린 날 안내.
 * 빈 칸만 보이면 "앱이 고장났나" 하고 오해하기 쉽다.
 */
@Composable
private fun EmptyDaysNotice(daysLabel: String, onAdd: () -> Unit) {
    val c = appColors()
    var helpOpen by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.row)
            .background(c.surface)
            .padding(horizontal = 14.dp, vertical = Space.x11)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${daysLabel}요일은 시간표가 없어요",
                style = AppType.secondaryMedium,
                color = c.ink,
                modifier = Modifier.weight(1f),
            )
            Text(
                "?",
                style = AppType.captionBold,
                color = c.inkTertiary,
                modifier = Modifier
                    .clip(Shapes.pill)
                    .border(1.5.dp, c.border, Shapes.pill)
                    .clickable { helpOpen = !helpOpen }
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            )
        }

        if (helpOpen) {
            Spacer(Modifier.height(Space.x9))
            Text(
                "시간표는 학교 선생님이 나이스에 직접 올리셔야 보입니다. " +
                    "담당 선생님마다 올리시는 시점이 달라서 개학 초에는 비어 있는 경우가 있어요. " +
                    "학교에서 올리면 새로고침으로 바로 받아올 수 있습니다.",
                style = AppType.caption,
                color = c.inkTertiary,
            )
        }

        Spacer(Modifier.height(Space.x11))
        Text(
            "직접 추가하기",
            style = AppType.captionBold,
            color = c.onAccent,
            modifier = Modifier
                .clip(Shapes.pill)
                .background(c.accent)
                .clickable(onClick = onAdd)
                .padding(horizontal = Space.x13, vertical = 8.dp),
        )
    }
}

/** 시간표를 넣는 세 가지 방법. */
@Composable
private fun AddTimetableSheet(
    onManual: () -> Unit,
    onScan: () -> Unit,
    onFromRoom: () -> Unit,
) {
    val c = appColors()
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.screen)
            .padding(bottom = Space.x22),
    ) {
        Text("시간표 직접 추가", style = AppType.screenTitle, color = c.ink)
        Spacer(Modifier.height(Space.x16))

        listOf(
            Triple("한 칸씩 입력", "빈 칸을 눌러서 과목을 적어요", onManual),
            Triple("사진으로 넣기", "주간학습안내나 시간표 사진을 읽어서 채워요", onScan),
            Triple("친구가 올린 것 불러오기", "공유 캘린더에 올라온 시간표를 가져와요", onFromRoom),
        ).forEach { (title, desc, action) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(Shapes.row)
                    .background(c.surface)
                    .clickable(onClick = action)
                    .padding(horizontal = Space.x16, vertical = Space.x16),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = AppType.cardTitle, color = c.ink)
                    Spacer(Modifier.height(3.dp))
                    Text(desc, style = AppType.caption, color = c.inkTertiary)
                }
                Text("›", style = AppType.screenTitle, color = c.inkQuaternary)
            }
            Spacer(Modifier.height(Space.x7))
        }
    }
}

/**
 * 빈 칸 직접 입력.
 *
 * 학교가 NEIS 에 아직 안 올렸거나, 이동수업·선택과목처럼 반 단위로만 나오는 경우를 메운다.
 * 학교가 나중에 올리면 그쪽이 우선이라 여기 넣은 값은 자동으로 가려진다.
 */
@Composable
private fun ManualEditSheet(target: EditTarget, viewModel: TimetableViewModel) {
    val c = appColors()

    Column(
        Modifier
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = Space.screen)
            .padding(bottom = Space.x22),
    ) {
        Text(
            "${target.date.monthValue}월 ${target.date.dayOfMonth}일 ${target.date.dayKo()}요일 " +
                "${target.period}교시",
            style = AppType.secondaryMedium,
            color = c.inkTertiary,
        )
        Spacer(Modifier.height(Space.x5))
        Text("직접 넣기", style = AppType.screenTitle, color = c.ink)
        Spacer(Modifier.height(Space.x7))
        Text(
            "학교가 아직 등록하지 않았거나 이동수업이라 다르게 나올 때 쓰세요. " +
                "학교에서 올리면 그쪽이 우선으로 보입니다.",
            style = AppType.caption,
            color = c.inkTertiary,
        )

        Spacer(Modifier.height(Space.x18))
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(Shapes.input)
                .background(c.surfaceAlt)
                .padding(horizontal = 15.dp, vertical = Space.x13),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (target.draft.isEmpty()) {
                Text("예) 국어", style = AppType.cardTitle, color = c.inkTertiary)
            }
            BasicTextField(
                value = target.draft,
                onValueChange = viewModel::setEditDraft,
                singleLine = true,
                textStyle = AppType.cardTitle.copy(color = c.ink),
                cursorBrush = SolidColor(c.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(Space.x18))
        PrimaryButton(
            text = if (target.draft.isBlank()) "비우기" else "저장",
            enabled = true,
            onClick = viewModel::saveEdit,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        )
    }
}

@Composable
private fun WeekHeader(
    state: WeekState,
    onToday: () -> Unit,
    onRefresh: () -> Unit,
) {
    val c = appColors()
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("시간표", style = AppType.screenTitle, color = c.ink)
                Spacer(Modifier.width(Space.x9))
                Text(
                    "${state.weekStart.monthValue}.${state.weekStart.dayOfMonth} – " +
                        "${state.weekEnd.monthValue}.${state.weekEnd.dayOfMonth}",
                    style = AppType.secondary,
                    color = c.inkTertiary,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            // 어느 학교 몇 학년 몇 반인지 — 제목보다 작고 조용하게
            if (state.schoolLabel.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(state.schoolLabel, style = AppType.caption, color = c.inkTertiary)
            }
        }
        // 학교가 시간표를 나중에 올리면 캐시 때문에 빈 칸이 남는다.
        // 그때 직접 다시 받을 수 있게 둔다.
        Text(
            if (state.refreshing) "받는 중" else "새로고침",
            style = AppType.caption,
            color = c.inkTertiary,
            modifier = Modifier
                .clip(Shapes.pill)
                .clickable(enabled = !state.refreshing, onClick = onRefresh)
                .padding(horizontal = Space.x9, vertical = 6.dp),
        )
        if (!state.isCurrentWeek) {
            Spacer(Modifier.width(Space.x5))
            Text(
                "오늘",
                style = AppType.captionBold,
                color = c.onAccent,
                modifier = Modifier
                    .clip(Shapes.pill)
                    .background(c.accent)
                    .clickable(onClick = onToday)
                    .padding(horizontal = Space.x11, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun WeekGrid(
    state: WeekState,
    onSelect: (Lesson) -> Unit,
    onEditEmpty: (LocalDate, Int) -> Unit,
    onAddTimetable: () -> Unit,
) {
    val c = appColors()
    val today = LocalDate.now()
    val inkColor = c.ink
    val hairlineColor = c.hairline

    // 칸을 정사각형으로 두고 격자를 화면 가운데에 놓는다.
    // 세로로 늘리면 글자만 떠 있는 큰 상자가 되어 답답하고,
    // 위에 붙이면 아래가 휑하게 남는다.
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
    ) {
        // 요일 헤더
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x5)) {
            Spacer(Modifier.width(26.dp))
            (1..5).forEach { dow ->
                val date = state.dateOf(dow)
                val isToday = date == today
                Column(
                    Modifier
                        .weight(1f)
                        .drawBehind {
                            val thickness = if (isToday) 2.dp.toPx() else 1.dp.toPx()
                            drawRect(
                                color = if (isToday) inkColor else hairlineColor,
                                topLeft = Offset(0f, size.height - thickness),
                                size = Size(size.width, thickness),
                            )
                        }
                        .padding(bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            DAY_KO[dow - 1],
                            style = if (isToday) {
                                AppType.secondaryMedium.copy(
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                )
                            } else AppType.secondaryMedium,
                            color = if (isToday) c.ink else c.inkTertiary,
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            date.dayOfMonth.toString(),
                            style = AppType.labelSmall,
                            color = c.inkQuaternary,
                        )
                    }
                }
            }
        }

        // 교시 행 — 남는 세로 공간을 행들이 나눠 갖는다
        (1..state.maxPeriod).forEach { period ->
            Spacer(Modifier.height(Space.x5))
            Row(
                horizontalArrangement = Arrangement.spacedBy(Space.x5),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(26.dp), contentAlignment = Alignment.Center) {
                    Text(
                        period.toString(),
                        style = AppType.labelSmall,
                        color = c.inkQuaternary,
                        textAlign = TextAlign.Center,
                    )
                }
                (1..5).forEach { dow ->
                    val lesson = state.at(dow, period)
                    Cell(
                        lesson = lesson,
                        hasAssessment = state.assessmentAt(dow, period) != null,
                        // 가로:세로 1:1. 5칸이라 폭의 1/5 가 곧 높이가 된다.
                        modifier = Modifier.weight(1f).aspectRatio(1f),
                        // 수업이 있으면 상세, 비었으면 직접 입력.
                        // 빈 칸을 눌렀을 때 아무 일도 안 일어나면 죽은 화면처럼 보인다.
                        onClick = {
                            if (lesson != null) onSelect(lesson)
                            else onEditEmpty(state.dateOf(dow), period)
                        },
                    )
                }
            }
        }

        // 학교가 아직 안 올린 날이 있으면 알려준다.
        // 빈 칸만 보이면 "앱이 고장났나" 하고 오해하기 쉽다.
        if (state.partiallyEmpty) {
            Spacer(Modifier.height(Space.x13))
            EmptyDaysNotice(state.emptyDaysLabel, onAdd = onAddTimetable)
        }
    }
}

@Composable
private fun Cell(
    lesson: Lesson?,
    hasAssessment: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val c = appColors()
    val hairlineColor = c.hairline
    val inkColor = c.ink
    if (lesson == null) {
        // 공강 — 1dp dashed hairline 빈 셀
        Box(
            modifier
                    .drawBehind {
                    drawRoundRect(
                        color = hairlineColor,
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f
                            ),
                        ),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(9.dp.toPx()),
                    )
                }
                // 빈 칸도 눌러서 직접 넣을 수 있다
                .clickable(onClick = onClick)
        )
        return
    }

    val ringColor = subjectColor(lesson.subject)

    Box(
        modifier
            .clip(Shapes.cell)
            .background(cellBackground(c.bg, lesson.subject))
            // 직접 넣은 칸은 테두리로 구분한다. 학교 데이터와 섞이면
            // 어느 게 확실한 정보인지 알 수 없다.
            .then(
                if (lesson.manual) Modifier.border(1.5.dp, ringColor, Shapes.cell)
                else Modifier
            )
            .clickable(onClick = onClick)
            .drawBehind {
                // 수행평가가 있는 칸은 왼쪽 아래에 점을 찍는다
                if (hasAssessment) {
                    drawCircle(
                        color = inkColor,
                        radius = 2.5.dp.toPx(),
                        center = Offset(6.dp.toPx(), size.height - 6.dp.toPx()),
                    )
                }
                if (!lesson.changed) return@drawBehind
                // 변경 표시 — inset 1.5dp 과목색 링 + 우상단 5dp ink 점
                val inset = 1.5.dp.toPx()
                drawRoundRect(
                    color = ringColor,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2, size.height - inset * 2),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()),
                    style = Stroke(width = inset),
                )
                drawCircle(
                    color = inkColor,
                    radius = 2.5.dp.toPx(),
                    center = Offset(size.width - 6.dp.toPx(), 6.dp.toPx()),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            shortSubject(lesson.subject, 5),
            style = AppType.captionBold,
            color = c.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

@Composable
private fun ChangeLegend() {
    val c = appColors()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(5.dp)
                .height(5.dp)
                .clip(Shapes.pill)
                .background(c.ink)
        )
        Spacer(Modifier.width(Space.x7))
        Text("변경된 수업", style = AppType.caption, color = c.inkTertiary)
    }
}

@Composable
private fun LessonSheet(lesson: Lesson, times: PeriodTimes) {
    val c = appColors()
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.screen)
            .padding(bottom = Space.x22),
    ) {
        Text(lesson.subject, style = AppType.screenTitle, color = c.ink)
        Spacer(Modifier.height(Space.x9))
        Text(
            listOfNotNull(
                "${lesson.period}교시 ${times.label(lesson.period)}",
                lesson.teacher?.let { "$it 선생님" },
                lesson.room,
            ).joinToString(" · "),
            style = AppType.body,
            color = c.inkSecondary,
        )
        Spacer(Modifier.height(Space.x18))
        Text(
            "이 과목의 할 일과 수행평가는 로그인하면 여기에 표시돼요.",
            style = AppType.caption,
            color = c.inkTertiary,
        )
    }
}
