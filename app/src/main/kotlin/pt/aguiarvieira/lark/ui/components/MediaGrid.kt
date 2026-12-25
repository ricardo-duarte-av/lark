package pt.aguiarvieira.lark.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.api.LarkJson
import pt.aguiarvieira.lark.data.api.Media
import pt.aguiarvieira.lark.data.api.MediaType
import pt.aguiarvieira.lark.data.api.media
import pt.aguiarvieira.lark.links.Route
import pt.aguiarvieira.lark.ui.LocalNavigator
import pt.aguiarvieira.lark.ui.LocalSession

private const val DefaultRatio = 16f / 9
private const val MinRatio = 0.75f
private const val MaxRatio = 2.2f

fun viewerRoute(media: List<Media>, index: Int) = Route.Viewer(LarkJson.encodeToString(media), index)

/** The attachments of a tweet. They're cropped to fit, and open in full. */
@Composable
fun MediaGrid(media: List<Media>, modifier: Modifier = Modifier) {
    if (media.isEmpty()) return
    val navigator = LocalNavigator.current
    val open = { index: Int -> navigator.open(viewerRoute(media, index)) }
    val gap = Arrangement.spacedBy(2.dp)
    val ratio = if (media.size == 1) {
        (media[0].aspectRatio ?: DefaultRatio).coerceIn(MinRatio, MaxRatio)
    } else {
        DefaultRatio
    }

    // Two columns, of which the second one gets more if the number is odd
    val columns = media.withIndex().toList().let { if (it.size == 1) listOf(it) else it.chunkedColumns() }
    Row(
        modifier.fillMaxWidth().aspectRatio(ratio).clip(MaterialTheme.shapes.large),
        horizontalArrangement = gap,
    ) {
        columns.forEach { column ->
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = gap) {
                column.forEach { (index, item) ->
                    MediaThumbnail(item, { open(index) }, Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
    }
}

private fun <T> List<T>.chunkedColumns(): List<List<T>> {
    if (size <= 3) return listOf(take(1), drop(1))
    // reading order: the first row is 1 and 2
    return listOf(filterIndexed { i, _ -> i % 2 == 0 }, filterIndexed { i, _ -> i % 2 == 1 })
}

@Composable
private fun MediaThumbnail(media: Media, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = media.alt?.ifBlank { null } ?: stringResource(
        when (media.type) {
            MediaType.PHOTO -> R.string.media_photo
            MediaType.VIDEO -> R.string.media_video
            MediaType.GIF -> R.string.media_gif
        },
    )
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest).clickable(onClick = onClick)) {
        AsyncImage(
            model = LocalSession.current.instance.media(media.thumbnail ?: media.url),
            contentDescription = description,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (media.type != MediaType.PHOTO) PlayBadge(Modifier.align(Alignment.Center))
        val label = when (media.type) {
            MediaType.PHOTO -> null
            MediaType.GIF -> stringResource(R.string.media_gif)
            MediaType.VIDEO -> media.durationMs?.takeIf { it > 0 }?.let(::formatDuration)
        }
        if (label != null) MediaLabel(label, Modifier.align(Alignment.BottomStart).padding(8.dp))
    }
}

@Composable
private fun PlayBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(56.dp),
        shape = MaterialShapes.Cookie9Sided.toShape(),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(32.dp))
        }
    }
}

@Composable
private fun MediaLabel(text: String, modifier: Modifier = Modifier) {
    Surface(modifier, MaterialTheme.shapes.small, Color.Black.copy(alpha = 0.7f), Color.White) {
        Text(text, Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelMedium)
    }
}
