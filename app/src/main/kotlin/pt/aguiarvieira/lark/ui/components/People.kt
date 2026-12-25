package pt.aguiarvieira.lark.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.api.Author
import pt.aguiarvieira.lark.data.api.Verified
import pt.aguiarvieira.lark.data.api.media
import pt.aguiarvieira.lark.links.Route
import pt.aguiarvieira.lark.ui.LocalNavigator
import pt.aguiarvieira.lark.ui.LocalSession
import pt.aguiarvieira.lark.ui.theme.groupColors

@Composable
fun Avatar(
    author: Author,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    shape: Shape = if (author.verified == Verified.BUSINESS) MaterialTheme.shapes.medium else CircleShape,
    onClick: (() -> Unit)? = null,
) {
    AsyncImage(
        model = LocalSession.current.instance.media(author.avatar),
        contentDescription = if (onClick != null) author.name else null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    )
}

/** Someone's name, along with their badges. */
@Composable
fun NameText(author: Author, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.titleMedium) {
    Row(modifier, Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        Text(
            author.name.ifEmpty { author.username },
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        VerifiedBadge(author.verified)
        if (author.protected) {
            Icon(
                Icons.Rounded.Lock,
                contentDescription = stringResource(R.string.protected_account),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun VerifiedBadge(verified: Verified) {
    val (description, color) = when (verified) {
        Verified.NONE -> return
        Verified.BLUE -> R.string.verified_blue to MaterialTheme.colorScheme.primary
        Verified.BUSINESS -> R.string.verified_business to Color(0xFFC79A00)
        Verified.GOVERNMENT -> R.string.verified_government to MaterialTheme.colorScheme.outline
    }
    Icon(Icons.Rounded.Verified, stringResource(description), Modifier.size(16.dp), tint = color)
}

@Composable
fun UserItem(
    user: Author,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val navigator = LocalNavigator.current
    SegmentedListItem(
        onClick = { navigator.open(Route.Profile(user.username)) },
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = groupColors(),
        modifier = modifier,
        leadingContent = { Avatar(user) },
        trailingContent = trailing,
        supportingContent = {
            val handle = "@${user.username}"
            Text(
                if (supporting.isNullOrBlank()) handle else "$handle\n$supporting",
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        },
    ) {
        NameText(user)
    }
}
