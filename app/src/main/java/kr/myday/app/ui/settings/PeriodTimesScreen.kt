package kr.myday.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.ui.common.SectionHeader

/**
 * 교시 시간 편집.
 * NEIS 는 교시 시각을 주지 않는다. 학교마다 달라서 여기서 직접 맞춘다.
 */
@Composable
fun PeriodTimesScreen(
    onBack: () -> Unit,
    viewModel: PeriodTimesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = appColors()

    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .systemBarsPadding()
            .imePadding(),
        contentPadding = PaddingValues(
            start = Space.screen, end = Space.screen,
            top = Space.x18, bottom = Space.x22,
        ),
        verticalArrangement = Arrangement.spacedBy(Space.x5),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "‹",
                    style = AppType.screenTitle,
                    color = c.ink,
                    modifier = Modifier
                        .clip(Shapes.pill)
                        .clickable(onClick = onBack)
                        .padding(horizontal = Space.x7),
                )
                Spacer(Modifier.width(Space.x5))
                Text("교시 시간", style = AppType.screenTitle, color = c.ink)
            }
            Spacer(Modifier.height(Space.x7))
            Text(
                "학교마다 달라서 직접 맞춰야 해요. 시작 시각만 넣으면 끝나는 시각은 수업 길이로 계산돼요.",
                style = AppType.body,
                color = c.inkTertiary,
            )
            Spacer(Modifier.height(Space.x18))
            SectionHeader("교시")
            Spacer(Modifier.height(Space.x9))
        }

        items(state.draftStarts.size) { index ->
            TimeRow(
                label = "${index + 1}교시",
                value = state.draftStarts[index],
                onValueChange = { viewModel.setStart(index, it) },
            )
        }

        item {
            Spacer(Modifier.height(Space.x9))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.x7)) {
                SmallButton("교시 추가", Modifier.weight(1f), viewModel::addPeriod)
                SmallButton("마지막 삭제", Modifier.weight(1f), viewModel::removePeriod)
            }

            Spacer(Modifier.height(Space.x18))
            SectionHeader("점심")
            Spacer(Modifier.height(Space.x9))
        }

        item {
            TimeRow("점심 시작", state.draftLunchStart, viewModel::setLunchStart)
        }
        item {
            TimeRow("점심 끝", state.draftLunchEnd, viewModel::setLunchEnd)
        }

        item {
            Spacer(Modifier.height(Space.x18))
            SectionHeader("수업 길이")
            Spacer(Modifier.height(Space.x9))
            TimeRow(
                label = "한 교시 (분)",
                value = state.draftLength,
                onValueChange = viewModel::setLength,
                hint = "45",
            )

            Spacer(Modifier.height(Space.x18))
            state.error?.let {
                Text(it, style = AppType.secondary, color = c.ink)
                Spacer(Modifier.height(Space.x9))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.x7)) {
                SmallButton("기본값으로", Modifier.weight(1f), viewModel::reset)
                Box(
                    Modifier
                        .weight(1f)
                        .clip(Shapes.button)
                        .background(c.accent)
                        .clickable { viewModel.save(onBack) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "저장",
                        style = AppType.cardTitle,
                        color = c.onAccent,
                        modifier = Modifier.padding(vertical = 14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    hint: String = "09:00",
) {
    val c = appColors()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = AppType.cardTitle, color = c.ink, modifier = Modifier.weight(1f))
        Box(
            Modifier
                .width(92.dp)
                .clip(Shapes.input)
                .background(c.surfaceAlt)
                .padding(horizontal = Space.x13, vertical = Space.x11),
            contentAlignment = Alignment.Center,
        ) {
            if (value.isEmpty()) {
                Text(hint, style = AppType.cardTitle, color = c.inkQuaternary)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = AppType.cardTitle.copy(color = c.ink, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(c.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SmallButton(text: String, modifier: Modifier, onClick: () -> Unit) {
    val c = appColors()
    Box(
        modifier
            .clip(Shapes.button)
            .border(1.5.dp, c.border, Shapes.button)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = AppType.secondaryMedium,
            color = c.ink,
            modifier = Modifier.padding(vertical = 14.dp),
        )
    }
}
