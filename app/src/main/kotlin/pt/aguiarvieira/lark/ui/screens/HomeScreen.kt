package pt.aguiarvieira.lark.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.MergedFeed
import pt.aguiarvieira.lark.data.PageSource
import pt.aguiarvieira.lark.data.api.TweetThread
import pt.aguiarvieira.lark.links.Route
import pt.aguiarvieira.lark.links.SearchKind
import pt.aguiarvieira.lark.ui.LocalContainer
import pt.aguiarvieira.lark.ui.LocalNavigator
import pt.aguiarvieira.lark.ui.components.LarkScaffold
import pt.aguiarvieira.lark.ui.components.MessageState
import pt.aguiarvieira.lark.ui.components.PagedList
import pt.aguiarvieira.lark.ui.components.ThreadCard
import pt.aguiarvieira.lark.ui.rememberFeed

@Composable
fun HomeScreen() {
    val container = LocalContainer.current
    val navigator = LocalNavigator.current
    val library by container.library.collectAsStateWithLifecycle()
    val settings by container.settings.collectAsStateWithLifecycle()
    val follows = library?.follows.orEmpty().map { it.username }

    LarkScaffold(
        title = stringResource(R.string.app_name),
        topLevel = true,
        subtitle = if (follows.isEmpty()) {
            null
        } else {
            pluralStringResource(R.plurals.home_following, follows.size, follows.size)
        },
    ) { padding ->
        if (follows.isEmpty()) {
            MessageState(
                icon = Icons.Rounded.PersonAdd,
                title = stringResource(R.string.home_empty_title),
                text = stringResource(R.string.home_empty_text),
                action = stringResource(R.string.home_find_people),
                onAction = { navigator.open(Route.Search(kind = SearchKind.USERS)) },
                modifier = Modifier.fillMaxSize().padding(padding),
            )
        } else {
            val hideRetweets = settings?.hideRetweets == true
            val feed = rememberFeed("home", TweetThread::key, version = follows.toSet() to hideRetweets) {
                // read again on each refresh, unlike the variables above
                val users = container.library.value?.follows.orEmpty().map { it.username }
                val withoutRetweets = container.settings.value?.hideRetweets == true
                homeSource(MergedFeed(users, container.api::timeline), withoutRetweets)
            }
            PagedList(feed, padding, emptyText = stringResource(R.string.home_no_tweets)) { _, _, thread ->
                ThreadCard(thread)
            }
        }
    }
}

private fun homeSource(feed: MergedFeed, withoutRetweets: Boolean): PageSource<TweetThread> =
    if (!withoutRetweets) {
        feed
    } else {
        PageSource {
            val page = feed.next()
            page.copy(items = page.items.filterNot { thread -> thread.tweets.any { it.retweetedBy != null } })
        }
    }
