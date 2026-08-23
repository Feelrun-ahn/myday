package kr.myday.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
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
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import kr.myday.app.core.util.dayKo
import kr.myday.app.data.neis.shortSubject

/**
 * 시간표 외 위젯들.
 *
 * 크기별로 나눈 기준: 2×2 는 숫자 하나 또는 짧은 목록, 4×2 는 목록 + 보조 정보,
 * 4×1 은 한 줄 요약. 위젯마다 탭하면 해당 탭으로 딥링크한다.
 *
 * 데이터는 모두 로컬 캐시(Room + Firestore CACHE)에서만 읽는다.
 */

/* ─────────────────────── 4. 2×2 — 오늘 급식 ─────────────────────── */

class MealWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Single
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = loadWidgetSnapshot(context)
        provideContent { GlanceTheme { MealContent(context, data) } }
    }
}

@Composable
private fun MealContent(context: Context, data: WidgetSnapshot) {
    Column(
        GlanceModifier
            .fillMaxSize()
            .background(data.palette.bg)
            .cornerRadius(26.dp)
            .padding(horizontal = 16.dp, vertical = 15.dp)
            .clickable(openTab(context, "meal"))
    ) {
        Row(GlanceModifier.fillMaxWidth()) {
            Text(
                if (data.showingFutureDay) "${data.displayLabel} 점심" else "점심",
                style = TextStyle(color = data.palette.inkTertiary, fontSize = 11.sp, fontWeight = FontWeight.Medium),
            )
            Spacer(GlanceModifier.defaultWeight())
            data.kcal?.let {
                Text(it, style = TextStyle(color = data.palette.inkQuaternary, fontSize = 11.sp))
            }
        }
        Spacer(GlanceModifier.height(9.dp))

        if (data.menu.isEmpty()) {
            Text("급식 없음", style = TextStyle(color = data.palette.inkTertiary, fontSize = 13.sp))
            Spacer(GlanceModifier.height(4.dp))
            Text(
                nextSchoolDayText(data),
                style = TextStyle(color = data.palette.inkQuaternary, fontSize = 11.sp),
            )
        } else {
            data.menu.take(5).forEach { name ->
                Row(GlanceModifier.padding(bottom = 3.dp)) {
                    Text(
                        name,
                        maxLines = 1,
                        style = TextStyle(
                            color = if (name in data.allergenHits) data.palette.ink else data.palette.mealInk,
                            fontSize = 12.5.sp,
                            // 알레르기에 걸리는 메뉴는 굵게 — 위젯에는 경고 점을 그릴 수 없다
                            fontWeight = if (name in data.allergenHits) FontWeight.Bold else FontWeight.Normal,
                        ),
                    )
                }
            }
            if (data.menu.size > 5) {
                Text(
                    "+${data.menu.size - 5}",
                    style = TextStyle(color = data.palette.inkQuaternary, fontSize = 11.sp),
                )
            }
        }
    }
}

/* ──────────────── 5. 4×2 — 급식 상세 (알레르기 포함) ──────────────── */

class MealDetailWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Single
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = loadWidgetSnapshot(context)
        provideContent { GlanceTheme { MealDetailContent(context, data) } }
    }
}

@Composable
private fun MealDetailContent(context: Context, data: WidgetSnapshot) {
    Column(
        GlanceModifier
            .fillMaxSize()
            .background(data.palette.bg)
            .cornerRadius(26.dp)
            .padding(horizontal = 17.dp, vertical = 15.dp)
            .clickable(openTab(context, "meal"))
    ) {
        Row(GlanceModifier.fillMaxWidth()) {
            Text(
                "${data.date.monthValue}.${data.date.dayOfMonth} ${data.date.dayKo()} 점심",
                style = TextStyle(color = data.palette.inkTertiary, fontSize = 11.sp, fontWeight = FontWeight.Medium),
            )
            Spacer(GlanceModifier.defaultWeight())
            data.kcal?.let {
                Text(it, style = TextStyle(color = data.palette.inkQuaternary, fontSize = 11.sp))
            }
        }
        Spacer(GlanceModifier.height(9.dp))

        if (data.dishes.isEmpty()) {
            Text("급식이 없는 날이에요", style = TextStyle(color = data.palette.inkTertiary, fontSize = 13.sp))
            return@Column
        }

        // 두 열로 나눠 담는다. 한 열에 최대 5줄.
        val half = (data.dishes.size + 1) / 2
        Row(GlanceModifier.fillMaxWidth()) {
            MealColumn(data, data.dishes.take(half).map { it.name }, GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.width(13.dp))
            MealColumn(data, data.dishes.drop(half).map { it.name }, GlanceModifier.defaultWeight())
        }

        if (data.allergenHits.isNotEmpty()) {
            Spacer(GlanceModifier.height(7.dp))
            Text(
                "굵은 글씨는 내 알레르기 재료가 들어간 메뉴예요",
                style = TextStyle(color = data.palette.inkQuaternary, fontSize = 10.sp),
            )
        }
    }
}

