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
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle

/**
 * 4×2 — 안내 위젯.
 *
 * 안 읽은 안내가 있으면 그것만 크게 보여준다. 눌러서 앱을 열면 같은 안내가
 * 다시 뜨고 거기서 확인을 누를 수 있다.
 *
 * 위젯에서 바로 "확인" 을 누르게 만들지 않은 이유: 주머니 속에서 잘못 눌려도
 * 읽음 처리가 돼버린다. 읽었다는 신호는 정확해야 의미가 있다.
 */
class NoticeWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = loadWidgetSnapshot(context)
        provideContent { GlanceTheme { NoticeContent(context, data) } }
    }
}

@Composable
private fun NoticeContent(context: Context, data: WidgetSnapshot) {
    val unread = data.latestUnread

    Column(
        GlanceModifier
            .fillMaxSize()
            .background(data.palette.bg)
            .cornerRadius(26.dp)
            .padding(horizontal = 17.dp, vertical = 15.dp)
            .clickable(openTab(context, "notice"))
    ) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (unread != null) {
                Box(
                    GlanceModifier
                        .width(6.dp)
                        .height(6.dp)
                        .cornerRadius(3.dp)
                        .background(data.palette.notice)
                ) {}
                Spacer(GlanceModifier.width(7.dp))
            }
            Text(
                "안내",
                style = TextStyle(color = data.palette.inkTertiary, fontSize = 11.sp, fontWeight = FontWeight.Medium),
            )
            Spacer(GlanceModifier.defaultWeight())
            if (data.unreadNotices > 1) {
                Text(
                    "${data.unreadNotices}개",
                    style = TextStyle(color = data.palette.inkQuaternary, fontSize = 11.sp),
                )
            }
        }

        Spacer(GlanceModifier.height(9.dp))

        when {
            !data.signedIn -> Text(
                "로그인하면 부모님과 안내를 주고받을 수 있어요",
                style = TextStyle(color = data.palette.inkTertiary, fontSize = 12.sp),
            )

            unread != null -> {
                Text(
                    unread.fromName.ifBlank { "새 안내" },
                    style = TextStyle(color = data.palette.inkTertiary, fontSize = 11.sp),
                )
                Spacer(GlanceModifier.height(4.dp))
                Text(
                    unread.text,
                    maxLines = 3,
                    style = TextStyle(color = data.palette.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    "눌러서 확인하기",
                    style = TextStyle(color = data.palette.inkQuaternary, fontSize = 11.sp),
                )
            }

            data.notices.isNotEmpty() -> Text(
                "새 안내 없음",
                style = TextStyle(color = data.palette.inkTertiary, fontSize = 12.sp),
            )

            else -> Text(
                "주고받은 안내가 없어요",
                style = TextStyle(color = data.palette.inkTertiary, fontSize = 12.sp),
            )
        }
    }
}

class NoticeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NoticeWidget()
}
