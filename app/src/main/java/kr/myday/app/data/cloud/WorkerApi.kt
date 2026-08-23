package kr.myday.app.data.cloud

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kr.myday.app.BuildConfig
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cloudflare Worker 백엔드 클라이언트.
 *
 * Cloud Functions 를 쓰지 않는 이유는 요금제 때문이다 — Functions 만 Blaze 를 요구해서
 * 그것 하나 때문에 Firebase 전체를 유료 플랜으로 올려야 한다. Worker 는 무료 티어로 충분하다.
 *
 * 인증은 Firebase ID 토큰을 Bearer 로 실어 보내고 Worker 가 Google 공개키로 검증한다.
 */
@Singleton
class WorkerApi @Inject constructor(
    private val client: OkHttpClient,
    private val auth: FirebaseAuth,
) {
    val baseUrl: String get() = BuildConfig.WORKER_BASE.trimEnd('/')
    val isConfigured: Boolean get() = baseUrl.isNotBlank()

    class WorkerException(val code: String, message: String) : Exception(message)

    private suspend fun idToken(): String? =
        auth.currentUser?.getIdToken(false)?.await()?.token

    suspend fun post(path: String, body: JSONObject = JSONObject()): JSONObject =
        withContext(Dispatchers.IO) {
            if (!isConfigured) throw WorkerException("no_base", "서버 주소가 설정되지 않았어요.")
            val token = idToken() ?: throw WorkerException("unauthenticated", "로그인이 필요해요.")

            val request = Request.Builder()
                .url("$baseUrl$path")
                .addHeader("Authorization", "Bearer $token")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { res ->
                val text = res.body?.string().orEmpty()
                val json = runCatching { JSONObject(text) }.getOrElse { JSONObject() }
                if (!res.isSuccessful) {
                    val code = json.optString("error", "http_${res.code}")
                    throw WorkerException(code, code.toKorean())
                }
                json
            }
        }

    private fun String.toKorean(): String = when (this) {
        "unauthenticated" -> "로그인이 필요해요."
        "invalid_code" -> "6자리 코드를 입력해 주세요."
        "not_found" -> "없는 코드예요."
        "already_used" -> "이미 사용된 코드예요."
        "expired" -> "만료된 코드예요. 새로 만들어 달라고 해주세요."
        "self_link" -> "자기 자신과는 연동할 수 없어요."
        else -> "잠시 뒤 다시 시도해 주세요."
    }
}
