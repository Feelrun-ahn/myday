package kr.myday.app.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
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
import kr.myday.app.core.util.DAY_KO
import kr.myday.app.core.util.dayKo
import kr.myday.app.data.neis.shortSubject
import java.time.LocalDate

internal fun openTab(context: Context, tab: String) = actionStartActivity(
    Intent(Intent.ACTION_VIEW, Uri.parse("myday://tab/$tab")).setPackage(context.packageName)
)

/**
 * 위젯 9종을 한 번에 다시 그리고, 워치에도 같은 스냅샷을 밀어준다.
 * 하나가 실패해도 나머지는 갱신된다.
 */
suspend fun updateAllWidgets(context: Context) {
    listOf(
        NextClassWidget(), TodayWidget(), WeekWidget(),
        MealWidget(), MealDetailWidget(), RoutineWidget(), TodoWidget(), SummaryWidget(),
        NoticeWidget(),
    ).forEach { widget ->
        runCatching { widget.updateAll(context) }
    }

    runCatching {
        val entry = dagger.hilt.android.EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java,
        )
        entry.wearSync().publish(loadWidgetSnapshot(context))
    }
}

internal fun nextSchoolDayText(data: WidgetSnapshot): String {
    val d = data.nextSchoolDay ?: return "다음 등교일을 아직 몰라요"
    return "다음 등교일 ${d.monthValue}월 ${d.dayOfMonth}일 ${d.dayKo()}요일"
}

/* ─────────────────────── 1. 2×2 — 다음 수업 ─────────────────────── */

class NextClassWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = loadWidgetSnapshot(context)
        provideContent { GlanceTheme { NextClassContent(context, data) } }
    }
}

@Composable
private fun NextClassContent(context: Context, data: WidgetSnapshot) {
    val next = data.nextLesson()

    Box(
        GlanceModifier
            .fillMaxSize()
            .background(data.palette.bg)
            .cornerRadius(26.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .clickable(openTab(context, "today"))
    ) {
        Column(GlanceModifier.fillMaxSize()) {
            WidgetHeader(
                palette = data.palette,
                title = if (data.showingFutureDay) data.displayLabel else "다음 수업",
                trailing = next?.let { "${it.period}교시" },
                showNoticeDot = data.unreadNotices > 0,
            )
            Spacer(GlanceModifier.height(10.dp))

            if (next == null) {
                Text(
                    "수업 없음",
                    style = TextStyle(color = data.palette.ink, fontSize = 19.sp, fontWeight = FontWeight.Bold),
                )
                Spacer(GlanceModifier.height(5.dp))
                Text(
                    nextSchoolDayText(data),
                    style = TextStyle(color = data.palette.inkSecondary, fontSize = 12.sp),
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SubjectBar(data.palette, next.subject, height = 28.dp, width = 4.dp)
                    Spacer(GlanceModifier.width(10.dp))
                    Text(
                        shortSubject(next.subject),
                        style = TextStyle(color = data.palette.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold),
                    )
                }
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    listOfNotNull(
                        data.times.label(next.period),
                        next.teacher,
                        next.room,
                    ).joinToString(" · "),
                    style = TextStyle(color = data.palette.inkSecondary, fontSize = 12.sp),
                    modifier = GlanceModifier.padding(start = 14.dp),
                )

                Spacer(GlanceModifier.defaultWeight())

                data.displayLessons.firstOrNull { it.period > next.period }?.let { after ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SubjectBar(data.palette, after.subject, height = 10.dp, width = 2.dp)
                        Spacer(GlanceModifier.width(6.dp))
                        Text(
                            "${shortSubject(after.subject)} ${data.times.label(after.period)}",
                            style = TextStyle(color = data.palette.inkQuaternary, fontSize = 11.sp),
                        )
                    }
                }
            }
        }
    }
}

/* ──────────────── 2. 4×2 — 오늘 전체 + 급식 ──────────────── */

class TodayWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = loadWidgetSnapshot(context)
        provideContent { GlanceTheme { TodayContent(context, data) } }
    }
}

