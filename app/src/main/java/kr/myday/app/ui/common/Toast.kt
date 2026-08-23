package kr.myday.app.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Motion
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.core.design.motionDuration

/**
 * 화면 아래에 잠깐 뜨는 알림.
 *
 * 시스템 Toast 를 안 쓴 이유: 시스템 Toast 는 앱 테마를 안 따르고 위치도 제멋대로다.
 * 여기서는 탭 바 바로 위에 떠서 방금 한 동작 옆에 붙어 보인다.
 */
@Composable
fun BoxScope.AppToast(
    message: String?,
    onDismiss: () -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp = 24.dp,
) {
    val c = appColors()

    LaunchedEffect(message) {
        if (message != null) {
            delay(1_800)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = message != null,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = Space.screen)
            .padding(bottom = bottomPadding),
        enter = slideInVertically(tween(motionDuration(Motion.ITEM_MS))) { it / 2 } +
            fadeIn(tween(motionDuration(Motion.ITEM_MS))),
        exit = fadeOut(tween(motionDuration(Motion.ITEM_MS))) +
            slideOutVertically(tween(motionDuration(Motion.ITEM_MS))) { it / 2 },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(Shapes.row)
                .background(c.accent)
                .padding(horizontal = Space.x16, vertical = 13.dp),
        ) {
            Text(
                message.orEmpty(),
                style = AppType.secondaryMedium,
                color = c.onAccent,
            )
        }
    }
}
