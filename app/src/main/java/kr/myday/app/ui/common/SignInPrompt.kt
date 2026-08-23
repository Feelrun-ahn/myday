package kr.myday.app.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kr.myday.app.R
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors

/**
 * 로그인 유도 화면.
 *
 * 로그인을 앞에 두고 가입을 뒤에 둔다. 두 번째부터는 로그인이 기본 동작이고,
 * 가입은 한 번만 하는 일이기 때문이다.
 */
@Composable
fun SignInPromptScreen(
    screenTitle: String,
    headline: String,
    description: String,
    onGoogle: () -> Unit,
    onSignIn: () -> Unit,
    onSignUp: () -> Unit,
) {
    val c = appColors()
    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .systemBarsPadding()
            .padding(horizontal = Space.screen),
    ) {
        Spacer(Modifier.height(Space.x18))
        Text(screenTitle, style = AppType.screenTitle, color = c.ink)

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(
                    if (c.isDark) R.drawable.wordmark_dark else R.drawable.wordmark_light
                ),
                contentDescription = "마이데이",
                contentScale = ContentScale.Fit,
                modifier = Modifier.height(46.dp),
            )
            Spacer(Modifier.height(Space.x22))
            Text(
                headline,
                style = AppType.signInTitle,
                color = c.ink,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Space.x11))
            Text(
                description,
                style = AppType.body,
                color = c.inkTertiary,
                textAlign = TextAlign.Center,
            )
        }

        PrimaryButton(
            text = "로그인",
            enabled = true,
            onClick = onSignIn,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        )
        Spacer(Modifier.height(Space.x9))
        OutlinedActionButton("Google 계속하기", onGoogle)

        Spacer(Modifier.height(Space.x16))
        Text(
            "계정이 없으신가요?  회원가입",
            style = AppType.secondary,
            color = c.inkTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(Shapes.pill)
                .clickable(onClick = onSignUp)
                .padding(vertical = Space.x9),
        )
        Spacer(Modifier.height(Space.x18))
    }
}

@Composable
private fun OutlinedActionButton(text: String, onClick: () -> Unit) {
    val c = appColors()
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(Shapes.button)
            .border(1.5.dp, c.border, Shapes.button)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = AppType.cardTitle, color = c.ink)
    }
}
