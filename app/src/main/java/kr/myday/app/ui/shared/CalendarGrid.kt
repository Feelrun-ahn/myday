package kr.myday.app.ui.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.domain.model.CalendarItem
import java.time.LocalDate

/**
 * 월간 달력.
 *
 * 점만 찍지 않고 **제목이 보이는 칩**을 넣는다. 애플 캘린더처럼.
 * 점만 있으면 결국 날짜를 하나씩 눌러봐야 해서 달력을 보는 의미가 없다.
 *
 * 칸 높이가 한정돼 있어 칩은 최대 2개까지만 보이고 나머지는 "+N" 으로 접는다.
 */
@Composable
fun CalendarGrid(
    anchor: LocalDate,
    selected: LocalDate,
    itemsOn: (LocalDate) -> List<CalendarItem>,
    colorOf: (CalendarItem) -> androidx.compose.ui.graphics.Color,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = appColors()
    val today = LocalDate.now()
    val first = anchor.withDayOfMonth(1)
    val leading = first.dayOfWeek.value % 7          // 일요일 시작
    val cells = List(leading) { null } +
        (1..anchor.lengthOfMonth()).map { first.withDayOfMonth(it) }

    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            listOf("일", "월", "화", "수", "목", "금", "토").forEach { d ->
                Text(
                    d,
                    style = AppType.labelSmall,
                    color = c.inkQuaternary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(bottom = 6.dp),
                )
            }
        }

        cells.chunked(7).forEach { week ->
            Row(
                Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                week.forEach { date ->
                    DayCell(
                        date = date,
                        isToday = date == today,
                        isSelected = date == selected,
                        items = date?.let(itemsOn).orEmpty(),
                        colorOf = colorOf,
                        onClick = { date?.let(onSelect) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate?,
    isToday: Boolean,
    isSelected: Boolean,
    items: List<CalendarItem>,
    colorOf: (CalendarItem) -> androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val c = appColors()
    if (date == null) {
        Box(modifier) {}
        return
    }

    Column(
        modifier
            .clip(Shapes.cell)
            .background(if (isSelected) c.surfaceAlt else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 오늘은 채운 원. 애플 캘린더와 같은 신호.
        Box(
            Modifier
                .size(20.dp)
                .clip(Shapes.pill)
                .background(if (isToday) c.accent else androidx.compose.ui.graphics.Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                date.dayOfMonth.toString(),
                style = AppType.labelSmall,
                color = when {
                    isToday -> c.onAccent
                    date.dayOfWeek.value == 7 -> c.inkTertiary
                    else -> c.ink
                },
            )
        }

        Spacer(Modifier.height(2.dp))

        items.take(2).forEach { item ->
            val color = colorOf(item)
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 1.5.dp)
                    .clip(Shapes.cellSmall)
                    .background(lerp(c.bg, color, 0.30f))
                    .padding(horizontal = 3.dp, vertical = 1.5.dp),
            ) {
                Text(
                    item.title,
                    style = AppType.labelSmall,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (items.size > 2) {
            Text(
                "+${items.size - 2}",
                style = AppType.labelSmall,
                color = c.inkQuaternary,
            )
        }
    }
}
