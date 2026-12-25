package pt.aguiarvieira.lark

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.aguiarvieira.lark.data.Page
import pt.aguiarvieira.lark.data.PageLoad
import pt.aguiarvieira.lark.data.PageSource
import pt.aguiarvieira.lark.data.Paginator
import pt.aguiarvieira.lark.data.api.ApiException

class PaginatorTest {
    private fun source(vararg pages: Page<Int>): () -> PageSource<Int> = {
        val iterator = pages.iterator()
        PageSource { iterator.next() }
    }

    @Test
    fun `pages accumulate without duplicates until the end`() = runTest {
        val paginator = Paginator(this, { it }, source(Page(listOf(1, 2), true), Page(listOf(2, 3), false)))
        paginator.refresh()
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(1, 2), paginator.state.value.items)

        paginator.loadMore()
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(1, 2, 3), paginator.state.value.items)
        assertFalse(paginator.state.value.hasMore)
    }

    @Test
    fun `empty pages are skipped`() = runTest {
        val paginator = Paginator(this, { it }, source(Page(emptyList(), true), Page(listOf(1), false)))
        paginator.refresh()
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(1), paginator.state.value.items)
    }

    @Test
    fun `a failed page keeps the items and can be retried`() = runTest {
        var calls = 0
        val paginator = Paginator(this, { item: Int -> item }) {
            PageSource {
                when (calls++) {
                    0 -> Page(listOf(1), true)
                    1 -> throw ApiException.RateLimited()
                    else -> Page(listOf(2), false)
                }
            }
        }
        paginator.refresh()
        testScheduler.advanceUntilIdle()
        paginator.loadMore()
        testScheduler.advanceUntilIdle()
        assertNotNull(paginator.state.value.error)
        assertEquals(listOf(1), paginator.state.value.items)

        paginator.loadMore()
        testScheduler.advanceUntilIdle()
        assertNull(paginator.state.value.error)
        assertEquals(listOf(1, 2), paginator.state.value.items)
    }

    @Test
    fun `refreshing replaces the items only once loaded`() = runTest {
        val gate = CompletableDeferred<Unit>()
        var refreshes = 0
        val paginator = Paginator(this, { item: Int -> item }) {
            val first = refreshes++ == 0
            PageSource {
                if (!first) gate.await()
                Page(listOf(if (first) 1 else 9), false)
            }
        }
        paginator.refresh()
        testScheduler.advanceUntilIdle()
        paginator.refresh()
        testScheduler.advanceUntilIdle()
        assertEquals(PageLoad.REFRESH, paginator.state.value.load)
        assertEquals(listOf(1), paginator.state.value.items)

        gate.complete(Unit)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(9), paginator.state.value.items)
        assertTrue(paginator.state.value.load == PageLoad.IDLE)
    }
}
