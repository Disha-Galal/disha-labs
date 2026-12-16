package com.disha.audioplayer

import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import com.disha.audioplayer.core.tag
import com.disha.audioplayer.core.trackLabel

// نحدّث بيانات المقطع الحالي فقط، دون تعديل قائمة التشغيل أو إعادة تحميل الصوت.
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class SessionPlayer(private val source: Player) : ForwardingSimpleBasePlayer(source) {
    private var activeId: String? = null
    private var details: MediaMetadata? = null

    fun show(id: String, art: Artwork.Art) {
        val item = source.currentMediaItem ?: return
        if (item.mediaId != id) return
        val original = item.mediaMetadata
        val title =
            tag(art.title)?.let { trackLabel(it, original.title.toString()) } ?: original.title
        val album = tag(art.album)
        val subtitle = tag(art.artist) ?: album ?: original.artist
        activeId = id
        details =
            original
                .buildUpon()
                .setTitle(title)
                .setDisplayTitle(title)
                .setArtist(subtitle)
                .setSubtitle(subtitle)
                .setAlbumTitle(album)
                .setArtworkData(art.thumbnail, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                .build()
        invalidateState()
    }

    override fun getState(): State {
        val state = super.getState()
        val metadata = details ?: return state
        if (source.currentMediaItem?.mediaId != activeId) return state
        return state.buildUpon().setPlaylist(state.timeline, state.currentTracks, metadata).build()
    }
}
