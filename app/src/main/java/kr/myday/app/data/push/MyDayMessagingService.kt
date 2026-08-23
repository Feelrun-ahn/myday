package kr.myday.app.data.push

import android.app.NotificationChannel
import android.app.NotificationManager
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kr.myday.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kr.myday.app.data.auth.AuthRepository
import kr.myday.app.widget.updateAllWidgets
import javax.inject.Inject

/**
 * 보호자 알림 수신. 학생 기기에서는 거의 쓰이지 않고,
 * 같은 앱을 보호자 역할로 쓸 때 루틴 완료 알림을 받는다.
 */
@AndroidEntryPoint
class MyDayMessagingService : FirebaseMessagingService() {

    @Inject lateinit var auth: AuthRepository
    @Inject lateinit var db: FirebaseFirestore

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)

        // 루틴 완료와 안내를 같은 채널에 두면 한쪽을 끄려다 다른 쪽까지 꺼진다.
        // 안내는 놓치면 곤란하므로 따로 둔다.
        listOf(
            getString(R.string.notification_channel_id) to "루틴 알림",
            getString(R.string.notification_channel_notice) to "안내",
        ).forEach { (id, name) ->
            if (manager.getNotificationChannel(id) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(id, name, NotificationManager.IMPORTANCE_DEFAULT)
                )
            }
        }
    }

    override fun onNewToken(token: String) {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid)
            .update("fcmTokens", FieldValue.arrayUnion(token))
    }

    override fun onMessageReceived(message: RemoteMessage) {
        // 알림이 오면 위젯도 같이 갱신해야 배지가 맞는다.
        // Firestore 캐시가 아직 안 받았을 수 있어 약간의 지연을 둔다.
        CoroutineScope(Dispatchers.IO).launch {
            delay(1_500)
            runCatching { updateAllWidgets(applicationContext) }
        }
        super.onMessageReceived(message)
    }
}
