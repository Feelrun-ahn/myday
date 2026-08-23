package kr.myday.app.ui.meal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kr.myday.app.core.util.weekStart
import kr.myday.app.data.prefs.SettingsStore
import kr.myday.app.data.repo.MealRepository
import kr.myday.app.domain.model.Meal
import java.time.LocalDate
import javax.inject.Inject

enum class MealRange { WEEK, MONTH }

data class MealState(
    val range: MealRange = MealRange.WEEK,
    val anchor: LocalDate = LocalDate.now(),
    val meals: List<Meal> = emptyList(),
    val myAllergens: Set<Int> = emptySet(),
    val selected: Meal? = null,
) {
    fun mealOn(date: LocalDate): Meal? = meals.firstOrNull { it.date == date }

    /** 설정한 알레르기에 걸리는 메뉴가 있으면 경고 점을 띄운다. */
    fun hasAllergenWarning(meal: Meal): Boolean =
        myAllergens.isNotEmpty() && meal.dishes.any { d -> d.allergens.any { it in myAllergens } }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MealViewModel @Inject constructor(
    private val repo: MealRepository,
    settings: SettingsStore,
) : ViewModel() {

    private val range = MutableStateFlow(MealRange.WEEK)
    private val anchor = MutableStateFlow(LocalDate.now())
    private val selected = MutableStateFlow<Meal?>(null)

    private fun boundsOf(range: MealRange, anchor: LocalDate): Pair<LocalDate, LocalDate> =
        when (range) {
            MealRange.WEEK -> anchor.weekStart() to anchor.weekStart().plusDays(4)
            MealRange.MONTH -> anchor.withDayOfMonth(1) to anchor.withDayOfMonth(anchor.lengthOfMonth())
        }

    val state: StateFlow<MealState> = combine(
        range,
        anchor,
        combine(range, anchor) { r, a -> boundsOf(r, a) }
            .flatMapLatest { (from, to) -> repo.observe(from, to) },
        settings.settings,
        selected,
    ) { r, a, meals, s, sel ->
        MealState(
            range = r,
            anchor = a,
            meals = meals,
            myAllergens = s.myAllergens,
            selected = sel,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MealState())

    init { refresh() }

    fun setRange(value: MealRange) {
        range.value = value
        refresh()
    }

    fun select(meal: Meal?) { selected.value = meal }

    private fun refresh() = viewModelScope.launch {
        val (from, to) = boundsOf(range.value, anchor.value)
        runCatching { repo.refresh(from, to) }
    }
}
