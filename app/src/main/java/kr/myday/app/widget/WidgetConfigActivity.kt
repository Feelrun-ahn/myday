package kr.myday.app.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.MyDayTheme
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.ThemeMode
import kr.myday.app.core.design.appColors
import kr.myday.app.data.prefs.SettingsStore
import kr.myday.app.ui.common.PrimaryButton
import javax.inject.Inject

/**
 * 위젯 설정 화면.
 *
 * 홈 화면에서 위젯을 길게 누르면 나오는 "설정" 이 여기로 온다.
 * 불투명도는 앱 전체 위젯에 공통으로 적용된다 — 위젯마다 다르게 두면
 * 홈 화면이 들쭉날쭉해져서 오히려 지저분해진다.
 */
@AndroidEntryPoint
class WidgetConfigActivity : ComponentActivity() {

    @Inject lateinit var settings: SettingsStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val widgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        // 취소하고 나가면 위젯이 안 놓이도록 먼저 결과를 실패로 둔다
        setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))

        val initial = runBlocking { runCatching { settings.current().widgetOpacity }.getOrDefault(100) }

        setContent {
            val prefs = runCatching { runBlocking { settings.current() } }.getOrNull()
            MyDayTheme(mode = ThemeMode.from(prefs?.theme)) {
                ConfigScreen(
                    initial = initial,
                    onDone = { opacity ->
                        CoroutineScope(Dispatchers.Main).launch {
                            settings.setWidgetOpacity(opacity)
                            updateAllWidgets(applicationContext)
                            setResult(
                                Activity.RESULT_OK,
                                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId),
                            )
                            finish()
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun ConfigScreen(initial: Int, onDone: (Int) -> Unit) {
    val c = appColors()
    var opacity by remember { mutableIntStateOf(initial) }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .systemBarsPadding()
            .padding(horizontal = Space.screen),
    ) {
        Spacer(Modifier.height(Space.x22))
        Text("위젯 설정", style = AppType.screenTitle, color = c.ink)
        Spacer(Modifier.height(Space.x7))
        Text(
            "배경이 얼마나 비칠지 정해요. 모든 마이데이 위젯에 함께 적용됩니다.",
            style = AppType.body,
            color = c.inkTertiary,
        )

        Spacer(Modifier.height(Space.x22))

        // 미리보기 — 고른 값이 실제로 어떻게 보이는지
        Box(
            Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(Shapes.card)
                .background(c.surfaceAlt),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .fillMaxWidth(0.8f)
                    .height(84.dp)
                    .clip(Shapes.card)
                    .background(c.bg.copy(alpha = opacity / 100f))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Column {
                    Text("다음 수업", style = AppType.label, color = c.inkTertiary)
                    Spacer(Modifier.height(4.dp))
                    Text("국어", style = AppType.homeTitle, color = c.ink)
                }
            }
        }

        Spacer(Modifier.height(Space.x18))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.x7),
        ) {
            listOf(100 to "불투명", 75 to "75%", 50 to "50%", 25 to "25%", 0 to "투명").forEach { (value, label) ->
                val selected = opacity == value
                Text(
                    label,
                    style = AppType.label,
                    color = if (selected) c.onAccent else c.inkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(Shapes.pill)
                        .background(if (selected) c.accent else c.surfaceAlt)
                        .clickable { opacity = value }
                        .padding(vertical = 11.dp),
                )
            }
        }

        Spacer(Modifier.weight(1f))

        PrimaryButton(
            text = "완료",
            enabled = true,
            onClick = { onDone(opacity) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        )
        Spacer(Modifier.height(Space.x22))
    }
}
