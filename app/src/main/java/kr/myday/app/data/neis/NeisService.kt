package kr.myday.app.data.neis

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/**
 * NEIS 개방 API 클라이언트.
 *
 * Retrofit + Moshi 대신 OkHttp + JSONObject 로 간 이유:
 * 응답이 `{ "<서비스명>": [ {head}, {row:[...]} ] }` 라는 위치 기반 배열이고
 * 결과가 없으면 아예 형태가 다른 `{ "RESULT": {...} }` 로 온다. 타입 어댑터로
 * 감싸면 서비스마다 DTO 가 두 벌씩 필요해서 오히려 깨지기 쉽다.
 * 여기서 흡수하고 바깥에는 항상 `List<JSONObject>` 만 준다 — 결과 없음은 빈 리스트.
 */
@Singleton
class NeisService @Inject constructor(
    private val client: OkHttpClient,
    private val key: String,
    private val workerBase: String,
) {
    companion object {
        private const val DIRECT_BASE = "https://open.neis.go.kr/hub/"
        /** 결과 없음. 실패가 아니라 빈 목록으로 취급한다 (NEIS_API.md §공통). */
        private const val NO_DATA = "INFO-200"

        /**
         * 캐시를 건너뛰는 표시.
         *
         * 학교가 시간표를 나중에 채워 넣으면 Worker 캐시(6시간) 때문에
         * 옛 값이 계속 나온다. 사용자가 직접 새로고침할 때만 붙인다 —
         * 늘 붙이면 캐시가 있으나 마나가 된다.
         */
        const val FRESH = "fresh"
    }

    /**
     * Worker 프록시가 설정돼 있으면 그쪽으로 간다. 인증키가 앱에 들어가지 않는다.
     * 비어 있으면(개발 중) 로컬 키로 NEIS 에 직접 붙는다.
     */
    private val useProxy: Boolean get() = workerBase.isNotBlank()

    class NeisException(val code: String, message: String) : Exception(message)



    private fun url(path: String, params: Map<String, String>, fresh: Boolean = false): HttpUrl {
        val base = if (useProxy) workerBase.trimEnd('/') + "/neis/" + path else DIRECT_BASE + path
        return base.toHttpUrl().newBuilder().apply {
            if (fresh && useProxy) addQueryParameter(FRESH, "1")
            if (!useProxy) addQueryParameter("KEY", key)
            addQueryParameter("Type", "json")
            params.forEach { (k, v) -> if (v.isNotBlank()) addQueryParameter(k, v) }
        }.build()
    }

    /**
     * 여러 쪽에 걸쳐 오는 응답을 끝까지 모은다.
     *
     * NEIS 는 pSize 를 크게 줘도 한 번에 다 주지 않을 때가 있다.
     * 한 쪽만 읽고 끝내면 시간표 뒷부분(수·목·금)이 통째로 비어 보인다.
     */
    suspend fun allRows(
        path: String,
        params: Map<String, String>,
        pSize: Int = 200,
        maxPages: Int = 5,
        fresh: Boolean = false,
    ): List<JSONObject> {
        val collected = mutableListOf<JSONObject>()
        for (page in 1..maxPages) {
            val chunk = rows(path, params, pIndex = page, pSize = pSize, fresh = fresh)
            collected += chunk
            if (chunk.size < pSize) break   // 마지막 쪽
        }
        return collected
    }

    suspend fun rows(
        path: String,
        params: Map<String, String>,
        pIndex: Int = 1,
        pSize: Int = 100,
        fresh: Boolean = false,
    ): List<JSONObject> = withContext(Dispatchers.IO) {
        val full = params + mapOf("pIndex" to pIndex.toString(), "pSize" to pSize.toString())
        val req = Request.Builder().url(url(path, full, fresh)).get().build()

        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) throw NeisException("HTTP-${res.code}", "NEIS 응답 ${res.code}")
            parse(path, body)
        }
    }

    private fun parse(path: String, body: String): List<JSONObject> {
        if (body.isBlank()) return emptyList()
        val root = runCatching { JSONObject(body) }.getOrElse {
            throw NeisException("PARSE", "응답을 읽지 못했습니다")
        }

        // 결과 없음 / 오류 — 최상위 RESULT
        root.optJSONObject("RESULT")?.let { r ->
            val code = r.optString("CODE")
            return if (code == NO_DATA) emptyList()
            else throw NeisException(code, r.optString("MESSAGE", "NEIS 오류 $code"))
        }

        val envelope = root.optJSONArray(path) ?: return emptyList()

        // 서비스명 배열 안에 RESULT 만 들어오는 경우도 있다
        for (i in 0 until envelope.length()) {
            envelope.optJSONObject(i)?.optJSONObject("RESULT")?.let { r ->
                val code = r.optString("CODE")
                if (code == NO_DATA) return emptyList()
                if (code.isNotBlank() && !code.startsWith("INFO-000")) {
                    throw NeisException(code, r.optString("MESSAGE", "NEIS 오류 $code"))
                }
            }
        }

        val rowArray: JSONArray = (0 until envelope.length())
            .mapNotNull { envelope.optJSONObject(it)?.optJSONArray("row") }
            .firstOrNull() ?: return emptyList()

        return (0 until rowArray.length()).mapNotNull { rowArray.optJSONObject(it) }
    }
}
