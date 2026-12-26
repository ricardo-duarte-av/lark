package pt.aguiarvieira.lark

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import pt.aguiarvieira.lark.data.api.AuthChallenge
import pt.aguiarvieira.lark.data.api.Conversation
import pt.aguiarvieira.lark.data.api.Credentials
import pt.aguiarvieira.lark.data.api.InstanceUrl
import pt.aguiarvieira.lark.data.api.LarkJson
import pt.aguiarvieira.lark.data.api.Tweet
import pt.aguiarvieira.lark.data.store.Library
import pt.aguiarvieira.lark.data.store.ThemeMode
import pt.aguiarvieira.lark.links.Route
import pt.aguiarvieira.lark.ui.Bookmarks
import pt.aguiarvieira.lark.ui.LocalBookmarks
import pt.aguiarvieira.lark.ui.LocalNavigator
import pt.aguiarvieira.lark.ui.LocalSession
import pt.aguiarvieira.lark.ui.Navigator
import pt.aguiarvieira.lark.ui.Session
import pt.aguiarvieira.lark.ui.components.AuthDialog
import pt.aguiarvieira.lark.ui.components.ConnectedButtons
import pt.aguiarvieira.lark.ui.components.TweetCard
import pt.aguiarvieira.lark.ui.theme.LarkTheme
import pt.aguiarvieira.lark.ui.theme.segmentShape

@RunWith(RobolectricTestRunner::class)
class UiTest {
    @get:Rule
    val compose = createComposeRule()

    private val opened = mutableListOf<Route>()
    private val navigator = object : Navigator {
        override fun open(route: Route) {
            opened += route
        }

        override fun openUrl(url: String) = Unit
        override fun replaceWithUrl(url: String) = Unit
        override fun openInBrowser(url: String) = Unit
        override fun back() = Unit
    }

    @Test
    fun `tweets show their content and open`() {
        val tweet = LarkJson.decodeFromString<Conversation>(Fixtures.conversation).tweet
        val bookmarked = mutableListOf<Tweet>()
        compose.setContent {
            LarkTheme(ThemeMode.LIGHT, dynamicColor = false) {
                CompositionLocalProvider(
                    LocalNavigator provides navigator,
                    // nowhere, so that no pictures are loaded
                    LocalSession provides Session("http://localhost:1/".toHttpUrl()),
                    LocalBookmarks provides Bookmarks(Library()) { bookmarked += it },
                ) {
                    TweetCard(tweet, segmentShape(0, 1))
                }
            }
        }
        compose.onNodeWithText("Hello @someone!", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Deleted", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("1:05", useUnmergedTree = true).assertExists()

        compose.onNodeWithContentDescription("Bookmark").performClick()
        assertEquals(listOf(tweet), bookmarked)

        compose.onNodeWithContentDescription("Space").performClick()
        compose.onNodeWithContentDescription("Video").performClick()
        assertEquals(Route.Profile("space"), opened[0])
        assertTrue(opened[1] is Route.Viewer)
    }

    @Test
    fun `the login dialog needs both fields`() {
        var submitted: Credentials? = null
        compose.setContent {
            LarkTheme(ThemeMode.DARK, dynamicColor = false) {
                AuthDialog(
                    AuthChallenge(InstanceUrl.default, "Private", rejected = true),
                    onSubmit = { submitted = it },
                    onDismiss = {},
                )
            }
        }
        compose.onNodeWithText("Wrong username or password.").assertIsDisplayed()
        compose.onNodeWithText("Sign in").assertIsNotEnabled()
        compose.onNodeWithText("Username").performTextInput("ana")
        compose.onNodeWithText("Password").performTextInput("secret")
        compose.onNodeWithText("Sign in").performClick()
        assertEquals(Credentials("ana", "secret"), submitted)
    }

    @Test
    fun `connected buttons select one option`() {
        var selected by mutableStateOf("One")
        compose.setContent {
            LarkTheme(ThemeMode.LIGHT, dynamicColor = false) {
                ConnectedButtons(listOf("One", "Two"), selected, { selected = it }) { it }
            }
        }
        compose.onNodeWithText("Two").performClick()
        compose.onNodeWithText("Two").assertIsOn()
        assertEquals("Two", selected)
    }
}
