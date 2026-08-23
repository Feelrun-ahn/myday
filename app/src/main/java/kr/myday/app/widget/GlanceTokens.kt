package kr.myday.app.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.glance.unit.ColorProvider
import kr.myday.app.core.design.DarkColors
import kr.myday.app.core.design.LightColors
import kr.myday.app.core.design.subjectColor

/**
 * 위젯 색.
 *
 * **Glance 는 ColorProvider 인터페이스를 직접 구현한 걸 못 받는다.**
 * 내부에서 FixedColorProvider / ResourceColorProvider / DayNightColorProvider 만
 * 분기해서 처리하고, 그 밖의 구현이 오면 그냥 그리지 않는다.
 * (위젯이 통째로 안 보이던 원인이 이거였다.)
 *
 * 그래서 라이트/다크를 위젯을 그리기 전에 Context 로 미리 판정하고,
 * 여기서는 `ColorProvider(color)` 즉 FixedColorProvider 만 만든다.
 * 불투명도도 이 시점에 이미 반영된다.
 */
data class WidgetPalette(
    val isDark: Boolean,
    val opacity: Int,
) {
    private val base = if (isDark) DarkColors else LightColors
    private val alpha: Float get() = opacity.coerceIn(0, 100) / 100f

    val bg: ColorProvider get() = ColorProvider(base.bg.copy(alpha = alpha))

    /** 배경이 투명해도 글씨가 읽히도록 카드는 최소한 채운다. */
    val card: ColorProvider get() = ColorProvider(base.surface.copy(alpha = alpha.coerceAtLeast(0.45f)))

    val ink: ColorProvider get() = ColorProvider(base.ink)
    val inkSecondary: ColorProvider get() = ColorProvider(base.inkSecondary)
    val inkTertiary: ColorProvider get() = ColorProvider(base.inkTertiary)
    val inkQuaternary: ColorProvider get() = ColorProvider(base.inkQuaternary)
    val hairline: ColorProvider get() = ColorProvider(base.hairline)

    /** 급식 메뉴 글씨 */
    val mealInk: ColorProvider
        get() = ColorProvider(if (isDark) base.inkSecondary else Color(0xFF3A3A34))

    /** 안 읽은 안내 표시 */
    val notice: ColorProvider get() = ColorProvider(Color(0xFFFF9E80))

    fun subject(subject: String): ColorProvider = ColorProvider(subjectColor(subject))

    /** 시간표 셀 — 배경과 26% 혼합 */
    fun cell(subject: String): ColorProvider = ColorProvider(
        Color(ColorUtils.blendARGB(base.bg.toArgb(), subjectColor(subject).toArgb(), 0.26f))
    )

    companion object {
        fun of(context: Context, opacity: Int): WidgetPalette {
            val mode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            return WidgetPalette(
                isDark = mode == Configuration.UI_MODE_NIGHT_YES,
                opacity = opacity,
            )
        }
    }
}
