package kr.myday.app.core.design

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * 접근성 — 시스템에서 애니메이션을 끈 사용자에게는 모든 전환을 즉시로 한다
 * (DESIGN_TOKENS.md §모션).
 */
val LocalReducedMotion: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

/** 애니메이션이 꺼져 있으면 0ms 로 접는다. */
@Composable
fun motionDuration(base: Int): Int = if (LocalReducedMotion.current) 0 else base
