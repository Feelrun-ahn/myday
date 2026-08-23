package kr.myday.app.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kr.myday.app.R
import kr.myday.app.core.design.LocalReducedMotion
import kr.myday.app.core.design.appColors

/**
 * 시작 화면.
 *
 * 로고 글자 네 개(마·이·데·이)를 따로 잘라 두고 순서대로 들여보낸다.
 * 앱 전체가 쓰는 등장 모션(220ms, 40ms 간격, 아래에서 위로 + 페이드)과 같은 언어라
 * 시작 화면에서 홈으로 넘어가는 흐름이 끊기지 않는다.
 *
 * 시스템 스플래시(런처 아이콘 확대)가 끝나는 지점에서 이어받는다.
 */
private const val GLYPH_MS = 260
private const val GLYPH_GAP_MS = 90
private const val HOLD_MS = 420L

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val c = appColors()
    val reduced = LocalReducedMotion.current

    val glyphs = if (c.isDark) {
        listOf(
            R.drawable.glyph_dark_1, R.drawable.glyph_dark_2,
            R.drawable.glyph_dark_3, R.drawable.glyph_dark_4,
        )
    } else {
        listOf(
            R.drawable.glyph_light_1, R.drawable.glyph_light_2,
            R.drawable.glyph_light_3, R.drawable.glyph_light_4,
        )
    }

    // 글자마다 0 → 1 로 오르는 진행값. 이걸로 알파와 위치를 함께 만든다.
    val progress = remember { List(4) { Animatable(if (reduced) 1f else 0f) } }

    LaunchedEffect(Unit) {
        if (!reduced) {
            progress.forEachIndexed { index, anim ->
                launch {
                    delay(index * GLYPH_GAP_MS.toLong())
                    anim.animateTo(1f, tween(GLYPH_MS, easing = FastOutSlowInEasing))
                }
            }
            delay(3 * GLYPH_GAP_MS + GLYPH_MS + HOLD_MS)
        } else {
            delay(200)
        }
        onFinished()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(c.bg),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            GlyphRow(glyphs[0], glyphs[1], progress[0], progress[1])
            Spacer(Modifier.height(14.dp))
            GlyphRow(glyphs[2], glyphs[3], progress[2], progress[3])
        }
    }
}

@Composable
private fun GlyphRow(
    leftRes: Int,
    rightRes: Int,
    leftProgress: Animatable<Float, *>,
    rightProgress: Animatable<Float, *>,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Glyph(leftRes, leftProgress)
        Spacer(Modifier.width(7.dp))
        Glyph(rightRes, rightProgress)
    }
}

@Composable
private fun Glyph(res: Int, progress: Animatable<Float, *>) {
    val p = progress.value
    Image(
        painter = painterResource(res),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .height(56.dp)
            .graphicsLayer {
                alpha = p
                // 아래에서 살짝 올라오면서 자리를 잡는다
                translationY = (1f - p) * 14.dp.toPx()
                // 0.94 에서 1 로. 너무 크게 잡으면 글자가 튀어 보인다.
                val s = 0.94f + 0.06f * p
                scaleX = s
                scaleY = s
            },
    )
}
