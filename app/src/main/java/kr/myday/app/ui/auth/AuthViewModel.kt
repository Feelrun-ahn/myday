package kr.myday.app.ui.auth

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kr.myday.app.data.auth.AuthRepository
import kr.myday.app.data.auth.AuthResult
import kr.myday.app.data.auth.GoogleSignInHelper
import kr.myday.app.data.repo.SupplyMigration
import javax.inject.Inject

enum class AuthMode { SIGN_IN, SIGN_UP }

data class AuthUiState(
    // 두 번째부터는 로그인이 기본 동작이다. 가입은 한 번만 하는 일.
    val mode: AuthMode = AuthMode.SIGN_IN,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val passwordConfirm: String = "",
    val busy: Boolean = false,
    val error: String? = null,
    val done: Boolean = false,
) {
    val isSignUp: Boolean get() = mode == AuthMode.SIGN_UP

    /** 가입일 때만 비밀번호를 두 번 받는다. */
    val passwordMismatch: Boolean
        get() = isSignUp && passwordConfirm.isNotEmpty() && password != passwordConfirm

    val canSubmit: Boolean
        get() = !busy && email.isNotBlank() && password.length >= 6 && when (mode) {
            AuthMode.SIGN_IN -> true
            AuthMode.SIGN_UP -> name.isNotBlank() && password == passwordConfirm
        }
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val google: GoogleSignInHelper,
    private val migration: SupplyMigration,
    private val settings: kr.myday.app.data.prefs.SettingsStore,
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun setMode(mode: AuthMode) = _state.update {
        // 모드를 바꾸면 입력한 비밀번호는 지운다. 가입용과 로그인용이 섞이면 헷갈린다.
        it.copy(mode = mode, error = null, password = "", passwordConfirm = "")
    }
    fun setName(v: String) = _state.update { it.copy(name = v, error = null) }
    fun setEmail(v: String) = _state.update { it.copy(email = v, error = null) }
    fun setPassword(v: String) = _state.update { it.copy(password = v, error = null) }
    fun setPasswordConfirm(v: String) = _state.update { it.copy(passwordConfirm = v, error = null) }

    fun submit() = viewModelScope.launch {
        val s = _state.value
        _state.update { it.copy(busy = true, error = null) }
        val role = settings.current().role.raw
        val result = when (s.mode) {
            AuthMode.SIGN_UP -> auth.signUpWithEmail(s.email, s.password, s.name, role)
            AuthMode.SIGN_IN -> auth.signInWithEmail(s.email, s.password)
        }
        finish(result)
    }

    fun signInWithGoogle(activityContext: Context, webClientId: String) = viewModelScope.launch {
        // SHA-1 을 Firebase 에 등록하지 않으면 google-services.json 에
        // default_web_client_id 가 생기지 않는다. 그 상태로는 무조건 취소로 끝나므로
        // "취소됐어요" 대신 진짜 원인을 알려준다.
        if (webClientId.isBlank() || webClientId.startsWith("여기에")) {
            _state.update {
                it.copy(error = "Google 로그인이 아직 설정되지 않았어요. 이메일로 로그인해 주세요.")
            }
            return@launch
        }

        _state.update { it.copy(busy = true, error = null) }
        val token = google.requestIdToken(activityContext, webClientId)
        if (token == null) {
            _state.update {
                it.copy(busy = false, error = "Google 로그인이 취소됐어요. 다시 시도하거나 이메일로 로그인해 주세요.")
            }
            return@launch
        }
        finish(auth.signInWithGoogleIdToken(token, settings.current().role.raw))
    }

    private suspend fun finish(result: AuthResult) {
        when (result) {
            is AuthResult.Success -> {
                // 비로그인 때 저장해 둔 준비물을 한 번만 Firestore 로 옮긴다.
                // 보호자에게는 옮길 준비물이 없다.
                if (!settings.current().isGuardian) {
                    runCatching { migration.migrateLocalSupplies() }
                }
                _state.update { it.copy(busy = false, done = true) }
            }
            is AuthResult.Failure ->
                _state.update { it.copy(busy = false, error = result.message) }
        }
    }
}
