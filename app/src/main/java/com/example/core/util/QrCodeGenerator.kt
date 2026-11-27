package com.example.core.util

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

object QrCodeGenerator {
    fun buildUpiPayUri(
        upiId: String,
        payeeName: String,
        amount: Double?,
        note: String?
    ): String {
        val builder = Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", upiId.trim())
            .appendQueryParameter("pn", payeeName.ifBlank { "GymBook" })
            .appendQueryParameter("cu", "INR")
        if (amount != null && amount > 0.0) {
            builder.appendQueryParameter("am", String.format(java.util.Locale.US, "%.2f", amount))
        }
        if (!note.isNullOrBlank()) {
            builder.appendQueryParameter("tn", note.take(50))
        }
        return builder.build().toString()
    }

    fun buildMemberQrContent(memberId: String): String = "GYMBOOK:MEMBER:$memberId"

    fun parseMemberQrContent(raw: String): String? {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("GYMBOOK:MEMBER:")) {
            trimmed.removePrefix("GYMBOOK:MEMBER:").trim().takeIf { it.isNotEmpty() }
        } else {
            null
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            bitmap.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            bitmap
        }.getOrNull()
    }
}
