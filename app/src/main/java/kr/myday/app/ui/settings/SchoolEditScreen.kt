package kr.myday.app.ui.settings

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.ui.common.PrimaryButton
import kr.myday.app.ui.common.StaggeredItem

/**
 * 학교·학년·반 바꾸기.
 *
 * 온보딩과 같은 흐름이지만 되돌릴 수 있어야 한다 — 잘못 눌러서 학교가 바뀌면
 * 시간표가 통째로 사라지므로, 저장을 누르기 전까지는 현재 설정을 건드리지 않는다.
 */
@Composable
fun SchoolEditScreen(
    onBack: () -> Unit,
    viewModel: SchoolEditViewModel = hiltViewModel(),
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
            Text("학교 · 학년 · 반", style = AppType.screenTitle, color = c.ink)
        }

        Spacer(Modifier.height(Space.x7))
        Text(
            "지금: ${state.currentLabel}",
            style = AppType.caption,
            color = c.inkTertiary,
        )

        Spacer(Modifier.height(Space.x18))
        Text("학교", style = AppType.sectionHeader, color = c.inkQuaternary)
        Spacer(Modifier.height(Space.x9))

        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(Shapes.input)
                .background(c.surfaceAlt)
                .padding(horizontal = 15.dp, vertical = Space.x13),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (state.query.isEmpty()) {
                Text("학교 이름으로 검색", style = AppType.secondary, color = c.inkTertiary)
            }
            BasicTextField(
                value = state.query,
                onValueChange = viewModel::search,
                singleLine = true,
                textStyle = AppType.cardTitle.copy(color = c.ink),
                cursorBrush = SolidColor(c.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        state.selected?.let { school ->
            Spacer(Modifier.height(Space.x11))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(Shapes.row)
                    .background(c.surface)
                    .padding(horizontal = 14.dp, vertical = Space.x13),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(school.name, style = AppType.cardTitle, color = c.ink)
                    Spacer(Modifier.height(2.dp))
                    Text(school.address, style = AppType.caption, color = c.inkTertiary)
                }
                Text("선택됨", style = AppType.label, color = c.inkTertiary)
            }
        }

        Box(Modifier.weight(1f)) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(Space.x5)) {
                itemsIndexed(state.results, key = { _, s -> s.officeCode + s.schoolCode }) { index, school ->
                    StaggeredItem(index) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(Shapes.row)
                                .clickable { viewModel.select(school) }
                                .padding(horizontal = 14.dp, vertical = Space.x11),
                        ) {
                            Text(school.name, style = AppType.listTitle, color = c.ink)
                            Spacer(Modifier.height(2.dp))
                            Text(school.address, style = AppType.caption, color = c.inkTertiary)
                        }
                    }
                }
            }
        }

        Text("학년 · 반", style = AppType.sectionHeader, color = c.inkQuaternary)
        Spacer(Modifier.height(Space.x9))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x7)) {
            NumberField(state.grade, viewModel::setGrade, "학년", Modifier.weight(1f))
            NumberField(state.classNum, viewModel::setClassNum, "반", Modifier.weight(1f))
        }

        state.error?.let {
            Spacer(Modifier.height(Space.x11))
            Text(it, style = AppType.secondary, color = c.ink)
        }

        Spacer(Modifier.height(Space.x18))
        PrimaryButton(
            text = if (state.saving) "불러오는 중…" else "저장",
            enabled = state.canSave && !state.saving,
            onClick = { viewModel.save(onBack) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        )
        Spacer(Modifier.height(Space.x7))
        Text(
            "바꾸면 시간표와 급식을 새로 받아옵니다",
            style = AppType.caption,
            color = c.inkTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Space.x22))
    }
}

@Composable
private fun NumberField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier,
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
            onValueChange = onChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = AppType.cardTitle.copy(color = c.ink),
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
