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

    private const val MAX_AVATAR_DIMENSION = 180

    // Decoded avatars are tiny but re-decoded on every scroll otherwise.
    private val bitmapCache = LruCache<String, ImageBitmap>(48)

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
            val baos = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, 72, baos)
            val bytes = baos.toByteArray()
            if (resized != original) resized.recycle()
            original.recycle()
            DATA_URI_PREFIX + Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64ToImageBitmap(photoData: String): ImageBitmap? {
        if (!photoData.startsWith(DATA_URI_PREFIX)) return null
        return try {
            val b64 = photoData.removePrefix(DATA_URI_PREFIX)
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    /** Same as [decodeBase64ToImageBitmap] but remembers the result. Safe to call off the main thread. */
    fun decodeBase64ToImageBitmapCached(photoData: String): ImageBitmap? {
        if (!photoData.startsWith(DATA_URI_PREFIX)) return null
        bitmapCache.get(photoData)?.let { return it }
        val decoded = decodeBase64ToImageBitmap(photoData) ?: return null
        bitmapCache.put(photoData, decoded)
        return decoded
    }
}
