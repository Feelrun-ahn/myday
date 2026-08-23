package kr.myday.app.data.wear

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kr.myday.app.data.auth.AuthRepository
import kr.myday.app.data.cloud.GuardianRepository
import kr.myday.app.data.cloud.NoticeRepository
import kr.myday.app.data.prefs.SettingsStore
import kr.myday.app.widget.updateAllWidgets
import javax.inject.Inject

/**
 * 워치에서 안내를 확인했을 때 폰이 대신 Firestore 에 기록한다.
 *
 * 워치가 직접 Firestore 를 치게 하면 워치에서도 로그인이 필요해진다.
 * 확인 신호만 폰으로 넘기고 실제 쓰기는 폰이 한다.
 */
@AndroidEntryPoint
class WearAckService : WearableListenerService() {

    @Inject lateinit var notices: NoticeRepository
    @Inject lateinit var auth: AuthRepository
    @Inject lateinit var guardians: GuardianRepository
    @Inject lateinit var settings: SettingsStore

    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != WearSync.PATH_NOTICE_ACK) return
        val noticeId = String(event.data)

        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val me = auth.currentUser ?: return@launch
                val studentUid = if (settings.current().isGuardian) {
                    guardians.children.first().firstOrNull()?.uid
                } else me.uid
                studentUid ?: return@launch

                notices.snapshot(studentUid)
                    .firstOrNull { it.id == noticeId }
                    ?.let { notices.markRead(studentUid, it) }

                updateAllWidgets(applicationContext)
            }
        }
    }
}
