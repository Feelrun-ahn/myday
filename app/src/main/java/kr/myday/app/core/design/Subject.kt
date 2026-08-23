package kr.myday.app.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * 교과군별 고정 팔레트. 사용자 커스텀 없음 (README §6).
 * enum 선언 순서가 곧 매칭 우선순위다 — 긴 키워드를 먼저 둔다("과학2" > "과학").
 */
enum class SubjectGroup(val color: Color, val keywords: List<String>) {
    SCIENCE2(Color(0xFF4FC3D9), listOf("과학2", "과2")),
    SCIENCE(Color(0xFF66D9E8), listOf("과학", "과1", "물리", "화학", "생명", "지구과학")),
    KOREAN(Color(0xFFFF9E80), listOf("국어", "문학", "화법", "작문")),
    MATH(Color(0xFFFFD75E), listOf("수학", "미적분", "확률과통계")),
    ENGLISH(Color(0xFFFFB570), listOf("영어")),
    HISTORY(Color(0xFF4ECDB4), listOf("역사", "한국사", "세계사")),
    SOCIAL(Color(0xFF7BD88F), listOf("사회", "지리", "도덕", "윤리", "경제", "정치")),
    HANJA(Color(0xFFF7A8C4), listOf("한문")),
    LANG2(Color(0xFFF58BA8), listOf("중국어", "일본어", "스페인어", "독일어", "프랑스어")),
    ART(Color(0xFFB8A6FF), listOf("미술")),
    MUSIC(Color(0xFF8BA4FF), listOf("음악")),
    PE(Color(0xFF6FB8F5), listOf("체육", "농구", "축구", "스포츠")),
    CREATIVE(Color(0xFFD6D6D0), listOf("창의적체험활동", "창체", "동아리", "학급")),
    OTHER(Color(0xFFC4C4BE), emptyList());

    companion object {
        fun of(subject: String): SubjectGroup =
            entries.firstOrNull { g -> g.keywords.any { subject.contains(it) } } ?: OTHER
    }
}

fun subjectColor(subject: String): Color = SubjectGroup.of(subject).color

/** 시간표 셀 배경 — 배경과 26% 혼합. 셀 텍스트는 항상 ink. */
fun cellBackground(bg: Color, subject: String): Color = lerp(bg, subjectColor(subject), 0.26f)

/** 과목 태그 배경 — 34% 혼합. */
fun tagBackground(bg: Color, subject: String): Color = lerp(bg, subjectColor(subject), 0.34f)
