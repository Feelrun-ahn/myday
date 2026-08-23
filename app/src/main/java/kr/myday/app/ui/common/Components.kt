package kr.myday.app.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.MinTouchTarget
import kr.myday.app.core.design.LocalReducedMotion
import kr.myday.app.core.design.Motion
import kr.myday.app.core.design.motionDuration
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.core.design.subjectColor
import kr.myday.app.core.design.tagBackground

/** 과목 색 막대. 혼합 없이 원색 (DESIGN_TOKENS.md). */
@Composable
fun SubjectBar(
    subject: String,
    width: Dp = 3.dp,
    height: Dp = 17.dp,
    radius: Dp = 1.5.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .size(width, height)
            .clip(RoundedCornerShape(radius))
            .background(subjectColor(subject))
    )
}

@Composable
fun PillTag(
    text: String,
    background: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    horizontal: Dp = 8.dp,
    vertical: Dp = 3.dp,
) {
    Text(
        text = text,
        style = AppType.label,
        color = contentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(Shapes.pill)
            .background(background)
            .padding(horizontal = horizontal, vertical = vertical),
    )
}

/** 과목색 34% 혼합 배경의 과목 태그. */
@Composable
fun SubjectTag(subject: String, modifier: Modifier = Modifier) {
    val c = appColors()
    PillTag(
        text = subject,
        background = tagBackground(c.bg, subject),
        contentColor = c.ink,
        modifier = modifier,
    )
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(text, style = AppType.sectionHeader, color = appColors().inkQuaternary, modifier = modifier)
}

/** 카드 — surface + 라운딩 17. outlined 는 1.5dp hairline 외곽선. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    outlined: Boolean = false,
    horizontalPadding: Dp = 15.dp,
    verticalPadding: Dp = Space.x13,
    content: @Composable () -> Unit,
) {
    val c = appColors()
    Box(
        modifier
            .clip(Shapes.card)
            .then(
                if (outlined) Modifier.border(1.5.dp, c.hairline, Shapes.card)
                else Modifier.background(c.surface)
            )
            .padding(horizontal = horizontalPadding, vertical = verticalPadding)
    ) { content() }
}

/** 체크박스 — 시각 19dp, 터치 48dp, 채움 스케일 0.8 → 1 스프링. */
@Composable
fun AppCheckbox(
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = appColors()
    val reduced = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.8f,
        animationSpec = if (reduced) tween(0) else spring(dampingRatio = 0.55f, stiffness = 380f),
        label = "checkboxScale",
    )
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(MinTouchTarget)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onToggle,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(19.dp)
                .graphicsLayer {
                    if (checked) {
                        scaleX = scale
                        scaleY = scale
                    }
                }
                .clip(Shapes.checkbox)
                .then(
                    if (checked) Modifier.background(c.accent)
                    else Modifier.border(1.5.dp, Color(0xFFD8D8D2), Shapes.checkbox)
                )
                .drawBehind {
                    if (!checked) return@drawBehind
                    val w = size.width
                    val stroke = 2.dp.toPx()
                    drawLine(
                        color = c.onAccent,
                        start = Offset(w * 0.28f, w * 0.52f),
                        end = Offset(w * 0.44f, w * 0.68f),
                        strokeWidth = stroke,
                    )
                    drawLine(
                        color = c.onAccent,
                        start = Offset(w * 0.44f, w * 0.68f),
                        end = Offset(w * 0.73f, w * 0.34f),
                        strokeWidth = stroke,
                    )
                }
        )
    }
}

/** 리스트 진입 스태거 — 항목별 40ms, 각 220ms, translateY 10dp → 0 + 페이드. */
@Composable
fun StaggeredItem(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // LazyColumn 이 항목을 재활용하면 remember 가 초기화돼 스크롤할 때마다
    // 애니메이션이 다시 돈다. 한 번 보여준 항목은 다시 재생하지 않는다.
    var visible by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    // 목록이 길면 마지막 항목이 몇 초씩 기다리게 된다. 상한을 둔다.
    val reduced = LocalReducedMotion.current
    val delay = if (reduced) 0
    else (index * Motion.ITEM_STAGGER_MS).coerceAtMost(Motion.ITEM_STAGGER_MAX_MS)

    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(
            durationMillis = motionDuration(Motion.ITEM_MS),
            delayMillis = delay,
        ),
        label = "stagger",
    )
    Box(
        modifier.graphicsLayer {
            alpha = progress
            translationY = (1f - progress) * 10.dp.toPx()
        }
    ) { content() }
}

@Composable
fun EmptyState(
    title: String,
    description: String? = null,
    modifier: Modifier = Modifier,
) {
    val c = appColors()
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.x9),
        ) {
            Text(title, style = AppType.signInTitle, color = c.ink)
            if (description != null) {
                Text(description, style = AppType.body, color = c.inkTertiary)
            }
        }
    }
}

/** 세그먼트 / 필터 칩 줄. 활성 accent, 비활성 surfaceAlt. */
@Composable
fun ChipRow(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = appColors()
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Space.x7)) {
        items.forEachIndexed { i, label ->
            val active = i == selectedIndex
            Text(
                label,
                style = AppType.captionMedium,
                color = if (active) c.onAccent else c.inkSecondary,
                modifier = Modifier
                    .clip(Shapes.pill)
                    .background(if (active) c.accent else c.surfaceAlt)
                    .clickable { onSelect(i) }
                    .padding(horizontal = Space.x13, vertical = Space.x7),
            )
        }
    }
}

/** [주간 | 월간] 같은 2분할 세그먼트. 배경 surfaceAlt, 패딩 3, 활성 칩 배경 bg. */
@Composable
fun SegmentedControl(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = appColors()
    Row(
        modifier
            .clip(Shapes.pill)
            .background(c.surfaceAlt)
            .padding(Space.x3),
        horizontalArrangement = Arrangement.spacedBy(Space.x3),
    ) {
        items.forEachIndexed { i, label ->
            val active = i == selectedIndex
            Text(
                label,
                style = AppType.captionBold,
                color = if (active) c.ink else c.inkTertiary,
                modifier = Modifier
                    .clip(Shapes.pill)
                    .background(if (active) c.bg else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(horizontal = Space.x13, vertical = 6.dp),
            )
        }
    }
}

/** 하단 고정 CTA. 미충족 시 불투명도 0.35. */
@Composable
fun PrimaryButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = appColors()
    Box(
        modifier
            .clip(Shapes.button)
            .background(c.accent.copy(alpha = if (enabled) 1f else 0.35f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = AppType.cardTitle,
            color = c.onAccent,
            modifier = Modifier.padding(vertical = 14.dp),
        )
    }
}
