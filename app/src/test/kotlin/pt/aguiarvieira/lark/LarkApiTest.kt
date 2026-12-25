package pt.aguiarvieira.lark

import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pt.aguiarvieira.lark.data.api.ApiException
import pt.aguiarvieira.lark.data.api.AuthGate
import pt.aguiarvieira.lark.data.api.AuthInterceptor
import pt.aguiarvieira.lark.data.api.CredentialStore
import pt.aguiarvieira.lark.data.api.Credentials
import pt.aguiarvieira.lark.data.api.LarkApi
import pt.aguiarvieira.lark.data.api.MediaType
import pt.aguiarvieira.lark.data.api.ReplySort
import pt.aguiarvieira.lark.data.api.SegmentType
import pt.aguiarvieira.lark.data.api.Verified

class LarkApiTest {
    private val server = MockWebServer()
    private val store = object : CredentialStore {
        val values = mutableMapOf<String, Credentials>()
        override fun get(instance: HttpUrl) = values[instance.toString()]
        override fun set(instance: HttpUrl, credentials: Credentials?) {
            if (credentials == null) values -= instance.toString() else values[instance.toString()] = credentials
        }
    }
    private val gate = AuthGate(store)
    private lateinit var client: OkHttpClient
    private lateinit var api: LarkApi

    @Before
    fun setUp() {
        server.start()
        client = OkHttpClient.Builder().addInterceptor(AuthInterceptor({ server.url("/") }, gate)).build()
        api = LarkApi(client) { server.url("/") }
    }

    @After
    fun tearDown() = server.close()

    private fun enqueue(body: String, code: Int = 200, vararg headers: Pair<String, String>) {
        val response = MockResponse.Builder().code(code).body(body)
        headers.forEach { (name, value) -> response.addHeader(name, value) }
        server.enqueue(response.build())
    }

    private suspend fun errorOf(block: suspend () -> Unit): Throwable? = runCatching { block() }.exceptionOrNull()

    @Test
    fun `conversations are parsed`() = runTest {
        enqueue(Fixtures.conversation)
        val conversation = api.tweet("20", ReplySort.RECENCY)

        assertEquals("/api/v1/tweets/20?sort=recency", server.takeRequest().target)
        val tweet = conversation.tweet
        assertEquals(Verified.GOVERNMENT, tweet.author?.verified)
        assertEquals(SegmentType.MENTION, tweet.text[1].type)
        assertEquals(MediaType.VIDEO, tweet.media.single().type)
        assertEquals(16f / 9, tweet.media.single().aspectRatio!!, 0.01f)
        assertFalse(tweet.quote!!.available)
        assertEquals("CUR", conversation.replies.cursor)
    }

    @Test
    fun `cursors are encoded`() = runTest {
        enqueue("""{"threads":[],"cursor":null}""")
        assertNull(api.timeline(listOf("a", "b"), "x+/=").cursor)
        val url = server.takeRequest().url
        assertEquals("a,b", url.queryParameter("users"))
        assertTrue(url.toString(), url.encodedQuery!!.contains("cursor=x%2B"))
    }

    @Test
    fun `errors are told apart`() = runTest {
        enqueue("""{"error":{"code":"user_suspended","message":"Gone"}}""", 403)
        assertEquals("user_suspended", (errorOf { api.user("a") } as ApiException.Rejected).code)

        enqueue("""{"error":{"code":"no_sessions","message":""}}""", 429)
        assertTrue(errorOf { api.user("a") } is ApiException.RateLimited)

        enqueue("<html>Bad gateway</html>", 502)
        assertTrue(errorOf { api.user("a") } is ApiException.Server)

        enqueue("<html>Not found</html>", 404)
        assertTrue(errorOf { api.instance() } is ApiException.Incompatible)

        enqueue("<html>Welcome</html>")
        assertTrue(errorOf { api.instance() } is ApiException.Incompatible)
    }

    @Test
    fun `basic auth is requested, sent and rejected`() = runTest {
        val challenge = "WWW-Authenticate" to "Basic realm=\"Private\""
        enqueue("", 401, challenge)
        assertTrue(errorOf { api.instance() } is ApiException.AuthRequired)
        assertNull(server.takeRequest().headers["Authorization"])
        val first = gate.challenge.value!!
        assertEquals("Private", first.realm)
        assertFalse(first.rejected)

        gate.submit(first, Credentials("ana", "olá"))
        assertNull(gate.challenge.value)
        assertEquals(1, gate.revision.value)

        enqueue("", 401, challenge)
        errorOf { api.instance() }
        assertEquals("Basic YW5hOm9sw6E=", server.takeRequest().headers["Authorization"])
        assertTrue(gate.challenge.value!!.rejected)
    }

    @Test
    fun `credentials are not sent to other hosts`() = runTest {
        store[server.url("/")] = Credentials("a", "b")
        MockWebServer().use { other ->
            other.start()
            other.enqueue(MockResponse(body = "x"))
            client.newCall(Request.Builder().url(other.url("/")).build()).execute().close()
            assertNull(other.takeRequest().headers["Authorization"])

            // not even when redirected there
            enqueue("", 302, "Location" to other.url("/x").toString())
            other.enqueue(MockResponse(body = "x"))
            client.newCall(Request.Builder().url(server.url("/pic")).build()).execute().close()
            assertNull(other.takeRequest().headers["Authorization"])
        }
    }

    @Test
    fun `links are resolved without following them`() = runTest {
        enqueue("", 303, "Location" to "https://example.com/a")
        assertEquals("https://example.com/a", api.resolve("/t.co/abc").toString())
        assertEquals("/t.co/abc", server.takeRequest().target)

        enqueue("invalid")
        assertNull(api.resolve("/t.co/abc"))
    }
}
