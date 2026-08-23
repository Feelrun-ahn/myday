package kr.myday.app.data.repo

import kr.myday.app.core.util.toLocalDateOrNull
import kr.myday.app.data.local.SupplyDao
import kr.myday.app.data.cloud.TodoRepository
import kr.myday.app.domain.model.TodoKind
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 비로그인 사용자가 Room 에 쌓아둔 준비물을 로그인 시 Firestore 로 1회 옮긴다
 * (DATA_MODEL.md §오프라인 정책).
 */
@Singleton
class SupplyMigration @Inject constructor(
    private val dao: SupplyDao,
    private val todos: TodoRepository,
) {
    suspend fun migrateLocalSupplies(from: LocalDate = LocalDate.now().minusDays(7)) {
        var day = from
        repeat(21) {
            dao.getDay(day.toYmd()).forEach { item ->
                todos.add(
                    title = item.title,
                    subject = item.subject,
                    dueDate = item.date.toLocalDateOrNull(),
                    kind = TodoKind.SUPPLY,
                )
                dao.delete(item.id)
            }
            day = day.plusDays(1)
        }
    }

    private fun LocalDate.toYmd(): String = kr.myday.app.core.util.YMD.format(this)
}
