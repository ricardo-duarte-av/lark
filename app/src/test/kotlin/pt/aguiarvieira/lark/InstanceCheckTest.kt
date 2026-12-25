package pt.aguiarvieira.lark

import kotlinx.coroutines.test.runTest
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pt.aguiarvieira.lark.data.api.ApiException
import pt.aguiarvieira.lark.data.api.Credentials
import pt.aguiarvieira.lark.data.api.basicAuth
import pt.aguiarvieira.lark.data.api.checkInstance

class InstanceCheckTest {
    private val server = MockWebServer()
    private val login = Credentials("ana", "secret")
    private var protected = false
    private val answers = mutableMapOf(
        "/api/v1/instance" to (200 to """{"software":"nitter","apiVersion":1}"""),
        "/api/v1/users/jack" to (200 to """{"user":{"username":"jack"}}"""),
        "/api/v1/timeline" to (200 to """{"threads":[]}"""),
        "/api/v1/tweets/20" to (200 to """{"tweet":{"id":"20"}}"""),
    )

    @Before
    fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (protected && request.headers["Authorization"] != basicAuth(login)) {
                    return MockResponse.Builder().code(401).addHeader("WWW-Authenticate", "Basic").build()
                }
                val (code, body) = answers[request.url.encodedPath] ?: (404 to "<html>Not found</html>")
                return MockResponse.Builder().code(code).body(body).build()
            }
        }
        server.start()
    }

    @After
    fun tearDown() = server.close()

    private suspend fun check(credentials: Credentials? = null): Throwable? =
        runCatching { checkInstance(OkHttpClient(), server.url("/"), credentials) }.exceptionOrNull()

    @Test
    fun `an instance with the API passes`() = runTest { assertNull(check()) }

    @Test
    fun `regular instances fail`() = runTest {
        answers.clear()
        assertTrue(check() is ApiException.Incompatible)
        // some answer everything with a page
        answers["/api/v1/instance"] = 200 to "<html>Welcome</html>"
        assertTrue(check() is ApiException.Incompatible)
    }

    @Test
    fun `every part of the API is needed`() = runTest {
        listOf("/api/v1/users/jack", "/api/v1/timeline", "/api/v1/tweets/20").forEach { path ->
            val answer = answers.remove(path)!!
            assertTrue(path, check() is ApiException.Incompatible)
            answers[path] = answer
        }
        answers["/api/v1/tweets/20"] = 200 to """{"tweet":{"id":"21"}}"""
        assertTrue(check() is ApiException.Incompatible)
    }

    @Test
    fun `a rate limited instance passes, and a broken one doesn't`() = runTest {
        answers["/api/v1/timeline"] = 429 to """{"error":{"code":"rate_limited","message":""}}"""
        assertNull(check())
        answers["/api/v1/timeline"] = 502 to "<html>Bad gateway</html>"
        assertTrue(check() is ApiException.Server)
    }

    @Test
    fun `protected instances need the right login`() = runTest {
        protected = true
        assertTrue(check() is ApiException.AuthRequired)
        assertTrue(check(Credentials("ana", "wrong")) is ApiException.AuthRequired)
        assertNull(check(login))
    }
}
