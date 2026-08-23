package kr.myday.app.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.core.design.subjectColor

/**
 * 앱 설명 페이지 (온보딩 1단계).
 *
 * 학교를 고르라고 하기 전에 이 앱이 뭘 해주는지 세 장으로 보여준다.
 * 권한 요청도, 계정 요구도 없이 넘어갈 수 있어야 한다 — 아동 대상 앱에서
 * 첫 화면부터 로그인을 요구하면 대부분 거기서 이탈한다.
 */
/**
 * 앱 설명 3장 (온보딩 1단계).
 *
 * 워드마크와 진행 표시는 OnboardingScreen 이 그린다 — 여기서 따로 그리면
 * 다음 단계로 넘어갈 때 위쪽이 통째로 바뀌어 화면이 튄다.
 */
@Composable
fun IntroPages(
    pagerState: PagerState,
    modifier: Modifier = Modifier,
) {
    HorizontalPager(state = pagerState, modifier = modifier.fillMaxSize()) { page ->
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
        ) {
            when (page) {
                0 -> PageOne()
                1 -> PageTwo()
                else -> PageThree()
            }
        }
    }
}

@Composable
private fun PageOne() {
    val c = appColors()
    // 홈 화면 교시 행을 그대로 축소해서 보여준다
    Column {
        listOf("국어" to "09:00", "수학" to "09:55", "과학" to "10:50").forEachIndexed { i, (subject, time) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = Space.x7)
                    .clip(Shapes.row)
                    .background(if (i == 1) c.accent else c.surface)
                    .padding(horizontal = Space.x13, vertical = Space.x11),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(3.dp, 17.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(subjectColor(subject))
                )
                Spacer(Modifier.width(Space.x9))
                Text(
                    time,
                    style = AppType.captionMedium,
                    color = if (i == 1) c.onAccent.copy(alpha = .6f) else c.inkTertiary,
                    modifier = Modifier.width(38.dp),
                )
                Text(
                    subject,
                    style = AppType.subjectHome,
                    color = if (i == 1) c.onAccent else c.ink,
                )
            }
        }
        Spacer(Modifier.height(Space.x18))
        Text("아침에 한 번,\n오늘 전체를", style = AppType.onboardingTitle, color = c.ink)
        Spacer(Modifier.height(Space.x9))
        Text(
            "다음 수업 하나가 아니라 오늘 시간표·급식·준비물을 한 화면에 담았어요. " +
                "등교 전에 한 번만 열면 됩니다.",
            style = AppType.body,
            color = c.inkTertiary,
        )
    }
}

@Composable
private fun PageTwo() {
    val c = appColors()
    Column {
        // 위젯 크기 비유
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x9)) {
            WidgetChip("다음 수업", "2×2", Modifier.weight(1f))
            WidgetChip("오늘 전체", "4×2", Modifier.weight(1.6f))
        }
        Spacer(Modifier.height(Space.x9))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x9)) {
            WidgetChip("급식", "2×2", Modifier.weight(1f))
            WidgetChip("루틴", "2×2", Modifier.weight(1f))
            WidgetChip("주간", "4×4", Modifier.weight(1f))
        }
        Spacer(Modifier.height(Space.x18))
        Text("앱을 안 열어도\n홈 화면에서", style = AppType.onboardingTitle, color = c.ink)
        Spacer(Modifier.height(Space.x9))
        Text(
            "위젯 여덟 가지를 크기별로 준비했어요. 원하는 걸 홈 화면에 올려두면 " +
                "잠금화면을 풀자마자 보입니다.",
            style = AppType.body,
            color = c.inkTertiary,
        )
    }
}

@Composable
private fun WidgetChip(label: String, size: String, modifier: Modifier) {
    val c = appColors()
    Column(
        modifier
            .clip(Shapes.card)
            .border(1.5.dp, c.hairline, Shapes.card)
            .padding(horizontal = Space.x11, vertical = Space.x13),
    ) {
        Text(label, style = AppType.captionBold, color = c.ink)
        Spacer(Modifier.height(2.dp))
        Text(size, style = AppType.labelSmall, color = c.inkQuaternary)
    }
}

@Composable
private fun PageThree() {
    val c = appColors()
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(Shapes.pill)
                    .background(c.linked)
            )
            Spacer(Modifier.width(Space.x9))
            Text("계정 없이 바로 시작", style = AppType.cardTitle, color = c.ink)
        }
        Spacer(Modifier.height(Space.x18))
        Text("학교·학년·반은\n이 휴대폰에만", style = AppType.onboardingTitle, color = c.ink)
        Spacer(Modifier.height(Space.x9))
        Text(
            "시간표와 급식은 로그인 없이 씁니다. 학교·학년·반은 서버로 보내지 않고 " +
                "휴대폰 안에만 저장돼요.\n\n할 일과 루틴을 기기 간에 이어 쓰고 싶을 때만 " +
                "나중에 로그인하면 됩니다.",
            style = AppType.body,
            color = c.inkTertiary,
        )
    }
}



