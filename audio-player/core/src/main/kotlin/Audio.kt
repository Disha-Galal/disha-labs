package com.disha.audioplayer.core

import java.util.Locale

// نوع الوسائط المدعومة: صوت أو فيديو.
enum class MediaKind {
    AUDIO,
    VIDEO,
}

data class Track(
    val uri: String,
    val name: String,
    val folder: String,
    val bytes: Long,
    val title: String = name,
    val key: String = uri,
    val modified: Long = 0,
    val kind: MediaKind = MediaKind.AUDIO,
)

private val parts = Regex("""\p{Nd}+|[^\p{Nd}]+""")

private fun String.numeric() =
    if (first().isDigit()) map { it.digitToInt() }.joinToString("").trimStart('0') else null

val natural =
    Comparator<String> { a, b ->
        val left = parts.findAll(a).iterator()
        val right = parts.findAll(b).iterator()
        while (left.hasNext() && right.hasNext()) {
            val x = left.next().value
            val y = right.next().value
            val m = x.numeric()
            val n = y.numeric()
            val diff =
                if (m != null && n != null) compareValuesBy(m, n, { it.length }, { it })
                else if (m != null) -1 else if (n != null) 1 else x.compareTo(y, true)
            if (diff != 0) return@Comparator diff
        }
        left.hasNext().compareTo(right.hasNext()).takeIf { it != 0 } ?: a.compareTo(b)
    }

val audioExtensions = setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus")
val videoExtensions = setOf("mp4", "mkv", "webm", "3gp", "mov", "avi", "m4v", "ts")

// يحدد نوع الملف من امتداده، ويعيد null إذا كان غير مدعوم.
fun mediaKindOf(name: String): MediaKind? =
    when (name.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        in audioExtensions -> MediaKind.AUDIO
        in videoExtensions -> MediaKind.VIDEO
        else -> null
    }

fun supportedAudio(name: String) = mediaKindOf(name) == MediaKind.AUDIO

fun supportedVideo(name: String) = mediaKindOf(name) == MediaKind.VIDEO

fun supported(name: String) = mediaKindOf(name) != null

fun filterByKind(tracks: List<Track>, kind: MediaKind) = tracks.filter { it.kind == kind }

fun local(uri: String) =
    uri.startsWith("content://") && uri.drop(10).substringBefore('/').isNotBlank()

data class Summary(val folders: Int, val files: Int, val bytes: Long)

data class MediaSummary(val total: Summary, val audio: Summary, val video: Summary)

class ChunkedLibraryScanner {
    fun scan(
        input: Sequence<Track>,
        excluded: List<String>,
        dryRun: Boolean = true,
        save: (List<Track>) -> Unit = {},
    ): Summary = scanDetailed(input, excluded, dryRun, save).total

    fun scanDetailed(
        input: Sequence<Track>,
        excluded: List<String>,
        dryRun: Boolean = true,
        save: (List<Track>) -> Unit = {},
    ): MediaSummary {
        val seen = HashSet<String>()
        val folders = HashSet<String>()
        val audioFolders = HashSet<String>()
        val videoFolders = HashSet<String>()
        var bytes = 0L
        var audioBytes = 0L
        var videoBytes = 0L
        var audioFiles = 0
        var videoFiles = 0

        input
            .mapNotNull { t ->
                val detected = mediaKindOf(t.name) ?: return@mapNotNull null
                if (!local(t.uri)) return@mapNotNull null
                if (excluded.any { it.isNotBlank() && t.folder.contains(it, true) })
                    return@mapNotNull null
                if (!seen.add(t.key)) return@mapNotNull null
                if (t.kind == detected) t else t.copy(kind = detected)
            }
            .chunked(50)
            .forEach { chunk ->
                chunk.forEach {
                    val safeBytes = it.bytes.coerceAtLeast(0)
                    folders.add(it.folder)
                    bytes += safeBytes
                    if (it.kind == MediaKind.VIDEO) {
                        videoFolders.add(it.folder)
                        videoBytes += safeBytes
                        videoFiles++
                    } else {
                        audioFolders.add(it.folder)
                        audioBytes += safeBytes
                        audioFiles++
                    }
                }
                if (!dryRun) save(chunk)
            }

        return MediaSummary(
            total = Summary(folders.size, seen.size, bytes),
            audio = Summary(audioFolders.size, audioFiles, audioBytes),
            video = Summary(videoFolders.size, videoFiles, videoBytes),
        )
    }
}

class PlaybackStateStore(
    private val read: (String) -> Long,
    private val write: (String, Long) -> Unit,
) {
    fun save(id: String, position: Long) = write(id, position.coerceAtLeast(0))

    fun resume(id: String) = read(id).coerceAtLeast(0)

    var a: Long? = null
    var b: Long? = null

    fun mark(ms: Long) {
        when {
            b != null -> clear()
            a == null -> a = ms
            ms > requireNotNull(a) -> b = ms
        }
    }

    fun clear() {
        a = null
        b = null
    }

    fun target(ms: Long): Long? = if (b != null && ms >= requireNotNull(b)) a else null
}

object GestureMath {
    fun seek(dx: Float, width: Int) = (dx / width.coerceAtLeast(1) * 120).toLong() * 1000

    fun speed(base: Float, dy: Float, height: Int) =
        (base - dy / height.coerceAtLeast(1) * 1.5f).coerceIn(.5f, 2f)

    fun volume(base: Int, dy: Float, height: Int, max: Int) =
        (base - dy / height.coerceAtLeast(1) * max).toInt().coerceIn(0, max)

    fun time(ms: Long): String {
        val s = ms.coerceAtLeast(0) / 1000
        return (if (s >= 3600) "%02d:".format(Locale.ROOT, s / 3600) else "") +
            "%02d:%02d".format(Locale.ROOT, s / 60 % 60, s % 60)
    }
}

fun playlist(ids: List<String>, available: Map<String, Track>) =
    ids.distinct().mapNotNull(available::get)

fun readable(granted: Boolean, source: () -> Sequence<Track>) = sequence {
    if (granted)
        try {
            yieldAll(source())
        } catch (_: SecurityException) {} catch (_: java.io.FileNotFoundException) {}
}

class Catalog(val tracks: List<Track>) {
    val folders = tracks.groupBy { it.folder }.toSortedMap(natural)
    val names = folders.keys.toList()
    val byUri = tracks.associateBy { it.uri }

    fun contents(folder: String?) = folder?.let { folders[it] }.orEmpty()
}

// قائمة «شُغّل مؤخرًا»: الأحدث أولًا دون تكرار وبحد أقصى.
fun pushRecent(list: List<String>, id: String, max: Int = 50) =
    (listOf(id) + list.filter { it != id }).take(max)

val speedSteps = listOf(.75f, 1f, 1.25f, 1.5f, 2f)

// يقفز إلى أقرب سرعة معدّة مسبقًا أعلى من الحالية، ثم يعود إلى الأبطأ.
fun nextSpeed(current: Float) =
    speedSteps.firstOrNull { it > current + .001f } ?: speedSteps.first()

// نحافظ على نسبة الأبعاد ونقيّد الضلع الأطول حتى مع الأغلفة الرأسية.
fun artworkSample(width: Int, height: Int): Int {
    val edge = maxOf(width, height)
    var sample = 1
    while (edge / sample > 640) sample *= 2
    return sample
}
