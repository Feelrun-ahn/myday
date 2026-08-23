package kr.myday.app.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    companion object {
        fun from(raw: String?) = when (raw) {
            "light" -> LIGHT
            "dark" -> DARK
            else -> SYSTEM
        }
    }
}

@Composable
fun MyDayTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (dark) DarkColors else LightColors

    // Material3 는 리플·바텀시트 같은 곳에서만 쓰인다. 실제 색은 LocalAppColors.
    val m3 = if (dark) {
        darkColorScheme(
            background = colors.bg, surface = colors.surface,
            onBackground = colors.ink, onSurface = colors.ink,
            primary = colors.accent, onPrimary = colors.onAccent,
        )
    } else {
        lightColorScheme(
            background = colors.bg, surface = colors.surface,
            onBackground = colors.ink, onSurface = colors.ink,
            primary = colors.accent, onPrimary = colors.onAccent,
        )
    }

    CompositionLocalProvider(
        LocalAppColors provides colors,
        LocalReducedMotion provides rememberReducedMotion(),
        LocalTextStyle provides AppType.body.copy(color = colors.ink),
    ) {
        MaterialTheme(colorScheme = m3, content = content)
    }
}

/** 화면에서 `val c = appColors()` 로 짧게 쓴다. */
@Composable
fun appColors(): AppColors = LocalAppColors.current
