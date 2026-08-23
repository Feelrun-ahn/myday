package kr.myday.app.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kr.myday.app.data.repo.RefreshCoordinator
import kr.myday.app.widget.updateAllWidgets
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * 새벽 4시 · 아침 6시 30분에 시간표와 급식을 갱신하고 위젯을 다시 그린다.
 * 실패해도 캐시로 동작해야 하므로 재시도는 한 번만 하고 성공으로 끝낸다.
 */
@HiltWorker
class RefreshWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val coordinator: RefreshCoordinator,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val outcome = runCatching { coordinator.refreshAround() }.getOrNull()
        updateAllWidgets(applicationContext)
        return when {
            outcome == null && runAttemptCount < 2 -> Result.retry()
            else -> Result.success()
        }
    }

    companion object {
        private const val DAWN = "refresh-dawn"
        private const val MORNING = "refresh-morning"

        fun schedule(context: Context) {
            val wm = WorkManager.getInstance(context)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            listOf(DAWN to LocalTime.of(4, 0), MORNING to LocalTime.of(6, 30)).forEach { (name, at) ->
                val request = PeriodicWorkRequestBuilder<RefreshWorker>(Duration.ofDays(1))
                    .setConstraints(constraints)
                    .setInitialDelay(delayUntil(at))
                    .build()
                wm.enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.UPDATE, request)
            }
        }

        /** 위젯 갱신 예산을 아끼려고 등교 시간대에만 자주 돈다. */
        fun scheduleWidgetTicks(context: Context) {
            val request = PeriodicWorkRequestBuilder<WidgetTickWorker>(Duration.ofMinutes(30))
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork("widget-tick", ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        private fun delayUntil(time: LocalTime): Duration {
            val now = LocalDateTime.now()
            var next = now.toLocalDate().atTime(time)
            if (!next.isAfter(now)) next = next.plusDays(1)
            return Duration.between(now, next)
        }
    }
}

/**
 * 네트워크를 치지 않고 위젯만 다시 그린다.
 * "지금 몇 교시" 표시가 시간이 지나면 틀어지기 때문에 필요하다.
 */
@HiltWorker
class WidgetTickWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val hour = LocalTime.now().hour
        if (hour in 6..16) updateAllWidgets(applicationContext)
        return Result.success()
    }
}
