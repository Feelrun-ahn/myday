package kr.myday.app.ui.common

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.core.util.QrCode

/**
 * 코드 공유 카드.
 *
 * 숫자를 불러주는 것 말고도 QR 과 링크를 준다.
 * 부모님께 "4821 입력하세요" 하는 것보다 QR 을 찍게 하는 편이 훨씬 빠르고,
 * 단톡방에는 링크가 편하다.
 *
 * QR 은 흰 배경 위에 그린다 — 다크 모드에서 색을 뒤집으면 못 읽는 스캐너가 있다.
 */
@Composable
fun CodeShareCard(
    code: String,
    link: String,
    shareText: String,
    modifier: Modifier = Modifier,
) {
    val c = appColors()
    val context = LocalContext.current

    val qr = remember(link) { QrCode.encode(link, pixelSize = 12) }

    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(Shapes.card)
                .background(c.accent)
                .padding(vertical = 22.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                code.toCharArray().joinToString("  "),
                style = AppType.onboardingTitle,
                color = c.onAccent,
            )
        }

        qr?.let { bitmap ->
            Spacer(Modifier.height(Space.x11))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(Shapes.card)
                    // QR 은 항상 흰 바탕. 다크 모드에서 뒤집으면 인식률이 떨어진다.
                    .background(androidx.compose.ui.graphics.Color.White)
                    .padding(Space.x11),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "초대 QR 코드",
                    modifier = Modifier.size(190.dp),
                )
            }
            Spacer(Modifier.height(Space.x7))
            Text(
                "카메라로 찍으면 바로 연결돼요",
                style = AppType.caption,
                color = c.inkTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(Space.x13))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x7)) {
            ShareButton("링크 보내기", Modifier.weight(1f)) {
                context.shareText(shareText)
            }
            ShareButton("코드 복사", Modifier.weight(1f)) {
                context.copyToClipboard(code)
            }
        }
    }
}

@Composable
private fun ShareButton(text: String, modifier: Modifier, onClick: () -> Unit) {
    val c = appColors()
    Box(
        modifier
            .clip(Shapes.pill)
            .border(1.5.dp, c.border, Shapes.pill)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = AppType.secondaryMedium, color = c.ink)
    }
}

private fun Context.shareText(text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    startActivity(Intent.createChooser(intent, null))
}

private fun Context.copyToClipboard(text: String) {
    val clipboard = getSystemService(android.content.ClipboardManager::class.java)
    clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("마이데이 코드", text))
}
