package com.disha.audioplayer.core

import java.util.Locale

data class Track(
    val uri: String,
    val name: String,
    val folder: String,
    val bytes: Long,
    val title: String = name,
    val key: String = uri,
    val modified: Long = 0,
)

private val parts = Regex("\\p{Nd}+|[^\\p{Nd}]+")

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

fun supported(name: String) =
    name.substringAfterLast('.', "").lowercase() in
        setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus")

fun local(uri: String) =
    uri.startsWith("content://") && uri.drop(10).substringBefore('/').isNotBlank()

data class Summary(val folders: Int, val files: Int, val bytes: Long)

class ChunkedLibraryScanner {
    fun scan(
        input: Sequence<Track>,
        excluded: List<String>,
        dryRun: Boolean = true,
        save: (List<Track>) -> Unit = {},
    ): Summary {
        val seen = HashSet<String>()
        val folders = HashSet<String>()
        var bytes = 0L
        input
            .filter { t ->
                local(t.uri) &&
                    supported(t.name) &&
                    excluded.none { it.isNotBlank() && t.folder.contains(it, true) } &&
                    seen.add(t.key)
            }
            .chunked(50)
            .forEach { chunk ->
                chunk.forEach {
                    folders.add(it.folder)
                    bytes += it.bytes.coerceAtLeast(0)
                }
                if (!dryRun) save(chunk)
            }
        return Summary(folders.size, seen.size, bytes)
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
