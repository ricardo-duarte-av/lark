package pt.aguiarvieira.lark

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.HttpUrl
import okio.Buffer
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.robolectric.Shadows.shadowOf
import pt.aguiarvieira.lark.data.AppContainer
import pt.aguiarvieira.lark.data.api.Author
import pt.aguiarvieira.lark.data.api.CredentialStore
import pt.aguiarvieira.lark.ui.LarkApp
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import pt.aguiarvieira.lark.data.api.Credentials as LarkCredentials

/** Runs the whole app against a fake instance. */
abstract class AppHarness {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    protected val server = MockWebServer()
    protected val requests = CopyOnWriteArrayList<String>()
    protected var password: String? = null
    protected lateinit var container: AppContainer
    private lateinit var pictures: List<ByteArray>

    @OptIn(DelicateCoilApi::class)
    @Before
    fun setUp() {
        pictures = List(6) { picture(hue = it * 60f) }
        warmUpNativeGraphics()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = respond(request)
        }
        server.start()
        // the loading indicators never stop moving, so time passes only when told to
        compose.mainClock.autoAdvance = false
        container = AppContainer(ApplicationProvider.getApplicationContext(), MemoryCredentialStore())
        // the default one belongs to the container of the application
        SingletonImageLoader.setUnsafe(container.imageLoader())
    }

    /**
     * Robolectric's native code aborts the process ("Class not found: java/nio/FloatBuffer")
     * if a background thread is the first to decode a file, like those of the image loader.
     */
    private fun warmUpNativeGraphics() {
        val file = File.createTempFile("picture", ".png")
        file.writeBytes(pictures.first())
        checkNotNull(file.inputStream().use { BitmapFactory.decodeFileDescriptor(it.fd) })
        file.delete()
    }

    @After
    fun tearDown() = server.close()

    private fun respond(request: RecordedRequest): MockResponse {
        val path = request.url.encodedPath
        requests += path
        if (password != null && request.headers["Authorization"] != password) {
            return MockResponse.Builder()
                .code(401)
                .addHeader("WWW-Authenticate", "Basic realm=\"Private\"")
                .build()
        }
        val body = when {
            path.startsWith("/pic/") -> {
                val picture = pictures[(path.hashCode() and 0xFFFF) % pictures.size]
                return MockResponse.Builder().body(Buffer().write(picture)).build()
            }
            path.startsWith("/t.co/") ->
                return MockResponse.Builder().code(303).addHeader("Location", "https://x.com/space").build()
            path == "/api/v1/timeline" || path == "/api/v1/search/tweets" || path.endsWith("/tweets") ->
                Fixtures.timeline
            path.startsWith("/api/v1/tweets/") -> Fixtures.conversation
            path == "/api/v1/users/space" -> Fixtures.user
            else -> """{"error":{"code":"tweet_not_found","message":""}}"""
        }
        return MockResponse.Builder().code(if ("error" in body.take(10)) 404 else 200).body(body).build()
    }

    private fun picture(hue: Float): ByteArray {
        val bitmap = Bitmap.createBitmap(64, 36, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.HSVToColor(floatArrayOf(hue, 0.45f, 0.8f)))
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        return stream.toByteArray()
    }

    protected fun launch(follow: Boolean = true, link: String? = null) {
        runBlocking {
            container.settingsStore.update { it.copy(instance = server.url("/").toString(), dynamicColor = false) }
            if (follow) container.libraryStore.toggleFollow(Author("1", "space", "Space"))
        }
        compose.setContent { LarkApp(container, onExit = compose.activity::finish, link = link) }
    }

    protected fun settle(frames: Int = 40) = repeat(frames) {
        shadowOf(Looper.getMainLooper()).idle()
        compose.mainClock.advanceTimeBy(32)
        Thread.sleep(5)
    }

    protected fun waitFor(description: String, condition: SemanticsNodeInteractionsProvider.() -> Boolean) {
        val deadline = System.currentTimeMillis() + 15_000
        while (!compose.condition()) {
            check(System.currentTimeMillis() < deadline) { "$description never appeared, requested: $requests" }
            settle(4)
        }
        settle()
    }

    protected fun waitForText(text: String) = waitFor(text) {
        onAllNodes(hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    protected fun click(text: String) {
        compose.onAllNodesWithText(text).onFirst().performClick()
        settle()
    }

    private fun capture() = compose.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap()

    /** Saves what is on the screen to build/screenshots/[name].png. */
    protected fun screenshot(name: String) {
        // pictures start to fade in once they are drawn, which only happens here
        capture()
        settle(100)
        val file = File("build/screenshots/$name.png").apply { parentFile?.mkdirs() }
        file.outputStream().use { capture().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

/** The real one needs the keystore of a device. */
private class MemoryCredentialStore : CredentialStore {
    private val credentials = ConcurrentHashMap<HttpUrl, LarkCredentials>()

    override fun get(instance: HttpUrl) = credentials[instance]

    override fun set(instance: HttpUrl, credentials: LarkCredentials?) {
        if (credentials == null) this.credentials.remove(instance) else this.credentials[instance] = credentials
    }
}
