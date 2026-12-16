package com.disha.audioplayer

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player
import androidx.media3.common.VideoSize

tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

// عرض الفيديو عبر SurfaceView مسرّع بالعتاد مع الحفاظ على نسبة الأبعاد.
@Composable
fun VideoViewport(player: Player, fillViewport: Boolean, modifier: Modifier = Modifier) {
    var playing by remember(player) { mutableStateOf(player.isPlaying) }
    var videoSize by remember(player) { mutableStateOf(player.videoSize) }

    DisposableEffect(player) {
        videoSize = player.videoSize
        val listener =
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    playing = isPlaying
                }

                override fun onVideoSizeChanged(size: VideoSize) {
                    videoSize = size
                }
            }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    val aspect =
        if (videoSize.width > 0 && videoSize.height > 0) {
            ((videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat())
                .coerceIn(0.2f, 5f)
        } else {
            16f / 9f
        }

    Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        val surfaceModifier =
            if (fillViewport) Modifier.fillMaxSize() else Modifier.aspectRatio(aspect)
        AndroidView(
            factory = { ctx ->
                SurfaceView(ctx).apply {
                    keepScreenOn = true
                    player.setVideoSurfaceView(this)
                }
            },
            modifier = surfaceModifier,
            update = { view -> view.keepScreenOn = playing },
            onRelease = { view ->
                view.keepScreenOn = false
                player.clearVideoSurfaceView(view)
            },
        )
    }
}

// إخفاء أشرطة النظام في وضع ملء الشاشة واستعادتها تلقائيًا عند الخروج.
@Composable
fun ImmersiveSystemBars(enabled: Boolean) {
    val ctx = LocalContext.current
    val view = LocalView.current
    DisposableEffect(enabled, view) {
        val window = ctx.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (enabled && controller != null) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
}
