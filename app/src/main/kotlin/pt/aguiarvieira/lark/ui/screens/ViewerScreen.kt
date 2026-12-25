package pt.aguiarvieira.lark.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.api.LarkJson
import pt.aguiarvieira.lark.data.api.Media
import pt.aguiarvieira.lark.data.api.MediaType
import pt.aguiarvieira.lark.data.api.media
import pt.aguiarvieira.lark.links.Route
import pt.aguiarvieira.lark.ui.LocalContainer
import pt.aguiarvieira.lark.ui.LocalNavigator
import pt.aguiarvieira.lark.ui.LocalSession
import pt.aguiarvieira.lark.ui.components.ActionButton
import pt.aguiarvieira.lark.ui.components.MessageState
import pt.aguiarvieira.lark.ui.components.Stream
import pt.aguiarvieira.lark.ui.components.VideoPlayer
import pt.aguiarvieira.lark.ui.download
import pt.aguiarvieira.lark.ui.shareText

@Composable
fun ViewerScreen(route: Route.Viewer) {
    val media = remember(route) { LarkJson.decodeFromString<List<Media>>(route.media) }
    val pager = rememberPagerState(route.index.coerceIn(media.indices)) { media.size }
    var showControls by remember { mutableStateOf(true) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { it }) { page ->
            MediaPage(media[page], active = page == pager.settledPage, onTap = { showControls = !showControls })
        }
        if (showControls) {
            // above the controls of the video player
            val bottom = if (media[pager.currentPage].type == MediaType.VIDEO) 72.dp else 16.dp
            ViewerToolbar(
                media[pager.currentPage],
                position = if (media.size > 1) pager.currentPage + 1 to media.size else null,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = bottom),
            )
        }
    }
}

@Composable
private fun MediaPage(media: Media, active: Boolean, onTap: () -> Unit) {
    val stream = media.stream()
    when {
        media.type == MediaType.PHOTO -> ZoomableAsyncImage(
            model = LocalSession.current.instance.media(media.original ?: media.url),
            contentDescription = media.alt?.ifBlank { null } ?: stringResource(R.string.media_photo),
            modifier = Modifier.fillMaxSize(),
            onClick = { onTap() },
        )
        stream != null && media.available ->
            VideoPlayer(stream, active, Modifier.fillMaxSize().safeDrawingPadding())
        else -> MessageState(
            Icons.Rounded.VideocamOff,
            stringResource(R.string.media_unavailable),
            Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun Media.stream(): Stream? {
    val instance = LocalSession.current.instance
    return when {
        type == MediaType.GIF -> instance.media(url)?.let { Stream(it, isHls = false, isGif = true) }
        // nitter can't serve parts of an mp4, so seeking only works well with HLS
        hls != null -> instance.media(hls)?.let { Stream(it, isHls = true) }
        else -> instance.media(downloadPath)?.let { Stream(it, isHls = false) }
    }
}

@Composable
private fun ViewerToolbar(media: Media, position: Pair<Int, Int>?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val instance = LocalSession.current.instance
    val gate = LocalContainer.current.authGate
    val file = media.downloadPath?.let(instance::resolve)

    HorizontalFloatingToolbar(expanded = true, modifier = modifier) {
        ActionButton(Icons.Rounded.Close, stringResource(R.string.close), navigator::back)
        if (position != null) {
            Text(
                stringResource(R.string.media_position, position.first, position.second),
                Modifier.align(Alignment.CenterVertically).padding(horizontal = 8.dp),
            )
        }
        if (file != null) {
            ActionButton(Icons.Rounded.Download, stringResource(R.string.download), {
                val extension = if (media.type == MediaType.PHOTO) "jpg" else "mp4"
                context.download(file, instance, gate.credentials(instance), extension)
            })
            ActionButton(Icons.Rounded.Share, stringResource(R.string.share), { context.shareText(file.toString()) })
        }
    }
}
