package pt.aguiarvieira.lark.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.api.Card
import pt.aguiarvieira.lark.data.api.Poll
import pt.aguiarvieira.lark.data.api.Tweet
import pt.aguiarvieira.lark.data.api.TweetStats
import pt.aguiarvieira.lark.data.api.TweetThread
import pt.aguiarvieira.lark.data.api.media
import pt.aguiarvieira.lark.links.Route
import pt.aguiarvieira.lark.ui.LocalBookmarks
import pt.aguiarvieira.lark.ui.LocalNavigator
import pt.aguiarvieira.lark.ui.LocalSession
import pt.aguiarvieira.lark.ui.Navigator
import pt.aguiarvieira.lark.ui.shareText
import pt.aguiarvieira.lark.ui.theme.segmentShape

/** Tweets that belong together, connected visually. */
@Composable
fun ThreadCard(thread: TweetThread, modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    Column(modifier, Arrangement.spacedBy(2.dp)) {
        thread.tweets.forEachIndexed { index, tweet ->
            TweetCard(tweet, segmentShape(index, thread.tweets.size))
        }
        if (thread.hasMore) {
            TextButton(onClick = { thread.tweets.lastOrNull()?.let { navigator.open(Route.Tweet(it.id)) } }) {
                Text(stringResource(R.string.show_more_replies))
            }
        }
    }
}

/** @param focused whether the screen is about this tweet, which shows more of it */
@Composable
fun TweetCard(tweet: Tweet, shape: Shape, modifier: Modifier = Modifier, focused: Boolean = false) {
    val navigator = LocalNavigator.current
    val color = MaterialTheme.colorScheme.run { if (focused) surfaceContainerHigh else surfaceContainerLow }
    val content = @Composable {
        // the buttons at the end have a margin of their own
        val endsInButtons = tweet.available && (focused || !tweet.hasThread)
        Column(
            Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = if (endsInButtons) 4.dp else 16.dp),
            Arrangement.spacedBy(10.dp),
        ) {
            if (tweet.available) TweetContent(tweet, focused) else UnavailableTweet(tweet)
        }
    }
    if (focused || !tweet.available) {
        Surface(modifier.fillMaxWidth(), shape, color, content = content)
    } else {
        Surface({ navigator.open(Route.Tweet(tweet.id)) }, modifier.fillMaxWidth(), shape = shape, color = color) {
            content()
        }
    }
}

