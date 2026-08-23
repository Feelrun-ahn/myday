package kr.myday.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kr.myday.app.core.util.PeriodTimes
import kr.myday.app.core.util.toLocalDateOrNull
import kr.myday.app.core.util.ymd
import java.time.LocalDate
import kr.myday.app.domain.model.UserRole
import kr.myday.app.domain.model.School
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "settings")

/**
 * 학교·학년·반은 기기에만 저장한다. 서버로 올리지 않는다 (README §6 개인정보).
 */
@Singleton
class SettingsStore @Inject constructor(
    private val context: Context,
) {
    private object K {
        val officeCode = stringPreferencesKey("officeCode")
        val schoolCode = stringPreferencesKey("schoolCode")
        val schoolName = stringPreferencesKey("schoolName")
        val schoolKind = stringPreferencesKey("schoolKind")
        val grade = intPreferencesKey("grade")
        val classNum = stringPreferencesKey("classNum")
        val semester = intPreferencesKey("semester")
        val theme = stringPreferencesKey("theme")
        val morningAlarm = stringPreferencesKey("morningAlarm")
        val showAcademy = booleanPreferencesKey("showAcademyInTimetable")
        val allergens = stringSetPreferencesKey("myAllergens")
        val onboarded = booleanPreferencesKey("onboarded")
        val periodTimes = stringPreferencesKey("periodTimes")
        val role = stringPreferencesKey("role")
        val widgetOpacity = intPreferencesKey("widgetOpacity")
        val ddayTitle = stringPreferencesKey("ddayTitle")
        val ddayDate = stringPreferencesKey("ddayDate")
    }

    data class Settings(
        val officeCode: String = "",
        val schoolCode: String = "",
        val schoolName: String = "",
        val schoolKind: String = "",
        val grade: Int = 1,
        val classNum: String = "1",
        val semester: Int = 0,        // 0 = 날짜로 자동 추정
        val theme: String = "system",
        val morningAlarm: String? = null,
        val showAcademyInTimetable: Boolean = true,
        val myAllergens: Set<Int> = emptySet(),
        val onboarded: Boolean = false,
        val periodTimes: PeriodTimes = PeriodTimes.DEFAULT,
        val role: UserRole = UserRole.STUDENT,
        /** 위젯 배경 불투명도 0~100. 100 이면 꽉 찬 배경. */
        val widgetOpacity: Int = 100,
        /** 직접 정한 디데이. 학사일정에서 짐작하지 않는다. */
        val ddayTitle: String = "",
        val ddayDate: LocalDate? = null,
    ) {
        val hasDday: Boolean get() = ddayTitle.isNotBlank() && ddayDate != null

        /** 시간표·급식을 부를 수 있는 상태인가. 보호자는 학교를 고르지 않는다. */
        val isConfigured: Boolean
            get() = role == UserRole.STUDENT && officeCode.isNotBlank() && schoolCode.isNotBlank()

        val isGuardian: Boolean get() = role == UserRole.GUARDIAN
    }

    val settings: Flow<Settings> = context.dataStore.data.map { it.toSettings() }

    suspend fun current(): Settings = settings.first()

    private fun Preferences.toSettings() = Settings(
        officeCode = this[K.officeCode].orEmpty(),
        schoolCode = this[K.schoolCode].orEmpty(),
        schoolName = this[K.schoolName].orEmpty(),
        schoolKind = this[K.schoolKind].orEmpty(),
        grade = this[K.grade] ?: 1,
        classNum = this[K.classNum] ?: "1",
        semester = this[K.semester] ?: 0,
        theme = this[K.theme] ?: "system",
        morningAlarm = this[K.morningAlarm],
        showAcademyInTimetable = this[K.showAcademy] ?: true,
        myAllergens = this[K.allergens]?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet(),
        onboarded = this[K.onboarded] ?: false,
        periodTimes = PeriodTimes.parse(this[K.periodTimes]),
        role = UserRole.from(this[K.role]),
        widgetOpacity = (this[K.widgetOpacity] ?: 100).coerceIn(0, 100),
        ddayTitle = this[K.ddayTitle].orEmpty(),
        ddayDate = this[K.ddayDate]?.toLocalDateOrNull(),
    )

    suspend fun setSchool(school: School) = context.dataStore.edit {
        it[K.officeCode] = school.officeCode
        it[K.schoolCode] = school.schoolCode
        it[K.schoolName] = school.name
        it[K.schoolKind] = school.kind
    }

    suspend fun setClass(grade: Int, classNum: String) = context.dataStore.edit {
        it[K.grade] = grade
        it[K.classNum] = classNum
    }

    suspend fun setOnboarded(value: Boolean) = context.dataStore.edit { it[K.onboarded] = value }
    suspend fun setTheme(value: String) = context.dataStore.edit { it[K.theme] = value }
    suspend fun setSemester(value: Int) = context.dataStore.edit { it[K.semester] = value }
    suspend fun setMorningAlarm(value: String?) = context.dataStore.edit {
        if (value == null) it.remove(K.morningAlarm) else it[K.morningAlarm] = value
    }
    suspend fun setShowAcademy(value: Boolean) = context.dataStore.edit { it[K.showAcademy] = value }
    suspend fun setAllergens(value: Set<Int>) = context.dataStore.edit {
        it[K.allergens] = value.map(Int::toString).toSet()
    }

    suspend fun setRole(value: UserRole) = context.dataStore.edit { it[K.role] = value.raw }

    suspend fun setDday(title: String, date: LocalDate?) = context.dataStore.edit {
        if (title.isBlank() || date == null) {
            it.remove(K.ddayTitle); it.remove(K.ddayDate)
        } else {
            it[K.ddayTitle] = title.trim()
            it[K.ddayDate] = date.ymd()
        }
    }

    suspend fun setWidgetOpacity(value: Int) = context.dataStore.edit {
        it[K.widgetOpacity] = value.coerceIn(0, 100)
    }

    suspend fun setPeriodTimes(value: PeriodTimes) = context.dataStore.edit {
        it[K.periodTimes] = value.serialize()
    }

    suspend fun resetPeriodTimes() = context.dataStore.edit { it.remove(K.periodTimes) }

    suspend fun wipe() = context.dataStore.edit { it.clear() }
}
