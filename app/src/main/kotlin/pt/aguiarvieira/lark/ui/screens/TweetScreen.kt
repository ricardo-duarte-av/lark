package pt.aguiarvieira.lark.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.Page
import pt.aguiarvieira.lark.data.PageSource
import pt.aguiarvieira.lark.data.Paginator
import pt.aguiarvieira.lark.data.api.Conversation
import pt.aguiarvieira.lark.data.api.LarkApi
import pt.aguiarvieira.lark.data.api.ReplySort
import pt.aguiarvieira.lark.data.api.TweetThread
import pt.aguiarvieira.lark.ui.Loaded
import pt.aguiarvieira.lark.ui.LocalContainer
import pt.aguiarvieira.lark.ui.LocalNavigator
import pt.aguiarvieira.lark.ui.LocalSession
import pt.aguiarvieira.lark.ui.components.ActionButton
import pt.aguiarvieira.lark.ui.components.ConnectedButtons
import pt.aguiarvieira.lark.ui.components.ErrorState
import pt.aguiarvieira.lark.ui.components.LarkScaffold
import pt.aguiarvieira.lark.ui.components.LoadingState
import pt.aguiarvieira.lark.ui.components.PagedList
import pt.aguiarvieira.lark.ui.components.ThreadCard
import pt.aguiarvieira.lark.ui.components.TweetCard
import pt.aguiarvieira.lark.ui.components.withMargins
import pt.aguiarvieira.lark.ui.rememberItem
import pt.aguiarvieira.lark.ui.theme.segmentShape

/** A tweet comes with the first page of its replies, so they're loaded as one. */
class TweetViewModel(private val api: LarkApi, private val id: String) : ViewModel() {
    private val mutableConversation = MutableStateFlow<Conversation?>(null)
    val conversation: StateFlow<Conversation?> = mutableConversation.asStateFlow()

    private val mutableSort = MutableStateFlow(ReplySort.RELEVANCE)
    val sort: StateFlow<ReplySort> = mutableSort.asStateFlow()

    val replies = Paginator(viewModelScope, TweetThread::key, ::newSource)
    private var version: Any? = null

    fun load(version: Any) {
        if (this.version == version) return
        this.version = version
        mutableConversation.value = null
        replies.reset()
    }

    fun setSort(sort: ReplySort) {
        if (mutableSort.value == sort) return
        mutableSort.value = sort
        replies.reset()
    }

    private fun newSource(): PageSource<TweetThread> {
        val sort = mutableSort.value
        var started = false
        var cursor: String? = null
        return PageSource {
            val page = if (started) {
                api.replies(id, sort, cursor)
            } else {
                api.tweet(id, sort).also { mutableConversation.value = it }.replies
            }
            started = true
            cursor = page.cursor
            Page(page.threads, hasMore = cursor != null)
        }
    }
}

@Composable
fun TweetScreen(id: String) {
    val api = LocalContainer.current.api
    val navigator = LocalNavigator.current
    val session = LocalSession.current
    val model = viewModel { TweetViewModel(api, id) }
    LaunchedEffect(model, session) { model.load(session) }

    val conversation by model.conversation.collectAsStateWithLifecycle()
    val sort by model.sort.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    // What it replies to is above, start with the tweet itself
    var positioned by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(conversation) {
        val current = conversation ?: return@LaunchedEffect
        if (!positioned && current.before.tweets.isNotEmpty()) listState.scrollToItem(1)
        positioned = true
    }

    LarkScaffold(
        title = stringResource(R.string.tweet),
        actions = {
            conversation?.let {
                ActionButton(Icons.Rounded.OpenInBrowser, stringResource(R.string.open_in_browser), {
                    navigator.openInBrowser(it.tweet.urlOn(session.instance))
                })
            }
        },
    ) { padding ->
        val current = conversation
        PagedList(
            model.replies,
            padding,
            listState = listState,
            emptyText = stringResource(R.string.no_replies),
            header = if (current == null) {
                null
            } else {
                {
                    if (current.before.tweets.isNotEmpty()) item("before") { ThreadCard(current.before) }
                    item("tweet") { TweetCard(current.tweet, segmentShape(0, 1), focused = true) }
                    if (current.after.tweets.isNotEmpty()) item("after") { ThreadCard(current.after) }
                    item("sort") {
                        ConnectedButtons(ReplySort.entries, sort, model::setSort, Modifier.padding(vertical = 8.dp)) {
                            stringResource(it.label)
                        }
                    }
                }
            },
        ) { _, _, thread -> ThreadCard(thread) }
    }
}

private val ReplySort.label
    get() = when (this) {
        ReplySort.RELEVANCE -> R.string.sort_relevance
        ReplySort.RECENCY -> R.string.sort_recency
        ReplySort.LIKES -> R.string.sort_likes
    }

@Composable
fun HistoryScreen(id: String) {
    val api = LocalContainer.current.api
    val model = rememberItem("history") { api.history(id) }
    val state by model.state.collectAsStateWithLifecycle()
    LarkScaffold(title = stringResource(R.string.edit_history)) { padding ->
        when (val current = state) {
            is Loaded.Loading -> LoadingState(Modifier.fillMaxSize().padding(padding))
            is Loaded.Failed -> ErrorState(current.error, model::reload, Modifier.fillMaxSize().padding(padding))
            is Loaded.Success -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = padding.withMargins(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item("label") {
                    Text(stringResource(R.string.edit_latest), style = MaterialTheme.typography.titleMediumEmphasized)
                }
                item("latest") { TweetCard(current.value.latest, segmentShape(0, 1)) }
                itemsIndexed(current.value.history) { index, tweet ->
                    TweetCard(tweet, segmentShape(index, current.value.history.size))
                }
            }
        }
    }
}
