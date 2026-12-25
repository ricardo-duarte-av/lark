package pt.aguiarvieira.lark.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.api.LarkApi
import pt.aguiarvieira.lark.data.api.TweetSearch
import pt.aguiarvieira.lark.data.api.TweetThread
import pt.aguiarvieira.lark.data.api.TwitterList
import pt.aguiarvieira.lark.data.api.User
import pt.aguiarvieira.lark.data.api.plainText
import pt.aguiarvieira.lark.data.cursorSource
import pt.aguiarvieira.lark.links.Route
import pt.aguiarvieira.lark.links.SearchKind
import pt.aguiarvieira.lark.links.TwitterLinks
import pt.aguiarvieira.lark.ui.LocalContainer
import pt.aguiarvieira.lark.ui.LocalNavigator
import pt.aguiarvieira.lark.ui.LocalSession
import pt.aguiarvieira.lark.ui.components.ActionButton
import pt.aguiarvieira.lark.ui.components.ConnectedButtons
import pt.aguiarvieira.lark.ui.components.LarkScaffold
import pt.aguiarvieira.lark.ui.components.MessageState
import pt.aguiarvieira.lark.ui.components.PagedList
import pt.aguiarvieira.lark.ui.components.ThreadCard
import pt.aguiarvieira.lark.ui.components.UserItem
import pt.aguiarvieira.lark.ui.components.withMargins
import pt.aguiarvieira.lark.ui.rememberFeed
import pt.aguiarvieira.lark.ui.theme.groupColors

@Composable
fun SearchScreen(route: Route.Search) {
    val container = LocalContainer.current
    val navigator = LocalNavigator.current
    val instance = LocalSession.current.instance
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    var text by rememberSaveable { mutableStateOf(route.query) }
    var query by rememberSaveable { mutableStateOf(route.query) }
    var kind by rememberSaveable { mutableStateOf(route.kind) }

    fun search(input: String) {
        val trimmed = input.trim()
        focus.clearFocus()
        val link = linkRoute(trimmed) { TwitterLinks.parse(it, instance) }
        if (link != null) {
            navigator.open(link)
            return
        }
        text = trimmed
        query = trimmed
        if (trimmed.isNotEmpty()) scope.launch { container.libraryStore.addSearch(trimmed) }
    }

    // Opened by a hashtag, for example, it's a page like others
    LarkScaffold(title = stringResource(R.string.nav_search), topLevel = route.query.isEmpty()) { padding ->
        val direction = LocalLayoutDirection.current
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            val margins = PaddingValues(
                start = padding.calculateStartPadding(direction),
                end = padding.calculateEndPadding(direction),
            ).withMargins()
            Column(
                Modifier.padding(
                    start = margins.calculateStartPadding(direction),
                    end = margins.calculateEndPadding(direction),
                    bottom = 8.dp,
                ),
                Arrangement.spacedBy(8.dp),
            ) {
                SearchField(text, { text = it }, { search(text) }, onClear = {
                    text = ""
                    query = ""
                })
                ConnectedButtons(SearchKind.entries, kind, { kind = it }) { stringResource(it.label) }
            }
            val below = PaddingValues(
                start = padding.calculateStartPadding(direction),
                end = padding.calculateEndPadding(direction),
                bottom = padding.calculateBottomPadding(),
            )
            if (query.isEmpty() || text != query) {
                Suggestions(text.trim(), below, ::search)
            } else {
                Results(query, kind, below)
            }
        }
    }
}

private fun linkRoute(text: String, parse: (String) -> Route?): Route? =
    if (text.startsWith("http://") || text.startsWith("https://")) parse(text) else null

private val SearchKind.label
    get() = when (this) {
        SearchKind.TOP -> R.string.search_top
        SearchKind.LATEST -> R.string.search_latest
        SearchKind.MEDIA -> R.string.search_media
        SearchKind.USERS -> R.string.search_users
        SearchKind.LISTS -> R.string.search_lists
    }

