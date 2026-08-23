package kr.myday.app.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.core.util.PeriodTimes
import kr.myday.app.core.util.hhmm
import kr.myday.app.core.util.dayKo
import kr.myday.app.domain.model.Lesson
import kr.myday.app.domain.model.Meal
import kr.myday.app.ui.common.AppCard
import kr.myday.app.ui.common.PillTag
import kr.myday.app.ui.common.StaggeredItem
import kr.myday.app.ui.common.SubjectBar
/**
 * 오늘 (홈) — 가장 중요한 화면.
 *
 * 주 사용 시점이 등교 전 아침 한 번이라 "다음 수업" 하나가 아니라 하루 전체를 담는다.
 * 오늘 수업이 없거나 하교하고 30분이 지나면 다음 등교일을 대신 보여준다.
 */
@Composable
fun TodayScreen(
    onOpenSettings: () -> Unit,
    onOpenSupplies: () -> Unit,
    onOpenDday: () -> Unit,
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = appColors()
    val current = state.currentPeriod()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg),
        contentPadding = PaddingValues(
            start = Space.screen, end = Space.screen, top = Space.x18, bottom = Space.x22,
        ),
        verticalArrangement = Arrangement.spacedBy(Space.x5),
    ) {
        item { TodayHeader(state, onOpenSettings, onOpenDday) }
        item { Spacer(Modifier.height(Space.x9)) }

        if (!state.hasClasses) {
            item { NoClassCard(state) }
        } else {
            itemsIndexed(state.lessons, key = { _, l -> l.period }) { index, lesson ->
                StaggeredItem(index) {
                    LessonRow(
                        lesson = lesson,
                        times = state.periodTimes,
                        assessment = state.assessmentAt(state.displayDate, lesson.period),
                        isCurrent = !state.showingFutureDay && current == lesson.period,
                        isPast = !state.showingFutureDay && state.isPast(lesson.period),
                    )
                }
            }
        }

        // 시간표 바로 아래에 점심. 사이를 벌리면 관계가 끊겨 보인다.
        item {
            Spacer(Modifier.height(Space.x5))
            MealCard(state.meal, state.periodTimes)
        }

        item {
            Spacer(Modifier.height(Space.x5))
            WeekTasksCard(state, onOpenSupplies)
        }
    }
}

@Composable
private fun TodayHeader(
    state: TodayState,
    onOpenSettings: () -> Unit,
    onOpenDday: () -> Unit,
) {
    val c = appColors()
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(
                "${state.date.monthValue}월 ${state.date.dayOfMonth}일 ${state.date.dayKo()}요일",
                style = AppType.secondaryMedium,
                color = c.inkTertiary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                when {
                    state.showingFutureDay ->
                        "${state.displayDate.monthValue}월 ${state.displayDate.dayOfMonth}일 시간표"
                    state.hasClasses -> "오늘 ${state.periodCount}교시"
                    else -> "오늘"
                },
                style = AppType.homeTitle,
                color = c.ink,
            )
            if (state.showingFutureDay) {
                Spacer(Modifier.height(3.dp))
                Text(
                    listOfNotNull(
                        state.emptyReason ?: "오늘은 수업이 없어요",
                        "다음 등교일 ${state.displayDate.dayKo()}요일",
                    ).joinToString(" · "),
                    style = AppType.caption,
                    color = c.inkTertiary,
                )
            }
        }
        Spacer(Modifier.width(Space.x9))
        Column(horizontalAlignment = Alignment.End) {
            // 디데이는 직접 정한다. 없으면 설정하러 갈 수 있게 둔다.
            Box(
                Modifier
                    .clip(Shapes.pill)
                    .background(if (state.ddayText != null) c.accent else c.surfaceAlt)
                    .clickable(onClick = onOpenDday)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    state.ddayText ?: "디데이 없음",
                    style = AppType.label,
                    color = if (state.ddayText != null) c.onAccent else c.inkTertiary,
                )
            }
            Spacer(Modifier.height(Space.x7))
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
    }
}

/** 교시 행 — 색 막대, 시각, 과목명, 수행평가 표시. */
@Composable
private fun LessonRow(
    lesson: Lesson,
    times: PeriodTimes,
    assessment: kr.myday.app.domain.model.Todo?,
    isCurrent: Boolean,
    isPast: Boolean,
) {
    val c = appColors()
    val accent = c.accent

    Box(
        Modifier
            .fillMaxWidth()
            .alpha(if (isPast) 0.45f else 1f)
            .clip(Shapes.row)
            .background(c.surface)
            .drawBehind {
                // 진행 중인 교시는 왼쪽 2dp 인디케이터
                if (isCurrent) {
                    drawRect(
                        color = accent,
                        size = androidx.compose.ui.geometry.Size(2.dp.toPx(), size.height),
                    )
                }
            }
    ) {
        Row(
            Modifier.padding(horizontal = Space.x13, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.x9),
        ) {
            SubjectBar(lesson.subject)
            // "09:00" 이 두 줄로 접히지 않게 넉넉히 잡고 줄바꿈을 막는다
            Text(
                times.label(lesson.period),
                style = AppType.captionMedium,
                color = c.inkTertiary,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.width(44.dp),
            )
            Text(
                lesson.subject,
                style = AppType.subjectHome,
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.weight(1f))

            // 이 교시에 수행평가가 있으면 눈에 띄게
            assessment?.let {
                PillTag(text = "수행", background = c.accent, contentColor = c.onAccent)
                Spacer(Modifier.width(Space.x5))
            }
            lesson.teacher?.let {
                Text(it, style = AppType.caption, color = c.inkTertiary)
            }
        }
    }
}

