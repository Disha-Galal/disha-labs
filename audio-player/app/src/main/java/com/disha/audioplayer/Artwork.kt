package com.disha.audioplayer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaMetadataRetriever.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.get
import androidx.core.graphics.scale
import androidx.core.net.toUri
import com.disha.audioplayer.core.artworkSample
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

// يقرأ الغلاف المضمّن في الملف الصوتي ويستخرج منه لونًا مميزًا لواجهة المشغل.
object Artwork {
    data class Art(
        val image: ImageBitmap,
        val accent: Color?,
        val thumbnail: ByteArray,
        val title: String?,
        val artist: String?,
        val album: String?,
    )

    private val cache = android.util.LruCache<String, Art>(4)
    private val lock = Mutex()

    suspend fun load(context: Context, uri: String, isVideo: Boolean = false): Art =
        withContext(Dispatchers.IO) {
            lock.withLock {
                cache.get(uri) ?: read(context, uri, isVideo).also { cache.put(uri, it) }
            }
        }

    private fun read(context: Context, uri: String, isVideo: Boolean = false): Art {
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        val cover =
            runCatching {
                    val reader = MediaMetadataRetriever()
                    try {
                        reader.setDataSource(context, uri.toUri())
                        title = reader.extractMetadata(METADATA_KEY_TITLE)
                        artist = reader.extractMetadata(METADATA_KEY_ARTIST)
                        album = reader.extractMetadata(METADATA_KEY_ALBUM)
                        if (isVideo) {
                            if (android.os.Build.VERSION.SDK_INT >= 27)
                                reader.getScaledFrameAtTime(0L, OPTION_CLOSEST_SYNC, 480, 480)
                            else
                                reader.getFrameAtTime(0L, OPTION_CLOSEST_SYNC)?.let { frame ->
                                    val sample = artworkSample(frame.width, frame.height)
                                    frame.scale(
                                        (frame.width / sample).coerceAtLeast(1),
                                        (frame.height / sample).coerceAtLeast(1),
                                    )
                                }
                        } else reader.embeddedPicture?.let(::decode)
                    } finally {
                        reader.release()
                    }
                }
                .getOrNull()
        val bitmap =
            cover ?: requireNotNull(context.getDrawable(R.drawable.cover)).toBitmap(512, 512)
        val ratio = (320f / maxOf(bitmap.width, bitmap.height)).coerceAtMost(1f)
        val thumb =
            bitmap.scale(
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
            )
        val output = ByteArrayOutputStream()
        thumb.compress(Bitmap.CompressFormat.JPEG, 85, output)
        return Art(
            bitmap.asImageBitmap(),
            cover?.let(::accent),
            output.toByteArray(),
            title,
            artist,
            album,
        )
    }

    private fun decode(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sample = artworkSample(bounds.outWidth, bounds.outHeight)
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    // متوسط الألوان موزونًا بالتشبّع، ثم ضبط السطوع ليبقى اللون مقروءًا على الخلفية الداكنة.
    private fun accent(bitmap: Bitmap): Color {
        val small = bitmap.scale(24, 24)
        val hsv = FloatArray(3)
        var r = 0f
        var g = 0f
        var b = 0f
        var total = 0f
        for (x in 0 until 24) for (y in 0 until 24) {
            val pixel = small[x, y]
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
