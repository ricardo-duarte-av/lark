package pt.aguiarvieira.lark.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.api.Community
import pt.aguiarvieira.lark.data.api.TweetThread
import pt.aguiarvieira.lark.data.api.media
import pt.aguiarvieira.lark.data.cursorSource
import pt.aguiarvieira.lark.links.Route
import pt.aguiarvieira.lark.links.UsersKind
import pt.aguiarvieira.lark.ui.LocalContainer
import pt.aguiarvieira.lark.ui.LocalNavigator
import pt.aguiarvieira.lark.ui.LocalSession
import pt.aguiarvieira.lark.ui.components.ConnectedButtons
import pt.aguiarvieira.lark.ui.components.LarkScaffold
import pt.aguiarvieira.lark.ui.components.PagedList
import pt.aguiarvieira.lark.ui.components.ThreadCard
import pt.aguiarvieira.lark.ui.components.formatCount
import pt.aguiarvieira.lark.ui.rememberFeed
import pt.aguiarvieira.lark.ui.rememberItem
import pt.aguiarvieira.lark.ui.valueOrNull

private enum class CommunityTab(val label: Int) {
    TOP(R.string.search_top),
    LATEST(R.string.search_latest),
    MEDIA(R.string.search_media),
}

@Composable
fun CommunityScreen(id: String) {
    val api = LocalContainer.current.api
    val state by rememberItem("community") { api.community(id) }.state.collectAsStateWithLifecycle()
    val community = state.valueOrNull
    var tab by rememberSaveable { mutableStateOf(CommunityTab.TOP) }
    // the lambda outlives this composition, so it needs its own copy of the tab
    val current = tab
    val feed = rememberFeed("tweets:$current", TweetThread::key) {
        cursorSource(
            fetch = { cursor ->
                when (current) {
                    CommunityTab.MEDIA -> api.communityMedia(id, cursor)
                    else -> api.communityTimeline(id, current == CommunityTab.LATEST, cursor)
                }
            },
            cursor = { it.cursor },
            items = { it.threads },
        )
    }

    LarkScaffold(title = community?.name.orEmpty(), subtitle = community?.category) { padding ->
        PagedList(feed, padding, header = {
            if (community != null) item("header") { CommunityHeader(community) }
            item("tabs") {
                ConnectedButtons(CommunityTab.entries, tab, { tab = it }) { stringResource(it.label) }
            }
        }) { _, _, thread -> ThreadCard(thread) }
    }
}

@Composable
private fun CommunityHeader(community: Community) {
    val navigator = LocalNavigator.current
    var showRules by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 4.dp), Arrangement.spacedBy(8.dp)) {
        if (community.banner != null) {
            AsyncImage(
                model = LocalSession.current.instance.media(community.banner),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(2.5f).clip(MaterialTheme.shapes.extraLarge),
            )
        }
        community.description?.ifBlank { null }?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        TextButton(onClick = { navigator.open(Route.Users(UsersKind.COMMUNITY_MEMBERS, community.id)) }) {
            Text(stringResource(R.string.members_count, formatCount(community.members)))
        }
        if (community.rules.isNotEmpty()) {
            TextButton(onClick = { showRules = !showRules }) { Text(stringResource(R.string.community_rules)) }
        }
        if (showRules) {
            community.rules.forEachIndexed { index, rule ->
                Text("${index + 1}. ${rule.name}", style = MaterialTheme.typography.titleSmallEmphasized)
                rule.description?.ifBlank { null }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}
