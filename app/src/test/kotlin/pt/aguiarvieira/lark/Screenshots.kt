package pt.aguiarvieira.lark

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Takes pictures of the main screens in build/screenshots/[device], for the screenshots
 * workflow. These only run with `-Pscreenshots`, and then they are the only tests that do.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class Screenshots(private val device: String) : AppHarness() {
    private fun save(name: String) = screenshot("$device/$name")

    @Test
    fun home() {
        launch()
        waitForText("Hello @someone!")
        save("1-home")
    }

    @Test
    fun tweet() {
        launch()
        waitForText("Hello @someone!")
        compose.onAllNodes(hasText("Hello @someone!", substring = true)).onFirst().performClick()
        waitForText("Most liked")
        waitForText("A reply")
        save("2-tweet")
    }

    @Test
    fun profile() {
        launch()
        waitForText("Hello @someone!")
        compose.onAllNodes(hasContentDescription("Space")).onFirst().performClick()
        waitForText("Exploring the universe")
        save("3-profile")
    }

    @Test
    fun search() {
        launch(link = "https://x.com/search?q=%23launch")
        waitForText("Hello @someone!")
        save("4-search")
    }

    @Test
    fun library() {
        launch()
        waitForText("Hello @someone!")
        click("Library")
        waitForText("@space")
        save("5-library")
    }

    @Test
    fun settings() {
        launch()
        waitForText("Hello @someone!")
        click("Settings")
        waitForText("Open Twitter links in Lark")
        save("6-settings")
    }
}

@Config(qualifiers = "w400dp-h860dp-420dpi")
class PhoneScreenshots : Screenshots("phone")

@Config(qualifiers = "w400dp-h860dp-night-420dpi")
class PhoneDarkScreenshots : Screenshots("phone-dark")

@Config(qualifiers = "w1280dp-h800dp-land-240dpi")
class TabletScreenshots : Screenshots("tablet")
