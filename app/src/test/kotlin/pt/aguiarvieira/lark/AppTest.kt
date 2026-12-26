package pt.aguiarvieira.lark

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.Credentials
import okhttp3.HttpUrl
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pt.aguiarvieira.lark.data.AppContainer
import pt.aguiarvieira.lark.data.api.Author
import pt.aguiarvieira.lark.data.api.CredentialStore
import pt.aguiarvieira.lark.ui.LarkApp
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import pt.aguiarvieira.lark.data.api.Credentials as LarkCredentials

/** Runs the whole app against a fake instance, and takes pictures of it in build/screenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h860dp-420dpi")
class AppTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val server = MockWebServer()
    private val requests = CopyOnWriteArrayList<String>()
    private var password: String? = null
    private lateinit var container: AppContainer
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
            path == "/api/v1/timeline" || path.endsWith("/tweets") -> Fixtures.timeline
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

    private fun launch(follow: Boolean = true, link: String? = null) {
        runBlocking {
            container.settingsStore.update { it.copy(instance = server.url("/").toString(), dynamicColor = false) }
            if (follow) container.libraryStore.toggleFollow(Author("1", "space", "Space"))
        }
        compose.setContent { LarkApp(container, onExit = compose.activity::finish, link = link) }
    }

    private fun settle(frames: Int = 40) = repeat(frames) {
        shadowOf(Looper.getMainLooper()).idle()
        compose.mainClock.advanceTimeBy(32)
        Thread.sleep(5)
    }

    private fun waitFor(description: String, condition: SemanticsNodeInteractionsProvider.() -> Boolean) {
        val deadline = System.currentTimeMillis() + 15_000
        while (!compose.condition()) {
            check(System.currentTimeMillis() < deadline) { "$description never appeared, requested: $requests" }
            settle(4)
        }
        settle()
    }

    private fun waitForText(text: String) = waitFor(text) {
        onAllNodes(hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun click(text: String) {
        compose.onAllNodesWithText(text).onFirst().performClick()
        settle()
    }

    private fun capture() = compose.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap()

    private fun screenshot(name: String) {
        // pictures start to fade in once they are drawn, which only happens here
        capture()
        settle(100)
        val file = File("build/screenshots/$name.png").apply { parentFile?.mkdirs() }
        file.outputStream().use { capture().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun `home, a tweet and its author`() {
        launch()
        waitForText("Hello @someone!")
        screenshot("home")

        compose.onAllNodes(hasText("Hello @someone!", substring = true)).onFirst().performClick()
        waitForText("Most liked")
        waitForText("A reply")
        screenshot("tweet")

        compose.onAllNodes(hasContentDescription("Space")).onFirst().performClick()
        waitForText("Exploring the universe")
        screenshot("profile")
    }

    @Test
    fun `tabs can be switched back and forth`() {
        launch(follow = false)
        waitForText("Your feed starts here")
        screenshot("home-empty")
        click("Library")
        waitForText("You aren't following anyone yet")
        click("Settings")
        waitForText("Open Twitter links in Lark")
        screenshot("settings")
        click("Search")
        waitForText("Search for tweets, people and lists")
        click("Home")
        waitForText("Your feed starts here")
        click("Settings")
        waitForText("Open Twitter links in Lark")
        click("Home")
        waitForText("Your feed starts here")
    }

    private fun pressBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        settle()
    }

    @Test
    fun `going back from a link leaves the app`() {
        launch(link = "https://x.com/space/status/2136484613333627248?s=46")
        waitForText("Most liked")
        compose.onAllNodes(hasContentDescription("Space")).onFirst().performClick()
        waitForText("Exploring the universe")

        pressBack()
        waitForText("Most liked")
        assertFalse(compose.activity.isFinishing)
        pressBack()
        assertTrue(compose.activity.isFinishing)
    }

    @Test
    fun `the back button leaves the app too`() {
        launch(link = "https://x.com/settings/account")
        waitForText("Lark can't show this page")
        compose.onAllNodes(hasContentDescription("Back")).onFirst().performClick()
        settle()
        assertTrue(compose.activity.isFinishing)
    }

    @Test
    fun `short links are replaced by where they lead`() {
        launch(link = "https://t.co/abc")
        waitForText("Exploring the universe")
        assertFalse(compose.activity.isFinishing)
        pressBack()
        assertTrue(compose.activity.isFinishing)
    }

    @Test
    fun `links to a search keep what is searched for`() {
        launch(link = "https://x.com/search?q=%23nim&f=live")
        waitForText("#nim")
        waitFor("search request") { "/api/v1/search/tweets" in requests }
    }

    @Test
    fun `texts without a link lead back right away`() {
        launch(link = "")
        waitFor("exit") { compose.activity.isFinishing }
    }

    @Test
    fun `links from other apps get a task of their own`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val view = Intent(Intent.ACTION_VIEW, "https://x.com/space".toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
        val share = Intent(Intent.ACTION_SEND).setType("text/plain")
        for (intent in listOf(view, share)) {
            val activity = context.packageManager.queryIntentActivities(intent.setPackage(context.packageName), 0)
                .single().activityInfo
            assertEquals(LinkActivity::class.java.name, activity.name)
            assertEquals(ActivityInfo.DOCUMENT_LAUNCH_ALWAYS, activity.documentLaunchMode)
        }
    }

    @Test
    fun `tweets and people are shared as links to the instance`() {
        launch()
        waitForText("Hello @someone!")
        assertEquals(server.url("/space/status/").toString(), share().substringBeforeLast('/') + "/")

        compose.onAllNodes(hasContentDescription("Space")).onFirst().performClick()
        waitForText("Exploring the universe")
        assertEquals(server.url("/space").toString(), share())
    }

    /** Presses the topmost share button, and returns what would be sent. */
    private fun share(): String {
        val buttons = compose.onAllNodes(hasContentDescription("Share"))
        val heights = buttons.fetchSemanticsNodes().map { it.positionInRoot.y }
        buttons[heights.indexOf(heights.min())].performClick()
        settle()
        val chooser = checkNotNull(shadowOf(compose.activity).nextStartedActivity)
        val intent = IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java)
        return checkNotNull(intent?.getStringExtra(Intent.EXTRA_TEXT))
    }

    @Test
    fun `instances are tested before they are saved`() {
        launch(follow = false)
        waitForText("Your feed starts here")
        click("Settings")
        waitForText("Open Twitter links in Lark")
        click(server.url("/").toString().trimEnd('/'))
        waitForText("Regular nitter instances won't work")
        // the one of this test only has a part of the API
        click("Test and save")
        waitForText("Lark can't use this address")
    }

    @Test
    fun `a protected instance asks for a login`() {
        password = Credentials.basic("ana", "secret")
        launch()
        waitForText("This instance is protected")
        // typing is up to UiTest, the dialog never gets idle here as time doesn't pass by itself
        val challenge = checkNotNull(container.authGate.challenge.value)
        container.authGate.submit(challenge, LarkCredentials("ana", "secret"))
        waitForText("Hello @someone!")
        waitFor("pictures") { requests.any { it.startsWith("/pic/") } }
    }

    @Test
    @Config(qualifiers = "w900dp-h600dp-night-320dpi")
    fun `large dark screens`() {
        launch()
        waitForText("Hello @someone!")
        screenshot("home-large-dark")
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
