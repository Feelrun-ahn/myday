package kr.myday.app.ui.shared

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.domain.model.Room
import kr.myday.app.domain.model.TimeType
import kr.myday.app.core.util.InviteLink
import kr.myday.app.ui.common.CodeShareCard
import kr.myday.app.ui.common.PrimaryButton

/* ───────────────────── 방 선택 / 만들기 / 들어가기 ───────────────────── */

@Composable
fun RoomSheet(
    state: SharedState,
    viewModel: SharedViewModel,
    prefillCode: String? = null,
    onClose: () -> Unit,
) {
    val c = appColors()
    val scope = rememberCoroutineScope()
    // 링크나 QR 로 들어왔으면 바로 '들어가기' 를 펼치고 코드를 채운다
    var mode by remember { mutableStateOf(if (prefillCode != null) 2 else 0) }
    var name by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var code by remember { mutableStateOf(prefillCode.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = Space.screen)
            .padding(bottom = Space.x22),
    ) {
        Text(
            when (mode) { 1 -> "방 만들기"; 2 -> "방 들어가기"; else -> "내 방" },
            style = AppType.screenTitle,
            color = c.ink,
        )
        Spacer(Modifier.height(Space.x16))

        when (mode) {
            0 -> {
                state.rooms.forEachIndexed { index, room ->
                    RoomRow(room, index == state.roomIndex) {
                        viewModel.selectRoom(index); onClose()
                    }
                    Spacer(Modifier.height(Space.x5))
                }
                Spacer(Modifier.height(Space.x11))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.x7)) {
                    Outlined("방 만들기", Modifier.weight(1f)) { mode = 1 }
                    Outlined("코드로 들어가기", Modifier.weight(1f)) { mode = 2 }
                }
            }

            else -> {
                if (mode == 1) {
                    Label("방 이름")
                    Field(name, { name = it }, "예) 3학년 15반")
                } else {
                    Label("방 코드")
                    Field(code, { code = it.filter { ch -> ch.isDigit() }.take(4) },
                        "4자리 숫자", KeyboardType.Number)
                    Spacer(Modifier.height(Space.x7))
                    Text(
                        "보호자 연동 코드와는 다른 코드예요. 방 코드는 숫자 4자리입니다.",
                        style = AppType.caption,
                        color = c.inkTertiary,
                    )
                }

                Spacer(Modifier.height(Space.x13))
                Label("이 방에서 쓸 이름")
                Field(nickname, { nickname = it.take(12) }, "예) 태현")
                Spacer(Modifier.height(Space.x7))
                Text(
                    "방마다 따로 정할 수 있어요. 친구들에게 보이는 이름입니다.",
                    style = AppType.caption,
                    color = c.inkTertiary,
                )

                error?.let {
                    Spacer(Modifier.height(Space.x11))
                    Text(it, style = AppType.secondary, color = c.ink)
                }

                Spacer(Modifier.height(Space.x18))
                PrimaryButton(
                    text = if (busy) "잠시만요…" else if (mode == 1) "만들기" else "들어가기",
                    enabled = !busy && nickname.isNotBlank() &&
                        (if (mode == 1) name.isNotBlank() else code.length == 4),
                    onClick = {
                        busy = true; error = null
                        scope.launch {
                            val result = if (mode == 1) {
                                viewModel.createRoom(name, nickname)
                            } else {
                                viewModel.joinRoom(code, nickname)
                            }
                            busy = false
                            if (result == null) onClose() else error = result
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                )
                Spacer(Modifier.height(Space.x9))
                Text(
                    "뒤로",
                    style = AppType.secondary,
                    color = c.inkTertiary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(Shapes.pill)
                        .clickable { mode = 0; error = null }
                        .padding(vertical = Space.x9),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun RoomRow(room: Room, selected: Boolean, onClick: () -> Unit) {
    val c = appColors()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.row)
            .background(if (selected) c.surfaceAlt else c.bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = Space.x13),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(room.name, style = AppType.cardTitle, color = c.ink)
            Spacer(Modifier.height(2.dp))
            Text(
                "${Room.displayCode(room.code)} · ${room.memberCount}명",
                style = AppType.caption,
                color = c.inkTertiary,
            )
        }
        if (selected) Text("보는 중", style = AppType.label, color = c.inkTertiary)
    }
}

/* ───────────────────── 방 관리 ───────────────────── */

@Composable
fun ManageSheet(state: SharedState, viewModel: SharedViewModel) {
    val c = appColors()
    val room = state.room ?: return

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.screen)
            .padding(bottom = Space.x22),
    ) {
        Text(room.name, style = AppType.screenTitle, color = c.ink)
        Spacer(Modifier.height(Space.x9))

        CodeShareCard(
            code = Room.displayCode(room.code),
            link = InviteLink.room(room.code),
            shareText = "\"${room.name}\" 방에 초대했어요.\n" +
                "아래 링크를 누르면 바로 들어갈 수 있어요.\n\n" +
                InviteLink.room(room.code),
        )
        Spacer(Modifier.height(Space.x9))
        Text(
            "최대 ${Room.MAX_MEMBERS}명까지 들어올 수 있어요.",
            style = AppType.caption,
            color = c.inkTertiary,
        )

        Spacer(Modifier.height(Space.x22))
        Label("알림")
        NotifyRow(state, viewModel)

        Spacer(Modifier.height(Space.x18))
        Label("참여자 ${state.members.size}명")
        state.members.forEach { member ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = Space.x9),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(member.nickname, style = AppType.listTitle, color = c.ink)
                if (member.isOwner) {
                    Spacer(Modifier.width(Space.x7))
                    Text("방장", style = AppType.labelSmall, color = c.inkQuaternary)
                }
                Spacer(Modifier.weight(1f))

                // 방장만, 자기 자신 말고
                if (state.isOwner && !member.isOwner) {
                    SmallGhost("내보내기") { viewModel.kick(member.uid, ban = false) }
                    Spacer(Modifier.width(Space.x5))
                    SmallGhost("차단") { viewModel.kick(member.uid, ban = true) }
                }
            }
        }
        Spacer(Modifier.height(Space.x7))
        Text(
            "‘내보내기’ 는 코드로 다시 들어올 수 있고, ‘차단’ 은 다시 못 들어옵니다.",
            style = AppType.caption,
            color = c.inkTertiary,
        )

        Spacer(Modifier.height(Space.x22))
        Text(
            "방 나가기",
            style = AppType.secondary,
            color = c.inkTertiary,
            modifier = Modifier
                .fillMaxWidth()
                .clip(Shapes.pill)
                .border(1.5.dp, c.border, Shapes.pill)
                .clickable { viewModel.leaveRoom() }
                .padding(vertical = Space.x11),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun NotifyRow(state: SharedState, viewModel: SharedViewModel) {
    val me = state.members.firstOrNull { it.uid == state.myUid }
    Row(horizontalArrangement = Arrangement.spacedBy(Space.x7)) {
        Toggle("올라올 때", me?.notifyOnAdd ?: true) {
            viewModel.setNotify(!(me?.notifyOnAdd ?: true), me?.notifyMorning ?: true)
        }
        Toggle("아침에", me?.notifyMorning ?: true) {
            viewModel.setNotify(me?.notifyOnAdd ?: true, !(me?.notifyMorning ?: true))
        }
    }
}

/* ───────────────────── 일정 입력 ───────────────────── */

@Composable
fun ItemComposer(state: SharedState, viewModel: SharedViewModel) {
    val c = appColors()
    val d = state.draft

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = Space.screen)
            .padding(bottom = Space.x22),
    ) {
        Text("일정 추가", style = AppType.screenTitle, color = c.ink)
        Spacer(Modifier.height(Space.x16))

        Field(d.title, { v -> viewModel.editDraft { it.copy(title = v.take(60)) } }, "무슨 일정인가요?")

        Spacer(Modifier.height(Space.x16))
        Label("태그")
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x5)) {
            state.tags.forEach { tag ->
                val active = d.tagId == tag.id
                Text(
                    tag.name,
                    style = AppType.label,
                    color = if (active) c.ink else c.inkTertiary,
                    modifier = Modifier
                        .clip(Shapes.pill)
                        .background(if (active) lerp(c.bg, tag.color, 0.34f) else c.surfaceAlt)
                        .clickable { viewModel.editDraft { it.copy(tagId = tag.id) } }
                        .padding(horizontal = Space.x11, vertical = 7.dp),
                )
            }
        }

        Spacer(Modifier.height(Space.x16))
        Label("날짜")
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x7)) {
            DateBox("${d.date.monthValue}월", Modifier.weight(1f)) {
                viewModel.editDraft { it.copy(date = it.date.minusMonths(1)) }
            }
            DateBox("${d.date.dayOfMonth}일", Modifier.weight(1f)) {
                viewModel.editDraft { it.copy(date = it.date.plusDays(1)) }
            }
        }
        Spacer(Modifier.height(Space.x5))
        Text(
            "월을 누르면 이전 달, 일을 누르면 다음 날로 넘어가요",
            style = AppType.caption,
            color = c.inkTertiary,
        )

        Spacer(Modifier.height(Space.x16))
        Label("시간")
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x5)) {
            listOf(
                TimeType.ALLDAY to "하루 종일",
                TimeType.PERIOD to "교시",
                TimeType.CLOCK to "시각",
            ).forEach { (type, label) ->
                val active = d.timeType == type
                Text(
                    label,
                    style = AppType.label,
                    color = if (active) c.onAccent else c.inkSecondary,
                    modifier = Modifier
                        .clip(Shapes.pill)
                        .background(if (active) c.accent else c.surfaceAlt)
                        .clickable { viewModel.editDraft { it.copy(timeType = type) } }
                        .padding(horizontal = Space.x11, vertical = 7.dp),
                )
            }
        }

        when (d.timeType) {
            TimeType.PERIOD -> {
                Spacer(Modifier.height(Space.x9))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.x5)) {
                    (1..7).forEach { p ->
                        val active = d.period == p.toString()
                        Text(
                            "$p",
                            style = AppType.label,
                            color = if (active) c.onAccent else c.inkSecondary,
                            modifier = Modifier
                                .weight(1f)
                                .clip(Shapes.pill)
                                .background(if (active) c.accent else c.surfaceAlt)
                                .clickable { viewModel.editDraft { it.copy(period = p.toString()) } }
                                .padding(vertical = 9.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
            }
            TimeType.CLOCK -> {
                Spacer(Modifier.height(Space.x9))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.x7)) {
                    Field(d.hour, { v -> viewModel.editDraft { it.copy(hour = v.filter { ch -> ch.isDigit() }.take(2)) } },
                        "시", KeyboardType.Number, Modifier.weight(1f))
                    Field(d.minute, { v -> viewModel.editDraft { it.copy(minute = v.filter { ch -> ch.isDigit() }.take(2)) } },
                        "분", KeyboardType.Number, Modifier.weight(1f))
                }
            }
            else -> Unit
        }

        Spacer(Modifier.height(Space.x16))
        Label("메모")
        Field(d.memo, { v -> viewModel.editDraft { it.copy(memo = v.take(300)) } },
            "준비물, 장소 같은 걸 적어두세요")

        state.error?.let {
            Spacer(Modifier.height(Space.x11))
            Text(it, style = AppType.secondary, color = c.ink)
        }

        Spacer(Modifier.height(Space.x22))
        PrimaryButton(
            text = if (state.busy) "올리는 중…" else "올리기",
            enabled = d.canSave && !state.busy,
            onClick = viewModel::submit,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        )
    }
}

