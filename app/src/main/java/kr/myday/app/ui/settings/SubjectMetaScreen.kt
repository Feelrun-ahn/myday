package kr.myday.app.ui.settings

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.ui.common.SubjectBar

/**
 * 과목별 선생님·이동교실.
 * NEIS 는 교사명을 주지 않는다 (NEIS_API.md §2). 그래서 여기서 직접 입력받아
 * 로컬에만 저장하고, 홈 화면 교시 행과 2×2 위젯에 표시한다.
 */
@Composable
fun SubjectMetaScreen(
    onBack: () -> Unit,
    viewModel: SubjectMetaViewModel = hiltViewModel(),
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
        verticalArrangement = Arrangement.spacedBy(Space.x7),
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
                Text("과목별 선생님", style = AppType.screenTitle, color = c.ink)
            }
            Spacer(Modifier.height(Space.x7))
            Text(
                "나이스는 선생님 이름을 주지 않아요. 여기 적어두면 홈 화면과 위젯에 같이 나와요. " +
                    "이 기기에만 저장됩니다.",
                style = AppType.body,
                color = c.inkTertiary,
            )
            Spacer(Modifier.height(Space.x16))
        }

        if (state.subjects.isEmpty()) {
            item {
                Text(
                    "이번 주 시간표를 먼저 불러오면 과목 목록이 나와요.",
                    style = AppType.body,
                    color = c.inkTertiary,
                    modifier = Modifier.padding(vertical = Space.x22),
                )
            }
        }

        items(state.subjects, key = { it }) { subject ->
            SubjectRow(
                subject = subject,
                teacher = state.teacherOf(subject),
                room = state.roomOf(subject),
                onTeacherChange = { viewModel.setTeacher(subject, it) },
                onRoomChange = { viewModel.setRoom(subject, it) },
            )
        }
    }
}

@Composable
private fun SubjectRow(
    subject: String,
    teacher: String,
    room: String,
    onTeacherChange: (String) -> Unit,
    onRoomChange: (String) -> Unit,
) {
    val c = appColors()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.row)
            .background(c.surface)
            .padding(horizontal = 14.dp, vertical = Space.x13),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SubjectBar(subject)
            Spacer(Modifier.width(Space.x9))
            Text(subject, style = AppType.cardTitle, color = c.ink)
        }
        Spacer(Modifier.height(Space.x9))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x7)) {
            MetaField("선생님", teacher, onTeacherChange, Modifier.weight(1f))
            MetaField("이동교실", room, onRoomChange, Modifier.weight(1f))
        }
    }
}

@Composable
private fun MetaField(
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = appColors()
    Box(
        modifier
            .clip(Shapes.input)
            .background(c.bg)
            .padding(horizontal = Space.x13, vertical = Space.x11),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(placeholder, style = AppType.secondary, color = c.inkQuaternary)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = AppType.secondary.copy(color = c.ink),
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
