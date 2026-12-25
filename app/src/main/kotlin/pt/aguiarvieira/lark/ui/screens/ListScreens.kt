package pt.aguiarvieira.lark.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.PageSource
import pt.aguiarvieira.lark.data.api.LarkApi
import pt.aguiarvieira.lark.data.api.TweetThread
import pt.aguiarvieira.lark.data.api.TwitterList
import pt.aguiarvieira.lark.data.api.User
import pt.aguiarvieira.lark.data.api.UserPage
import pt.aguiarvieira.lark.data.api.plainText
import pt.aguiarvieira.lark.data.cursorSource
import pt.aguiarvieira.lark.links.Route
import pt.aguiarvieira.lark.links.UsersKind
import pt.aguiarvieira.lark.ui.Loaded
import pt.aguiarvieira.lark.ui.LocalContainer
import pt.aguiarvieira.lark.ui.LocalNavigator
import pt.aguiarvieira.lark.ui.components.ErrorState
import pt.aguiarvieira.lark.ui.components.LarkScaffold
import pt.aguiarvieira.lark.ui.components.LoadingState
import pt.aguiarvieira.lark.ui.components.PagedList
import pt.aguiarvieira.lark.ui.components.ThreadCard
import pt.aguiarvieira.lark.ui.components.UserItem
import pt.aguiarvieira.lark.ui.components.formatCount
import pt.aguiarvieira.lark.ui.rememberFeed
import pt.aguiarvieira.lark.ui.rememberItem
import pt.aguiarvieira.lark.ui.theme.groupColors
import pt.aguiarvieira.lark.ui.valueOrNull

@Composable
fun ListItem(list: TwitterList, index: Int, count: Int, modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    SegmentedListItem(
        onClick = { navigator.open(Route.TwitterList(list.id)) },
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = groupColors(),
        modifier = modifier,
        leadingContent = { Icon(Icons.AutoMirrored.Rounded.ViewList, contentDescription = null) },
        supportingContent = {
            val members = stringResource(R.string.members_count, formatCount(list.members))
            Text(listOfNotNull(byLine(list), members).joinToString(" · "))
        },
    ) {
        Text(list.name)
    }
}

@Composable
private fun byLine(list: TwitterList): String? =
    list.ownerUsername.ifEmpty { null }?.let { stringResource(R.string.list_by, it) }

/** Lists have an id, but some links only have their name. */
@Composable
fun ListBySlugScreen(route: Route.ListBySlug) {
    val api = LocalContainer.current.api
    val model = rememberItem("slug") { api.listBySlug(route.owner, route.slug) }
    val state by model.state.collectAsStateWithLifecycle()
    when (val current = state) {
        is Loaded.Success -> ListScreen(current.value.id)
        else -> LarkScaffold(title = route.slug, subtitle = "@${route.owner}") { padding ->
            val modifier = Modifier.fillMaxSize().padding(padding)
            if (current is Loaded.Failed) ErrorState(current.error, model::reload, modifier) else LoadingState(modifier)
        }
    }
}

@Composable
fun ListScreen(id: String) {
    val container = LocalContainer.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val library by container.library.collectAsStateWithLifecycle()
    val state by rememberItem("list") { container.api.list(id) }.state.collectAsStateWithLifecycle()
    val list = state.valueOrNull
    val saved = library?.hasList(id) == true
    val feed = rememberFeed("tweets", TweetThread::key) {
        cursorSource({ container.api.listTimeline(id, it) }, { it.cursor }, { it.threads })
    }

    LarkScaffold(
        title = list?.name.orEmpty(),
        subtitle = list?.let { byLine(it) },
        actions = {
            if (list != null) {
                IconToggleButton(
                    checked = saved,
                    onCheckedChange = { scope.launch { container.libraryStore.toggleList(list) } },
                    shapes = IconButtonDefaults.toggleableShapes(),
                ) {
                    Icon(
                        if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = stringResource(R.string.save_list),
                    )
                }
            }
        },
    ) { padding ->
        PagedList(feed, padding, header = {
            if (list != null) {
                item("header") {
                    Column(Modifier.padding(horizontal = 4.dp), Arrangement.spacedBy(4.dp)) {
                        list.description?.ifBlank { null }?.let {
                            Text(it, style = MaterialTheme.typography.bodyLarge)
                        }
                        TextButton(onClick = { navigator.open(Route.Users(UsersKind.LIST_MEMBERS, id)) }) {
                            Text(stringResource(R.string.members_count, formatCount(list.members)))
                        }
                    }
                }
            }
        }) { _, _, thread -> ThreadCard(thread) }
    }
}

@Composable
fun UsersScreen(route: Route.Users) {
    val api = LocalContainer.current.api
    val feed = rememberFeed("users", User::id) { usersSource { fetchUsers(api, route, it) } }
    LarkScaffold(
        title = stringResource(
            when (route.kind) {
                UsersKind.FOLLOWERS -> R.string.users_followers
                UsersKind.FOLLOWING -> R.string.users_following
                UsersKind.LIST_MEMBERS, UsersKind.COMMUNITY_MEMBERS -> R.string.users_members
            },
        ),
        subtitle = when (route.kind) {
            UsersKind.FOLLOWERS, UsersKind.FOLLOWING -> "@${route.id}"
            UsersKind.LIST_MEMBERS, UsersKind.COMMUNITY_MEMBERS -> null
        },
    ) { padding ->
        PagedList(feed, padding, spacing = ListItemDefaults.SegmentedGap) { index, count, user ->
            UserItem(user.toAuthor(), index, count, supporting = user.bio.plainText())
        }
    }
}

private fun usersSource(fetch: suspend (String?) -> UserPage): PageSource<User> =
    cursorSource(fetch, UserPage::cursor, UserPage::users)

private suspend fun fetchUsers(
    api: LarkApi,
    route: Route.Users,
    cursor: String?,
): UserPage = when (route.kind) {
    UsersKind.FOLLOWERS -> api.followers(route.id, cursor)
    UsersKind.FOLLOWING -> api.following(route.id, cursor)
    UsersKind.LIST_MEMBERS -> api.listMembers(route.id, cursor)
    UsersKind.COMMUNITY_MEMBERS -> api.communityMembers(route.id, cursor)
}
