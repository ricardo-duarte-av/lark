package pt.aguiarvieira.lark

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import okhttp3.Credentials
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pt.aguiarvieira.lark.data.api.Credentials as LarkCredentials

/** Goes through the app against a fake instance, [ScreenshotTest] takes pictures of it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h860dp-420dpi")
class AppTest : AppHarness() {
    @Test
    fun `home, a tweet and its author`() {
        launch()
        waitForText("Hello @someone!")

        compose.onAllNodes(hasText("Hello @someone!", substring = true)).onFirst().performClick()
        waitForText("Most liked")
        waitForText("A reply")

        compose.onAllNodes(hasContentDescription("Space")).onFirst().performClick()
        waitForText("Exploring the universe")
    }

    @Test
    fun `tabs can be switched back and forth`() {
        launch(follow = false)
        waitForText("Your feed starts here")
        click("Library")
        waitForText("You aren't following anyone yet")
        click("Settings")
        waitForText("Open Twitter links in Lark")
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
    }
}
