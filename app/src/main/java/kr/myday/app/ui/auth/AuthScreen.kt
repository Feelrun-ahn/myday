package kr.myday.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.ui.common.PrimaryButton

@Composable
fun AuthScreen(
    webClientId: String,
    onBack: () -> Unit,
    onDone: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = appColors()
    val context = LocalContext.current

    LaunchedEffect(state.done) { if (state.done) onDone() }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = Space.screen),
    ) {
        Spacer(Modifier.height(Space.x18))
        Text(
            "‹",
            style = AppType.screenTitle,
            color = c.ink,
            modifier = Modifier
                .clip(Shapes.pill)
                .clickable(onClick = onBack)
                .padding(horizontal = Space.x7),
        )

        Spacer(Modifier.height(Space.x18))
        Text(
            if (state.isSignUp) "계정 만들기" else "로그인",
            style = AppType.onboardingTitle,
            color = c.ink,
        )
        Spacer(Modifier.height(Space.x7))
        Text(
            if (state.isSignUp) {
                "할 일과 루틴만 계정에 저장돼요. 학교·학년·반은 이 기기에만 남습니다."
            } else {
                "가입할 때 쓴 이메일로 로그인해 주세요."
            },
            style = AppType.body,
            color = c.inkTertiary,
        )

        Spacer(Modifier.height(Space.x18))

        if (state.isSignUp) {
            AuthField(state.name, viewModel::setName, "이름")
            Spacer(Modifier.height(Space.x9))
        }
        AuthField(state.email, viewModel::setEmail, "이메일", KeyboardType.Email)
        Spacer(Modifier.height(Space.x9))
        AuthField(
            state.password,
            viewModel::setPassword,
            if (state.isSignUp) "비밀번호 (6자 이상)" else "비밀번호",
            KeyboardType.Password,
            secret = true,
        )

        if (state.isSignUp) {
            Spacer(Modifier.height(Space.x9))
            AuthField(
                state.passwordConfirm,
                viewModel::setPasswordConfirm,
                "비밀번호 확인",
                KeyboardType.Password,
                secret = true,
                error = state.passwordMismatch,
            )
            if (state.passwordMismatch) {
                Spacer(Modifier.height(Space.x7))
                Text("비밀번호가 서로 달라요.", style = AppType.caption, color = c.ink)
            }
        }

        state.error?.let {
            Spacer(Modifier.height(Space.x11))
            Text(it, style = AppType.secondary, color = c.ink)
        }

        Spacer(Modifier.weight(1f))

        PrimaryButton(
            text = when {
                state.busy -> "잠시만요…"
                state.isSignUp -> "가입하기"
                else -> "로그인"
            },
            enabled = state.canSubmit,
            onClick = viewModel::submit,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        )
        Spacer(Modifier.height(Space.x9))

        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(Shapes.button)
                .border(1.5.dp, c.border, Shapes.button)
                .clickable(enabled = !state.busy) {
                    viewModel.signInWithGoogle(context, webClientId)
                },
            contentAlignment = Alignment.Center,
        ) {
            Text("Google 계속하기", style = AppType.cardTitle, color = c.ink)
        }

        Spacer(Modifier.height(Space.x16))
        Text(
            if (state.isSignUp) "이미 계정이 있어요  로그인" else "계정이 없으신가요?  회원가입",
            style = AppType.secondary,
            color = c.inkTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(Shapes.pill)
                .clickable {
                    viewModel.setMode(if (state.isSignUp) AuthMode.SIGN_IN else AuthMode.SIGN_UP)
                }
                .padding(vertical = Space.x9),
        )
        Spacer(Modifier.height(Space.x18))
    }
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    secret: Boolean = false,
    error: Boolean = false,
) {
    val c = appColors()
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()

    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(Shapes.input)
            .background(c.surfaceAlt)
            .then(
                when {
                    error -> Modifier.border(1.5.dp, c.ink, Shapes.input)
                    focused -> Modifier.border(1.5.dp, c.accent, Shapes.input)
                    else -> Modifier
                }
            )
            .padding(horizontal = 15.dp, vertical = Space.x13),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(placeholder, style = AppType.cardTitle, color = c.inkTertiary)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            interactionSource = interaction,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            textStyle = AppType.cardTitle.copy(color = c.ink),
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
