package kr.myday.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.stateIn
import kr.myday.app.core.design.ThemeMode
import kr.myday.app.data.prefs.SettingsStore
import javax.inject.Inject

data class AppState(
    val loading: Boolean = true,
    val onboarded: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isGuardian: Boolean = false,
)

@HiltViewModel
class AppViewModel @Inject constructor(
    private val auth: kr.myday.app.data.auth.AuthRepository,
    settings: SettingsStore,
) : ViewModel() {

    init {
        // 하루에 한 번만 기록된다 (AuthRepository.touchActive 주석 참고)
        viewModelScope.launch { runCatching { auth.touchActive() } }
    }

    val state: StateFlow<AppState> = settings.settings
        .map { s ->
            AppState(
                loading = false,
                // 보호자는 학교를 고르지 않으므로 isConfigured 를 따지지 않는다
                onboarded = s.onboarded && (s.isGuardian || s.isConfigured),
                themeMode = ThemeMode.from(s.theme),
                isGuardian = s.isGuardian,
            )
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppState())
}
