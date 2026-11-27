package com.example.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ImageUtils {
    suspend fun saveCompressedImageFromUri(
        context: Context,
        uri: Uri,
        subDir: String = "images",
        maxDimension: Int = 720,
        quality: Int = 82
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }

            var inSampleSize = 1
            val (w, h) = boundsOpts.outWidth to boundsOpts.outHeight
            if (w > maxDimension || h > maxDimension) {
                while ((w / inSampleSize) > maxDimension * 2 || (h / inSampleSize) > maxDimension * 2) {
                    inSampleSize *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@runCatching null

            val scaled = scaleDown(decoded, maxDimension)
            if (scaled !== decoded) decoded.recycle()

            val dir = File(context.filesDir, subDir).apply { mkdirs() }
            val outFile = File(dir, "${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, fos)
            }
            scaled.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    suspend fun encodeThumbnailBase64(
        path: String?,
        maxDimension: Int = 200,
        maxBytes: Int = 30 * 1024
    ): String? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        val file = File(path)
        if (!file.exists() || !file.isFile) return@withContext null
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var inSampleSize = 1
            while ((bounds.outWidth / inSampleSize) > maxDimension * 2 ||
                (bounds.outHeight / inSampleSize) > maxDimension * 2
            ) {
                inSampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
            val decoded = BitmapFactory.decodeFile(path, decodeOpts) ?: return@runCatching null
            val scaled = scaleDown(decoded, maxDimension)
            if (scaled !== decoded) decoded.recycle()

            var quality = 78
            var compressed: ByteArray
            do {
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                compressed = baos.toByteArray()
                quality -= 12
            } while (compressed.size > maxBytes && quality >= 30)

            scaled.recycle()
            if (compressed.size > maxBytes) null
            else Base64.encodeToString(compressed, Base64.NO_WRAP)
        }.getOrNull()
    }

    fun decodeThumbnailBytes(base64: String?): ByteArray? {
        if (base64.isNullOrBlank()) return null
        return runCatching { Base64.decode(base64, Base64.DEFAULT) }.getOrNull()
    }

    private fun scaleDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap
        val ratio = minOf(maxDimension.toFloat() / width, maxDimension.toFloat() / height)
        val newW = (width * ratio).toInt().coerceAtLeast(1)
        val newH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    fun deleteLocalImage(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }
}
