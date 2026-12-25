package pt.aguiarvieira.lark.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.PageLoad
import pt.aguiarvieira.lark.data.Paginator

/**
 * An endless list that can be refreshed.
 *
 * @param padding from the surrounding scaffold
 * @param header content above the items, which scrolls along and is always there
 */
@Composable
fun <T : Any> PagedList(
    paginator: Paginator<T>,
    padding: PaddingValues,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    spacing: Dp = 8.dp,
    emptyText: String = stringResource(R.string.empty_generic),
    onRefresh: () -> Unit = {},
    header: (LazyListScope.() -> Unit)? = null,
    item: @Composable LazyItemScope.(index: Int, count: Int, item: T) -> Unit,
) {
    val state by paginator.state.collectAsStateWithLifecycle()
    val pullState = rememberPullToRefreshState()
    val refreshing = state.load == PageLoad.REFRESH

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            onRefresh()
            paginator.refresh()
        },
        modifier = modifier.fillMaxSize(),
        state = pullState,
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                state = pullState,
                isRefreshing = refreshing,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = padding.calculateTopPadding()),
            )
        },
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = padding.withMargins(),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            header?.invoke(this)

            // Without a header the messages are all there is, so they're centered
            fun LazyListScope.message(key: String, content: @Composable (Modifier) -> Unit) = item(key) {
                content(if (header == null && state.items.isEmpty()) Modifier.fillParentMaxSize() else Modifier)
            }

            val error = state.error
            if (error != null && state.failed != PageLoad.APPEND) {
                message("error") { ErrorState(error, paginator::retry, it) }
            }
            itemsIndexed(state.items, key = { _, value -> paginator.key(value) }) { index, value ->
                item(index, state.items.size, value)
            }
            when {
                state.load == PageLoad.INITIAL -> message("loading") { LoadingState(it) }
                state.isEmpty -> message("empty") { MessageState(Icons.Rounded.Inbox, emptyText, it) }
                error != null && state.failed == PageLoad.APPEND ->
                    message("more-error") { ErrorState(error, paginator::retry, it) }
                error == null && state.hasMore -> item("more") {
                    // also when a refresh ends, which might not change the number of items
                    LaunchedEffect(state.items.size, state.load) { paginator.loadMore() }
                    LoadingState()
                }
            }
        }
    }
}
