package pt.aguiarvieira.lark.ui

import androidx.compose.runtime.staticCompositionLocalOf
import okhttp3.HttpUrl
import pt.aguiarvieira.lark.data.AppContainer
import pt.aguiarvieira.lark.data.api.InstanceUrl
import pt.aguiarvieira.lark.data.api.Tweet
import pt.aguiarvieira.lark.data.store.Library
import pt.aguiarvieira.lark.links.Route

/** Where content comes from. Whatever was loaded in one session has to be loaded again in another. */
data class Session(val instance: HttpUrl = InstanceUrl.default, val revision: Int = 0)

interface Navigator {
    fun open(route: Route)

    /** Opens links to Twitter in the app, and others in the browser. */
    fun openUrl(url: String)

    /** Like [openUrl], but going back from there skips the current screen. */
    fun replaceWithUrl(url: String)

    fun openInBrowser(url: String)

    fun back()
}

class Bookmarks(private val library: Library, val toggle: (Tweet) -> Unit) {
    operator fun contains(tweet: Tweet) = library.hasBookmark(tweet.id)
}

val LocalContainer = staticCompositionLocalOf<AppContainer> { error("No container") }
val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator") }
val LocalSession = staticCompositionLocalOf { Session() }
val LocalBookmarks = staticCompositionLocalOf { Bookmarks(Library()) {} }
