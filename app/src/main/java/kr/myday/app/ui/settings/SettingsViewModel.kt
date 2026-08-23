package kr.myday.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.combine
import kr.myday.app.core.util.PeriodTimes
import kr.myday.app.widget.updateAllWidgets
import kr.myday.app.data.auth.AuthRepository
import kr.myday.app.data.cloud.GuardianRepository
import kr.myday.app.data.local.AppDatabase
import kr.myday.app.data.prefs.SettingsStore
import javax.inject.Inject

data class SettingsState(
    val schoolName: String = "",
    val grade: Int = 1,
    val classNum: String = "1",
    val theme: String = "system",
    val morningAlarm: String? = null,
    val showAcademy: Boolean = true,
    val allergenCount: Int = 0,
    val signedIn: Boolean = false,
    val displayName: String? = null,
    val guardianLinked: Boolean = false,
    val inviteCode: String? = null,
    val inviteBusy: Boolean = false,
    val periodTimes: PeriodTimes = PeriodTimes.DEFAULT,
    val subjectMetaCount: Int = 0,
    val redeemDraft: String = "",
    val redeemBusy: Boolean = false,
    val redeemMessage: String? = null,
    val isGuardian: Boolean = false,
    val widgetOpacity: Int = 100,
    val ddayTitle: String = "",
) {
    val ddayLabel: String get() = ddayTitle.ifBlank { "없음" }

    val opacityLabel: String get() = if (widgetOpacity >= 100) "불투명" else "${widgetOpacity}%"

    val periodCount: Int get() = periodTimes.starts.size
    val firstPeriodLabel: String get() = periodTimes.label(1)

    val accountLabel: String get() = when {
        !signedIn -> "로그인하지 않음"
        else -> displayName ?: "로그인됨"
    }

    val classLabel: String get() = "${grade}학년 ${classNum}반"
    val themeLabel: String get() = when (theme) {
        "light" -> "라이트"
        "dark" -> "다크"
        else -> "시스템"
    }
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsStore,
    private val db: AppDatabase,
    private val auth: AuthRepository,
    private val guardians: GuardianRepository,
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
) : ViewModel() {

    private val invite = MutableStateFlow<Pair<String?, Boolean>>(null to false)
    private val redeem = MutableStateFlow(RedeemState())

    private data class RedeemState(
        val draft: String = "",
        val busy: Boolean = false,
        val message: String? = null,
    )

    val state: StateFlow<SettingsState> = combine(
        settings.settings,
        auth.authState,
        guardians.link,
        invite,
        combine(redeem, db.subjectMetaDao().observeAll()) { r, metas -> r to metas.size },
    ) { s, user, link, inviteState, (redeemState, metaCount) ->
        val (code, busy) = inviteState
        SettingsState(
            schoolName = s.schoolName,
            grade = s.grade,
            classNum = s.classNum,
            theme = s.theme,
            morningAlarm = s.morningAlarm,
            showAcademy = s.showAcademyInTimetable,
            allergenCount = s.myAllergens.size,
            signedIn = user != null,
            displayName = user?.displayName ?: user?.email,
            guardianLinked = link.linked,
            inviteCode = code,
            inviteBusy = busy,
            periodTimes = s.periodTimes,
            subjectMetaCount = metaCount,
            redeemDraft = redeemState.draft,
            redeemBusy = redeemState.busy,
            redeemMessage = redeemState.message,
            isGuardian = s.isGuardian,
            widgetOpacity = s.widgetOpacity,
            ddayTitle = s.ddayTitle,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsState())

    /** 보호자 연동 — 6자리 코드 생성. 24시간 유효. */
    fun createInviteCode() = viewModelScope.launch {
        invite.value = null to true
        val result = guardians.createInviteCode(settings.current().role)
        invite.value = result.getOrNull() to false
    }

    fun setRedeemDraft(value: String) = redeem.update {
        it.copy(draft = value.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(6), message = null)
    }

    /** 보호자 역할로 자녀 코드를 입력했을 때. */
    fun redeemCode() = viewModelScope.launch {
        val code = redeem.value.draft
        if (code.length != 6) {
            redeem.update { it.copy(message = "6자리 코드를 입력해 주세요.") }
            return@launch
        }
        redeem.update { it.copy(busy = true, message = null) }
        val result = guardians.redeemInviteCode(code)
        redeem.update {
            it.copy(
                busy = false,
                draft = if (result.isSuccess) "" else it.draft,
                message = if (result.isSuccess) "연결됐어요."
                else result.exceptionOrNull()?.message ?: "연결하지 못했어요.",
            )
        }
    }

    fun signOut() {
        auth.signOut()
        invite.value = null to false
    }

    /**
     * 아침 알림 시각 — 꺼짐 → 07:00 → 07:30 → 08:00 → 꺼짐 순으로 돈다.
     * 별도 화면을 만들 만큼 고를 게 많지 않다.
     */
    fun cycleMorningAlarm() = viewModelScope.launch {
        val next = when (settings.current().morningAlarm) {
            null -> "07:00"
            "07:00" -> "07:30"
            "07:30" -> "08:00"
            else -> null
        }
        settings.setMorningAlarm(next)
    }

    /** 위젯 배경 불투명도 — 100 → 75 → 50 → 25 → 0 → 100 순으로 돈다. */
    fun cycleWidgetOpacity() = viewModelScope.launch {
        val next = when (settings.current().widgetOpacity) {
            in 76..100 -> 75
            in 51..75 -> 50
            in 26..50 -> 25
            in 1..25 -> 0
            else -> 100
        }
        settings.setWidgetOpacity(next)
        updateAllWidgets(context)
    }

    fun cycleTheme() = viewModelScope.launch {
        val next = when (settings.current().theme) {
            "system" -> "light"
            "light" -> "dark"
            else -> "system"
        }
        settings.setTheme(next)
    }

    fun toggleAcademy() = viewModelScope.launch {
        settings.setShowAcademy(!settings.current().showAcademyInTimetable)
    }

    /** 데이터 초기화 — 로컬 캐시와 설정을 비운다. Firestore 데이터는 건드리지 않는다. */
    fun resetAll() = viewModelScope.launch {
        db.timetableDao().wipeTimetable()
        db.timetableDao().wipeBaseline()
        db.mealDao().wipe()
        db.scheduleDao().wipe()
        db.subjectMetaDao().wipe()
        db.supplyDao().wipe()
        settings.wipe()
    }
}
