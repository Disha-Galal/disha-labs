package com.disha.audioplayer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.net.toUri
import com.disha.audioplayer.core.artworkSample
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// يقرأ الغلاف المضمّن في الملف الصوتي ويستخرج منه لونًا مميزًا لواجهة المشغل.
object Artwork {
    class Art(val image: ImageBitmap?, val accent: Color?)

    private val none = Art(null, null)
    private val cache = android.util.LruCache<String, Art>(4)

    suspend fun load(context: Context, uri: String): Art {
        cache.get(uri)?.let {
            return it
        }
        val art =
            withContext(Dispatchers.IO) {
                runCatching {
                        val retriever = MediaMetadataRetriever()
                        try {
                            retriever.setDataSource(context, uri.toUri())
                            val bytes = retriever.embeddedPicture
                            if (bytes == null) none else decode(bytes)
                        } finally {
                            retriever.release()
                        }
                    }
                    .getOrDefault(none)
            }
        cache.put(uri, art)
        return art
    }

    private fun decode(bytes: ByteArray): Art {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return none
        val sample = artworkSample(bounds.outWidth, bounds.outHeight)
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return none
        return Art(bitmap.asImageBitmap(), accent(bitmap))
    }

    // متوسط الألوان موزونًا بالتشبّع، ثم ضبط السطوع ليبقى اللون مقروءًا على الخلفية الداكنة.
    private fun accent(bitmap: Bitmap): Color {
        val small = Bitmap.createScaledBitmap(bitmap, 24, 24, true)
        val hsv = FloatArray(3)
        var r = 0f
        var g = 0f
        var b = 0f
        var total = 0f
        for (x in 0 until 24) for (y in 0 until 24) {
            val pixel = small.getPixel(x, y)
            android.graphics.Color.colorToHSV(pixel, hsv)
            val weight = hsv[1] * hsv[2] + 0.02f
            r += android.graphics.Color.red(pixel) * weight
            g += android.graphics.Color.green(pixel) * weight
            b += android.graphics.Color.blue(pixel) * weight
            total += weight
        }
        val mean =
            android.graphics.Color.rgb(
                (r / total).toInt(),
                (g / total).toInt(),
                (b / total).toInt(),
            )
        android.graphics.Color.colorToHSV(mean, hsv)
        hsv[1] = hsv[1].coerceAtLeast(0.45f)
        hsv[2] = hsv[2].coerceIn(0.65f, 0.95f)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }
}
