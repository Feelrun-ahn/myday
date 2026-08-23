package kr.myday.app.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kr.myday.app.BuildConfig
import kr.myday.app.data.local.AppDatabase
import kr.myday.app.data.neis.NeisService
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun okHttp(@ApplicationContext context: Context): OkHttpClient =
        OkHttpClient.Builder()
            .cache(Cache(context.cacheDir.resolve("http"), 8L * 1024 * 1024))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

    @Provides
    @Singleton
    fun neis(client: OkHttpClient): NeisService =
        NeisService(client, BuildConfig.NEIS_KEY, BuildConfig.WORKER_BASE)

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "myday.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides fun timetableDao(db: AppDatabase) = db.timetableDao()
    @Provides fun mealDao(db: AppDatabase) = db.mealDao()
    @Provides fun scheduleDao(db: AppDatabase) = db.scheduleDao()
    @Provides fun subjectMetaDao(db: AppDatabase) = db.subjectMetaDao()
    @Provides fun supplyDao(db: AppDatabase) = db.supplyDao()
    @Provides fun manualLessonDao(db: AppDatabase) = db.manualLessonDao()
    @Provides fun weeklyLessonDao(db: AppDatabase) = db.weeklyLessonDao()

    @Provides
    @Singleton
    fun appContext(@ApplicationContext context: Context): Context = context
}
