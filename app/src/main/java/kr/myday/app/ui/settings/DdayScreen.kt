package kr.myday.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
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
import kr.myday.app.ui.common.PrimaryButton

/**
 * D-day 직접 설정.
 *
 * 학사일정 이름으로 자동 추측하던 걸 없앴다 — 학교가 "중간고사" 를 언제 올리느냐에 따라
 * 엉뚱한 날짜가 뜨고, 사용자는 왜 그게 떴는지 알 수가 없다. 직접 정하는 편이 낫다.
 */
@Composable
fun DdayScreen(
    onBack: () -> Unit,
    viewModel: DdayViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = appColors()

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = Space.screen),
    ) {
        Spacer(Modifier.height(Space.x18))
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
            Text("D-day", style = AppType.screenTitle, color = c.ink)
        }

        Spacer(Modifier.height(Space.x7))
        Text(
            "가장 신경 쓰이는 날 하나만 정해요. 홈 화면 오른쪽 위에 남은 날짜가 뜹니다.",
            style = AppType.body,
            color = c.inkTertiary,
        )
        Spacer(Modifier.height(Space.x22))

        Text("이름", style = AppType.sectionHeader, color = c.inkQuaternary)
        Spacer(Modifier.height(Space.x9))
        Field(
            value = state.title,
            onValueChange = viewModel::setTitle,
            placeholder = "예) 중간고사, 수학여행",
        )

        Spacer(Modifier.height(Space.x18))
        Text("날짜", style = AppType.sectionHeader, color = c.inkQuaternary)
        Spacer(Modifier.height(Space.x9))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x7)) {
            Field(
                value = state.year,
                onValueChange = viewModel::setYear,
                placeholder = "년",
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1.4f),
            )
            Field(
                value = state.month,
                onValueChange = viewModel::setMonth,
                placeholder = "월",
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f),
            )
            Field(
                value = state.day,
                onValueChange = viewModel::setDay,
                placeholder = "일",
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f),
            )
        }

        state.preview?.let {
            Spacer(Modifier.height(Space.x13))
            Text(it, style = AppType.body, color = c.ink)
        }
        state.error?.let {
            Spacer(Modifier.height(Space.x11))
            Text(it, style = AppType.secondary, color = c.ink)
        }

        Spacer(Modifier.weight(1f))

        PrimaryButton(
            text = "저장",
            enabled = state.canSave,
            onClick = { viewModel.save(onBack) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        )
        if (state.hasExisting) {
            Spacer(Modifier.height(Space.x11))
            Text(
                "D-day 지우기",
                style = AppType.secondary,
                color = c.inkTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(Shapes.pill)
                    .clickable { viewModel.clear(onBack) }
                    .padding(vertical = Space.x9),
            )
        }
        Spacer(Modifier.height(Space.x22))
    }
}

@Composable
private fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    val c = appColors()
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(Shapes.input)
            .background(c.surfaceAlt)
            .padding(horizontal = 15.dp, vertical = Space.x13),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(placeholder, style = AppType.secondary, color = c.inkTertiary)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = AppType.cardTitle.copy(color = c.ink),
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