@Composable
private fun TodayContent(context: Context, data: WidgetSnapshot) {
    Box(
        GlanceModifier
            .fillMaxSize()
            .background(data.palette.bg)
            .cornerRadius(26.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .clickable(openTab(context, "today"))
    ) {
        Column(GlanceModifier.fillMaxSize()) {
            WidgetHeader(
                palette = data.palette,
                title = if (data.showingFutureDay) {
                    "${data.displayLabel} 시간표"
                } else {
                    "${data.date.monthValue}.${data.date.dayOfMonth} ${data.date.dayKo()}"
                },
                trailing = data.kcal,
                showNoticeDot = data.unreadNotices > 0,
            )
            Spacer(GlanceModifier.height(9.dp))

            Row(GlanceModifier.fillMaxSize()) {
                Column(GlanceModifier.defaultWeight()) {
                    if (data.displayLessons.isEmpty()) {
                        Text("수업 없음", style = TextStyle(color = data.palette.inkTertiary, fontSize = 12.sp))
                    } else {
                        data.displayLessons.take(7).forEach { lesson ->
                            LessonRow(
                                palette = data.palette,
                                lesson = lesson,
                                timeLabel = data.times.label(lesson.period),
                                dimmed = !data.showingFutureDay && data.isPast(lesson.period),
                                compact = true,
                            )
                        }
                    }
                }

                Spacer(GlanceModifier.width(12.dp))
                VerticalHairline(data.palette)
                Spacer(GlanceModifier.width(12.dp))

                Column(GlanceModifier.defaultWeight()) {
                    Text(
                        "점심",
                        style = TextStyle(color = data.palette.inkTertiary, fontSize = 10.sp, fontWeight = FontWeight.Medium),
                    )
                    Spacer(GlanceModifier.height(6.dp))
                    if (data.menu.isEmpty()) {
                        Text("급식 없음", style = TextStyle(color = data.palette.inkTertiary, fontSize = 12.sp))
                    } else {
                        data.menu.take(6).forEach { name ->
                            Text(
                                name,
                                maxLines = 1,
                                style = TextStyle(color = data.palette.mealInk, fontSize = 11.5.sp),
                                modifier = GlanceModifier.padding(bottom = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/* ─────────────────────── 3. 4×4 — 주간 전체 ─────────────────────── */

class WeekWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = loadWidgetSnapshot(context)
        provideContent { GlanceTheme { WeekContent(context, data) } }
    }
}

/**
 * 주간 시간표.
 *
 * 4×4 칸을 실제로 다 쓴다. 격자가 남는 세로 공간을 나눠 가지도록
 * 각 행에 defaultWeight 를 줘서 위젯 높이에 맞춰 늘어난다.
 * 토·일은 애초에 격자에 없다 (weekDays 가 월~금만 준다).
 */
@Composable
private fun WeekContent(context: Context, data: WidgetSnapshot) {
    val today = LocalDate.now()
    val days = data.weekDays

    Box(
        GlanceModifier
            .fillMaxSize()
            .background(data.palette.bg)
            .cornerRadius(26.dp)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .clickable(openTab(context, "timetable"))
    ) {
        Column(GlanceModifier.fillMaxSize()) {
            WidgetHeader(
                palette = data.palette,
                title = "이번 주",
                trailing = "${days.first().monthValue}.${days.first().dayOfMonth} – " +
                    "${days.last().monthValue}.${days.last().dayOfMonth}",
                showNoticeDot = data.unreadNotices > 0,
            )
            Spacer(GlanceModifier.height(10.dp))

            // 요일 머리글
            Row(GlanceModifier.fillMaxWidth()) {
                days.forEachIndexed { index, date ->
                    val isToday = date == today
                    Box(
                        GlanceModifier.defaultWeight().padding(end = if (index < 4) 4.dp else 0.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                DAY_KO[date.dayOfWeek.value - 1],
                                style = TextStyle(
                                    color = if (isToday) data.palette.ink else data.palette.inkQuaternary,
                                    fontSize = 11.sp,
                                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                ),
                            )
                            Spacer(GlanceModifier.height(3.dp))
                            // 오늘 아래에만 밑줄
                            Box(
                                GlanceModifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .cornerRadius(1.dp)
                                    .background(if (isToday) data.palette.ink else data.palette.hairline)
                            ) {}
                        }
                    }
                }
            }
            Spacer(GlanceModifier.height(7.dp))

            // 교시 격자 — 남는 높이를 행들이 나눠 갖는다
            Column(GlanceModifier.fillMaxSize()) {
                (1..data.maxPeriod).forEach { period ->
                    Row(
                        GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                            .padding(bottom = 4.dp)
                    ) {
                        days.forEachIndexed { index, date ->
                            SubjectCell(
                                palette = data.palette,
                                lesson = data.at(date.dayOfWeek.value, period),
                                modifier = GlanceModifier
                                    .defaultWeight()
                                    .fillMaxHeight()
                                    .padding(end = if (index < 4) 4.dp else 0.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/* ─────────────────────────── Receivers ─────────────────────────── */

class NextClassWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextClassWidget()
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

class WeekWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeekWidget()
}
