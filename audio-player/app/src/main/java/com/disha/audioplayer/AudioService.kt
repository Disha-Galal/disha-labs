package com.disha.audioplayer

import android.app.PendingIntent
import android.content.*
import android.os.*
import android.widget.Toast
import androidx.core.content.edit
import androidx.media3.common.*
import androidx.media3.datasource.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.*
import com.disha.audioplayer.core.*
import com.google.common.util.concurrent.Futures
import kotlinx.coroutines.*
import org.json.JSONArray

fun Track.item() =
    MediaItem.Builder()
        .setUri(uri)
        .setMediaId(uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(trackLabel(title, name))
                .setArtist(folderLabel(folder))
                .setExtras(Bundle().apply { putString("kind", kind.name) })
                .build()
        )
        .build()

fun MediaItem.mediaKind(): MediaKind {
    val raw = mediaMetadata.extras?.getString("kind")
    if (raw != null) {
        runCatching {
            return MediaKind.valueOf(raw)
        }
    }
    val candidate = localConfiguration?.uri?.toString() ?: mediaId
    return mediaKindOf(candidate.substringAfterLast('/')) ?: MediaKind.AUDIO
}

fun Context.history() = getSharedPreferences("history", Context.MODE_PRIVATE)

fun command(action: String) = SessionCommand(action, Bundle.EMPTY)

const val STOP = "dismiss"
const val LOOP = "loop"
const val SLEEP = "sleep"
const val EQ = "equalizer"
const val RECENT = "⏱"

