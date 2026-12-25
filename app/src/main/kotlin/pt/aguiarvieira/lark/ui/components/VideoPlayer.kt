package pt.aguiarvieira.lark.ui.components

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.ui.LocalContainer

data class Stream(val url: String, val isHls: Boolean, val isGif: Boolean = false)

/** @param active whether it should be playing, as far as its surroundings are concerned */
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayer(stream: Stream, active: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val client = LocalContainer.current.httpClient
    var failed by remember(stream) { mutableStateOf(false) }

    val player = remember(stream) {
        ExoPlayer.Builder(context)
            // the instance might need a login for videos too
            .setMediaSourceFactory(DefaultMediaSourceFactory(OkHttpDataSource.Factory(client)))
            .build()
            .apply {
                if (stream.isGif) {
                    volume = 0f
                    repeatMode = Player.REPEAT_MODE_ONE
                } else {
                    val attributes = AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build()
                    setAudioAttributes(attributes, true)
                    setHandleAudioBecomingNoisy(true)
                }
                val type = if (stream.isHls) MimeTypes.APPLICATION_M3U8 else MimeTypes.VIDEO_MP4
                setMediaItem(MediaItem.Builder().setUri(stream.url).setMimeType(type).build())
                prepare()
            }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                failed = true
            }
        }
        player.addListener(listener)
        onDispose { player.release() }
    }
    LaunchedEffect(player, active) { player.playWhenReady = active }
    LifecycleStartEffect(player) {
        onStopOrDispose { player.pause() }
    }

    Box(modifier, contentAlignment = Alignment.Center) {
        if (failed) {
            MessageState(
                icon = Icons.Rounded.ErrorOutline,
                text = stringResource(R.string.playback_error),
                action = stringResource(R.string.retry),
                onAction = {
                    failed = false
                    player.prepare()
                },
            )
        } else {
            AndroidView(
                factory = { PlayerView(it) },
                modifier = Modifier.fillMaxSize(),
                update = {
                    it.player = player
                    it.useController = !stream.isGif
                    it.keepScreenOn = active
                    it.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                },
                onRelease = { it.player = null },
            )
        }
    }
}
