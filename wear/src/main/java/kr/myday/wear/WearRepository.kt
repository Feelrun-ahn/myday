package kr.myday.wear

import android.content.Context
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

private const val PATH_TODAY = "/myday/today"
private const val PATH_NOTICE_ACK = "/myday/notice-ack"
private const val KEY_PAYLOAD = "payload"

/**
 * 워치가 폰에서 오는 데이터를 받는 통로.
 *
 * 앱을 열 때는 마지막으로 저장된 값을 먼저 읽고(즉시 화면이 채워진다),
 * 그다음부터는 폰이 밀어줄 때마다 갱신한다.
 */
class WearRepository(private val context: Context) {

    fun observeToday(): Flow<WearToday> = callbackFlow {
        val client = Wearable.getDataClient(context)

        // 1) 마지막 값 먼저 — 화면이 빈 채로 뜨지 않게
        runCatching {
            client.dataItems.await().use { buffer ->
                buffer.firstOrNull { it.uri.path == PATH_TODAY }?.let { item ->
                    val payload = DataMapItem.fromDataItem(item).dataMap.getString(KEY_PAYLOAD)
                    if (payload != null) trySend(WearToday.parse(payload))
                }
            }
        }.onFailure { trySend(WearToday(loaded = true)) }

        // 2) 이후 갱신 구독
        val listener = DataClient.OnDataChangedListener { events ->
            events.forEach { event ->
                if (event.type != DataEvent.TYPE_CHANGED) return@forEach
                if (event.dataItem.uri.path != PATH_TODAY) return@forEach
                val payload = DataMapItem.fromDataItem(event.dataItem).dataMap.getString(KEY_PAYLOAD)
                if (payload != null) trySend(WearToday.parse(payload))
            }
            events.release()
        }

        client.addListener(listener)
        awaitClose { client.removeListener(listener) }
    }

    /**
     * 안내 확인 — 폰에 신호만 보낸다. Firestore 쓰기는 폰이 한다.
     * 폰이 꺼져 있으면 실패하고, 사용자는 나중에 폰에서 확인하면 된다.
     */
    suspend fun acknowledgeNotice(noticeId: String): Boolean = runCatching {
        val nodes = Wearable.getNodeClient(context).connectedNodes.await()
        if (nodes.isEmpty()) return false
        nodes.forEach { node ->
            Wearable.getMessageClient(context)
                .sendMessage(node.id, PATH_NOTICE_ACK, noticeId.toByteArray())
                .await()
        }
        true
    }.getOrDefault(false)
}
