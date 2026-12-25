package pt.aguiarvieira.lark.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import pt.aguiarvieira.lark.data.api.Timeline
import pt.aguiarvieira.lark.data.api.TweetThread

/**
 * The home feed. The API can only combine a limited number of users, so larger
 * sets are split up and their timelines merged here, newest first.
 */
class MergedFeed(
    users: List<String>,
    private val fetch: suspend (users: List<String>, cursor: String?) -> Timeline,
) : PageSource<TweetThread> {

    private class Part(val users: List<String>) {
        val pending = ArrayDeque<TweetThread>()
        var cursor: String? = null
        var started = false
        val hasMore get() = !started || cursor != null
        val needsLoading get() = pending.isEmpty() && hasMore
    }

    private val parts = chunk(users).map(::Part)

    override suspend fun next(): Page<TweetThread> {
        val items = mutableListOf<TweetThread>()
        var blocked = false
        while (items.size < PageSize && !blocked) {
            // Without the next item of every part it's unknown which one is newest.
            // Stop at that point if there's something to show already.
            if (parts.any(Part::needsLoading)) {
                if (items.isEmpty()) load() else blocked = true
            }
            val next = if (blocked) null else takeNewest()
            if (next == null) blocked = true else items += next
        }
        return Page(items, hasMore = parts.any { it.hasMore || it.pending.isNotEmpty() })
    }

    private fun takeNewest(): TweetThread? =
        parts.filter { it.pending.isNotEmpty() }
            .maxByOrNull { it.pending.first().timelineTime }
            ?.pending?.removeFirst()

    private suspend fun load() = coroutineScope {
        parts.filter(Part::needsLoading).map { part ->
            async {
                val timeline = fetch(part.users, part.cursor)
                part.pending += timeline.threads.sortedByDescending(TweetThread::timelineTime)
                // an empty page with a cursor would be requested forever
                part.cursor = timeline.cursor.takeIf { timeline.threads.isNotEmpty() }
                part.started = true
            }
        }.awaitAll()
    }

    companion object {
        private const val PageSize = 20
        private const val MaxUsers = 20

        // Twitter limits queries to about 500 characters, of which nitter needs some
        private const val MaxQueryLength = 400
        private const val QueryOverhead = "from: OR ".length

        fun chunk(users: List<String>): List<List<String>> {
            val chunks = mutableListOf<MutableList<String>>()
            var length = 0
            for (user in users) {
                val cost = user.length + QueryOverhead
                if (chunks.isEmpty() || chunks.last().size == MaxUsers || length + cost > MaxQueryLength) {
                    chunks += mutableListOf<String>()
                    length = 0
                }
                chunks.last() += user
                length += cost
            }
            return chunks
        }
    }
}
