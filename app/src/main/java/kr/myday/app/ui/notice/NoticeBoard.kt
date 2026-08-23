package kr.myday.app.ui.notice

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Motion
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.core.design.motionDuration
import kr.myday.app.domain.model.Notice
import kr.myday.app.domain.model.NoticeFrom
import kr.myday.app.ui.common.StaggeredItem
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 안내 칸 — 학생 화면과 보호자 화면 맨 위에 같은 모양으로 올라간다.
 *
 * 대화가 아니라 한 방향 안내다. 답장 입력란이 없고, 받은 쪽은 "확인" 만 누른다.
 * 확인을 누르면 보낸 쪽에 "읽음" 이 뜬다.
 */
@Composable
fun NoticeBoard(
    notices: List<Notice>,
    myUid: String?,
    myRole: NoticeFrom,
    draft: String,
    sending: Boolean,
    error: String?,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onAcknowledge: (Notice) -> Unit,
    onDelete: (Notice) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = appColors()

    Column(modifier.fillMaxWidth()) {
        Composer(
            draft = draft,
            sending = sending,
            placeholder = if (myRole == NoticeFrom.STUDENT) {
                "부모님께 알릴 내용 (예: 스카에서 한 시간 더 있다 갈게)"
            } else {
                "자녀에게 알릴 내용 (예: 5시에 보강인 거 잊지 마)"
            },
            onDraftChange = onDraftChange,
            onSend = onSend,
        )

        error?.let {
            Spacer(Modifier.height(Space.x7))
            Text(it, style = AppType.caption, color = c.ink)
        }

        if (notices.isNotEmpty()) {
            Spacer(Modifier.height(Space.x11))
            notices.take(6).forEachIndexed { index, notice ->
                StaggeredItem(index) {
                    NoticeCard(
                        notice = notice,
                        myUid = myUid,
                        onAcknowledge = { onAcknowledge(notice) },
                        onDelete = { onDelete(notice) },
                    )
                }
                Spacer(Modifier.height(Space.x5))
            }
        }
    }
}

@Composable
private fun Composer(
    draft: String,
    sending: Boolean,
    placeholder: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    val c = appColors()
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
    ) {
        Box(
            Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(Shapes.input)
                .background(c.surfaceAlt)
                .padding(horizontal = 14.dp, vertical = Space.x13),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (draft.isEmpty()) {
                Text(
                    placeholder,
                    style = AppType.secondary,
                    color = c.inkTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = draft,
                onValueChange = { if (it.length <= 200) onDraftChange(it) },
                maxLines = 3,
                textStyle = AppType.secondaryStrong.copy(color = c.ink),
                cursorBrush = SolidColor(c.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.width(Space.x7))
        Text(
            if (sending) "보내는 중" else "보내기",
            style = AppType.captionBold,
            color = if (draft.isBlank()) c.inkQuaternary else c.onAccent,
            modifier = Modifier
                .clip(Shapes.pill)
                .background(if (draft.isBlank()) c.surfaceAlt else c.accent)
                .clickable(enabled = draft.isNotBlank() && !sending, onClick = onSend)
                .padding(horizontal = Space.x13, vertical = 13.dp),
        )
    }
}

@Composable
private fun NoticeCard(
    notice: Notice,
    myUid: String?,
    onAcknowledge: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = appColors()
    val mine = notice.fromUid == myUid
    val unread = !notice.isReadBy(myUid)

    Box(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.row)
            .then(
                // 안 읽은 안내만 채워진 배경. 읽고 나면 조용해진다.
                if (unread) Modifier.background(c.surface)
                else Modifier.border(1.5.dp, c.hairline, Shapes.row)
            )
            .padding(horizontal = 14.dp, vertical = Space.x13)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (unread) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(Shapes.pill)
                            .background(c.ink)
                    )
                    Spacer(Modifier.width(Space.x7))
                }
                Text(
                    if (mine) "내가 보냄" else notice.fromName.ifBlank { "안내" },
                    style = AppType.label,
                    color = c.inkTertiary,
                )
                Spacer(Modifier.weight(1f))
                Text(timeLabel(notice.createdAt), style = AppType.labelSmall, color = c.inkQuaternary)
            }

            Spacer(Modifier.height(Space.x7))
            Text(notice.text, style = AppType.body, color = c.ink)
            Spacer(Modifier.height(Space.x9))

            Row(verticalAlignment = Alignment.CenterVertically) {
                when {
                    // 내가 보낸 안내 → 상대가 읽었는지 보여준다
                    mine && notice.readByOther() -> Text(
                        "확인함",
                        style = AppType.caption,
                        color = c.linked,
                    )
                    mine -> Text("아직 확인 전", style = AppType.caption, color = c.inkQuaternary)

                    // 받은 안내 → 확인 버튼
                    unread -> Text(
                        "확인",
                        style = AppType.captionBold,
                        color = c.onAccent,
                        modifier = Modifier
                            .clip(Shapes.pill)
                            .background(c.accent)
                            .clickable(onClick = onAcknowledge)
                            .padding(horizontal = Space.x13, vertical = 7.dp),
                    )
                    else -> Text("확인함", style = AppType.caption, color = c.inkQuaternary)
                }

                Spacer(Modifier.weight(1f))
                if (mine) {
                    Text(
                        "삭제",
                        style = AppType.caption,
                        color = c.inkQuaternary,
                        modifier = Modifier
                            .clip(Shapes.pill)
                            .clickable(onClick = onDelete)
                            .padding(horizontal = Space.x9, vertical = Space.x5),
                    )
                }
            }
        }
    }
}

private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("M/d HH:mm")

private fun timeLabel(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    val t = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
    val now = java.time.LocalDateTime.now()
    return if (t.toLocalDate() == now.toLocalDate()) {
        t.format(DateTimeFormatter.ofPattern("HH:mm"))
    } else {
        t.format(TIME_FMT)
    }
}
