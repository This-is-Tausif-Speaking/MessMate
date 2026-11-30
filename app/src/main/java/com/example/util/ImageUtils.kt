package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import kotlin.math.max

object ImageUtils {
    private const val DATA_URI_PREFIX = "data:image/jpeg;base64,"

    fun encodeUriToCompressedBase64(context: Context, uri: Uri): String? {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            val original = input.use { BitmapFactory.decodeStream(it) } ?: return null
            val maxDim = 180
            val scale = maxDim.toFloat() / max(original.width, original.height).toFloat()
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
}
