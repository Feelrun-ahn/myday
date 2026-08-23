package kr.myday.app.core.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * DESIGN_TOKENS.md 를 그대로 옮긴 값. 여기 없는 색을 화면에서 직접 쓰지 않는다.
 * Material3 ColorScheme 와 1:1로 맞지 않아 별도 CompositionLocal 로 둔다.
 */
@Immutable
data class AppColors(
    val bg: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val ink: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val inkQuaternary: Color,
    val hairline: Color,
    val border: Color,
    val accent: Color,
    val onAccent: Color,
    val linked: Color,
    val isDark: Boolean,
)

val LightColors = AppColors(
    bg = Color(0xFFFFFFFF),
    surface = Color(0xFFF7F7F5),
    surfaceAlt = Color(0xFFF4F4F1),
    ink = Color(0xFF111111),
    inkSecondary = Color(0xFF57574F),
    inkTertiary = Color(0xFF9A9A92),
    inkQuaternary = Color(0xFFB0B0A8),
    hairline = Color(0xFFF0F0EC),
    border = Color(0xFFE4E4DE),
    accent = Color(0xFF111111),
    onAccent = Color(0xFFFFFFFF),
    linked = Color(0xFF7BD88F),
    isDark = false,
)

val DarkColors = AppColors(
    bg = Color(0xFF0E0E10),
    surface = Color(0xFF181A1E),
    surfaceAlt = Color(0xFF1E2126),
    ink = Color(0xFFF2F3F6),
    inkSecondary = Color(0xFFF2F3F6).copy(alpha = .72f),
    inkTertiary = Color(0xFFF2F3F6).copy(alpha = .48f),
    inkQuaternary = Color(0xFFF2F3F6).copy(alpha = .32f),
    hairline = Color.White.copy(alpha = .07f),
    border = Color.White.copy(alpha = .12f),
    accent = Color(0xFFF2F3F6),
    onAccent = Color(0xFF0E0E10),
    linked = Color(0xFF7BD88F),
    isDark = true,
)

val LocalAppColors = staticCompositionLocalOf { LightColors }

/** 간격 스케일 — 이 값 밖의 숫자를 새로 만들지 않는다. */
object Space {
    val x3 = 3.dp
    val x5 = 5.dp
    val x7 = 7.dp
    val x9 = 9.dp
    val x11 = 11.dp
    val x13 = 13.dp
    val x16 = 16.dp
    val x18 = 18.dp
    val x22 = 22.dp

    /** 화면 좌우 패딩. 시간표 화면만 16. */
    val screen = 20.dp
    val screenTimetable = 16.dp
}

object Shapes {
    val card = RoundedCornerShape(17.dp)
    val row = RoundedCornerShape(14.dp)
    val button = RoundedCornerShape(13.dp)
    val input = RoundedCornerShape(14.dp)
    val cell = RoundedCornerShape(9.dp)
    val cellSmall = RoundedCornerShape(6.dp)
    val gradeChip = RoundedCornerShape(11.dp)
    val classChip = RoundedCornerShape(9.dp)
    val pill = RoundedCornerShape(50)
    val checkbox = RoundedCornerShape(6.dp)
    val squareButton = RoundedCornerShape(11.dp)
    val listRow = RoundedCornerShape(10.dp)
}

object Motion {
    const val SCREEN_MS = 260
    const val TAB_MS = 260
    const val ITEM_MS = 220
    const val ITEM_STAGGER_MS = 40
    /** 목록이 길어도 이 이상 기다리지 않는다 */
    const val ITEM_STAGGER_MAX_MS = 240
    const val PROGRESS_MS = 400
    const val INDICATOR_MS = 220
}

/** 터치 타겟 최소치 — 체크박스 시각 크기는 19dp 지만 영역은 48dp. */
val MinTouchTarget = 48.dp