@Composable
private fun UnavailableTweet(tweet: Tweet) {
    Text(
        tweet.unavailableReason?.ifBlank { null } ?: stringResource(R.string.tweet_unavailable),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Tighter than the default, so that long tweets and their empty lines fit on the screen. */
private val TweetTextStyle = TextStyle(lineHeight = 21.sp, letterSpacing = 0.sp)

@Composable
private fun TweetContent(tweet: Tweet, focused: Boolean) {
    val typography = MaterialTheme.typography
    tweet.retweetedBy?.let {
        ContextLine(Icons.Rounded.Repeat, stringResource(R.string.retweeted_by, it.name))
    }
    if (tweet.pinned) ContextLine(Icons.Rounded.PushPin, stringResource(R.string.pinned))

    TweetHeader(tweet, showTime = !focused)
    if (tweet.replyTo.isNotEmpty()) {
        MutedText(stringResource(R.string.replying_to, tweet.replyTo.joinToString(" ") { "@$it" }))
    }
    if (tweet.text.isNotEmpty()) {
        RichText(tweet.text, style = typography.bodyLarge.merge(TweetTextStyle))
    }
    MediaGrid(tweet.media)
    tweet.poll?.let { PollView(it) }
    tweet.article?.let { article ->
        LinkPreview(
            icon = Icons.AutoMirrored.Rounded.Article,
            label = stringResource(R.string.article),
            title = article.title,
            description = article.preview,
            image = article.cover,
            route = { it.open(Route.Article(article.id)) },
        )
    }
    tweet.card?.let { CardView(it) }
    tweet.quote?.let { QuoteCard(it) }
    if (tweet.communityNote.isNotEmpty()) CommunityNote(tweet)
    if (focused) TweetDetails(tweet)
    TweetActions(tweet)
    if (tweet.hasThread && !focused) {
        Text(
            stringResource(R.string.show_thread),
            style = typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun MutedText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun ContextLine(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TweetHeader(tweet: Tweet, showTime: Boolean) {
    val navigator = LocalNavigator.current
    val author = tweet.author ?: return
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(author, onClick = { navigator.open(Route.Profile(author.username)) })
        Column(Modifier.weight(1f)) {
            NameText(author)
            MutedText("@${author.username}")
        }
        if (showTime) tweet.createdAt?.let { MutedText(formatRelative(it)) }
    }
}

/** The details that would be clutter in a timeline. */
@Composable
private fun TweetDetails(tweet: Tweet) {
    val navigator = LocalNavigator.current
    val details = listOfNotNull(
        tweet.createdAt?.let(::formatDateTime),
        tweet.location?.ifBlank { null },
        stringResource(R.string.made_with_ai).takeIf { tweet.isAI },
        stringResource(R.string.ad).takeIf { tweet.isAd },
    )
    MutedText(details.joinToString(" · "))
    if (tweet.mediaTags.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tweet.mediaTags.forEach { person ->
                TextButton(onClick = { navigator.open(Route.Profile(person.username)) }) {
                    Text("@${person.username}")
                }
            }
        }
    }
    if (tweet.editIds.size > 1) {
        TextButton(onClick = { navigator.open(Route.History(tweet.id)) }) {
            Text(stringResource(R.string.edit_history))
        }
    }
}

@Composable
private fun TweetActions(tweet: Tweet) {
    val context = LocalContext.current
    val bookmarks = LocalBookmarks.current
    val bookmarked = tweet in bookmarks
    val link = tweet.urlOn(LocalSession.current.instance)
    // lines up the last icon, rather than its button, with the content above
    Row(Modifier.offset(x = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        StatsRow(tweet.stats, Modifier.weight(1f).offset(x = (-12).dp))
        IconToggleButton(
            checked = bookmarked,
            onCheckedChange = { bookmarks.toggle(tweet) },
            shapes = IconButtonDefaults.toggleableShapes(),
        ) {
            Icon(
                if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                contentDescription = stringResource(R.string.bookmark),
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(onClick = { context.shareText(link) }, shapes = IconButtonDefaults.shapes()) {
            Icon(
                Icons.Rounded.Share,
                contentDescription = stringResource(R.string.share),
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun StatsRow(stats: TweetStats, modifier: Modifier = Modifier) {
    FlowRow(modifier, Arrangement.spacedBy(14.dp)) {
        Stat(Icons.Rounded.ChatBubbleOutline, stats.replies, R.string.stat_replies)
        Stat(Icons.Rounded.Repeat, stats.retweets, R.string.stat_retweets)
        Stat(Icons.Rounded.FavoriteBorder, stats.likes, R.string.stat_likes)
        if (stats.views > 0) Stat(Icons.Rounded.BarChart, stats.views, R.string.stat_views)
    }
}

@Composable
private fun Stat(icon: ImageVector, count: Long, label: Int) {
    val number = formatCount(count)
    val description = stringResource(label, number)
    Row(
        Modifier.clearAndSetSemantics { contentDescription = description },
        Arrangement.spacedBy(4.dp),
        Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            number,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PollView(poll: Poll) {
    val total = poll.options.sumOf { it.votes }.coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        poll.options.forEachIndexed { index, option ->
            val share = option.votes.toFloat() / total
            val colors = MaterialTheme.colorScheme
            val leads = index == poll.leader
            val bar = if (leads) colors.primaryContainer else colors.surfaceContainerHighest
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(colors.surfaceContainer)
                    .drawBehind { drawRect(bar, size = Size(size.width * share, size.height)) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                Arrangement.spacedBy(12.dp),
            ) {
                val typography = MaterialTheme.typography
                val style = if (leads) typography.bodyMediumEmphasized else typography.bodyMedium
                Text(option.label, Modifier.weight(1f), style = style)
                Text("${(share * 100).toInt()}%", style = style)
            }
        }
        val votes = pluralStringResource(
            R.plurals.poll_votes,
            poll.votes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            formatCount(poll.votes),
        )
        MutedText(listOf(votes, poll.status).filter(String::isNotBlank).joinToString(" · "))
    }
}

@Composable
private fun CardView(card: Card) {
    val video = card.video
    if (video != null) MediaGrid(listOf(video))
    if (card.title.isBlank() && card.url == null) return
    LinkPreview(
        icon = null,
        label = card.domain,
        title = card.title,
        description = card.description,
        image = card.image.takeIf { video == null },
        route = { navigator -> card.url?.let(navigator::openUrl) },
    )
}

@Composable
private fun LinkPreview(
    icon: ImageVector?,
    label: String?,
    title: String,
    description: String?,
    image: String?,
    route: (Navigator) -> Unit,
) {
    val navigator = LocalNavigator.current
    Surface(
        onClick = { route(navigator) },
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column {
            if (image != null) {
                AsyncImage(
                    model = LocalSession.current.instance.media(image),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(PreviewRatio),
                )
            }
            Column(Modifier.padding(12.dp), Arrangement.spacedBy(2.dp)) {
                when {
                    icon != null && label != null -> ContextLine(icon, label)
                    label != null -> MutedText(label)
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!description.isNullOrBlank()) {
                    Text(
                        description,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private const val PreviewRatio = 1.91f
private const val QuoteLines = 8

@Composable
private fun QuoteCard(tweet: Tweet) {
    val navigator = LocalNavigator.current
    Surface(
        onClick = { navigator.open(Route.Tweet(tweet.id)) },
        modifier = Modifier.fillMaxWidth(),
        enabled = tweet.available,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(12.dp), Arrangement.spacedBy(8.dp)) {
            if (!tweet.available) {
                UnavailableTweet(tweet)
                return@Column
            }
            tweet.author?.let { author ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(author, size = 24.dp)
                    NameText(author, Modifier.weight(1f), MaterialTheme.typography.titleSmall)
                    tweet.createdAt?.let { MutedText(formatRelative(it)) }
                }
            }
            if (tweet.text.isNotEmpty()) {
                RichText(tweet.text, style = MaterialTheme.typography.bodyMedium, maxLines = QuoteLines)
            }
            MediaGrid(tweet.media)
        }
    }
}

@Composable
private fun CommunityNote(tweet: Tweet) {
    Surface(
        Modifier.fillMaxWidth(),
        MaterialTheme.shapes.large,
        MaterialTheme.colorScheme.tertiaryContainer,
    ) {
        Column(Modifier.padding(12.dp), Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Groups, null, Modifier.size(20.dp))
                Text(stringResource(R.string.community_note), style = MaterialTheme.typography.titleSmallEmphasized)
            }
            RichText(tweet.communityNote, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
