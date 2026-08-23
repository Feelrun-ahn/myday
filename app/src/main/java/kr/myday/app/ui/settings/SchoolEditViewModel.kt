package kr.myday.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kr.myday.app.data.repo.SchoolSearchRepository
import kr.myday.app.data.prefs.SettingsStore
import kr.myday.app.data.repo.RefreshCoordinator
import kr.myday.app.domain.model.School
import javax.inject.Inject

data class SchoolEditState(
    val currentLabel: String = "",
    val query: String = "",
    val results: List<School> = emptyList(),
    val selected: School? = null,
    val grade: String = "",
    val classNum: String = "",
    val saving: Boolean = false,
    val error: String? = null,
) {
    val canSave: Boolean
        get() = selected != null && grade.isNotBlank() && classNum.isNotBlank()
}

@OptIn(FlowPreview::class)
@HiltViewModel
class SchoolEditViewModel @Inject constructor(
    private val settings: SettingsStore,
    private val schools: SchoolSearchRepository,
    private val refresh: RefreshCoordinator,
) : ViewModel() {

    private val _state = MutableStateFlow(SchoolEditState())
    val state: StateFlow<SchoolEditState> = _state.asStateFlow()

    private val queries = MutableStateFlow("")

    init {
        viewModelScope.launch {
            val s = settings.current()
            _state.update {
                it.copy(
                    currentLabel = listOf(s.schoolName, "${s.grade}학년 ${s.classNum}반")
                        .filter { v -> v.isNotBlank() }
                        .joinToString(" · ")
                        .ifBlank { "설정되지 않음" },
                    grade = s.grade.takeIf { g -> g > 0 }?.toString().orEmpty(),
                    classNum = s.classNum.takeIf { c -> c.isNotBlank() }.orEmpty(),
                )
            }
        }

        // 글자마다 조회하면 NEIS 를 두드리는 횟수가 폭증한다
        viewModelScope.launch {
            queries.debounce(300).filter { it.length >= 2 }.collect { q ->
                val found = runCatching { schools.search(q) }.getOrDefault(emptyList())
                _state.update { it.copy(results = found) }
            }
        }
    }

    fun search(value: String) {
        _state.update { it.copy(query = value, error = null) }
        queries.value = value.trim()
    }

    fun select(school: School) = _state.update {
        it.copy(selected = school, results = emptyList(), query = school.name)
    }

    fun setGrade(v: String) = _state.update {
        it.copy(grade = v.filter { c -> c.isDigit() }.take(1), error = null)
    }

    fun setClassNum(v: String) = _state.update {
        it.copy(classNum = v.filter { c -> c.isDigit() }.take(2), error = null)
    }

    /**
     * 저장을 누르기 전까지는 설정을 건드리지 않는다.
     * 중간에 나가도 원래 학교가 그대로 남아 있어야 한다.
     */
    fun save(onDone: () -> Unit) = viewModelScope.launch {
        val s = _state.value
        val school = s.selected ?: return@launch
        _state.update { it.copy(saving = true, error = null) }

        settings.setSchool(school)
        settings.setClass(
            grade = s.grade.toIntOrNull() ?: 1,
            classNum = s.classNum,
        )
        runCatching { refresh.refreshAround() }

        _state.update { it.copy(saving = false) }
        onDone()
    }
}
