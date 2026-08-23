package kr.myday.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kr.myday.app.data.prefs.SettingsStore
import javax.inject.Inject

@HiltViewModel
class AllergenViewModel @Inject constructor(
    private val settings: SettingsStore,
) : ViewModel() {

    val selected: StateFlow<Set<Int>> = settings.settings
        .map { it.myAllergens }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    fun toggle(code: Int) = viewModelScope.launch {
        val current = settings.current().myAllergens
        settings.setAllergens(if (code in current) current - code else current + code)
    }
}
