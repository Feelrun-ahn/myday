package kr.myday.app.core.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Pretendard Variable (SIL OFL). res/font 에 정적 웨이트 4종을 넣는다.
 * 폰트 리소스가 없으면 시스템 산세리프로 떨어진다.
 */
/**
 * res/font 에 Pretendard 정적 웨이트 4종을 넣으면 아래 주석을 풀고 교체한다.
 * 파일이 없는 상태로 R.font.xxx 를 참조하면 컴파일 자체가 실패하므로
 * 지금은 시스템 산세리프를 쓴다.
 *
 * val Pretendard: FontFamily = FontFamily(
 *     Font(R.font.pretendard_regular, FontWeight.Normal),
 *     Font(R.font.pretendard_medium, FontWeight.Medium),
 *     Font(R.font.pretendard_semibold, FontWeight.SemiBold),
 *     Font(R.font.pretendard_bold, FontWeight.Bold),
 * )
 */
val Pretendard: FontFamily = FontFamily.SansSerif

private fun t(
    size: Double,
    weight: FontWeight = FontWeight.Normal,
    tracking: Double = 0.0,
    lineHeightMul: Double = 1.4,
) = TextStyle(
    fontFamily = Pretendard,
    fontSize = size.sp,
    fontWeight = weight,
    letterSpacing = tracking.em,
    lineHeight = (size * lineHeightMul).sp,
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    ),
)

@Immutable
object AppType {
    val onboardingTitle = t(26.0, FontWeight.Bold, -0.03, 1.3)
    val homeTitle = t(27.0, FontWeight.Bold, -0.03, 1.3)
    val screenTitle = t(23.0, FontWeight.Bold, -0.03, 1.3)
    val signInTitle = t(20.0, FontWeight.Bold, -0.02, 1.4)
    val subjectHome = t(16.0, FontWeight.SemiBold, -0.01)
    val cardTitle = t(15.0, FontWeight.SemiBold, -0.01)
    val listTitle = t(15.0, FontWeight.Medium)
    val body = t(14.0, FontWeight.Normal, 0.0, 1.6)
    val secondary = t(13.0, FontWeight.Normal)
    val secondaryMedium = t(13.0, FontWeight.Medium)
    val secondaryStrong = t(13.5, FontWeight.Normal)
    val caption = t(12.0, FontWeight.Normal)
    val captionMedium = t(12.0, FontWeight.Medium)
    val captionBold = t(12.0, FontWeight.SemiBold)
    val mealMenu = t(12.5, FontWeight.Normal, 0.0, 1.55)
    val mealChip = t(11.5, FontWeight.Normal)
    val label = t(11.0, FontWeight.SemiBold)
    val labelSmall = t(10.0, FontWeight.Medium)
    val sectionHeader = t(12.0, FontWeight.SemiBold, 0.06)
    val widgetSubject = t(28.0, FontWeight.Bold, -0.03, 1.2)
}
