package pt.aguiarvieira.lark

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.aguiarvieira.lark.data.MergedFeed
import pt.aguiarvieira.lark.data.api.ApiException
import pt.aguiarvieira.lark.data.api.Timeline
import pt.aguiarvieira.lark.data.api.Tweet
import pt.aguiarvieira.lark.data.api.TweetThread

class MergedFeedTest {
    private val users = List(25) { "user$it" }

    private fun timeline(vararg times: Long, cursor: String? = null) =
        Timeline(times.map { TweetThread(listOf(Tweet(id = "$it", createdAt = it))) }, cursor)

    @Test
    fun `users are split by count and query length`() {
        assertEquals(listOf(20, 5), MergedFeed.chunk(users).map { it.size })
        assertEquals(users, MergedFeed.chunk(users).flatten())

        val long = List(20) { "a_very_long_name_$it" }
        assertTrue(MergedFeed.chunk(long).size > 1)
        assertTrue(MergedFeed.chunk(emptyList()).isEmpty())
    }

    @Test
    fun `timelines are merged in order, across pages`() = runTest {
        val feed = MergedFeed(users) { names, cursor ->
            when {
                names.size == 20 && cursor == null -> timeline(100, 90, cursor = "next")
                names.size == 20 -> timeline(50, 10)
                else -> timeline(95, 60, 20)
            }
        }
        // 60 has to wait, the first part might have something newer
        val first = feed.next()
        assertEquals(listOf(100L, 95L, 90L), first.items.map { it.timelineTime })
        assertTrue(first.hasMore)

        val second = feed.next()
        assertEquals(listOf(60L, 50L, 20L, 10L), second.items.map { it.timelineTime })
        assertFalse(second.hasMore)
    }

    @Test
    fun `retweets are sorted by when they were retweeted`() = runTest {
        val feed = MergedFeed(listOf("a")) { _, _ ->
            Timeline(
                listOf(
                    TweetThread(listOf(Tweet(id = "1", createdAt = 50))),
                    TweetThread(listOf(Tweet(id = "2", createdAt = 1, retweetedAt = 99))),
                ),
            )
        }
        assertEquals(listOf(99L, 50L), feed.next().items.map { it.timelineTime })
    }

    @Test
    fun `a failure can be retried without losing tweets`() = runTest {
        var failed = false
        val feed = MergedFeed(users) { names, _ ->
            if (names.size == 5 && !failed) {
                failed = true
                throw ApiException.RateLimited()
            }
            timeline(names.size.toLong())
        }
        val error = runCatching { feed.next() }.exceptionOrNull()
        assertTrue(error is ApiException.RateLimited)
        assertEquals(listOf(20L, 5L), feed.next().items.map { it.timelineTime })
    }
}
