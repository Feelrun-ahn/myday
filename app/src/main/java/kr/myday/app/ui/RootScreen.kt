package kr.myday.app.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Motion
import kr.myday.app.core.design.motionDuration
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.appColors
import kr.myday.app.ui.meal.MealScreen
import kr.myday.app.ui.shared.SharedScreen
import kr.myday.app.ui.timetable.TimetableScreen
import kr.myday.app.ui.today.TodayScreen
import kr.myday.app.ui.todo.TodoScreen
import kotlin.math.absoluteValue

/**
 * 하단 탭.
 *
 * 루틴을 빼고 공유를 넣었다. 루틴은 아침에 한 번 보는 것이라 탭을 하나 차지할
 * 만큼 자주 오가지 않는다. 할 일 안의 필터로 옮기고, 진행률은 홈 카드로 보여준다.
 */
enum class Tab(val label: String) {
    TODAY("오늘"),
    TIMETABLE("시간표"),
    MEAL("급식"),
    TODO("할 일"),
    SHARED("공유"),
}

/**
 * 하단 탭 5개 — HorizontalPager + 직접 만든 NavigationBar.
 * 갤럭시 사진앱처럼 좌우 스와이프로도 넘어간다 (README §3).
 */
@Composable
fun RootScreen(
    initialTab: Tab = Tab.TODAY,
    onOpenSettings: () -> Unit,
    onSignIn: () -> Unit,
    onOpenDday: () -> Unit,
    onOpenScan: () -> Unit,
    /** 링크나 QR 로 들어온 초대 코드. 화면이 뜨면 입력창에 미리 채운다. */
    pendingRoomCode: String? = null,
    pendingGuardianCode: String? = null,
    onInviteConsumed: () -> Unit = {},
) {
    val c = appColors()
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = initialTab.ordinal) { Tab.entries.size }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
        ) { page ->
            // 탭 전환 — 좌우 슬라이드 12dp + 페이드
            val offset = (pagerState.currentPage - page + pagerState.currentPageOffsetFraction)
            val density = LocalDensity.current
            Box(
                Modifier.graphicsLayer {
                    alpha = (1f - offset.absoluteValue.coerceIn(0f, 1f))
                    translationX = with(density) { (-offset * 12.dp.toPx()) }
                }
            ) {
                when (Tab.entries[page]) {
                    Tab.TODAY -> TodayScreen(
                        onOpenSettings = onOpenSettings,
                        onOpenSupplies = { scope.launch { pagerState.animateScrollToPage(Tab.TODO.ordinal) } },
                        onOpenDday = onOpenDday,
                    )
                    Tab.TIMETABLE -> TimetableScreen(
                        onOpenScan = onOpenScan,
                        onOpenShared = { scope.launch { pagerState.animateScrollToPage(Tab.SHARED.ordinal) } },
                    )
                    Tab.MEAL -> MealScreen()
                    Tab.TODO -> TodoScreen(onSignIn = onSignIn)
                    Tab.SHARED -> SharedScreen(
                        onSignIn = onSignIn,
                        pendingCode = pendingRoomCode,
                        onCodeConsumed = onInviteConsumed,
                    )
                }
            }
        }

        BottomTabs(
            selected = pagerState.currentPage,
            onSelect = { scope.launch { pagerState.animateScrollToPage(it) } },
        )
    }
}

@Composable
private fun BottomTabs(selected: Int, onSelect: (Int) -> Unit) {
    val c = appColors()
    Column {
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(c.hairline)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .background(c.bg)
                .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            Tab.entries.forEachIndexed { index, tab ->
                val active = index == selected
                Column(
                    Modifier
                        .weight(1f)
                        .clip(Shapes.listRow)
                        .clickable { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // 탭 인디케이터 — 상단 2dp 라인
                    val indicatorWidth by animateDpAsState(
                        targetValue = if (active) 22.dp else 0.dp,
                        animationSpec = tween(motionDuration(Motion.INDICATOR_MS)),
                        label = "tabIndicator",
                    )
                    Box(
                        Modifier
                            .width(indicatorWidth)
                            .height(2.dp)
                            .background(c.ink)
                    )
                    Text(
                        tab.label,
                        style = AppType.label,
                        color = if (active) c.ink else c.inkTertiary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp, bottom = 10.dp),
                    )
                }
            }
        }
    }
}