@Composable
private fun SearchField(text: String, onChange: (String) -> Unit, onSearch: () -> Unit, onClear: () -> Unit) {
    TextField(
        value = text,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = if (text.isEmpty()) {
            null
        } else {
            { ActionButton(Icons.Rounded.Close, stringResource(R.string.clear), onClear) }
        },
        singleLine = true,
        shape = CircleShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

private val Username = Regex("@?[A-Za-z0-9_]{1,20}")

private class Suggestion(
    val icon: ImageVector,
    val text: String,
    val onRemove: (() -> Unit)? = null,
    val onClick: () -> Unit,
)

@Composable
private fun Suggestions(text: String, padding: PaddingValues, onSearch: (String) -> Unit) {
    val container = LocalContainer.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val library by container.library.collectAsStateWithLifecycle()

    val suggestions = buildList {
        if (Username.matches(text)) {
            val name = text.removePrefix("@")
            add(
                Suggestion(Icons.Rounded.AlternateEmail, stringResource(R.string.search_go_to, name)) {
                    navigator.open(Route.Profile(name))
                },
            )
        }
        if (linkRoute(text) { Route.Home } != null) {
            add(Suggestion(Icons.Rounded.Link, stringResource(R.string.search_open_link)) { navigator.openUrl(text) })
        }
        library?.searches.orEmpty().filter { it.contains(text, ignoreCase = true) }.forEach { search ->
            add(
                Suggestion(
                    Icons.Rounded.History,
                    search,
                    onRemove = {
                        scope.launch { container.libraryStore.removeSearch(search) }
                    },
                    onClick = { onSearch(search) },
                ),
            )
        }
    }
    if (suggestions.isEmpty() && text.isEmpty()) {
        MessageState(Icons.Rounded.Search, stringResource(R.string.search_start), Modifier.fillMaxSize())
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = padding.withMargins(),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        itemsIndexed(suggestions) { index, suggestion ->
            SegmentedListItem(
                onClick = suggestion.onClick,
                shapes = ListItemDefaults.segmentedShapes(index, suggestions.size),
                colors = groupColors(),
                leadingContent = { Icon(suggestion.icon, contentDescription = null) },
                trailingContent = suggestion.onRemove?.let { remove -> removeButton(remove) },
            ) {
                Text(suggestion.text)
            }
        }
    }
}

private fun removeButton(onClick: () -> Unit): @Composable () -> Unit = {
    ActionButton(Icons.Rounded.Close, stringResource(R.string.search_remove), onClick)
}

@Composable
private fun Results(query: String, kind: SearchKind, padding: PaddingValues) {
    val api = LocalContainer.current.api
    val empty = stringResource(R.string.search_no_results)
    when (kind) {
        SearchKind.USERS -> {
            val feed = rememberFeed("users:$query", User::id) {
                cursorSource({ api.searchUsers(query, it) }, { it.cursor }, { it.users })
            }
            PagedList(feed, padding, spacing = ListItemDefaults.SegmentedGap, emptyText = empty) { index, count, user ->
                UserItem(user.toAuthor(), index, count, supporting = user.bio.plainText())
            }
        }
        SearchKind.LISTS -> {
            val feed = rememberFeed("lists:$query", TwitterList::id) {
                cursorSource({ api.searchLists(query, it) }, { it.cursor }, { it.lists })
            }
            PagedList(feed, padding, spacing = ListItemDefaults.SegmentedGap, emptyText = empty) { index, count, list ->
                ListItem(list, index, count)
            }
        }
        SearchKind.TOP -> TweetResults(api, query, TweetSearch.TOP, padding, empty)
        SearchKind.LATEST -> TweetResults(api, query, TweetSearch.LATEST, padding, empty)
        SearchKind.MEDIA -> TweetResults(api, query, TweetSearch.MEDIA, padding, empty)
    }
}

@Composable
private fun TweetResults(api: LarkApi, query: String, kind: TweetSearch, padding: PaddingValues, empty: String) {
    val feed = rememberFeed("$kind:$query", TweetThread::key) {
        cursorSource({ api.searchTweets(query, kind, it) }, { it.cursor }, { it.threads })
    }
    PagedList(feed, padding, emptyText = empty) { _, _, thread -> ThreadCard(thread) }
}
