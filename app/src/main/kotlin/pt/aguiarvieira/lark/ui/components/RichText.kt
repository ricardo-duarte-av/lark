package pt.aguiarvieira.lark.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import pt.aguiarvieira.lark.data.api.Segment
import pt.aguiarvieira.lark.data.api.SegmentType
import pt.aguiarvieira.lark.links.Route
import pt.aguiarvieira.lark.links.SearchKind
import pt.aguiarvieira.lark.ui.LocalNavigator
import pt.aguiarvieira.lark.ui.Navigator

/** Text with links to people, hashtags and websites. */
@Composable
fun RichText(
    segments: List<Segment>,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    maxLines: Int = Int.MAX_VALUE,
) {
    val navigator = LocalNavigator.current
    val linkColor = MaterialTheme.colorScheme.primary
    val text = remember(segments, navigator, linkColor) { richText(segments, navigator, linkColor) }
    Text(text, modifier, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

private fun richText(segments: List<Segment>, navigator: Navigator, linkColor: Color): AnnotatedString =
    buildAnnotatedString {
        val styles = TextLinkStyles(SpanStyle(color = linkColor))
        segments.forEach { segment ->
            val action = segment.action(navigator)
            if (action == null) {
                append(segment.text)
            } else {
                withLink(LinkAnnotation.Clickable(segment.text, styles) { action() }) { append(segment.text) }
            }
        }
    }

private fun Segment.action(navigator: Navigator): (() -> Unit)? = when (type) {
    SegmentType.TEXT -> null
    SegmentType.MENTION -> username?.let { { navigator.open(Route.Profile(it)) } }
    // the text includes the symbol, which matters to the search
    SegmentType.HASHTAG, SegmentType.CASHTAG -> ({ navigator.open(Route.Search(text, SearchKind.LATEST)) })
    SegmentType.LINK -> url?.let { { navigator.openUrl(it) } }
}
