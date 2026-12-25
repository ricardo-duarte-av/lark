package pt.aguiarvieira.lark.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.api.Article
import pt.aguiarvieira.lark.data.api.ArticleBlock
import pt.aguiarvieira.lark.data.api.ArticleSpan
import pt.aguiarvieira.lark.data.api.BlockType
import pt.aguiarvieira.lark.data.api.media
import pt.aguiarvieira.lark.links.Route
import pt.aguiarvieira.lark.ui.Loaded
import pt.aguiarvieira.lark.ui.LocalContainer
import pt.aguiarvieira.lark.ui.LocalNavigator
import pt.aguiarvieira.lark.ui.LocalSession
import pt.aguiarvieira.lark.ui.components.Avatar
import pt.aguiarvieira.lark.ui.components.ErrorState
import pt.aguiarvieira.lark.ui.components.LarkScaffold
import pt.aguiarvieira.lark.ui.components.LoadingState
import pt.aguiarvieira.lark.ui.components.MediaGrid
import pt.aguiarvieira.lark.ui.components.NameText
import pt.aguiarvieira.lark.ui.components.StatsRow
import pt.aguiarvieira.lark.ui.components.TweetCard
import pt.aguiarvieira.lark.ui.components.formatDate
import pt.aguiarvieira.lark.ui.components.withMargins
import pt.aguiarvieira.lark.ui.rememberItem
import pt.aguiarvieira.lark.ui.theme.segmentShape

@Composable
fun ArticleScreen(id: String) {
    val api = LocalContainer.current.api
    val model = rememberItem("article") { api.article(id) }
    val state by model.state.collectAsStateWithLifecycle()
    LarkScaffold(title = stringResource(R.string.article)) { padding ->
        when (val current = state) {
            is Loaded.Loading -> LoadingState(Modifier.fillMaxSize().padding(padding))
            is Loaded.Failed -> ErrorState(current.error, model::reload, Modifier.fillMaxSize().padding(padding))
            is Loaded.Success -> {
                val article = current.value
                val numbers = remember(article) { itemNumbers(article.blocks) }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = padding.withMargins(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item { ArticleHeader(article) }
                    itemsIndexed(article.blocks) { index, block -> Block(block, numbers[index]) }
                }
            }
        }
    }
}

/** The position of each item of a numbered list. Lists end where something else begins. */
fun itemNumbers(blocks: List<ArticleBlock>): List<Int> {
    var number = 0
    return blocks.map { block ->
        number = if (block.type == BlockType.ORDERED_ITEM) number + 1 else 0
        number
    }
}

@Composable
private fun ArticleHeader(article: Article) {
    val navigator = LocalNavigator.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (article.cover != null) {
            AsyncImage(
                model = LocalSession.current.instance.media(article.cover),
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge),
            )
        }
        Text(article.title, style = MaterialTheme.typography.headlineLargeEmphasized)
        article.author?.let { author ->
            Row(
                Modifier.fillMaxWidth().clickable { navigator.open(Route.Profile(author.username)) },
                Arrangement.spacedBy(12.dp),
                Alignment.CenterVertically,
            ) {
                Avatar(author)
                Column {
                    NameText(author)
                    article.createdAt?.let { Text(formatDate(it), style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
        StatsRow(article.stats)
        HorizontalDivider()
    }
}

@Composable
private fun Block(block: ArticleBlock, number: Int) {
    val typography = MaterialTheme.typography
    when (block.type) {
        BlockType.PARAGRAPH -> Spans(block.spans, typography.bodyLarge)
        BlockType.HEADING1 -> Spans(block.spans, typography.headlineMediumEmphasized)
        BlockType.HEADING2 -> Spans(block.spans, typography.headlineSmallEmphasized)
        BlockType.HEADING3 -> Spans(block.spans, typography.titleLargeEmphasized)
        BlockType.ORDERED_ITEM -> ListBlock("$number.", block.spans)
        BlockType.UNORDERED_ITEM -> ListBlock("•", block.spans)
        BlockType.QUOTE -> Surface(
            Modifier.fillMaxWidth(),
            MaterialTheme.shapes.large,
            MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Spans(block.spans, typography.bodyLarge.copy(fontStyle = FontStyle.Italic), Modifier.padding(16.dp))
        }
        BlockType.CODE -> Spans(
            block.spans,
            typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .horizontalScroll(rememberScrollState())
                .padding(16.dp),
        )
        BlockType.MEDIA -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MediaGrid(block.media)
            block.caption?.ifBlank { null }?.let { Text(it, style = typography.bodySmall) }
        }
        BlockType.TWEET -> block.tweet?.let { TweetCard(it, segmentShape(0, 1)) }
        BlockType.DIVIDER -> HorizontalDivider()
    }
}

@Composable
private fun ListBlock(marker: String, spans: List<ArticleSpan>) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(marker, style = MaterialTheme.typography.bodyLarge)
        Spans(spans, MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Spans(spans: List<ArticleSpan>, style: TextStyle, modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    val linkColor = MaterialTheme.colorScheme.primary
    val text = remember(spans, navigator, linkColor) { spansText(spans, linkColor, navigator::openUrl) }
    Text(text, modifier, style = style)
}

private fun spansText(spans: List<ArticleSpan>, linkColor: Color, onOpen: (String) -> Unit): AnnotatedString =
    buildAnnotatedString {
        spans.forEach { span ->
            withStyle(span.style()) {
                val url = span.url
                if (url == null) {
                    append(span.text)
                } else {
                    val link = LinkAnnotation.Clickable(url, TextLinkStyles(SpanStyle(linkColor))) { onOpen(url) }
                    withLink(link) { append(span.text) }
                }
            }
        }
    }

private fun ArticleSpan.style() = SpanStyle(
    fontWeight = if (bold) FontWeight.Bold else null,
    fontStyle = if (italic) FontStyle.Italic else null,
    fontFamily = if (code) FontFamily.Monospace else null,
    textDecoration = TextDecoration.combine(
        listOfNotNull(
            TextDecoration.LineThrough.takeIf { strikethrough },
            TextDecoration.Underline.takeIf { underline },
        ),
    ),
)