@Composable
private fun MealColumn(data: WidgetSnapshot, names: List<String>, modifier: GlanceModifier) {
    Column(modifier) {
        names.take(5).forEach { name ->
            Text(
                name,
                maxLines = 1,
                style = TextStyle(
                    color = if (name in data.allergenHits) data.palette.ink else data.palette.mealInk,
                    fontSize = 12.sp,
                    fontWeight = if (name in data.allergenHits) FontWeight.Bold else FontWeight.Normal,
                ),
                modifier = GlanceModifier.padding(bottom = 3.dp),
            )
        }
    }
}

/* ─────────────────────── 6. 2×2 — 루틴 진행률 ─────────────────────── */

class RoutineWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Single
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = loadWidgetSnapshot(context)
        provideContent { GlanceTheme { RoutineContent(context, data) } }
    }
}

@Composable
private fun RoutineContent(context: Context, data: WidgetSnapshot) {
    Column(
        GlanceModifier
            .fillMaxSize()
            .background(data.palette.bg)
            .cornerRadius(26.dp)
            .padding(horizontal = 16.dp, vertical = 15.dp)
            .clickable(openTab(context, "routine"))
    ) {
        Text("오늘 루틴", style = TextStyle(color = data.palette.inkTertiary, fontSize = 11.sp, fontWeight = FontWeight.Medium))
        Spacer(GlanceModifier.height(9.dp))

        if (!data.signedIn) {
            Text("로그인하면\n루틴을 볼 수 있어요", style = TextStyle(color = data.palette.inkTertiary, fontSize = 13.sp))
            return@Column
        }
        if (data.routinesTotal == 0) {
            Text("루틴이 아직 없어요", style = TextStyle(color = data.palette.inkTertiary, fontSize = 13.sp))
            return@Column
        }

        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "${data.routinesDone}",
                style = TextStyle(color = data.palette.ink, fontSize = 32.sp, fontWeight = FontWeight.Bold),
            )
            Text(
                " / ${data.routinesTotal}",
                style = TextStyle(color = data.palette.inkTertiary, fontSize = 14.sp),
            )
        }
        Spacer(GlanceModifier.height(9.dp))

        // Glance 에는 진행 바가 없어서 칸을 나눠 그린다.
        // 항목이 많으면 칸이 실처럼 얇아지므로 8칸으로 압축해서 비율만 보여준다.
        val segments = data.routinesTotal.coerceAtMost(8)
        val filled = if (data.routinesTotal == 0) 0
        else (data.routinesDone * segments + data.routinesTotal - 1) / data.routinesTotal

        Row(GlanceModifier.fillMaxWidth().height(5.dp)) {
            repeat(segments) { index ->
                Box(
                    GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                        .cornerRadius(3.dp)
                        .background(if (index < filled) data.palette.ink else data.palette.hairline)
                ) {}
                if (index < segments - 1) Spacer(GlanceModifier.width(3.dp))
            }
        }
        Spacer(GlanceModifier.height(9.dp))

        data.routines.firstOrNull { !it.done }?.let { next ->
            Text(
                "다음 · ${next.title}",
                maxLines = 1,
                style = TextStyle(color = data.palette.inkSecondary, fontSize = 12.sp),
            )
        } ?: Text("다 했어요", style = TextStyle(color = data.palette.inkSecondary, fontSize = 12.sp))
    }
}

/* ─────────────────────── 7. 4×2 — 오늘 할 일 ─────────────────────── */

class TodoWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Single
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = loadWidgetSnapshot(context)
        provideContent { GlanceTheme { TodoContent(context, data) } }
    }
}

