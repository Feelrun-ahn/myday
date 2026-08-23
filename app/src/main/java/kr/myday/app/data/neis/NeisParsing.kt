package kr.myday.app.data.neis

import kr.myday.app.domain.model.Dish

private val PAREN = Regex("""\([^)]*\)""")
private val VARIANT_PAREN = Regex("""^(.+?)\(\s*([1-9])\s*\)$""")

/**
 * 긴 과목명을 시간표 칸에 들어가게 줄인다.
 * NEIS 가 주는 이름이 길어서 그냥 자르면 "생활 중" 처럼 뜻이 사라진다.
 */
private val ABBREVIATIONS = listOf(
    "생활 중국어" to "중국어",
    "생활중국어" to "중국어",
    "생활 일본어" to "일본어",
    "창의적체험활동" to "창체",
    "창의적 체험활동" to "창체",
    "스포츠클럽" to "스포츠",
    "정보통신" to "정보",
    "진로와직업" to "진로",
    "진로와 직업" to "진로",
    "기술가정" to "기가",
    "기술·가정" to "기가",
    "기술 가정" to "기가",
    "생활과 윤리" to "생윤",
    "한국지리" to "한지",
    "세계지리" to "세지",
    "동아시아사" to "동아사",
    "통합사회" to "통사",
    "통합과학" to "통과",
)
private val ALLERGEN_BLOCK = Regex("""\(([\d.\s]+)\)""")

/**
 * 식품 알레르기 유발물질 표시 번호 (식약처 고시 기준, 19종).
 * NEIS 급식 메뉴 뒤 괄호에 이 번호가 붙어 온다.
 */
val ALLERGENS: Map<Int, String> = linkedMapOf(
    1 to "난류(계란)", 2 to "우유", 3 to "메밀", 4 to "땅콩", 5 to "대두",
    6 to "밀", 7 to "고등어", 8 to "게", 9 to "새우", 10 to "돼지고기",
    11 to "복숭아", 12 to "토마토", 13 to "아황산류", 14 to "호두", 15 to "닭고기",
    16 to "쇠고기", 17 to "오징어", 18 to "조개류(굴·전복·홍합 포함)", 19 to "잣",
)
private val TRAILING_NUM = Regex("""[\d.\s]+$""")
private val SPACES = Regex("""\s+""")
private val BR = Regex("""<br\s*/?>""")

/**
 * ITRT_CNTNT 정리.
 *
 * NEIS 는 "국어(3)" 처럼 괄호로 학년 표시를 붙여 온다. 그건 떼되,
 * **과목명 자체에 붙은 숫자는 지우면 안 된다** — 과학1 과 과학2 는 다른 과목이다.
 */
fun cleanSubject(raw: String): String {
    var s = raw.replace(PAREN, "").replace(SPACES, " ").trim()
    // 과목명 끝에 숫자가 붙는 경우가 있어 괄호 제거 후 남은 공백만 정리한다
    s = s.replace(Regex("""\s+(\d)$"""), "$1")
    s = when {
        s.startsWith("창의적체험활동") || s == "창체" -> "창체"
        s == "스포츠클럽" || s == "학교스포츠클럽" -> "스포츠"
        else -> s
    }
    return s.ifBlank { raw.trim() }
}

/**
 * 좁은 칸에 넣을 짧은 이름.
 *
 * 그냥 앞에서 잘라내면 "생활 중국어" 가 "생활 중" 이 되어 무슨 과목인지 알 수 없다.
 * 흔한 수식어를 먼저 떼고, 그래도 길면 끝의 숫자는 살린 채 줄인다.
 */
private val DROPPABLE = listOf("생활 ", "생활", "실용 ", "실용", "기초 ", "기초", "심화 ", "심화")

fun shortSubject(s: String, max: Int = 4): String {
    if (s.length <= max) return s

    // 1) 수식어 떼보기
    var core = s
    for (prefix in DROPPABLE) {
        if (core.startsWith(prefix) && core.length > prefix.length) {
            core = core.removePrefix(prefix).trim()
            break
        }
    }
    if (core.length <= max) return core

    // 2) 공백이 있으면 마지막 낱말이 대개 핵심이다 ("학교 스포츠클럽" → "스포츠클럽")
    core.split(" ").lastOrNull()?.let { last ->
        if (last.length in 1..max) return last
    }

    // 3) 그래도 길면 자르되 끝의 숫자는 살린다 ("과학1" 의 1 을 잃으면 안 된다)
    val tailDigit = core.lastOrNull()?.takeIf { it.isDigit() }
    return if (tailDigit != null) core.take(max - 1) + tailDigit else core.take(max)
}

/** DDISH_NM 파싱 — <br/> 구분, 알레르기 번호 분리 (NEIS_API.md §3) */
fun parseDishes(raw: String): List<Dish> =
    raw.split(BR)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { line ->
            val block = ALLERGEN_BLOCK.find(line)?.groupValues?.get(1).orEmpty()
            val allergens = Regex("""\d+""").findAll(block).map { it.value.toInt() }.toList()
            Dish(
                name = line.replace(ALLERGEN_BLOCK, "")
                    .replace(TRAILING_NUM, "")
                    .replace(SPACES, " ")
                    .trim(),
                allergens = allergens,
            )
        }
        .filter { it.name.isNotBlank() }

/** "868.4 Kcal" → "868 kcal" */
fun cleanKcal(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val n = Regex("""[\d.]+""").find(raw)?.value?.toDoubleOrNull() ?: return raw.trim()
    return "${n.toInt()} kcal"
}
