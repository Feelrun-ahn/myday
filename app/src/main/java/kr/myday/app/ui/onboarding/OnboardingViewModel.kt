package kr.myday.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kr.myday.app.data.prefs.SettingsStore
import kr.myday.app.data.repo.RefreshCoordinator
import kr.myday.app.data.repo.SchoolSearchRepository
import kr.myday.app.domain.model.School
import kr.myday.app.domain.model.UserRole
import javax.inject.Inject

enum class OnboardingStage { INTRO, ROLE, SCHOOL, CLASS }

data class OnboardingState(
    val stage: OnboardingStage = OnboardingStage.INTRO,
    val role: UserRole? = null,
    val query: String = "",
    val results: List<School> = emptyList(),
    val searching: Boolean = false,
    val emptyResult: Boolean = false,
    val error: String? = null,
    val selected: School? = null,
    val grade: Int? = null,
    val classNum: String? = null,
    val saving: Boolean = false,
    val done: Boolean = false,
) {
    val gradeCount: Int get() = if (selected?.kind?.contains("초등") == true) 6 else 3
    val canContinue: Boolean get() = selected != null
    val canFinish: Boolean get() = grade != null && classNum != null
}

@OptIn(FlowPreview::class)
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val search: SchoolSearchRepository,
    private val settings: SettingsStore,
    private val refresh: RefreshCoordinator,
) : ViewModel() {

    private val _state = MutableStateFlow(OnboardingState())
    val state: StateFlow<OnboardingState> = _state.asStateFlow()

    private var searchJob: Job? = null

    /** 디바운스 300ms 로 schoolInfo 호출 (README §4.1). */
    fun onQueryChange(value: String) {
        _state.update { it.copy(query = value, emptyResult = false, error = null) }
        searchJob?.cancel()
        if (value.isBlank()) {
            _state.update { it.copy(results = emptyList(), searching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(300)
            _state.update { it.copy(searching = true) }
            val result = runCatching { search.search(value.trim()) }
            _state.update { s ->
                result.fold(
                    onSuccess = { list ->
                        s.copy(
                            results = list,
                            searching = false,
                            emptyResult = list.isEmpty(),
                            error = null,
                        )
                    },
                    onFailure = {
                        s.copy(
                            results = emptyList(),
                            searching = false,
                            error = "학교를 불러오지 못했어요. 잠시 뒤 다시 시도해 주세요.",
                        )
                    },
                )
            }
        }
    }

    fun selectSchool(school: School) = _state.update { it.copy(selected = school) }

    fun finishIntro() = _state.update { it.copy(stage = OnboardingStage.ROLE) }

    /**
     * 역할 선택.
     * 보호자는 학교·학년·반을 고를 필요가 없다 — 그 정보는 자녀 기기에만 있고
     * 보호자에게 물어봐야 알 수도 없다. 바로 온보딩을 끝내고 연결 화면으로 보낸다.
     */
    fun selectRole(role: UserRole) {
        _state.update { it.copy(role = role) }
        if (role == UserRole.GUARDIAN) {
            viewModelScope.launch {
                settings.setRole(role)
                settings.setOnboarded(true)
                _state.update { it.copy(done = true) }
            }
        } else {
            _state.update { it.copy(stage = OnboardingStage.SCHOOL) }
        }
    }

    fun goToClassStep() {
        if (_state.value.canContinue) _state.update { it.copy(stage = OnboardingStage.CLASS) }
    }

    fun back() = _state.update {
        when (it.stage) {
            OnboardingStage.CLASS -> it.copy(stage = OnboardingStage.SCHOOL)
            OnboardingStage.SCHOOL -> it.copy(stage = OnboardingStage.ROLE)
            else -> it.copy(stage = OnboardingStage.INTRO)
        }
    }

    fun selectGrade(grade: Int) = _state.update { it.copy(grade = grade) }
    fun selectClass(classNum: String) = _state.update { it.copy(classNum = classNum) }

    fun finish() {
        val s = _state.value
        val school = s.selected ?: return
        val grade = s.grade ?: return
        val classNum = s.classNum ?: return

        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            settings.setRole(UserRole.STUDENT)
            settings.setSchool(school)
            settings.setClass(grade, classNum)
            settings.setOnboarded(true)
            // 첫 화면이 비어 보이지 않게 여기서 한 번 당겨온다. 실패해도 넘어간다.
            runCatching { refresh.refreshAround() }
            _state.update { it.copy(saving = false, done = true) }
        }
    }
}
