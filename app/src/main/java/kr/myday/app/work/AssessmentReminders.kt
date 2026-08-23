package kr.myday.app.work

import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kr.myday.app.R
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 수행평가 알림.
 *
 * 일주일 전과 전날 저녁에 한 번씩. 당일 아침에 알려주면 이미 늦었다.
 * 알림 시각은 저녁 8시 — 그때가 준비를 시작할 수 있는 마지막 시점이다.
 */
@Singleton
class AssessmentReminders @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    companion object {
        private val NOTIFY_AT: LocalTime = LocalTime.of(20, 0)
        const val KEY_TITLE = "title"
        const val KEY_MESSAGE = "message"
    }

    fun schedule(title: String, dueDate: LocalDate) {
        listOf(
            7L to "일주일 뒤예요",
            1L to "내일이에요",
        ).forEach { (daysBefore, phrase) ->
            val at = dueDate.minusDays(daysBefore).atTime(NOTIFY_AT)
            val delay = Duration.between(LocalDateTime.now(), at)
            if (delay.isNegative) return@forEach   // 이미 지난 시점은 건너뛴다

            val request = OneTimeWorkRequestBuilder<AssessmentReminderWorker>()
                .setInitialDelay(delay)
                .setInputData(
                    Data.Builder()
                        .putString(KEY_TITLE, title)
                        .putString(KEY_MESSAGE, "$title · $phrase")
                        .build()
                )
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                "assessment-$title-$daysBefore",
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }

    fun cancel(title: String) {
        listOf(7L, 1L).forEach {
            WorkManager.getInstance(context).cancelUniqueWork("assessment-$title-$it")
        }
    }
}

@HiltWorker
class AssessmentReminderWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val message = inputData.getString(AssessmentReminders.KEY_MESSAGE) ?: return Result.success()
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        val channel = applicationContext.getString(R.string.notification_channel_notice)

        val notification = NotificationCompat.Builder(applicationContext, channel)
            .setSmallIcon(R.mipmap.ic_launcher_foreground)
            .setContentTitle("수행평가")
            .setContentText(message)
            .setAutoCancel(true)
            .build()

        runCatching { manager.notify(message.hashCode(), notification) }
        return Result.success()
    }
}
