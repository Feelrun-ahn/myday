package kr.myday.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import kr.myday.app.work.RefreshWorker
import javax.inject.Inject

@HiltAndroidApp
class MyDayApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        RefreshWorker.schedule(this)
        RefreshWorker.scheduleWidgetTicks(this)
    }
}
