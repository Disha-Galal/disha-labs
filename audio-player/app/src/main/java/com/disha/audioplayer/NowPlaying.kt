package com.disha.audioplayer

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import com.disha.audioplayer.core.GestureMath as Math
import com.disha.audioplayer.core.nextSpeed
import kotlin.math.abs
import kotlinx.coroutines.delay

@Composable
fun NowPlaying(
    p: MediaController,
    revision: Int,
    skip: Int,
    favorite: Boolean,
    toggleFavorite: () -> Unit,
    back: () -> Unit,
    queue: () -> Unit,
) {
    val ctx = LocalContext.current
    val audio = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var locked by rememberSaveable { mutableStateOf(false) }
    var hint by remember { mutableStateOf("") }
    var sleep by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(p.currentPosition) }
    var duration by remember { mutableLongStateOf(p.duration) }
    val metadata = remember(revision) { p.currentMediaItem?.mediaMetadata }
    val id = remember(revision) { p.currentMediaItem?.mediaId }
    var art by remember { mutableStateOf<Artwork.Art?>(null) }
    LaunchedEffect(id) {
        art = null
        if (id != null) art = Artwork.load(ctx, id)
    }
    val accent by animateColorAsState(art?.accent ?: mint, label = "accent")
    LaunchedEffect(revision) {
        do {
            position = p.currentPosition
            duration = p.duration
            delay(500)
        } while (p.isPlaying)
    }
    LaunchedEffect(hint) {
        if (hint.isNotEmpty()) {
            delay(1300)
            hint = ""
        }
    }
    BackHandler { if (!locked) back() }
    val stream = AudioManager.STREAM_MUSIC
    fun seek(ms: Long) {
        p.seekTo(ms.coerceIn(0, p.duration.takeIf { it > 0 } ?: Long.MAX_VALUE))
    }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (!locked)
                IconButton(back) { Ico(Ic.ChevronDown, tr("Library", "المكتبة"), size = 30.dp) }
            Spacer(Modifier.weight(1f))
            IconButton({ locked = !locked }) {
                Ico(
                    if (locked) Ic.Lock else Ic.LockOpen,
                    if (locked) tr("Unlock", "فتح") else tr("Lock", "قفل"),
                    tint = if (locked) accent else Color.White,
                )
            }
        }
        Box(
            Modifier.weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.verticalGradient(listOf(accent.copy(alpha = .45f), panel)))
                .pointerInput(locked, skip) {
                    if (!locked)
                        detectTapGestures(
                            onDoubleTap = {
                                val forward = it.x > size.width / 2
                                seek(p.currentPosition + (if (forward) skip else -skip) * 1000L)
                                hint = (if (forward) "+" else "−") + Math.time(skip * 1000L)
                            }
                        )
                }
                .pointerInput(locked) {
                    if (!locked) {
                        var right = false
                        var start = 0L
                        var volume = 0
                        var speed = 1f
                        var x = 0f
                        var y = 0f
                        var axis = 0
                        val max = audio.getStreamMaxVolume(stream)
                        detectDragGestures(
                            onDragStart = {
                                right = it.x > size.width / 2
                                start = p.currentPosition
                                speed = p.playbackParameters.speed
                                volume = audio.getStreamVolume(stream)
                                x = 0f
                                y = 0f
                                axis = 0
                            },
                            onDragEnd = { if (axis == 1) seek(start + Math.seek(x, size.width)) },
                        ) { change, amount ->
                            change.consume()
                            x += amount.x
                            y += amount.y
                            if (axis == 0) axis = if (abs(x) > abs(y)) 1 else 2
                            hint =
                                when {
                                    axis == 1 -> {
                                        val delta = Math.seek(x, size.width)
                                        (if (delta >= 0) "+" else "−") + Math.time(abs(delta))
                                    }
                                    right -> {
                                        val level = Math.volume(volume, y, size.height, max)
                                        runCatching { audio.setStreamVolume(stream, level, 0) }
                                        "🔊 $level / $max"
                                    }
                                    else -> {
                                        val factor = Math.speed(speed, y, size.height)
                                        p.setPlaybackSpeed(factor)
                                        "%.2f×".format(factor)
                                    }
                                }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val image = art?.image
            if (image != null)
                Image(
                    image,
                    null,
                    Modifier.padding(20.dp)
                        .fillMaxWidth()
                        .aspectRatio(image.width.toFloat() / image.height.coerceAtLeast(1))
                        .clip(RoundedCornerShape(20.dp)),
                    contentScale = ContentScale.Crop,
                )
            else Ico(Ic.Music, null, tint = accent, size = 96.dp)
            if (hint.isNotEmpty())
                Box(
                    Modifier.background(Color.Black.copy(alpha = .6f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Text(hint, color = Color.White, fontSize = 28.sp)
                }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    metadata?.title?.toString().orEmpty(),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = metadata?.artist?.toString().orEmpty()
                if (subtitle.isNotBlank())
                    Text(
                        subtitle,
                        color = Color.LightGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
            }
            if (!locked)
                IconButton(toggleFavorite) {
                    Ico(
                        if (favorite) Ic.Heart else Ic.HeartOutline,
                        tr("Favorites", "المفضلة"),
                        tint = accent,
                        size = 28.dp,
                    )
                }
        }
        if (!locked)
            Column(
                Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Slider(
                        position.toFloat().coerceIn(0f, duration.coerceAtLeast(1).toFloat()),
                        { seek(it.toLong()) },
                        enabled = duration > 0,
                        valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
                        colors =
                            SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            Math.time(position),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.LightGray,
                        )
                        Text(
                            Math.time(duration),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.LightGray,
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton({ p.shuffleModeEnabled = !p.shuffleModeEnabled }) {
                            Ico(
                                Ic.Shuffle,
                                tr("Shuffle", "عشوائي"),
                                tint = if (p.shuffleModeEnabled) accent else Color.Gray,
                            )
                        }
                        IconButton({ p.seekToPreviousMediaItem() }) {
                            Ico(Ic.Previous, tr("Previous", "السابق"), size = 34.dp)
                        }
                        Surface(
                            onClick = { p.togglePlay() },
                            shape = CircleShape,
                            color = accent,
                            modifier = Modifier.size(72.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Ico(
                                    if (p.isPlaying) Ic.Pause else Ic.Play,
                                    if (p.isPlaying) tr("Pause", "إيقاف مؤقت")
                                    else tr("Play", "تشغيل"),
                                    tint = Color.Black,
                                    size = 38.dp,
                                )
                            }
                        }
                        IconButton({ p.seekToNextMediaItem() }) {
                            Ico(Ic.Next, tr("Next", "التالي"), size = 34.dp)
                        }
                        IconButton({ p.repeatMode = (p.repeatMode + 1) % 3 }) {
                            Ico(
                                if (p.repeatMode == Player.REPEAT_MODE_ONE) Ic.RepeatOne
                                else Ic.Repeat,
                                tr("Repeat", "تكرار"),
                                tint =
                                    if (p.repeatMode == Player.REPEAT_MODE_OFF) Color.Gray
                                    else accent,
                            )
                        }
                    }
                }
                Strip {
                    AssistChip(
                        queue,
                        { Text(tr("Queue", "الانتظار")) },
                        leadingIcon = { Ico(Ic.Queue, null, size = 18.dp) },
                    )
                    AssistChip(
                        { p.sendCustomCommand(command(LOOP), Bundle.EMPTY) },
                        { Text("A–B") },
                    )
                    AssistChip(
                        { sleep = true },
                        { Text(tr("Sleep", "النوم")) },
                        leadingIcon = { Ico(Ic.Moon, null, size = 18.dp) },
                    )
                    AssistChip(
                        {
                            val factor = nextSpeed(p.playbackParameters.speed)
                            p.setPlaybackSpeed(factor)
                            hint = "%.2f×".format(factor)
                        },
                        { Text("%.2f×".format(p.playbackParameters.speed)) },
                    )
                    AssistChip(
                        {
                            val answer = p.sendCustomCommand(command(EQ), Bundle.EMPTY)
                            answer.addListener(
                                {
                                    runCatching {
                                            ctx.startActivity(
                                                Intent(
                                                        AudioEffect
                                                            .ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL
                                                    )
                                                    .putExtra(
                                                        AudioEffect.EXTRA_AUDIO_SESSION,
                                                        answer.get().extras.getInt("session"),
                                                    )
                                                    .putExtra(
                                                        AudioEffect.EXTRA_PACKAGE_NAME,
                                                        ctx.packageName,
                                                    )
                                                    .putExtra(
                                                        AudioEffect.EXTRA_CONTENT_TYPE,
                                                        AudioEffect.CONTENT_TYPE_MUSIC,
                                                    )
                                            )
                                        }
                                        .onFailure { hint = "EQ ×" }
                                },
                                androidx.core.content.ContextCompat.getMainExecutor(ctx),
                            )
                        },
                        { Text("EQ") },
                    )
                    AssistChip(
                        { p.sendCustomCommand(command(STOP), Bundle.EMPTY) },
                        { Text(ctx.getString(R.string.dismiss)) },
                        leadingIcon = { Ico(Ic.Close, null, size = 18.dp) },
                    )
                }
            }
    }
    if (sleep)
        AlertDialog(
            { sleep = false },
            title = { Text(tr("Sleep · minutes", "النوم · دقائق")) },
            text = {
                Column {
                    listOf(0, 10, 20, 30, 45, 60, 90).forEach { n ->
                        TextButton({
                            p.sendCustomCommand(
                                command(SLEEP),
                                Bundle().apply { putInt("minutes", n) },
                            )
                            hint = "◷ $n"
                            sleep = false
                        }) {
                            Text(if (n == 0) tr("Off", "إلغاء المؤقت") else n.toString())
                        }
                    }
                }
            },
            confirmButton = {},
        )
}

// مشغّل مصغّر يعرض التقدّم الحالي ويفتح الشاشة الكاملة عند النقر على العنوان.
@Composable
fun MiniPlayer(
    p: MediaController,
    revision: Int,
    item: MediaItem,
    playing: Boolean,
    open: () -> Unit,
) {
    var fraction by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(revision) {
        do {
            val total = p.duration
            fraction = if (total > 0) (p.currentPosition.toFloat() / total).coerceIn(0f, 1f) else 0f
            delay(500)
        } while (p.isPlaying)
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = panel,
        modifier = Modifier.padding(vertical = 8.dp),
    ) {
        Column {
            Row(
                Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).clickable(onClick = open).padding(10.dp)) {
                    Text(
                        item.mediaMetadata.title?.toString().orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = item.mediaMetadata.artist?.toString().orEmpty()
                    if (subtitle.isNotBlank())
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.LightGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                }
                IconButton({ p.togglePlay() }) {
                    Ico(
                        if (playing) Ic.Pause else Ic.Play,
                        if (playing) tr("Pause", "إيقاف مؤقت") else tr("Play", "تشغيل"),
                        tint = mint,
                        size = 30.dp,
                    )
                }
                IconButton({ p.seekToNextMediaItem() }) { Ico(Ic.Next, tr("Next", "التالي")) }
            }
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = mint,
                trackColor = Color.Transparent,
            )
        }
    }
}
