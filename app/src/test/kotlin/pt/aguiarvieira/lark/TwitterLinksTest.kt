package pt.aguiarvieira.lark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pt.aguiarvieira.lark.data.api.InstanceUrl
import pt.aguiarvieira.lark.links.Route
import pt.aguiarvieira.lark.links.SearchKind
import pt.aguiarvieira.lark.links.TwitterLinks
import pt.aguiarvieira.lark.links.UsersKind

class TwitterLinksTest {
    private fun parse(url: String) = TwitterLinks.parse(url, InstanceUrl.default)

    @Test
    fun `tweets are recognized in all their forms`() {
        listOf(
            "https://twitter.com/jack/status/20",
            "https://x.com/jack/status/20?s=46&t=abc",
            "http://www.x.com/jack/status/20/",
            "https://mobile.twitter.com/jack/statuses/20",
            "https://m.twitter.com/jack/status/20/photo/1",
            "https://x.com/i/web/status/20",
            "https://x.com/i/status/20#m",
            "https://nitter.aguiarvieira.pt/jack/status/20#m",
            "/jack/status/20",
        ).forEach { assertEquals(it, Route.Tweet("20"), parse(it)) }
    }

    @Test
    fun `profiles and their tabs`() {
        assertEquals(Route.Profile("jack"), parse("https://x.com/jack"))
        assertEquals(Route.Profile("jack"), parse("https://x.com/jack/likes"))
        assertEquals(Route.Profile("jack", "MEDIA"), parse("https://x.com/jack/media"))
        assertEquals(Route.Profile("jack"), parse("https://x.com/intent/user?screen_name=jack"))
        assertEquals(Route.Users(UsersKind.FOLLOWERS, "jack"), parse("https://x.com/jack/verified_followers"))
        assertEquals(Route.Resolve("/i/user/12"), parse("https://x.com/i/user/12"))
    }

    @Test
    fun `search, lists, communities and media`() {
        assertEquals(Route.Search("a b", SearchKind.LATEST), parse("https://x.com/search?q=a%20b&f=live"))
        assertEquals(Route.Search("#nim", SearchKind.LATEST), parse("https://x.com/hashtag/nim?src=x"))
        assertEquals(Route.TwitterList("5"), parse("https://x.com/i/lists/5"))
        assertEquals(Route.ListBySlug("jack", "a-b"), parse("https://x.com/jack/lists/a-b"))
        assertEquals(Route.Community("5"), parse("https://x.com/i/communities/5"))
        assertEquals(Route.Space("1abC"), parse("https://x.com/i/spaces/1abC"))
        assertEquals(Route.Broadcast("1abC"), parse("https://x.com/i/broadcasts/1abC"))
        assertEquals(Route.Article("7"), parse("https://x.com/jack/article/7"))
        assertEquals(Route.Home, parse("https://x.com"))
    }

    @Test
    fun `short links are resolved by the instance`() {
        assertEquals(Route.Resolve("/t.co/AbC1"), parse("https://t.co/AbC1"))
        assertEquals(Route.Resolve("/t.co/AbC1"), parse("https://pic.twitter.com/AbC1"))
    }

    @Test
    fun `pages without an equivalent are unsupported`() {
        listOf(
            "https://x.com/settings/account",
            "https://x.com/i/grok",
            "https://x.com/messages",
            "https://x.com/intent/post?text=hi",
        ).forEach { assertEquals(Route.Unsupported(it), parse(it)) }
    }

    @Test
    fun `other sites are left alone`() {
        assertNull(parse("https://example.com/jack/status/20"))
        assertNull(parse("https://notx.com/jack"))
        assertNull(parse("https://x.com.evil.com/jack"))
        assertNull(parse("mailto:a@x.com"))
        assertNull(parse("//example.com/jack"))
    }

    @Test
    fun `links are found in shared text`() {
        assertEquals("https://x.com/a/status/1", TwitterLinks.findUrl("Look: https://x.com/a/status/1."))
        assertNull(TwitterLinks.findUrl("nothing here"))
    }
}