fun Context.recent(): List<String> =
    runCatching {
            val data = JSONArray(history().getString("recent", "[]"))
            List(data.length()) { data.getString(it) }
        }
        .getOrDefault(emptyList())

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class AudioService : MediaSessionService(), Player.Listener {
    private var session: MediaSession? = null
    private lateinit var player: ExoPlayer
    private lateinit var presentation: SessionPlayer
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var coverJob: Job? = null

    private fun refreshDetails(item: MediaItem?) {
        coverJob?.cancel()
        val id = item?.mediaId ?: return
        coverJob =
            scope.launch {
                presentation.show(
                    id,
                    Artwork.load(applicationContext, id, item.mediaKind() == MediaKind.VIDEO),
                )
            }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { history() }
    private val positions by lazy { Positions(applicationContext) }
    private val state by lazy { PlaybackStateStore(positions::read, positions::write) }
    private val timer = Runnable {
        player.pause()
        save()
    }
    private var savedAt = 0L
    private val tick =
        object : Runnable {
            override fun run() {
                if (!player.isPlaying) return
                state.target(player.currentPosition)?.let(player::seekTo)
                if (SystemClock.elapsedRealtime() - savedAt >= 5000) save()
                handler.postDelayed(this, if (state.b != null) 75 else 1000)
            }
        }

    private fun save() {
        val id = player.currentMediaItem?.mediaId ?: return
        savedAt = SystemClock.elapsedRealtime()
        state.save(
            id,
            if (player.playbackState == Player.STATE_ENDED) 0 else player.currentPosition,
        )
        prefs.edit {
            putString("last", id)
            putFloat("speed", player.playbackParameters.speed)
        }
    }

    private val callback =
        object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
            ): MediaSession.ConnectionResult {
                val allowed =
                    MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                        .add(command(STOP))
                if (controller.packageName == packageName)
                    allowed.add(command(LOOP)).add(command(SLEEP)).add(command(EQ))
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(allowed.build())
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle,
            ): com.google.common.util.concurrent.ListenableFuture<SessionResult> {
                when (customCommand.customAction) {
                    EQ ->
                        return Futures.immediateFuture(
                            SessionResult(
                                SessionResult.RESULT_SUCCESS,
                                Bundle().apply { putInt("session", player.audioSessionId) },
                            )
                        )
                    STOP -> handler.post { shutdown() }
                    LOOP -> {
                        state.mark(player.currentPosition)
                        handler.removeCallbacks(tick)
                        handler.post(tick)
                        Toast.makeText(
                                this@AudioService,
                                when {
                                    state.b != null ->
                                        "A–B  " +
                                            GestureMath.time(state.a!!) +
                                            " – " +
                                            GestureMath.time(state.b!!)
                                    state.a != null -> "A  " + GestureMath.time(state.a!!)
                                    else -> "A–B ×"
                                },
                                Toast.LENGTH_SHORT,
                            )
                            .show()
                    }
                    SLEEP -> {
                        handler.removeCallbacks(timer)
                        val minutes = args.getInt("minutes")
                        if (minutes in 1..240) handler.postDelayed(timer, minutes * 60000L)
                    }
                }
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }

            override fun onAddMediaItems(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                mediaItems: List<MediaItem>,
            ) =
                Futures.immediateFuture(
                    mediaItems
                        .filter { local(it.mediaId) }
                        .map {
                            it.buildUpon()
                                .setUri(it.mediaId)
                                .setMediaMetadata(it.mediaMetadata)
                                .build()
                        }
                )
        }

    override fun onCreate() {
        super.onCreate()
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setChannelName(R.string.brand)
                .build()
                .apply { setSmallIcon(R.drawable.ic_notification) }
        )
        val factory = DefaultMediaSourceFactory(DataSource.Factory { ContentDataSource(this) })
        // تفعيل مسارات الصوت والفيديو معًا دون حظر TRACK_TYPE_VIDEO.
        player =
            ExoPlayer.Builder(this)
                .setMediaSourceFactory(factory)
                .setAudioAttributes(AudioAttributes.DEFAULT, true)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .build()
        player.videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
        val stop =
            CommandButton.Builder(CommandButton.ICON_STOP)
                .setDisplayName(getString(R.string.dismiss))
                .setSessionCommand(command(STOP))
                .build()
        val open =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )
        presentation = SessionPlayer(player)
        session =
            MediaSession.Builder(this, presentation)
                .setCallback(callback)
                .setSessionActivity(open)
                .setMediaButtonPreferences(listOf(stop))
                .build()
        val restored =
            runCatching {
                    val data =
                        JSONArray(
                            getSharedPreferences("queue", MODE_PRIVATE).getString("queue", "[]")
                        )
                    (0 until data.length()).mapNotNull { i ->
                        val row = data.getJSONArray(i)
                        val id = row.getString(0)
                        val kind =
                            runCatching {
                                    MediaKind.valueOf(row.optString(3, MediaKind.AUDIO.name))
                                }
                                .getOrDefault(MediaKind.AUDIO)
                        if (local(id))
                            Track(id, row.getString(1), row.getString(2), 0, kind = kind).item()
                        else null
                    }
                }
                .getOrDefault(emptyList())
        if (restored.isNotEmpty()) {
            val index =
                restored.indexOfFirst { it.mediaId == prefs.getString("last", "") }.coerceAtLeast(0)
            player.setMediaItems(restored, index, state.resume(restored[index].mediaId))
        }
        player.setPlaybackSpeed(prefs.getFloat("speed", 1f))
        player.shuffleModeEnabled = prefs.getBoolean("shuffle", false)
        player.repeatMode = prefs.getInt("repeat", Player.REPEAT_MODE_OFF)
        player.addListener(this)
        refreshDetails(player.currentMediaItem)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onTimelineChanged(timeline: Timeline, reason: Int) {
        if (reason != Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) return
        val data = JSONArray()
        repeat(player.mediaItemCount) {
            val item = player.getMediaItemAt(it)
            data.put(
                JSONArray()
                    .put(item.mediaId)
                    .put(item.mediaMetadata.title.toString())
                    .put(item.mediaMetadata.artist.toString())
                    .put(item.mediaKind().name)
            )
        }
        getSharedPreferences("queue", MODE_PRIVATE).edit { putString("queue", data.toString()) }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        val old = oldPosition.mediaItem?.mediaId
        if (old != null) {
            if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) state.save(old, 0)
            else if (old != newPosition.mediaItem?.mediaId) state.save(old, oldPosition.positionMs)
            else if (reason == Player.DISCONTINUITY_REASON_SEEK && state.b == null)
                state.save(old, newPosition.positionMs)
        }
    }

    private fun recordPlaying() {
        if (!player.isPlaying) return
        val id = player.currentMediaItem?.mediaId ?: return
        val old = recent()
        if (old.firstOrNull() != id)
            prefs.edit { putString("recent", JSONArray(pushRecent(old, id)).toString()) }
    }

    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
        prefs.edit { putBoolean("shuffle", shuffleModeEnabled) }
    }

    override fun onRepeatModeChanged(repeatMode: Int) {
        prefs.edit { putInt("repeat", repeatMode) }
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        refreshDetails(mediaItem)
        state.clear()
        recordPlaying()
        if (
            mediaItem != null &&
                reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT &&
                player.currentPosition == 0L
        ) {
            val pos = state.resume(mediaItem.mediaId)
            if (pos > 0) player.seekTo(pos)
        }
        save()
    }

    override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) = save()

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) recordPlaying()
        handler.removeCallbacks(tick)
        if (isPlaying) handler.post(tick) else save()
    }

    override fun onPlayerError(error: PlaybackException) {
        player.pause()
        Toast.makeText(this, R.string.unavailable, Toast.LENGTH_LONG).show()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (
            session != null && (!player.playWhenReady || player.playbackState == Player.STATE_ENDED)
        )
            shutdown()
    }

    private fun shutdown() {
        val current = session ?: return
        save()
        handler.removeCallbacksAndMessages(null)
        scope.cancel()
        player.removeListener(this)
        player.stop()
        session = null
        removeSession(current)
        current.release()
        player.release()
        positions.finish()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        shutdown()
        super.onDestroy()
    }
}
