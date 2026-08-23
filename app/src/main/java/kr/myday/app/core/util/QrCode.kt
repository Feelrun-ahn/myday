package kr.myday.app.core.util

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * QR 코드 만들기.
 *
 * 처음엔 라이브러리 없이 직접 구현했는데, 표준 구현과 대조해 보니
 * 1089개 모듈 중 380개가 달랐다. QR 은 하나만 어긋나도 스캔이 안 되므로
 * 검증된 구현(zxing core)을 쓴다. 스캔 기능은 안 쓰므로 core 만 가져온다.
 */
object QrCode {

    /**
     * @param pixelSize 한 모듈의 픽셀 크기. 화면에서 흐려 보이지 않게 넉넉히 잡는다.
     * @param quietZone 테두리 여백. 스펙상 4모듈 이상이어야 인식이 잘 된다.
     */
    fun encode(
        text: String,
        pixelSize: Int = 16,
        quietZone: Int = 4,
        dark: Int = Color.BLACK,
        light: Int = Color.WHITE,
    ): Bitmap? = runCatching {
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            // 링크가 짧아 M 이면 충분하다. 높이면 격자만 촘촘해진다.
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to quietZone,
        )

        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 1, 1, hints)
        val w = matrix.width
        val h = matrix.height

        val bmp = Bitmap.createBitmap(w * pixelSize, h * pixelSize, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * pixelSize * h * pixelSize)

        for (y in 0 until h) {
            for (x in 0 until w) {
                val color = if (matrix.get(x, y)) dark else light
                val px = x * pixelSize
                val py = y * pixelSize
                for (dy in 0 until pixelSize) {
                    val rowStart = (py + dy) * w * pixelSize
                    for (dx in 0 until pixelSize) {
                        pixels[rowStart + px + dx] = color
                    }
                }
            }
        }
        bmp.setPixels(pixels, 0, w * pixelSize, 0, 0, w * pixelSize, h * pixelSize)
        bmp
    }.getOrNull()
}
