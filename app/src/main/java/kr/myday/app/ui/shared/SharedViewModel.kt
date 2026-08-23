package kr.myday.app.ui.shared

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kr.myday.app.data.auth.AuthRepository
import kr.myday.app.data.cloud.CalendarRepository
import kr.myday.app.data.cloud.RoomRepository
import kr.myday.app.data.cloud.TodoRepository
import kr.myday.app.domain.model.CalendarItem
import kr.myday.app.domain.model.Room
import kr.myday.app.domain.model.RoomMember
import kr.myday.app.domain.model.RoomTag
import kr.myday.app.domain.model.TimeType
import kr.myday.app.domain.model.TodoKind
import java.time.LocalDate
import javax.inject.Inject

/** 일정 입력 중인 내용. */
data class ItemDraft(
    val title: String = "",
    val date: LocalDate = LocalDate.now(),
    val timeType: TimeType = TimeType.ALLDAY,
    val period: String = "",
    val hour: String = "",
    val minute: String = "",
    val tagId: String = "assessment",
    val memo: String = "",
) {
    val canSave: Boolean get() = title.isNotBlank()

    val timeValue: String?
        get() = if (timeType == TimeType.CLOCK && hour.isNotBlank()) {
            "%02d:%02d".format(hour.toIntOrNull() ?: 0, minute.toIntOrNull() ?: 0)
        } else null
}

