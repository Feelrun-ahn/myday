package kr.myday.app.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import kr.myday.app.data.neis.shortSubject
import kr.myday.app.domain.model.Lesson

/**
 * 위젯 공통 조각.
 *
 * 앱 화면과 같은 언어를 쓴다 — 과목 색 막대, 26% 혼합 셀, 라운딩 카드.
 * 글씨만 나열하면 홈 화면에서 그냥 메모장처럼 보인다.
 */

/** 위젯 바깥 껍데기. 불투명도와 라운딩을 한 곳에서 처리한다. */
@Composable
fun WidgetShell(
    palette: WidgetPalette,
    modifier: GlanceModifier = GlanceModifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(palette.bg)
            .cornerRadius(26.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) { content() }
}

/** 위젯 상단 라벨 줄. 왼쪽 제목, 오른쪽 보조 정보. */
@Composable
fun WidgetHeader(
    palette: WidgetPalette,
    title: String,
    trailing: String? = null,
    showNoticeDot: Boolean = false,
) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = TextStyle(color = palette.inkTertiary, fontSize = 11.sp, fontWeight = FontWeight.Medium),
        )
        if (showNoticeDot) {
            Spacer(GlanceModifier.width(5.dp))
            Dot(palette.notice, 5.dp)
        }
        Spacer(GlanceModifier.defaultWeight())
        trailing?.let {
            Text(it, style = TextStyle(color = palette.inkQuaternary, fontSize = 11.sp))
        }
    }
}

@Composable
fun Dot(color: androidx.glance.unit.ColorProvider, size: androidx.compose.ui.unit.Dp = 5.dp) {
    Box(
        GlanceModifier
            .width(size)
            .height(size)
            .cornerRadius(size / 2)
            .background(color)
    ) {}
}

/** 과목 색 막대 — 앱의 SubjectBar 와 같은 역할. */
@Composable
fun SubjectBar(
    palette: WidgetPalette,
    subject: String,
    height: androidx.compose.ui.unit.Dp = 16.dp,
    width: androidx.compose.ui.unit.Dp = 3.dp,
) {
    Box(
        GlanceModifier
            .width(width)
            .height(height)
            .cornerRadius(width / 2)
            .background(palette.subject(subject))
    ) {}
}

/** 교시 한 줄 — 색 막대 + 시각 + 과목명. */
@Composable
fun LessonRow(
    palette: WidgetPalette,
    lesson: Lesson,
    timeLabel: String,
    dimmed: Boolean = false,
    compact: Boolean = false,
) {
    Row(
        GlanceModifier.fillMaxWidth().padding(bottom = if (compact) 4.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SubjectBar(palette, lesson.subject, height = if (compact) 12.dp else 15.dp)
        Spacer(GlanceModifier.width(8.dp))
        // "09:00" 이 두 줄로 접히지 않도록 넉넉히 잡는다
        Text(
            timeLabel,
            maxLines = 1,
            style = TextStyle(color = palette.inkQuaternary, fontSize = if (compact) 10.sp else 11.sp),
            modifier = GlanceModifier.width(if (compact) 36.dp else 42.dp),
        )
        Text(
            shortSubject(lesson.subject, 5),
            maxLines = 1,
            style = TextStyle(
                color = if (dimmed) palette.inkQuaternary else palette.ink,
                fontSize = if (compact) 12.sp else 13.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
    }
}

/** 과목 색이 26% 섞인 시간표 셀. 주간 위젯에서 쓴다. */
@Composable
fun SubjectCell(
    palette: WidgetPalette,
    lesson: Lesson?,
    modifier: GlanceModifier,
) {
    if (lesson == null) {
        Box(modifier) {}
        return
    }
    Box(
        modifier
            .cornerRadius(7.dp)
            .background(palette.cell(lesson.subject)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            shortSubject(lesson.subject, 3),
            maxLines = 1,
            style = TextStyle(color = palette.ink, fontSize = 10.sp, fontWeight = FontWeight.Medium),
        )
    }
}

/** 안이 빈 카드. 배경이 투명해도 내용이 읽히도록 살짝 채운다. */
@Composable
fun WidgetCard(
    palette: WidgetPalette,
    modifier: GlanceModifier = GlanceModifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier
            .cornerRadius(16.dp)
            .background(palette.card)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) { content() }
}

/** 세로 구분선. */
@Composable
fun VerticalHairline(palette: WidgetPalette) {
    Box(GlanceModifier.width(1.dp).fillMaxHeight().background(palette.hairline)) {}
}
