package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import kotlin.math.max

object ImageUtils {
    const val DATA_URI_PREFIX = "data:image/jpeg;base64,"
    const val MAX_PHOTO_DATA_LENGTH = 120_000

    private val SUPPORTED_DATA_URI_PREFIXES = listOf(
        "data:image/jpeg;base64,",
        "data:image/png;base64,",
        "data:image/webp;base64,"
    )

    private const val MAX_AVATAR_DIMENSION = 180
    private const val MAX_DECODE_SOURCE_DIMENSION = 2048
    private const val MAX_DECODE_SOURCE_PIXELS = 4_194_304L // 4 MP cap prevents decompression bombs
    private const val MAX_CACHE_BYTES = 4 * 1024 * 1024 // 4 MB byte budget

    // Byte-budgeted LRU cache prevents oversized bitmaps from exhausting heap memory.
    private val bitmapCache = object : LruCache<String, ImageBitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            val bitmapBytes = value.width * value.height * 4
            return (bitmapBytes + key.length * 2).coerceAtLeast(1)
        }
    }

    fun isEmbeddedImageDataUri(photoData: String): Boolean =
        SUPPORTED_DATA_URI_PREFIXES.any { photoData.startsWith(it) }

    fun clearCache() {
        bitmapCache.evictAll()
    }

    fun encodeUriToCompressedBase64(context: Context, uri: Uri): String? {
        return try {
            // First pass: read only the dimensions so a large photo never gets fully decoded.
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            while (max(bounds.outWidth, bounds.outHeight) / sampleSize > MAX_AVATAR_DIMENSION * 2) {
                sampleSize *= 2
            }
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val original = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOptions)
            } ?: return null

            val scale = MAX_AVATAR_DIMENSION.toFloat() / max(original.width, original.height).toFloat()
            val targetW = if (scale < 1f) (original.width * scale).toInt().coerceAtLeast(1) else original.width
            val targetH = if (scale < 1f) (original.height * scale).toInt().coerceAtLeast(1) else original.height
            val resized = Bitmap.createScaledBitmap(original, targetW, targetH, true)
            var encoded: String? = null
            for (quality in listOf(72, 55, 40)) {
                val baos = ByteArrayOutputStream()
                resized.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                val candidate = DATA_URI_PREFIX + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                if (candidate.length <= MAX_PHOTO_DATA_LENGTH) {
                    encoded = candidate
                    break
                }
            }
            if (resized != original) resized.recycle()
            original.recycle()
            encoded
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64ToImageBitmap(photoData: String): ImageBitmap? {
        if (photoData.length > MAX_PHOTO_DATA_LENGTH) return null
        val prefix = SUPPORTED_DATA_URI_PREFIXES.firstOrNull { photoData.startsWith(it) } ?: return null
        return try {
            val b64 = photoData.removePrefix(prefix)
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            if (bytes.isEmpty()) return null

            // Guard against tiny-byte compressed images with massive pixel dimensions (OOM DoS).
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val width = bounds.outWidth
            val height = bounds.outHeight
            if (width <= 0 || height <= 0 ||
                width > MAX_DECODE_SOURCE_DIMENSION ||
                height > MAX_DECODE_SOURCE_DIMENSION ||
                width.toLong() * height.toLong() > MAX_DECODE_SOURCE_PIXELS
            ) {
                return null
            }

            var sampleSize = 1
            while (max(width, height) / sampleSize > MAX_AVATAR_DIMENSION * 2) {
                sampleSize *= 2
            }
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    /** Same as [decodeBase64ToImageBitmap] but remembers the result. Safe to call off the main thread. */
    fun decodeBase64ToImageBitmapCached(photoData: String): ImageBitmap? {
        if (!isEmbeddedImageDataUri(photoData) || photoData.length > MAX_PHOTO_DATA_LENGTH) return null
        bitmapCache.get(photoData)?.let { return it }
        val decoded = decodeBase64ToImageBitmap(photoData) ?: return null
        bitmapCache.put(photoData, decoded)
        return decoded
    }
}
