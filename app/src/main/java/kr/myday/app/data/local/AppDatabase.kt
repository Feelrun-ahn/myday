package kr.myday.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        TimetableEntity::class,
        BaselineEntity::class,
        MealEntity::class,
        ScheduleEntity::class,
        SubjectMetaEntity::class,
        ManualLessonEntity::class,
        WeeklyLessonEntity::class,
        LocalSupplyEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun timetableDao(): TimetableDao
    abstract fun mealDao(): MealDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun subjectMetaDao(): SubjectMetaDao
    abstract fun manualLessonDao(): ManualLessonDao
    abstract fun weeklyLessonDao(): WeeklyLessonDao
    abstract fun supplyDao(): SupplyDao
}
