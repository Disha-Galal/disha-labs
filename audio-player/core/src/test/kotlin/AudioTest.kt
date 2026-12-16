package com.disha.audioplayer.core

import org.junit.Assert.*
import org.junit.Test

class AudioTest {
    private fun song(i: Int) = Track("content://media/$i", "صوت $i.MP3", "مكتبة/أغاني", 12)

    private fun clip(i: Int) =
        Track("content://video/$i", "فيديو $i.MP4", "مكتبة/فيديو", 240, kind = MediaKind.VIDEO)

    @Test
    fun arabic() {
        assertEquals(
            listOf("حلقة ١", "حلقة 2", "حلقة ١٠"),
            listOf("حلقة ١٠", "حلقة 2", "حلقة ١").sortedWith(natural),
        )
    }

    @Test
    fun dryRun() {
        val x = song(1)
        val result =
            ChunkedLibraryScanner().scan(
                sequenceOf(
                    x,
                    x.copy(uri = "content://other/1"),
                    song(2).copy(folder = "WhatsApp Audio"),
                    song(3).copy(name = "notes.pdf"),
                ),
                listOf("WhatsApp"),
            ) {
                fail()
            }
        assertEquals(Summary(1, 1, 12), result)
    }

    @Test
    fun mixedAudioAndVideoScan() {
        val detailed =
            ChunkedLibraryScanner().scanDetailed(
                sequenceOf(
                    song(1),
                    clip(1),
                    clip(2).copy(name = "movie.mkv", bytes = 500),
                    clip(3).copy(folder = "WhatsApp Video"),
                    song(2).copy(name = "document.txt"),
                ),
                listOf("WhatsApp"),
            ) {
                fail()
            }
        assertEquals(Summary(2, 3, 752), detailed.total)
        assertEquals(Summary(1, 1, 12), detailed.audio)
        assertEquals(Summary(1, 2, 740), detailed.video)
    }

    @Test
    fun mediaExtensionsAndKindFiltering() {
        assertEquals(MediaKind.AUDIO, mediaKindOf("track.mp3"))
        assertEquals(MediaKind.AUDIO, mediaKindOf("voice.OPUS"))
        assertEquals(MediaKind.VIDEO, mediaKindOf("sample_h264_aac.mp4"))
        assertEquals(MediaKind.VIDEO, mediaKindOf("clip.MKV"))
        assertEquals(MediaKind.VIDEO, mediaKindOf("reel.webm"))
        assertNull(mediaKindOf("cover.jpg"))
        assertTrue(supported("sample_h264_aac.mp4"))
        assertTrue(supportedVideo("sample_h264_aac.mp4"))
        assertFalse(supportedAudio("sample_h264_aac.mp4"))

        val mixed = listOf(song(1), clip(1), song(2), clip(2))
        assertEquals(2, filterByKind(mixed, MediaKind.AUDIO).size)
        assertEquals(2, filterByKind(mixed, MediaKind.VIDEO).size)
        assertTrue(filterByKind(mixed, MediaKind.VIDEO).all { it.kind == MediaKind.VIDEO })
    }

    @Test
    fun large() {
        var batches = 0
        val result =
            ChunkedLibraryScanner().scan((1..50001).asSequence().map(::song), emptyList(), false) {
                assertTrue(it.size <= 50)
                batches++
            }
        assertEquals(1001, batches)
        assertEquals(50001, result.files)
    }

    @Test
    fun gestures() {
        assertEquals(-10000L, GestureMath.seek(-10f, 120))
        assertEquals(2f, GestureMath.speed(1f, -120f, 100))
        assertEquals(.5f, GestureMath.speed(1f, 120f, 100))
        assertEquals(0, GestureMath.volume(4, 100f, 100, 15))
        assertEquals("01:01:02", GestureMath.time(3662000))
        assertEquals("00:09", GestureMath.time(9000))
    }

    @Test
    fun resumeAndLoop() {
        val data = mutableMapOf<String, Long>()
        fun store() = PlaybackStateStore({ data[it] ?: 0 }) { k, v -> data[k] = v }
        store().save("أ", 1587)
        val state = store()
        assertEquals(1587L, state.resume("أ"))
        assertEquals(0L, state.resume("ب"))
        state.mark(100)
        state.mark(90)
        assertNull(state.target(200))
        state.mark(200)
        assertEquals(100L, state.target(201))
        state.mark(300)
        assertNull(state.target(301))
    }

    @Test
    fun lists() {
        assertEquals(
            listOf(song(2), song(1)),
            playlist(listOf("ب", "مفقود", "أ", "ب"), mapOf("أ" to song(1), "ب" to song(2))),
        )
    }

    @Test
    fun denied() {
        assertTrue(readable(false) { error("رفض") }.none())
        assertTrue(readable(true) { throw SecurityException() }.none())
    }

    @Test
    fun missing() {
        assertTrue(readable(true) { throw java.io.FileNotFoundException() }.none())
        assertFalse(local("https://example.org/test.mp3"))
        assertFalse(local("http://example.org/test.mp3"))
    }

    @Test
    fun catalogNavigation() {
        val catalog =
            Catalog(listOf(song(2).copy(folder = "درس ١٠"), song(1).copy(folder = "درس ٢")))
        assertEquals(listOf("درس ٢", "درس ١٠"), catalog.names)
        assertTrue(catalog.contents(null).isEmpty())
        assertTrue(catalog.contents("غير متاح").isEmpty())
        assertEquals(song(1).uri, catalog.contents("درس ٢").single().uri)
    }

    @Test
    fun recentKeepsNewestFirstWithoutDuplicates() {
        assertEquals(listOf("c", "a", "b"), pushRecent(listOf("a", "b", "c"), "c"))
        assertEquals(listOf("b", "a"), pushRecent(listOf("a", "b"), "b", 2))
        assertEquals(listOf("x", "a"), pushRecent(listOf("a", "b", "c"), "x", 2))
    }

    @Test
    fun speedCyclesThroughPresets() {
        assertEquals(1.25f, nextSpeed(1f), 0f)
        assertEquals(.75f, nextSpeed(2f), 0f)
        assertEquals(1f, nextSpeed(.9f), 0f)
        assertEquals(1.5f, nextSpeed(1.37f), 0f)
    }

    @Test
    fun portraitAndLandscapeArtwork() {
        assertEquals(1, artworkSample(640, 480))
        assertEquals(8, artworkSample(300, 4096))
        assertEquals(8, artworkSample(4096, 300))
    }

    @Test
    fun recentHistoryLimit() {
        val recent =
            (1..100).fold(emptyList<String>()) { list, id -> pushRecent(list, id.toString()) }
        assertEquals(50, recent.size)
        assertEquals("100", recent.first())
        assertEquals("51", recent.last())
    }

    @Test
    fun readableLabels() {
        assertEquals("أغنية ١", trackLabel("<unknown>", "primary:snaptube/أغنية_١.MP3"))
        assertEquals("Some Song", trackLabel("Some_Song", "Some_Song.opus"))
        assertEquals("Title: Live", trackLabel("Title: Live", "raw_1.aac"))
        assertEquals("My music", folderLabel("primary:snaptube/My_music/"))
        assertEquals("Disha Media", folderLabel("primary:"))
        assertEquals("Disha Media", trackLabel(null, ""))
        assertNull(tag("Unknown Artist"))
    }
}
