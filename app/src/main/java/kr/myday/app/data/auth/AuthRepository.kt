package kr.myday.app.data.auth

import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kr.myday.app.data.cloud.user
import javax.inject.Inject
import javax.inject.Singleton

data class AuthUser(
    val uid: String,
    val email: String?,
    val displayName: String?,
)

sealed interface AuthResult {
    data object Success : AuthResult
    data class Failure(val message: String) : AuthResult
}

@Singleton
class AuthRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore,
) {
    val currentUser: AuthUser?
        get() = auth.currentUser?.let { AuthUser(it.uid, it.email, it.displayName) }

    /** 로그인 상태를 Flow 로 흘린다. 화면은 이걸 구독해서 로그인 전/후를 가른다. */
    val authState: Flow<AuthUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { fa ->
            trySend(fa.currentUser?.let { AuthUser(it.uid, it.email, it.displayName) })
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun signUpWithEmail(
        email: String,
        password: String,
        name: String,
        role: String = "student",
    ): AuthResult =
        runCatching {
            val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
            ensureUserDocument(result.user!!.uid, name, role)
            // 인증 메일을 보내되 인증 전에도 앱은 쓸 수 있게 둔다.
            // 아동 대상 앱에서 메일 인증을 강제하면 대부분 거기서 이탈한다.
            runCatching { result.user?.sendEmailVerification()?.await() }
        }.fold({ AuthResult.Success }, { AuthResult.Failure(it.toKorean()) })

    suspend fun signInWithEmail(email: String, password: String): AuthResult =
        runCatching {
            auth.signInWithEmailAndPassword(email.trim(), password).await()
        }.fold({ AuthResult.Success }, { AuthResult.Failure(it.toKorean()) })

    /** Credential Manager 가 돌려준 Google ID 토큰으로 로그인. */
    suspend fun signInWithGoogleIdToken(idToken: String, role: String = "student"): AuthResult =
        runCatching {
            val credential: AuthCredential = GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).await()
            ensureUserDocument(result.user!!.uid, result.user?.displayName.orEmpty(), role)
        }.fold({ AuthResult.Success }, { AuthResult.Failure(it.toKorean()) })

    suspend fun sendPasswordReset(email: String): AuthResult =
        runCatching { auth.sendPasswordResetEmail(email.trim()).await() }
            .fold({ AuthResult.Success }, { AuthResult.Failure(it.toKorean()) })

    fun signOut() = auth.signOut()

    /**
     * 마지막 사용 시각을 남긴다.
     *
     * 며칠 단위로만 쓰기 때문에 하루에 한 번만 갱신한다 — 앱을 열 때마다
     * 쓰면 무료 플랜 쓰기 한도를 사용자 수만큼 곱해서 태운다.
     */
    suspend fun touchActive() {
        val uid = auth.currentUser?.uid ?: return
        val today = java.time.LocalDate.now().toString()
        runCatching {
            val doc = db.user(uid).get().await()
            if (doc.getString("lastActiveDate") == today) return
            db.user(uid).set(
                mapOf(
                    "lastActiveDate" to today,
                    "lastActiveAt" to com.google.firebase.Timestamp.now(),
                ),
                com.google.firebase.firestore.SetOptions.merge(),
            ).await()
        }
    }

    /** 이메일 인증 여부. 지금은 표시용이고 기능을 막지는 않는다. */
    val isEmailVerified: Boolean
        get() = auth.currentUser?.isEmailVerified ?: false

    suspend fun resendVerification(): AuthResult = runCatching {
        auth.currentUser?.sendEmailVerification()?.await()
        Unit
    }.fold({ AuthResult.Success }, { AuthResult.Failure(it.toKorean()) })

    /**
     * users/{uid} 문서를 만든다.
     * 학교·학년·반은 올리지 않는다 — 기기에만 둔다 (DATA_MODEL.md §아동 개인정보).
     */
    private suspend fun ensureUserDocument(uid: String, name: String, role: String) {
        val doc = db.collection("users").document(uid)
        val data = mapOf(
            "displayName" to name.ifBlank { "학생" },
            "role" to role,
            "createdAt" to com.google.firebase.Timestamp.now(),
        )
        doc.set(data, SetOptions.merge()).await()
    }

    private fun Throwable.toKorean(): String = when {
        message?.contains("password is invalid", true) == true ||
            message?.contains("INVALID_LOGIN_CREDENTIALS", true) == true ->
            "이메일이나 비밀번호가 맞지 않아요."
        message?.contains("email address is already in use", true) == true ->
            "이미 가입된 이메일이에요."
        message?.contains("badly formatted", true) == true ->
            "이메일 형식을 확인해 주세요."
        message?.contains("at least 6 characters", true) == true ->
            "비밀번호는 6자 이상이어야 해요."
        message?.contains("network", true) == true ->
            "네트워크에 연결되지 않았어요."
        else -> "로그인에 실패했어요. 잠시 뒤 다시 시도해 주세요."
    }
}