@Composable
private fun TodoContent(context: Context, data: WidgetSnapshot) {
    val items = data.todayTodos

    Column(
        GlanceModifier
            .fillMaxSize()
            .background(data.palette.bg)
            .cornerRadius(26.dp)
            .padding(horizontal = 17.dp, vertical = 15.dp)
            .clickable(openTab(context, "todo"))
    ) {
        Row(GlanceModifier.fillMaxWidth()) {
            Text("오늘 할 일", style = TextStyle(color = data.palette.inkTertiary, fontSize = 11.sp, fontWeight = FontWeight.Medium))
            Spacer(GlanceModifier.defaultWeight())
            if (items.isNotEmpty()) {
                Text(
                    "${items.count { !it.done }}개 남음",
                    style = TextStyle(color = data.palette.inkQuaternary, fontSize = 11.sp),
                )
            }
        }
        Spacer(GlanceModifier.height(9.dp))

        when {
            !data.signedIn -> Text(
                "로그인하면 할 일과 준비물이 여기 나와요",
                style = TextStyle(color = data.palette.inkTertiary, fontSize = 12.sp),
            )
            items.isEmpty() -> Text(
                "오늘 할 일이 없어요",
                style = TextStyle(color = data.palette.inkTertiary, fontSize = 12.sp),
            )
            else -> items.take(4).forEach { todo ->
                Row(
                    GlanceModifier.padding(bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        GlanceModifier
                            .width(5.dp)
                            .height(5.dp)
                            .cornerRadius(3.dp)
                            .background(if (todo.done) data.palette.hairline else data.palette.ink)
                    ) {}
                    Spacer(GlanceModifier.width(9.dp))
                    Text(
                        todo.title,
                        maxLines = 1,
                        style = TextStyle(
                            color = if (todo.done) data.palette.inkQuaternary else data.palette.ink,
                            fontSize = 12.5.sp,
                            textDecoration = if (todo.done) TextDecoration.LineThrough else TextDecoration.None,
                        ),
                    )
                }
            }
        }
    }
}

/* ────────────────── 8. 4×1 — 한 줄 요약 (얇은 위젯) ────────────────── */

class SummaryWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Single
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = loadWidgetSnapshot(context)
        provideContent { GlanceTheme { SummaryContent(context, data) } }
    }
}

@Composable
private fun SummaryContent(context: Context, data: WidgetSnapshot) {
    val next = data.nextLesson()

    Box(
        GlanceModifier
            .fillMaxSize()
            .background(data.palette.bg)
            .cornerRadius(26.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .clickable(openTab(context, "today"))
    ) {
        Row(
            GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 왼쪽 — 다음 수업
            if (next != null) {
                SubjectBar(data.palette, next.subject, height = 20.dp, width = 3.dp)
                Spacer(GlanceModifier.width(9.dp))
                Column {
                    if (data.showingFutureDay) {
                        Text(
                            data.displayLabel,
                            style = TextStyle(color = data.palette.inkQuaternary, fontSize = 9.sp),
                        )
                        Spacer(GlanceModifier.height(1.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            shortSubject(next.subject),
                            style = TextStyle(color = data.palette.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        )
                        Spacer(GlanceModifier.width(6.dp))
                        Text(
                            data.times.label(next.period),
                            style = TextStyle(color = data.palette.inkTertiary, fontSize = 11.sp),
                        )
                    }
                }
            } else {
                Text(
                    "수업 없음",
                    style = TextStyle(color = data.palette.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                )
            }

            // 가운데를 비워 좌우가 양 끝에 붙게 한다.
            // 왼쪽에만 몰려 있으면 4×1 위젯이 반쯤 빈 것처럼 보인다.
            Spacer(GlanceModifier.defaultWeight())

            // 오른쪽 — 급한 순서대로 하나만
            when {
                data.unreadNotices > 0 -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(data.palette.notice, 6.dp)
                    Spacer(GlanceModifier.width(6.dp))
                    Text(
                        "안내 ${data.unreadNotices}",
                        style = TextStyle(color = data.palette.ink, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    )
                }

                data.routinesTotal > 0 && data.routinesDone < data.routinesTotal -> Text(
                    "루틴 ${data.routinesDone}/${data.routinesTotal}",
                    style = TextStyle(color = data.palette.inkSecondary, fontSize = 12.sp),
                )

                data.menu.isNotEmpty() -> Text(
                    data.menu.first(),
                    maxLines = 1,
                    style = TextStyle(color = data.palette.inkSecondary, fontSize = 12.sp),
                )

                else -> Text(
                    "${data.date.monthValue}.${data.date.dayOfMonth} ${data.date.dayKo()}",
                    style = TextStyle(color = data.palette.inkQuaternary, fontSize = 11.sp),
                )
            }
        }
    }
}

/* ─────────────────────────── Receivers ─────────────────────────── */

class MealWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MealWidget()
}

class MealDetailWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MealDetailWidget()
}

class RoutineWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RoutineWidget()
}

class TodoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodoWidget()
}

class SummaryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SummaryWidget()
}