/* ───────────────────── 작은 조각들 ───────────────────── */

@Composable
private fun Label(text: String) {
    Text(text, style = AppType.sectionHeader, color = appColors().inkQuaternary)
    Spacer(Modifier.height(Space.x7))
}

@Composable
private fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    val c = appColors()
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(Shapes.input)
            .background(c.surfaceAlt)
            .padding(horizontal = 15.dp, vertical = Space.x13),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(placeholder, style = AppType.secondary, color = c.inkTertiary)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = AppType.cardTitle.copy(color = c.ink),
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun DateBox(text: String, modifier: Modifier, onClick: () -> Unit) {
    val c = appColors()
    Box(
        modifier
            .clip(Shapes.input)
            .background(c.surfaceAlt)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = AppType.cardTitle, color = c.ink)
    }
}

@Composable
private fun Outlined(text: String, modifier: Modifier, onClick: () -> Unit) {
    val c = appColors()
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(Shapes.button)
            .border(1.5.dp, c.border, Shapes.button)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = AppType.secondaryMedium, color = c.ink)
    }
}

@Composable
private fun SmallGhost(text: String, onClick: () -> Unit) {
    val c = appColors()
    Text(
        text,
        style = AppType.labelSmall,
        color = c.inkTertiary,
        modifier = Modifier
            .clip(Shapes.pill)
            .border(1.dp, c.border, Shapes.pill)
            .clickable(onClick = onClick)
            .padding(horizontal = Space.x9, vertical = 5.dp),
    )
}

@Composable
private fun Toggle(label: String, active: Boolean, onClick: () -> Unit) {
    val c = appColors()
    Text(
        label,
        style = AppType.label,
        color = if (active) c.onAccent else c.inkSecondary,
        modifier = Modifier
            .clip(Shapes.pill)
            .background(if (active) c.accent else c.surfaceAlt)
            .clickable(onClick = onClick)
            .padding(horizontal = Space.x13, vertical = 8.dp),
    )
}
