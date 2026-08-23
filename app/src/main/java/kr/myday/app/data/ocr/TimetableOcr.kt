package kr.myday.app.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kr.myday.app.data.neis.cleanSubject
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

/**
 * 시간표 사진 읽기.
 *
 * ML Kit 은 글자만 주는 게 아니라 **글자마다 좌표(boundingBox)** 를 준다.
 * 그 좌표로 표를 되살린다:
 *   1. "월 화 수 목 금" 을 찾아 열의 x 중심을 잡는다
 *   2. "1 2 3 ... 7" 또는 "1교시" 를 찾아 행의 y 중심을 잡는다
 *   3. 나머지 글자를 가장 가까운 (열, 행) 칸에 넣는다
 *
 * 요일·교시 머리글을 못 찾으면 좌표만으로 묶는 방법으로 물러선다.
 * 어느 쪽이든 **결과를 그대로 저장하지 않고 확인 화면을 거친다** —
 * 잘못 읽은 시간표가 조용히 저장되면 없느니만 못하다.
 *
 * 사진은 기기 안에서만 처리하고 서버로 보내지 않는다.
 */
@Singleton
class TimetableOcr @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val recognizer by lazy {
        TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
    }

    /** 읽어낸 한 칸. */
    data class Cell(
        val dayIndex: Int,      // 0=월 … 4=금
        val period: Int,        // 1부터
        val subject: String,
    )

    data class Result(
        val cells: List<Cell>,
        val usedHeaders: Boolean,   // 요일·교시 머리글을 찾았는지
        val rawLineCount: Int,
    ) {
        val isEmpty: Boolean get() = cells.isEmpty()

        /** 읽은 결과가 미덥지 않은지. 확인 화면에서 경고를 띄운다. */
        val looksUnreliable: Boolean
            get() = !usedHeaders || cells.size < 10
    }

    suspend fun read(uri: Uri): kotlin.Result<Result> = withContext(Dispatchers.Default) {
        runCatching {
            val image = InputImage.fromFilePath(context, uri)
            val text = recognizer.await(image)
            parse(text)
        }
    }

    /* ─────────────────── 표 재구성 ─────────────────── */

    private val DAY_HEADERS = listOf("월", "화", "수", "목", "금")

    private fun parse(text: Text): Result {
        val elements = text.textBlocks
            .flatMap { it.lines }
            .flatMap { line -> line.elements.map { it } }
            .filter { it.boundingBox != null && it.text.isNotBlank() }

        if (elements.isEmpty()) return Result(emptyList(), false, 0)

        val columns = findDayColumns(elements)
        val rows = findPeriodRows(elements)

        if (columns.size >= 3 && rows.size >= 3) {
            return Result(assign(elements, columns, rows), usedHeaders = true, rawLineCount = elements.size)
        }

        // 머리글을 못 찾았을 때 — 좌표만으로 묶는다
        val fallbackCols = clusterCenters(elements.map { it.center().first }, 5)
        val fallbackRows = clusterCenters(elements.map { it.center().second }, 7)
        if (fallbackCols.size < 2 || fallbackRows.size < 2) {
            return Result(emptyList(), false, elements.size)
        }
        return Result(
            assign(elements, fallbackCols, fallbackRows),
            usedHeaders = false,
            rawLineCount = elements.size,
        )
    }

    /** "월 화 수 목 금" 글자를 찾아 열 중심 x 를 얻는다. */
    private fun findDayColumns(elements: List<Text.Element>): List<Int> {
        val found = DAY_HEADERS.mapNotNull { day ->
            elements
                .filter { it.text.trim().startsWith(day) && it.text.trim().length <= 3 }
                // 머리글은 보통 맨 위에 있다
                .minByOrNull { it.center().second }
                ?.center()?.first
        }
        return if (found.size >= 3) found.sorted() else emptyList()
    }

    /** 교시 숫자를 찾아 행 중심 y 를 얻는다. 보통 표 왼쪽 끝에 있다. */
    private fun findPeriodRows(elements: List<Text.Element>): List<Int> {
        val leftEdge = elements.minOf { it.boundingBox!!.left }
        val leftBand = elements.filter {
            it.boundingBox!!.left < leftEdge + (it.boundingBox!!.width() * 4)
        }

        val rows = (1..7).mapNotNull { p ->
            leftBand
                .filter { e ->
                    val t = e.text.trim()
                    t == p.toString() || t == "${p}교시" || t == "$p."
                }
                .minByOrNull { it.center().second }
                ?.center()?.second
        }
        return if (rows.size >= 3) rows.sorted() else emptyList()
    }

    /** 각 글자를 가장 가까운 칸에 넣고, 같은 칸에 든 것끼리 합친다. */
    private fun assign(
        elements: List<Text.Element>,
        columns: List<Int>,
        rows: List<Int>,
    ): List<Cell> {
        val buckets = mutableMapOf<Pair<Int, Int>, MutableList<Pair<Text.Element, Int>>>()

        elements.forEach { e ->
            val (cx, cy) = e.center()
            val col = columns.indexOfNearest(cx)
            val row = rows.indexOfNearest(cy)

            // 머리글 자리(요일 줄, 교시 열)는 내용이 아니다
            if (abs(cy - rows.first()) > (rows.spacing() * 0.7) || row > 0) {
                if (isHeaderText(e.text)) return@forEach
            }
            buckets.getOrPut(col to row) { mutableListOf() }.add(e to e.boundingBox!!.left)
        }

        return buckets.mapNotNull { (key, items) ->
            val (col, row) = key
            // 한 칸 안에서는 왼쪽부터 이어 붙인다
            val raw = items.sortedBy { it.second }.joinToString("") { it.first.text }.trim()
            val subject = cleanSubject(raw)
            if (subject.isBlank() || subject.length > 12) return@mapNotNull null
            if (isHeaderText(subject)) return@mapNotNull null
            Cell(dayIndex = col, period = row + 1, subject = subject)
        }.sortedWith(compareBy({ it.dayIndex }, { it.period }))
    }

    private fun isHeaderText(t: String): Boolean {
        val s = t.trim()
        if (s.isEmpty()) return true
        if (s in DAY_HEADERS) return true
        if (s.toIntOrNull() != null) return true
        if (s.endsWith("교시") && s.length <= 3) return true
        return false
    }

    /* ─────────────────── 작은 도구들 ─────────────────── */

    private fun Text.Element.center(): Pair<Int, Int> {
        val b: Rect = boundingBox!!
        return b.centerX() to b.centerY()
    }

    private fun List<Int>.indexOfNearest(value: Int): Int =
        indices.minByOrNull { abs(this[it] - value) } ?: 0

    private fun List<Int>.spacing(): Int =
        if (size < 2) 1 else ((last() - first()) / (size - 1)).coerceAtLeast(1)

    /**
     * 좌표를 k 덩어리로 묶는다. 머리글을 못 찾았을 때만 쓴다.
     * 간격이 가장 큰 곳을 잘라 나눈다 — 표는 칸 사이가 글자 사이보다 넓다.
     */
    private fun clusterCenters(values: List<Int>, maxGroups: Int): List<Int> {
        if (values.isEmpty()) return emptyList()
        val sorted = values.sorted()
        val gaps = sorted.zipWithNext { a, b -> (b - a) to a }
            .sortedByDescending { it.first }
            .take(maxGroups - 1)
            .map { it.second }
            .toSet()

        val groups = mutableListOf<MutableList<Int>>()
        var current = mutableListOf<Int>()
        sorted.forEach { v ->
            current.add(v)
            if (v in gaps) { groups.add(current); current = mutableListOf() }
        }
        if (current.isNotEmpty()) groups.add(current)

        return groups.filter { it.isNotEmpty() }.map { it.average().toInt() }
    }

    private suspend fun com.google.mlkit.vision.text.TextRecognizer.await(
        image: InputImage,
    ): Text = suspendCancellableCoroutine { cont ->
        process(image)
            .addOnSuccessListener { cont.resume(it) }
            .addOnFailureListener { cont.resumeWithException(it) }
    }
}
