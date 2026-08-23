package kr.myday.app.ui.scan

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.core.util.DAY_KO
import kr.myday.app.ui.common.PrimaryButton

/**
 * 사진으로 시간표 넣기.
 *
 * 사진 → 읽는 중 → **확인** → 저장.
 * 확인 단계를 반드시 거친다. 잘못 읽은 시간표가 조용히 저장되면 없느니만 못하다.
 *
 * 사진은 기기 안에서만 처리하고 어디에도 올리지 않는다.
 */
@Composable
fun ScanScreen(
    onBack: () -> Unit,
    viewModel: ScanViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = appColors()

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(viewModel::read) }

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
            Text(
                if (state.stage == ScanStage.REVIEW) "읽은 내용 확인" else "사진으로 넣기",
                style = AppType.screenTitle,
                color = c.ink,
            )
        }

        when (state.stage) {
            ScanStage.READING -> Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("사진을 읽는 중이에요", style = AppType.cardTitle, color = c.ink)
                Spacer(Modifier.height(Space.x7))
                Text("잠시만 기다려 주세요", style = AppType.caption, color = c.inkTertiary)
            }

            ScanStage.REVIEW -> ReviewGrid(state, viewModel, onBack)

            else -> PickStage(state, viewModel) {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
    }
}

@Composable
private fun ColumnScope.PickStage(
    state: ScanState,
    viewModel: ScanViewModel,
    onPick: () -> Unit,
) {
    val c = appColors()

    Spacer(Modifier.height(Space.x18))
    Text(
        "주간학습안내나 시간표 사진을 고르면 표를 읽어서 채워 드려요.",
        style = AppType.body,
        color = c.inkTertiary,
    )

    Spacer(Modifier.height(Space.x22))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.card)
            .background(c.surface)
            .padding(Space.x16)
    ) {
        Text("잘 읽히는 사진", style = AppType.cardTitle, color = c.ink)
        Spacer(Modifier.height(Space.x9))
        listOf(
            "표 전체가 화면에 들어오게",
            "위에서 똑바로 내려다보고 (비스듬하면 칸이 어긋나요)",
            "밝은 곳에서, 그림자 없이",
            "손글씨보다 인쇄된 표가 훨씬 정확해요",
        ).forEach {
            Row(Modifier.padding(bottom = Space.x5)) {
                Text("· ", style = AppType.caption, color = c.inkTertiary)
                Text(it, style = AppType.caption, color = c.inkTertiary)
            }
        }
    }

    state.error?.let {
        Spacer(Modifier.height(Space.x13))
        Text(it, style = AppType.secondary, color = c.ink)
    }

    Spacer(Modifier.weight(1f))
    PrimaryButton(
        text = "사진 고르기",
        enabled = true,
        onClick = onPick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    )
    Spacer(Modifier.height(Space.x7))
    Text(
        "사진은 이 휴대폰 안에서만 읽고 어디에도 올리지 않아요",
        style = AppType.caption,
        color = c.inkTertiary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(Space.x22))
}

@Composable
private fun ColumnScope.ReviewGrid(
    state: ScanState,
    viewModel: ScanViewModel,
    onBack: () -> Unit,
) {
    val c = appColors()

    Spacer(Modifier.height(Space.x11))
    state.warning?.let {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(Shapes.row)
                .background(c.surface)
                .padding(horizontal = 14.dp, vertical = Space.x11)
        ) {
            Text(it, style = AppType.secondary, color = c.ink)
        }
        Spacer(Modifier.height(Space.x11))
    }

    Text(
        "${state.filledCount}칸을 읽었어요. 틀린 곳은 눌러서 고칠 수 있어요.",
        style = AppType.caption,
        color = c.inkTertiary,
    )

    Column(
        Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(top = Space.x13),
    ) {
        // 요일 머리글
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x3)) {
            Spacer(Modifier.width(22.dp))
            (1..5).forEach { day ->
                Text(
                    DAY_KO[day - 1],
                    style = AppType.labelSmall,
                    color = c.inkQuaternary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(Space.x5))

        (1..state.periodCount).forEach { period ->
            Row(
                Modifier.padding(bottom = Space.x3),
                horizontalArrangement = Arrangement.spacedBy(Space.x3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "$period",
                    style = AppType.labelSmall,
                    color = c.inkQuaternary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(22.dp),
                )
                (1..5).forEach { day ->
                    EditableCell(
                        value = state.at(day, period),
                        onChange = { viewModel.edit(day, period, it) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Spacer(Modifier.height(Space.x13))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("교시 수", style = AppType.caption, color = c.inkTertiary)
            Spacer(Modifier.width(Space.x9))
            listOf(5, 6, 7).forEach { n ->
                val active = state.periodCount == n
                Text(
                    "$n",
                    style = AppType.label,
                    color = if (active) c.onAccent else c.inkSecondary,
                    modifier = Modifier
                        .padding(end = Space.x5)
                        .clip(Shapes.pill)
                        .background(if (active) c.accent else c.surfaceAlt)
                        .clickable { viewModel.setPeriodCount(n) }
                        .padding(horizontal = Space.x11, vertical = 6.dp),
                )
            }
        }
    }

    // 매주 반복 여부
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.row)
            .clickable { viewModel.setRepeatWeekly(!state.repeatWeekly) }
            .padding(vertical = Space.x11),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .height(19.dp)
                .width(19.dp)
                .clip(Shapes.checkbox)
                .then(
                    if (state.repeatWeekly) Modifier.background(c.accent)
                    else Modifier.border(1.5.dp, c.border, Shapes.checkbox)
                )
        )
        Spacer(Modifier.width(Space.x11))
        Column {
            Text("매주 반복", style = AppType.listTitle, color = c.ink)
            Spacer(Modifier.height(2.dp))
            Text(
                "학기 시간표라면 켜두세요. 학교가 등록하면 그쪽이 우선으로 보입니다.",
                style = AppType.caption,
                color = c.inkTertiary,
            )
        }
    }

    PrimaryButton(
        text = "저장",
        enabled = state.filledCount > 0,
        onClick = { viewModel.save(onBack) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    )
    Spacer(Modifier.height(Space.x22))
}

@Composable
private fun EditableCell(value: String, onChange: (String) -> Unit, modifier: Modifier) {
    val c = appColors()
    Box(
        modifier
            .heightIn(min = 40.dp)
            .clip(Shapes.cell)
            .background(if (value.isBlank()) c.surfaceAlt else c.surface)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = AppType.labelSmall.copy(
                color = c.ink,
                textAlign = TextAlign.Center,
            ),
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
