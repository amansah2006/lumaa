package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object ImageUtils {
    private val bitmapCache = object : LruCache<Int, ImageBitmap>(40) {}

    fun colorMatrixValues(filter: MediaFilter, intensity: Float = 1f): FloatArray {
        val t = intensity.coerceIn(0f, 1f)
        val identity = floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
        val target = when (filter) {
            MediaFilter.ORIGINAL -> identity
            MediaFilter.WARM -> floatArrayOf(
                1.08f, 0f, 0f, 0f, 14f,
                0f, 1.02f, 0f, 0f, 6f,
                0f, 0f, 0.88f, 0f, -6f,
                0f, 0f, 0f, 1f, 0f,
            )
            MediaFilter.GOLDEN -> floatArrayOf(
                1.14f, 0.04f, 0f, 0f, 18f,
                0.02f, 1.06f, 0f, 0f, 8f,
                0f, 0f, 0.78f, 0f, -8f,
                0f, 0f, 0f, 1f, 0f,
            )
            MediaFilter.FILM -> floatArrayOf(
                0.96f, 0.05f, 0.03f, 0f, 12f,
                0.02f, 0.94f, 0.04f, 0f, 10f,
                0.02f, 0.03f, 0.90f, 0f, 14f,
                0f, 0f, 0f, 1f, 0f,
            )
            MediaFilter.NOIR -> floatArrayOf(
                0.33f, 0.59f, 0.11f, 0f, -8f,
                0.33f, 0.59f, 0.11f, 0f, -8f,
                0.33f, 0.59f, 0.11f, 0f, -8f,
                0f, 0f, 0f, 1f, 0f,
            )
            MediaFilter.COOL -> floatArrayOf(
                0.90f, 0f, 0f, 0f, -4f,
                0f, 1.01f, 0f, 0f, 4f,
                0f, 0.02f, 1.14f, 0f, 12f,
                0f, 0f, 0f, 1f, 0f,
            )
            MediaFilter.VIVID -> floatArrayOf(
                1.24f, -0.06f, -0.06f, 0f, 4f,
                -0.06f, 1.24f, -0.06f, 0f, 4f,
                -0.06f, -0.06f, 1.24f, 0f, 4f,
                0f, 0f, 0f, 1f, 0f,
            )
        }
        return FloatArray(20) { i -> identity[i] + (target[i] - identity[i]) * t }
    }

    fun composeColorFilter(filter: MediaFilter, intensity: Float = 1f): ColorFilter? {
        if (filter == MediaFilter.ORIGINAL || intensity <= 0.01f) return null
        return ColorFilter.colorMatrix(
            androidx.compose.ui.graphics.ColorMatrix(colorMatrixValues(filter, intensity))
        )
    }

    fun applyFilterToBitmap(source: Bitmap, filter: MediaFilter, intensity: Float = 1f): Bitmap {
        if (filter == MediaFilter.ORIGINAL || intensity <= 0.01f) return source
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(colorMatrixValues(filter, intensity)))
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }

    suspend fun decodeResizedBitmap(
        context: Context,
        uri: Uri,
        maxEdgePx: Int = 900,
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            var sampleSize = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / sampleSize > maxEdgePx * 2) {
                sampleSize *= 2
            }

            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            } ?: return@withContext null

            scaleDown(decoded, maxEdgePx)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun decodeDrawableBitmap(
        context: Context,
        resId: Int,
        maxEdgePx: Int = 900,
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val decoded = BitmapFactory.decodeResource(context.resources, resId) ?: return@withContext null
            scaleDown(decoded, maxEdgePx)
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDown(bitmap: Bitmap, maxEdgePx: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxEdgePx) return bitmap
        val ratio = maxEdgePx.toFloat() / longest.toFloat()
        val w = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    suspend fun encodeToBase64(
        bitmap: Bitmap,
        maxEdgePx: Int = 820,
        maxBase64Chars: Int = 580_000,
    ): String = withContext(Dispatchers.Default) {
        var current = scaleDown(bitmap, maxEdgePx)
        var quality = 78
        var encoded = compress(current, quality)
        while (encoded.length > maxBase64Chars && quality > 42) {
            quality -= 10
            encoded = compress(current, quality)
        }
        if (encoded.length > maxBase64Chars) {
            current = scaleDown(current, 600)
            encoded = compress(current, 52)
        }
        encoded
    }

    private fun compress(bitmap: Bitmap, quality: Int): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    fun decodeBase64Image(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        val key = base64.hashCode()
        bitmapCache.get(key)?.let { return it }
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            if (bmp != null) bitmapCache.put(key, bmp)
            bmp
        } catch (_: Exception) {
            null
        }
    }
}
