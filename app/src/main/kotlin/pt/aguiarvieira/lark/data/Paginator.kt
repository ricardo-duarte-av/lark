package pt.aguiarvieira.lark.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pt.aguiarvieira.lark.data.api.ApiException

data class Page<out T>(val items: List<T>, val hasMore: Boolean)

/** Produces consecutive pages. If [next] fails, calling it again retries the same page. */
fun interface PageSource<out T> {
    suspend fun next(): Page<T>
}

/** A source for endpoints that return a cursor along with their items. */
fun <R, T> cursorSource(
    fetch: suspend (cursor: String?) -> R,
    cursor: (R) -> String?,
    items: (R) -> List<T>,
): PageSource<T> {
    var next: String? = null
    return PageSource {
        val response = fetch(next)
        next = cursor(response)
        Page(items(response), hasMore = next != null)
    }
}

enum class PageLoad { IDLE, INITIAL, REFRESH, APPEND }

data class PagedState<out T>(
    val items: List<T> = emptyList(),
    val load: PageLoad = PageLoad.INITIAL,
    val error: ApiException? = null,
    /** What was being loaded when the error happened. */
    val failed: PageLoad = PageLoad.IDLE,
    val hasMore: Boolean = true,
) {
    val isEmpty: Boolean get() = items.isEmpty() && load == PageLoad.IDLE && error == null
}

/** Accumulates the pages of a source into a list for the UI. Must be used from a single thread. */
class Paginator<T>(
    private val scope: CoroutineScope,
    val key: (T) -> Any,
    private val newSource: () -> PageSource<T>,
) {
    private val mutableState = MutableStateFlow(PagedState<T>())
    val state: StateFlow<PagedState<T>> = mutableState.asStateFlow()

    private var source: PageSource<T>? = null
    private var job: Job? = null

    /** Starts over. The current items stay visible until there's something to replace them with. */
    fun refresh() {
        job?.cancel()
        val fresh = newSource()
        mutableState.update {
            it.copy(load = if (it.items.isEmpty()) PageLoad.INITIAL else PageLoad.REFRESH, error = null)
        }
        load(fresh, emptyList())
    }

    /** Discards everything, for when the items belong to something else now. */
    fun reset() {
        job?.cancel()
        source = null
        mutableState.value = PagedState()
        refresh()
    }

    fun loadMore() {
        val current = mutableState.value
        if (current.load != PageLoad.IDLE || !current.hasMore) return
        val source = source ?: return refresh()
        mutableState.update { it.copy(load = PageLoad.APPEND, error = null) }
        load(source, current.items)
    }

    fun retry() = if (mutableState.value.failed == PageLoad.APPEND) loadMore() else refresh()

    private fun load(from: PageSource<T>, existing: List<T>) {
        job = scope.launch {
            try {
                val seen = existing.mapTo(HashSet(), key)
                val added = mutableListOf<T>()
                var page: Page<T>
                var attempts = 0
                do {
                    page = from.next()
                    page.items.filterTo(added) { seen.add(key(it)) }
                    attempts++
                    // pages of only filtered or repeated items would otherwise look like the end
                } while (added.isEmpty() && page.hasMore && attempts < MaxEmptyPages)

                source = from
                mutableState.value = PagedState(
                    items = existing + added,
                    load = PageLoad.IDLE,
                    hasMore = page.hasMore && added.isNotEmpty(),
                )
            } catch (e: ApiException) {
                mutableState.update { it.copy(load = PageLoad.IDLE, error = e, failed = it.load) }
            }
        }
    }

    private companion object {
        const val MaxEmptyPages = 3
    }
}