data class SharedState(
    val signedIn: Boolean = false,
    val rooms: List<Room> = emptyList(),
    val roomIndex: Int = 0,
    val members: List<RoomMember> = emptyList(),
    val myNickname: String = "",
    val items: List<CalendarItem> = emptyList(),
    val anchor: LocalDate = LocalDate.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    /** 꺼둔 태그. 여기 든 태그는 달력에서 숨는다. */
    val hiddenTags: Set<String> = emptySet(),
    val showMine: Boolean = true,
    val myUid: String? = null,
    val blockedUids: Set<String> = emptySet(),
    val composerOpen: Boolean = false,
    val draft: ItemDraft = ItemDraft(),
    val busy: Boolean = false,
    val toast: String? = null,
    val error: String? = null,
) {
    val room: Room? get() = rooms.getOrNull(roomIndex)
    val tags: List<RoomTag> get() = room?.tags ?: RoomTag.DEFAULTS
    val isOwner: Boolean get() = room?.isOwner(myUid) == true

    fun tagOf(id: String): RoomTag = tags.firstOrNull { it.id == id } ?: RoomTag.DEFAULTS.last()

    /** 필터를 통과한 일정만. */
    val visible: List<CalendarItem>
        get() = items
            // 차단한 사람 글은 아예 안 보인다
            .filter { it.authorUid !in blockedUids }
            .filter { it.tagId !in hiddenTags }
            .filter { showMine || it.authorUid != myUid }

    fun itemsOn(date: LocalDate): List<CalendarItem> =
        visible.filter { it.date == date }.sortedBy { it.sortKey }

    val selectedItems: List<CalendarItem> get() = itemsOn(selectedDate)
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SharedViewModel @Inject constructor(
    private val rooms: RoomRepository,
    private val calendar: CalendarRepository,
    private val todos: TodoRepository,
    private val reports: kr.myday.app.data.cloud.ReportRepository,
    private val auth: AuthRepository,
) : ViewModel() {

    private val roomIndex = MutableStateFlow(0)
    private val anchor = MutableStateFlow(LocalDate.now())
    private val selected = MutableStateFlow(LocalDate.now())
    private val ui = MutableStateFlow(UiState())

    private data class UiState(
        val hiddenTags: Set<String> = emptySet(),
        val showMine: Boolean = true,
        val composerOpen: Boolean = false,
        val draft: ItemDraft = ItemDraft(),
        val busy: Boolean = false,
        val toast: String? = null,
        val error: String? = null,
    )

    private val currentRoom = combine(rooms.myRooms, roomIndex) { list, index ->
        list.getOrNull(index.coerceIn(0, (list.size - 1).coerceAtLeast(0)))
    }

    private data class RoomData(
        val members: List<RoomMember> = emptyList(),
        val nickname: String = "",
        val items: List<CalendarItem> = emptyList(),
    )

    private val roomData = combine(currentRoom, anchor) { room, a -> room to a }
        .flatMapLatest { (room, a) ->
            if (room == null) flowOf(RoomData())
            else combine(
                rooms.observeMembers(room.id),
                rooms.observeMyNickname(room.id),
                calendar.observeMonth(room.id, a),
            ) { members, nick, items -> RoomData(members, nick, items) }
        }

    val state: StateFlow<SharedState> = combine(
        auth.authState,
        rooms.myRooms,
        combine(roomIndex, anchor, selected) { i, a, s -> Triple(i, a, s) },
        roomData,
        combine(ui, reports.blockedUids) { u, blocked -> u to blocked },
    ) { user, roomList, (index, a, sel), data, (u, blocked) ->
        SharedState(
            signedIn = user != null,
            rooms = roomList,
            roomIndex = index.coerceIn(0, (roomList.size - 1).coerceAtLeast(0)),
            members = data.members,
            myNickname = data.nickname,
            items = data.items,
            anchor = a,
            selectedDate = sel,
            hiddenTags = u.hiddenTags,
            showMine = u.showMine,
            myUid = user?.uid,
            blockedUids = blocked,
            composerOpen = u.composerOpen,
            draft = u.draft,
            busy = u.busy,
            toast = u.toast,
            error = u.error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SharedState())

    fun selectRoom(index: Int) { roomIndex.value = index }

    /** 성공하면 null, 실패하면 보여줄 메시지를 돌려준다. */
    suspend fun createRoom(name: String, nickname: String): String? {
        val result = rooms.create(name, nickname)
        return if (result.isSuccess) {
            roomIndex.value = 0
            ui.update { it.copy(toast = "방을 만들었어요") }
            null
        } else "방을 만들지 못했어요."
    }

    suspend fun joinRoom(code: String, nickname: String): String? {
        val result = rooms.join(code, nickname)
        if (result.isSuccess) {
            ui.update { it.copy(toast = "방에 들어왔어요") }
            return null
        }
        val message = result.exceptionOrNull()?.message.orEmpty()
        return when {
            message.contains("없는") || message.contains("not_found") -> "없는 코드예요."
            message.contains("banned") -> "이 방에는 들어갈 수 없어요."
            message.contains("full") -> "방이 가득 찼어요."
            else -> "들어가지 못했어요."
        }
    }

    fun leaveRoom() = viewModelScope.launch {
        val room = state.value.room ?: return@launch
        rooms.leave(room.id)
        roomIndex.value = 0
        ui.update { it.copy(toast = "방에서 나왔어요") }
    }

    fun kick(targetUid: String, ban: Boolean) = viewModelScope.launch {
        val room = state.value.room ?: return@launch
        val result = rooms.kick(room.id, targetUid, ban)
        ui.update {
            it.copy(
                toast = if (result.isSuccess) {
                    if (ban) "차단했어요" else "내보냈어요"
                } else null,
                error = if (result.isFailure) "처리하지 못했어요." else null,
            )
        }
    }

    fun setNotify(onAdd: Boolean, morning: Boolean) {
        val room = state.value.room ?: return
        rooms.setNotify(room.id, onAdd, morning)
    }
    fun selectDate(date: LocalDate) { selected.value = date }
    fun shiftMonth(months: Long) {
        anchor.value = anchor.value.plusMonths(months)
    }
    fun goToday() {
        anchor.value = LocalDate.now()
        selected.value = LocalDate.now()
    }

    fun toggleTag(tagId: String) = ui.update {
        it.copy(hiddenTags = if (tagId in it.hiddenTags) it.hiddenTags - tagId else it.hiddenTags + tagId)
    }
    fun toggleMine() = ui.update { it.copy(showMine = !it.showMine) }
    fun clearToast() = ui.update { it.copy(toast = null, error = null) }

    fun openComposer() = ui.update {
        it.copy(
            composerOpen = true,
            draft = ItemDraft(
                date = selected.value,
                tagId = state.value.tags.firstOrNull()?.id ?: "etc",
            ),
        )
    }
    fun closeComposer() = ui.update { it.copy(composerOpen = false, draft = ItemDraft()) }
    fun editDraft(block: (ItemDraft) -> ItemDraft) = ui.update { it.copy(draft = block(it.draft)) }

    fun submit() = viewModelScope.launch {
        val room = state.value.room ?: return@launch
        val d = ui.value.draft
        if (!d.canSave) return@launch

        ui.update { it.copy(busy = true, error = null) }
        val result = calendar.add(
            roomId = room.id,
            nickname = state.value.myNickname,
            title = d.title,
            date = d.date,
            timeType = d.timeType,
            period = d.period.toIntOrNull(),
            time = d.timeValue,
            tagId = d.tagId,
            memo = d.memo,
        )
        ui.update {
            if (result.isSuccess) UiState(toast = "일정을 올렸어요")
            else it.copy(busy = false, error = "올리지 못했어요. 다시 시도해 주세요.")
        }
    }

    /**
     * 신고. 신고하는 순간 그 사람 글이 나한테서 사라진다 —
     * 검토를 기다리는 동안에도 계속 보이면 신고한 의미가 없다.
     */
    fun report(item: CalendarItem, reason: String) = viewModelScope.launch {
        val room = state.value.room ?: return@launch
        val result = reports.reportCalendarItem(room.id, room.name, item, reason)
        ui.update {
            it.copy(
                toast = if (result.isSuccess) "신고했어요. 이 사람 글은 이제 보이지 않아요" else null,
                error = if (result.isFailure) "신고하지 못했어요." else null,
            )
        }
    }

    fun delete(item: CalendarItem) {
        val room = state.value.room ?: return
        calendar.delete(room.id, item)
        ui.update { it.copy(toast = "일정을 지웠어요") }
    }

    /** 내 수행평가 목록으로 가져온다. 알림은 담은 것에만 온다. */
    fun copyToMine(item: CalendarItem) = viewModelScope.launch {
        todos.add(
            title = item.title,
            subject = null,
            dueDate = item.date,
            kind = TodoKind.ASSESSMENT,
            period = item.period,
        )
        ui.update { it.copy(toast = "내 목록에 담았어요") }
    }
}
