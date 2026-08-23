package kr.myday.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import kr.myday.app.ui.common.AppCard

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    onOpenPeriodTimes: () -> Unit,
    onOpenSubjectMeta: () -> Unit,
    onOpenDday: () -> Unit,
    onOpenSchool: () -> Unit,
    onOpenAllergens: () -> Unit,
    onOpenLicenses: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = appColors()

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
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
            Text("설정", style = AppType.screenTitle, color = c.ink)
        }
        Spacer(Modifier.height(Space.x16))

        AppCard(Modifier.fillMaxWidth(), horizontalPadding = Space.x16, verticalPadding = 15.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(c.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (state.isGuardian) "보" else state.schoolName.take(1).ifBlank { "학" },
                        style = AppType.cardTitle,
                        color = c.onAccent,
                    )
                }
                Spacer(Modifier.width(Space.x13))
                Column {
                    Text(
                        if (state.isGuardian) "마이데이 보호자"
                        else listOf(state.schoolName, state.classLabel)
                            .filter { it.isNotBlank() }
                            .joinToString(" · "),
                        style = AppType.cardTitle,
                        color = c.ink,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        listOfNotNull(
                            if (state.isGuardian) "보호자" else null,
                            state.accountLabel,
                        ).joinToString(" · "),
                        style = AppType.caption,
                        color = c.inkTertiary,
                    )
                }
            }
        }

        Spacer(Modifier.height(Space.x16))

        if (!state.isGuardian) {
            SettingsRow("학교 · 학년 · 반", state.classLabel, onClick = onOpenSchool)
        }
        SettingsRow("테마", state.themeLabel, onClick = viewModel::cycleTheme)
        if (!state.isGuardian) {
            SettingsRow(
                "교시 시간",
                "${state.periodCount}교시 · ${state.firstPeriodLabel} 시작",
                onClick = onOpenPeriodTimes,
            )
            SettingsRow("위젯 배경", state.opacityLabel, onClick = viewModel::cycleWidgetOpacity)
            SettingsRow("D-day", state.ddayLabel, onClick = onOpenDday)
        }
        SettingsRow("아침 알림", state.morningAlarm ?: "꺼짐", onClick = viewModel::cycleMorningAlarm)
        SettingsRow(
            label = if (state.isGuardian) "자녀 연동" else "보호자 연동",
            value = when {
                !state.signedIn -> "로그인 필요"
                state.inviteBusy -> "코드 만드는 중…"
                state.inviteCode != null -> state.inviteCode.orEmpty()
                state.guardianLinked -> "연동됨"
                else -> "코드 만들기"
            },
            onClick = {
                when {
                    !state.signedIn -> onSignIn()
                    // 보호자는 코드를 만드는 게 아니라 받는 쪽이다
                    state.isGuardian -> Unit
                    else -> viewModel.createInviteCode()
                }
            },
        )
        if (state.inviteCode != null) {
            Text(
                "보호자 앱에서 이 코드를 입력하면 연동돼요. 24시간 동안 유효합니다.",
                style = AppType.caption,
                color = c.inkTertiary,
                modifier = Modifier.padding(horizontal = Space.x13, vertical = Space.x5),
            )
        }
        if (state.isGuardian && state.signedIn && !state.guardianLinked) {
            RedeemRow(
                code = state.redeemDraft,
                busy = state.redeemBusy,
                message = state.redeemMessage,
                onChange = viewModel::setRedeemDraft,
                onSubmit = viewModel::redeemCode,
            )
        }
        SettingsRow("학원 시간표", if (state.showAcademy) "시간표에 표시" else "숨김", onClick = viewModel::toggleAcademy)
        if (!state.isGuardian) {
            SettingsRow(
                "과목별 선생님",
                if (state.subjectMetaCount > 0) "${state.subjectMetaCount}개 입력됨" else "직접 입력",
                onClick = onOpenSubjectMeta,
            )
            SettingsRow(
                "내 알레르기",
                if (state.allergenCount == 0) "없음" else "${state.allergenCount}개",
                onClick = onOpenAllergens,
            )
        }
        SettingsRow("데이터 초기화", "", onClick = viewModel::resetAll)
        SettingsRow("오픈소스 라이선스", "", onClick = onOpenLicenses)
        if (state.signedIn) {
            SettingsRow("로그아웃", "", onClick = viewModel::signOut)
        } else {
            SettingsRow("로그인", "", onClick = onSignIn)
        }

        Spacer(Modifier.height(Space.x22))
    }
}

/** 보호자가 자녀의 코드를 입력하는 곳. 같은 앱을 보호자 역할로 쓸 때 사용한다. */
@Composable
private fun RedeemRow(
    code: String,
    busy: Boolean,
    message: String?,
    onChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val c = appColors()
    Column(Modifier.padding(horizontal = Space.x13, vertical = Space.x5)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .weight(1f)
                    .clip(Shapes.input)
                    .background(c.surfaceAlt)
                    .padding(horizontal = Space.x13, vertical = Space.x11),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (code.isEmpty()) {
                    Text("자녀 코드 입력 (6자리)", style = AppType.secondary, color = c.inkTertiary)
                }
                BasicTextField(
                    value = code,
                    onValueChange = onChange,
                    singleLine = true,
                    textStyle = AppType.secondary.copy(color = c.ink),
                    cursorBrush = SolidColor(c.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.width(Space.x7))
            Text(
                if (busy) "확인 중" else "연결",
                style = AppType.captionBold,
                color = c.onAccent,
                modifier = Modifier
                    .clip(Shapes.pill)
                    .background(c.accent)
                    .clickable(enabled = !busy, onClick = onSubmit)
                    .padding(horizontal = Space.x13, vertical = 10.dp),
            )
        }
        message?.let {
            Spacer(Modifier.height(Space.x5))
            Text(it, style = AppType.caption, color = c.inkTertiary)
        }
    }
}

@Composable
private fun SettingsRow(label: String, value: String, onClick: () -> Unit) {
    val c = appColors()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.listRow)
            .clickable(onClick = onClick)
            .padding(horizontal = Space.x13, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = AppType.cardTitle.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = c.ink)
        Text(value, style = AppType.secondaryStrong, color = c.inkTertiary)
    }
}
