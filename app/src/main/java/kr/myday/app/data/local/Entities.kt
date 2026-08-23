package kr.myday.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "timetable", primaryKeys = ["date", "period"])
data class TimetableEntity(
    val date: String,        // YYYYMMDD
    val period: Int,
    val subject: String,     // 정리된 과목명
    val rawSubject: String,  // NEIS 원본
    val changed: Boolean = false,
    val fetchedAt: Long,
)

/**
 * 사용자가 직접 넣은 교시.
 *
 * 학교가 NEIS 에 아직 안 올렸거나, 이동수업·선택과목처럼 NEIS 가 반 단위로만
 * 주는 경우를 메운다. 학교 데이터와 따로 보관해서, 나중에 학교가 올려도
 * 사용자가 넣은 값이 덮이지 않는다.
 */
@Entity(tableName = "manual_lesson", primaryKeys = ["date", "period"])
data class ManualLessonEntity(
    val date: String,        // YYYYMMDD
    val period: Int,
    val subject: String,
    val editedAt: Long,
)

/**
 * 매주 반복되는 직접 입력 시간표.
 *
 * 날짜별(manual_lesson)과 따로 둔다. 시간표는 대부분 매주 같아서
 * 한 번 넣고 반복을 걸면 끝나지만, "이번 주만 바뀐 수업" 도 있어야 한다.
 * 날짜별이 있으면 그게 요일별보다 우선한다.
 */
@Entity(tableName = "weekly_lesson", primaryKeys = ["dayOfWeek", "period"])
data class WeeklyLessonEntity(
    val dayOfWeek: Int,      // 1=월 … 5=금
    val period: Int,
    val subject: String,
    val editedAt: Long,
)

/** 변경 감지용 기준값 — 같은 요일·교시의 직전 과목 */
@Entity(tableName = "timetable_baseline", primaryKeys = ["dayOfWeek", "period"])
data class BaselineEntity(
    val dayOfWeek: Int,      // 1=월 … 5=금
    val period: Int,
    val subject: String,
    val date: String,
)

@Entity(tableName = "meal")
data class MealEntity(
    @PrimaryKey val date: String,
    val dishesJson: String,
    val kcal: String?,
    val fetchedAt: Long,
)

@Entity(tableName = "schedule")
data class ScheduleEntity(
    @PrimaryKey val id: String,   // date + name
    val date: String,
    val name: String,
    val isHoliday: Boolean,
)

/** NEIS 가 주지 않는 값 — 사용자가 설정에서 직접 입력 */
@Entity(tableName = "subject_meta")
data class SubjectMetaEntity(
    @PrimaryKey val subject: String,
    val teacher: String?,
    val room: String?,
)

/** 비로그인 사용자의 준비물. 로그인 시 Firestore 로 1회 병합한다. */
@Entity(tableName = "local_supply")
data class LocalSupplyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val title: String,
    val subject: String?,
    val done: Boolean = false,
)