@Composable
private fun NoClassCard(state: TodayState) {
    val c = appColors()
    AppCard(Modifier.fillMaxWidth()) {
        Column {
            Text(
                state.emptyReason ?: "오늘은 수업이 없어요",
                style = AppType.cardTitle,
                color = c.ink,
            )
            state.nextSchoolDay?.let { next ->
                Spacer(Modifier.height(Space.x7))
                Text(
                    "다음 등교일 ${next.monthValue}월 ${next.dayOfMonth}일 ${next.dayKo()}요일",
                    style = AppType.caption,
                    color = c.inkTertiary,
                )
            }
        }
    }
}

/** 급식 카드 — 메뉴는 알약 칩으로 줄바꿈. 알레르기 번호는 여기서 감춘다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MealCard(meal: Meal?, times: PeriodTimes) {
    val c = appColors()
    AppCard(Modifier.fillMaxWidth()) {
        Column {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("점심", style = AppType.cardTitle, color = c.ink)
                Spacer(Modifier.width(Space.x7))
                Text(times.lunchStart.hhmm(), style = AppType.caption, color = c.inkTertiary)
                Spacer(Modifier.weight(1f))
                meal?.kcal?.let { Text(it, style = AppType.caption, color = c.inkTertiary) }
            }
            Spacer(Modifier.height(Space.x11))
            if (meal == null || meal.dishes.isEmpty()) {
                Text("급식 없음", style = AppType.caption, color = c.inkTertiary)
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Space.x5),
                    verticalArrangement = Arrangement.spacedBy(Space.x5),
                ) {
                    meal.dishes.forEach { dish ->
                        Text(
                            dish.name,
                            style = AppType.mealChip,
                            color = c.inkSecondary,
                            modifier = Modifier
                                .clip(Shapes.pill)
                                .background(c.bg)
                                .padding(horizontal = 10.dp, vertical = Space.x5),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 이번 주 할 일과 수행평가.
 *
 * 준비물만 따로 보여주던 카드를 합쳤다. 아침에 확인하고 싶은 건
 * "오늘 뭐 챙기지" 와 "이번 주에 뭐 있지" 이고, 둘을 나눠 두면 두 번 봐야 한다.
 * 주말이면 다음 주 것이 보인다.
 */
@Composable
private fun WeekTasksCard(state: TodayState, onOpen: () -> Unit) {
    val c = appColors()

    AppCard(Modifier.fillMaxWidth(), outlined = true) {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onOpen),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("할 일 및 수행평가", style = AppType.cardTitle, color = c.ink)
                Spacer(Modifier.weight(1f))
                Text("›", style = AppType.cardTitle, color = c.inkQuaternary)
            }

            if (!state.hasWeekItems && state.supplies.isEmpty()) {
                Spacer(Modifier.height(Space.x9))
                Text("이번 주는 등록된 게 없어요", style = AppType.caption, color = c.inkTertiary)
                return@Column
            }

            state.supplies.forEach { item ->
                Spacer(Modifier.height(Space.x9))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(Shapes.pill).background(c.ink))
                    Spacer(Modifier.width(Space.x9))
                    Text(
                        item.title,
                        style = AppType.listTitle,
                        color = if (item.done) c.inkQuaternary else c.ink,
                        textDecoration = if (item.done) TextDecoration.LineThrough else null,
                    )
                    Spacer(Modifier.weight(1f))
                    Text("준비물", style = AppType.labelSmall, color = c.inkQuaternary)
                }
            }

            state.weekAssessments.forEach { item ->
                Spacer(Modifier.height(Space.x9))
                TaskLine(
                    title = item.title,
                    tag = "수행평가",
                    trailing = listOfNotNull(
                        state.dateLabel(item.dueDate),
                        item.period?.let { "${it}교시" },
                    ).joinToString(" · "),
                    emphasised = item.dueDate == state.displayDate,
                )
            }

            state.weekTodos.forEach { item ->
                Spacer(Modifier.height(Space.x9))
                TaskLine(
                    title = item.title,
                    tag = null,
                    trailing = state.dateLabel(item.dueDate).orEmpty(),
                    emphasised = item.dueDate == state.displayDate,
                )
            }
        }
    }
}

@Composable
private fun TaskLine(title: String, tag: String?, trailing: String, emphasised: Boolean) {
    val c = appColors()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(6.dp)
                .clip(Shapes.pill)
                .background(if (emphasised) c.ink else c.inkQuaternary)
        )
        Spacer(Modifier.width(Space.x9))
        Text(
            title,
            style = AppType.listTitle,
            color = if (emphasised) c.ink else c.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        tag?.let {
            Spacer(Modifier.width(Space.x5))
            Text(it, style = AppType.labelSmall, color = c.inkQuaternary)
        }
        Spacer(Modifier.weight(1f))
        Text(trailing, style = AppType.caption, color = c.inkTertiary)
    }
}
