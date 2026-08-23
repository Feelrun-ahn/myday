package kr.myday.app.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kr.myday.app.core.design.Motion
import kr.myday.app.core.design.appColors
import kr.myday.app.core.design.motionDuration

/**
 * 온보딩 진행 표시.
 *
 * 두 가지 모양을 쓴다.
 *  - [Style.FILL] 채우기: 지나온 단계가 계속 차 있다. 되돌아갈 수 있는 단계용.
 *  - [Style.EXPAND] 늘어나기: 현재 점만 길어진다. 페이지를 넘기는 용도.
 *
 * 둘 다 색과 너비가 220ms 로 이어진다. 즉시 바뀌면 "다음"을 눌렀을 때
 * 진행됐다는 느낌이 안 난다.
 */
object ProgressIndicator {
    enum class Style { FILL, EXPAND }
}

@Composable
fun StepIndicator(
    active: Int,
    count: Int,
    style: ProgressIndicator.Style = ProgressIndicator.Style.FILL,
    modifier: Modifier = Modifier,
    arrangement: Arrangement.Horizontal = Arrangement.Start,
) {
    val c = appColors()
    val duration = motionDuration(Motion.INDICATOR_MS)

    Row(modifier, horizontalArrangement = arrangement) {
        repeat(count) { i ->
            val filled = when (style) {
                ProgressIndicator.Style.FILL -> i <= active
                ProgressIndicator.Style.EXPAND -> i == active
            }
            val width by animateDpAsState(
                targetValue = when (style) {
                    ProgressIndicator.Style.FILL -> 18.dp
                    ProgressIndicator.Style.EXPAND -> if (filled) 18.dp else 6.dp
                },
                animationSpec = tween(duration),
                label = "indicatorWidth",
            )
            val color by animateColorAsState(
                targetValue = if (filled) c.accent else c.border,
                animationSpec = tween(duration),
                label = "indicatorColor",
            )
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .size(width = width, height = 3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}
