package kr.myday.app.core.util

/**
 * 초대 링크와 QR.
 *
 * 링크를 `myday://` 로만 만들면 앱이 없는 사람이 눌렀을 때 아무 일도 안 일어난다.
 * 부모님이 앱을 아직 안 깔았을 수 있으므로 웹 주소로 만들고,
 * 그 페이지가 앱을 열거나 없으면 설치 페이지로 보낸다.
 */
object InviteLink {

    /** GitHub Pages 주소. 개인정보처리방침과 같은 곳에 올린다. */
    const val WEB_BASE = "https://feelrun-ahn.github.io/myday"

    const val SCHEME = "myday"

    /** 보호자 연동 — 영숫자 6자리 */
    fun guardian(code: String) = "$WEB_BASE/join?g=$code"

    /** 공유 캘린더 방 — 숫자 4자리 */
    fun room(code: String) = "$WEB_BASE/join?r=$code"

    /** 앱이 직접 받는 주소. 웹 페이지가 이걸로 넘겨준다. */
    fun guardianDeepLink(code: String) = "$SCHEME://join?g=$code"
    fun roomDeepLink(code: String) = "$SCHEME://join?r=$code"

    /** 링크에서 코드를 꺼낸다. 어느 형식이든 받는다. */
    fun parse(uri: android.net.Uri?): Parsed? {
        if (uri == null) return null
        val guardian = uri.getQueryParameter("g")
        val room = uri.getQueryParameter("r")
        return when {
            !guardian.isNullOrBlank() -> Parsed.Guardian(guardian.uppercase().take(6))
            !room.isNullOrBlank() -> Parsed.Room(room.filter { it.isDigit() }.take(4))
            else -> null
        }
    }

    sealed interface Parsed {
        data class Guardian(val code: String) : Parsed
        data class Room(val code: String) : Parsed
    }
}
