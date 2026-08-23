package kr.myday.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 워치 앱.
 *
 * 화면이 작으니 담는 걸 줄였다. 위에서부터 안내 → 다음 수업 → 오늘 교시 → 루틴/급식.
 * 시간표 전체를 다 보여주려 하지 않는다 — 손목에서 보고 싶은 건 "지금 뭐 하지" 다.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val repo = WearRepository(applicationContext)

        setContent {
            MaterialTheme {
                val flow = remember {
                    repo.observeToday().stateIn(
                        scope = lifecycleScope,
                        started = SharingStarted.WhileSubscribed(5_000),
                        initialValue = WearToday(),
                    )
                }
                val data by flow.collectAsStateWithLifecycle()
                WearApp(data, repo)
            }
        }
    }
}

private val Ink = Color(0xFFF2F3F6)
private val InkDim = Color(0xFF9A9AA0)
private val Surface = Color(0xFF181A1E)
private val Accent = Color(0xFFFF9E80)

@Composable
private fun WearApp(data: WearToday, repo: WearRepository) {
    val listState = rememberScalingLazyListState()
    val scope = rememberCoroutineScope()
    var ackedId by remember { mutableStateOf<String?>(null) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        TimeText()

        ScalingLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // 안내 — 안 읽은 게 있으면 제일 위, 제일 크게
            data.notice?.takeIf { it.id != ackedId }?.let { notice ->
                item {
                    NoticeCard(
                        notice = notice,
                        onAcknowledge = {
                            ackedId = notice.id
                            scope.launch { repo.acknowledgeNotice(notice.id) }
                        },
                    )
                }
            }

            // 다음 수업
            item {
                if (data.nextSubject != null) {
                    Card {
                        Text("다음", color = InkDim, fontSize = 11.sp)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            data.nextSubject,
                            color = Ink,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        data.nextTime?.let {
                            Text(it, color = InkDim, fontSize = 13.sp)
                        }
                    }
                } else {
                    Card {
                        Text(
                            if (data.lessons.isEmpty()) "오늘은 학교에 가지 않아요" else "오늘 수업 끝",
                            color = Ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            if (data.lessons.isNotEmpty()) {
                item { SectionLabel("오늘") }
                items(data.lessons) { lesson ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .alpha(if (lesson.past) 0.4f else 1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Surface)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            lesson.time,
                            color = InkDim,
                            fontSize = 11.sp,
                            modifier = Modifier.width(38.dp),
                        )
                        Text(
                            lesson.subject,
                            color = Ink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (data.routinesTotal > 0) {
                item { SectionLabel("루틴") }
                item {
                    Card {
                        Text(
                            "${data.routinesDone} / ${data.routinesTotal}",
                            color = Ink,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (data.todoCount > 0) {
                            Spacer(Modifier.height(3.dp))
                            Text("할 일 ${data.todoCount}개 남음", color = InkDim, fontSize = 12.sp)
                        }
                    }
                }
            }

            if (data.meal.isNotEmpty()) {
                item { SectionLabel("점심") }
                item {
                    Card {
                        Text(
                            data.meal.joinToString(" · "),
                            color = InkDim,
                            fontSize = 12.sp,
                        )
                    }
                }
            }

            if (!data.loaded) {
                item {
                    Text(
                        "폰에서 불러오는 중",
                        color = InkDim,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else if (data.lessons.isEmpty() && data.notice == null && data.routinesTotal == 0) {
                item {
                    Text(
                        "폰에서 마이데이를 한 번 열어주세요",
                        color = InkDim,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Surface)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) { content() }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        color = InkDim,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 6.dp, start = 4.dp),
    )
}

@Composable
private fun NoticeCard(notice: WearNotice, onAcknowledge: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Surface)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Accent)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                notice.from.ifBlank { "새 안내" },
                color = InkDim,
                fontSize = 11.sp,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(notice.text, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(Ink)
                .clickable(onClick = onAcknowledge)
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("확인", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}
