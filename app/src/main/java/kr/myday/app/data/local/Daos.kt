package kr.myday.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TimetableDao {
    @Query("SELECT * FROM timetable WHERE date = :date ORDER BY period")
    fun observeDay(date: String): Flow<List<TimetableEntity>>

    @Query("SELECT * FROM timetable WHERE date BETWEEN :from AND :to ORDER BY date, period")
    fun observeRange(from: String, to: String): Flow<List<TimetableEntity>>

    @Query("SELECT * FROM timetable WHERE date = :date ORDER BY period")
    suspend fun getDay(date: String): List<TimetableEntity>

    @Query("SELECT * FROM timetable WHERE date BETWEEN :from AND :to ORDER BY date, period")
    suspend fun getRange(from: String, to: String): List<TimetableEntity>

    @Upsert
    suspend fun upsert(items: List<TimetableEntity>)

    @Query("DELETE FROM timetable WHERE date BETWEEN :from AND :to")
    suspend fun clearRange(from: String, to: String)

    @Query("UPDATE timetable SET changed = 0 WHERE date BETWEEN :from AND :to")
    suspend fun acknowledgeChanges(from: String, to: String)

    @Transaction
    suspend fun replaceRange(from: String, to: String, items: List<TimetableEntity>) {
        clearRange(from, to)
        upsert(items)
    }

    @Query("SELECT * FROM timetable_baseline")
    suspend fun baseline(): List<BaselineEntity>

    @Upsert
    suspend fun upsertBaseline(items: List<BaselineEntity>)

    @Query("DELETE FROM timetable")
    suspend fun wipeTimetable()

    @Query("DELETE FROM timetable_baseline")
    suspend fun wipeBaseline()
}

@Dao
interface ManualLessonDao {
    @Query("SELECT * FROM manual_lesson WHERE date BETWEEN :from AND :to")
    fun observeRange(from: String, to: String): Flow<List<ManualLessonEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ManualLessonEntity)

    @Query("DELETE FROM manual_lesson WHERE date = :date AND period = :period")
    suspend fun delete(date: String, period: Int)

    /** 학교가 올린 시간표로 갈아탈 때 그 날짜 것을 통째로 지운다. */
    @Query("DELETE FROM manual_lesson WHERE date = :date")
    suspend fun clearDay(date: String)
}

@Dao
interface WeeklyLessonDao {
    @Query("SELECT * FROM weekly_lesson")
    fun observeAll(): Flow<List<WeeklyLessonEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<WeeklyLessonEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: WeeklyLessonEntity)

    @Query("DELETE FROM weekly_lesson WHERE dayOfWeek = :dayOfWeek AND period = :period")
    suspend fun delete(dayOfWeek: Int, period: Int)

    @Query("DELETE FROM weekly_lesson")
    suspend fun clear()
}

@Dao
interface MealDao {
    @Query("SELECT * FROM meal WHERE date = :date")
    fun observeDay(date: String): Flow<MealEntity?>

    @Query("SELECT * FROM meal WHERE date BETWEEN :from AND :to ORDER BY date")
    fun observeRange(from: String, to: String): Flow<List<MealEntity>>

    @Query("SELECT * FROM meal WHERE date = :date")
    suspend fun getDay(date: String): MealEntity?

    @Query("SELECT * FROM meal WHERE date BETWEEN :from AND :to ORDER BY date")
    suspend fun getRange(from: String, to: String): List<MealEntity>

    @Upsert
    suspend fun upsert(items: List<MealEntity>)

    @Query("DELETE FROM meal")
    suspend fun wipe()
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedule WHERE date BETWEEN :from AND :to ORDER BY date")
    fun observeRange(from: String, to: String): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedule WHERE date >= :from ORDER BY date LIMIT :limit")
    suspend fun upcoming(from: String, limit: Int): List<ScheduleEntity>

    @Query("SELECT * FROM schedule WHERE date = :date")
    suspend fun onDate(date: String): List<ScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(items: List<ScheduleEntity>)

    @Query("DELETE FROM schedule")
    suspend fun wipe()
}

@Dao
interface SubjectMetaDao {
    @Query("SELECT * FROM subject_meta")
    fun observeAll(): Flow<List<SubjectMetaEntity>>

    @Query("SELECT * FROM subject_meta")
    suspend fun all(): List<SubjectMetaEntity>

    @Upsert
    suspend fun upsert(item: SubjectMetaEntity)

    @Query("DELETE FROM subject_meta")
    suspend fun wipe()
}

@Dao
interface SupplyDao {
    @Query("SELECT * FROM local_supply WHERE date = :date ORDER BY id")
    fun observeDay(date: String): Flow<List<LocalSupplyEntity>>

    @Query("SELECT * FROM local_supply WHERE date = :date ORDER BY id")
    suspend fun getDay(date: String): List<LocalSupplyEntity>

    @Upsert
    suspend fun upsert(item: LocalSupplyEntity)

    @Query("UPDATE local_supply SET done = :done WHERE id = :id")
    suspend fun setDone(id: Long, done: Boolean)

    @Query("DELETE FROM local_supply WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM local_supply")
    suspend fun wipe()
}
