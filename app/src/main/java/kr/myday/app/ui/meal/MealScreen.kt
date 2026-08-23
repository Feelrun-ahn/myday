package kr.myday.app.ui.meal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.core.util.dayKo
import kr.myday.app.core.util.weekStart
import kr.myday.app.domain.model.Meal
import kr.myday.app.domain.model.allergenName
import kr.myday.app.ui.common.ScreenTransition
import kr.myday.app.ui.common.SegmentedControl
import kr.myday.app.ui.common.StaggeredItem
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealScreen(viewModel: MealViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = appColors()

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.screen)
                .padding(top = Space.x18, bottom = Space.x13),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("급식", style = AppType.screenTitle, color = c.ink)
            Spacer(Modifier.weight(1f))
            SegmentedControl(
                items = listOf("주간", "월간"),
                selectedIndex = if (state.range == MealRange.WEEK) 0 else 1,
                onSelect = { viewModel.setRange(if (it == 0) MealRange.WEEK else MealRange.MONTH) },
            )
        }

        // 주간 ↔ 월간이 툭 바뀌면 같은 화면인지 헷갈린다
        ScreenTransition(
            targetState = state.range,
            forward = state.range == MealRange.MONTH,
            modifier = Modifier.weight(1f),
        ) { range ->
            when (range) {
                MealRange.WEEK -> WeekList(state, viewModel)
                MealRange.MONTH -> MonthGrid(state, viewModel)
            }
        }
    }

    state.selected?.let { meal ->
        ModalBottomSheet(onDismissRequest = { viewModel.select(null) }) {
            MealSheet(meal, state.myAllergens)
        }
    }
}

@Composable
private fun WeekList(state: MealState, viewModel: MealViewModel) {
    val today = LocalDate.now()
    val start = state.anchor.weekStart()
    val days = (0..4).map { start.plusDays(it.toLong()) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = Space.screen, vertical = Space.x5),
        verticalArrangement = Arrangement.spacedBy(Space.x9),
    ) {
        itemsIndexed(days, key = { _, d -> d.toString() }) { index, date ->
            StaggeredItem(index) {
                DayCard(
                    date = date,
                    meal = state.mealOn(date),
                    isToday = date == today,
                    warn = state.mealOn(date)?.let { state.hasAllergenWarning(it) } ?: false,
                    onClick = { state.mealOn(date)?.let(viewModel::select) },
                )
            }
        }
    }
}

/** 오늘 카드는 반전 — 배경 accent, 메뉴는 흰색 78%. */
@Composable
private fun DayCard(
    date: LocalDate,
    meal: Meal?,
    isToday: Boolean,
    warn: Boolean,
    onClick: () -> Unit,
) {
    val c = appColors()
    val bg = if (isToday) c.accent else c.surface
    val titleColor = if (isToday) c.onAccent else c.ink
    val menuColor = if (isToday) c.onAccent.copy(alpha = .78f) else c.inkSecondary

    Box(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.card)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 14.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${date.dayKo()} ${date.dayOfMonth}",
                    style = AppType.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                    color = titleColor,
                )
                if (warn) {
                    Spacer(Modifier.width(Space.x5))
                    Box(
                        Modifier
                            .size(5.dp)
                            .clip(Shapes.pill)
                            .background(if (isToday) c.onAccent else c.ink)
                    )
                }
                Spacer(Modifier.weight(1f))
                meal?.kcal?.let {
                    Text(it, style = AppType.caption, color = menuColor)
                }
            }
            Spacer(Modifier.height(Space.x7))
            Text(
                text = meal?.dishes?.joinToString(" · ") { it.name } ?: "급식 없음",
                style = AppType.mealMenu,
                color = menuColor,
            )
        }
    }
}

@Composable
private fun MonthGrid(state: MealState, viewModel: MealViewModel) {
    val c = appColors()
    val first = state.anchor.withDayOfMonth(1)
    val daysInMonth = state.anchor.lengthOfMonth()
    val leadingBlanks = first.dayOfWeek.value % 7   // 일요일 시작
    val cells = List(leadingBlanks) { null } + (1..daysInMonth).map { first.withDayOfMonth(it) }
    val today = LocalDate.now()

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = Space.screen),
        verticalArrangement = Arrangement.spacedBy(Space.x3),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x3)) {
            listOf("일", "월", "화", "수", "목", "금", "토").forEach { d ->
                Text(
                    d,
                    style = AppType.labelSmall,
                    color = c.inkQuaternary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(bottom = Space.x5),
                )
            }
        }

        // 남는 세로 공간을 주들이 나눠 갖는다.
        // 고정 높이로 두면 화면 아래가 통째로 비어 보인다.
        cells.chunked(7).forEach { week ->
            Row(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(Space.x3),
            ) {
                week.forEach { date ->
                    val meal = date?.let { state.mealOn(it) }
                    val isToday = date == today
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(Shapes.cell)
                            .background(
                                when {
                                    isToday -> c.accent
                                    meal != null -> c.surface
                                    else -> c.bg
                                }
                            )
                            .clickable(enabled = meal != null) { meal?.let(viewModel::select) }
                            .padding(horizontal = 5.dp, vertical = 6.dp),
                    ) {
                        if (date != null) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        date.dayOfMonth.toString(),
                                        style = AppType.labelSmall,
                                        color = if (isToday) c.onAccent else c.inkTertiary,
                                    )
                                    if (meal != null && state.hasAllergenWarning(meal)) {
                                        Spacer(Modifier.width(3.dp))
                                        Box(
                                            Modifier
                                                .size(4.dp)
                                                .clip(Shapes.pill)
                                                .background(if (isToday) c.onAccent else c.ink)
                                        )
                                    }
                                }
                                // 칸이 커진 만큼 메뉴를 세 개까지 보여준다
                                meal?.dishes?.take(3)?.forEach { dish ->
                                    Text(
                                        dish.name,
                                        style = AppType.labelSmall,
                                        color = if (isToday) c.onAccent.copy(alpha = .8f) else c.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(Space.x13))
    }
}

/** 알레르기 번호는 목록에서 빼고 여기에서만 보여준다. */
@Composable
private fun MealSheet(meal: Meal, myAllergens: Set<Int>) {
    val c = appColors()
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.screen)
            .padding(bottom = Space.x22),
    ) {
        Text(
            "${meal.date.monthValue}월 ${meal.date.dayOfMonth}일 ${meal.date.dayKo()}요일",
            style = AppType.screenTitle,
            color = c.ink,
        )
        meal.kcal?.let {
            Spacer(Modifier.height(Space.x5))
            Text(it, style = AppType.caption, color = c.inkTertiary)
        }
        Spacer(Modifier.height(Space.x16))

        meal.dishes.forEach { dish ->
            val hit = dish.allergens.any { it in myAllergens }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        dish.name,
                        style = AppType.listTitle,
                        color = if (hit) c.ink else c.inkSecondary,
                    )
                    if (dish.allergens.isNotEmpty()) {
                        Text(
                            dish.allergens.joinToString(" · ") { allergenName(it) },
                            style = AppType.caption,
                            color = c.inkTertiary,
                        )
                    }
                }
                if (hit) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(Shapes.pill)
                            .background(c.ink)
                    )
                }
            }
        }
    }
}
