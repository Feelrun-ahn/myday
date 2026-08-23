package kr.myday.app.data.repo

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kr.myday.app.core.util.toLocalDateOrNull
import kr.myday.app.core.util.ymd
import kr.myday.app.data.local.MealDao
import kr.myday.app.data.local.MealEntity
import kr.myday.app.data.neis.NeisService
import kr.myday.app.data.neis.cleanKcal
import kr.myday.app.data.neis.parseDishes
import kr.myday.app.data.prefs.SettingsStore
import kr.myday.app.domain.model.Dish
import kr.myday.app.domain.model.Meal
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MealRepository @Inject constructor(
    private val neis: NeisService,
    private val dao: MealDao,
    private val settings: SettingsStore,
) {
    fun observe(from: LocalDate, to: LocalDate): Flow<List<Meal>> =
        dao.observeRange(from.ymd(), to.ymd()).map { list -> list.mapNotNull { it.toMeal() } }

    fun observeDay(date: LocalDate): Flow<Meal?> =
        dao.observeDay(date.ymd()).map { it?.toMeal() }

    suspend fun snapshotDay(date: LocalDate): Meal? = dao.getDay(date.ymd())?.toMeal()

    suspend fun refresh(from: LocalDate, to: LocalDate): Result<Unit> = runCatching {
        val s = settings.current()
        if (!s.isConfigured) return@runCatching

        val rows = neis.allRows(
            path = "mealServiceDietInfo",
            params = mapOf(
                "ATPT_OFCDC_SC_CODE" to s.officeCode,
                "SD_SCHUL_CODE" to s.schoolCode,
                "MLSV_FROM_YMD" to from.ymd(),
                "MLSV_TO_YMD" to to.ymd(),
                "MMEAL_SC_CODE" to "2",   // 중식
            ),
            pSize = 200,
        )
        if (rows.isEmpty()) return@runCatching   // 급식 없는 날은 정상

        val now = System.currentTimeMillis()
        dao.upsert(
            rows.mapNotNull { r ->
                val date = r.optString("MLSV_YMD").toLocalDateOrNull() ?: return@mapNotNull null
                MealEntity(
                    date = date.ymd(),
                    dishesJson = parseDishes(r.optString("DDISH_NM")).toJson(),
                    kcal = cleanKcal(r.optString("CAL_INFO")),
                    fetchedAt = now,
                )
            }
        )
    }

    private fun MealEntity.toMeal(): Meal? {
        val d = date.toLocalDateOrNull() ?: return null
        return Meal(date = d, dishes = dishesJson.toDishes(), kcal = kcal)
    }
}

internal fun List<Dish>.toJson(): String {
    val arr = JSONArray()
    forEach { d ->
        arr.put(
            JSONObject().apply {
                put("n", d.name)
                put("a", JSONArray(d.allergens))
            }
        )
    }
    return arr.toString()
}

internal fun String.toDishes(): List<Dish> = runCatching {
    val arr = JSONArray(this)
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val a = o.optJSONArray("a")
        Dish(
            name = o.optString("n"),
            allergens = (0 until (a?.length() ?: 0)).map { a!!.optInt(it) },
        )
    }
}.getOrDefault(emptyList())
