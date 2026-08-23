package kr.myday.app.ui.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kr.myday.app.core.design.LocalReducedMotion
import kr.myday.app.core.design.Motion
import kr.myday.app.core.design.motionDuration

/**
 * 화면 전환.
 *
 * 앞으로 갈 때는 새 화면이 오른쪽에서 들어오고, 뒤로 갈 때는 반대로 나간다.
 * 이동 거리는 화면 폭의 1/4 만 쓴다 — 전체 폭을 밀면 260ms 안에 끝내기엔 너무 빨라 보인다.
 *
 * 접근성 설정에서 애니메이션을 끈 사용자에게는 페이드조차 없이 즉시 바뀐다.
 */
@Composable
fun <T> ScreenTransition(
    targetState: T,
    modifier: Modifier = Modifier,
    forward: Boolean = true,
    content: @Composable (T) -> Unit,
) {
    val duration = motionDuration(Motion.SCREEN_MS)
    val reduced = LocalReducedMotion.current

    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = {
            if (reduced) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else {
                val direction = if (forward) 1 else -1
                ContentTransform(
                    targetContentEnter = slideInHorizontally(tween(duration)) { it / 4 * direction } +
                        fadeIn(tween(duration)),
                    initialContentExit = slideOutHorizontally(tween(duration)) { -it / 4 * direction } +
                        fadeOut(tween(duration)),
                    targetContentZIndex = 0f,
                )
            }
        },
        label = "screen",
    ) { state -> content(state) }
}
