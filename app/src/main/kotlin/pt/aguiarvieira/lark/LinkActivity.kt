package pt.aguiarvieira.lark

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import pt.aguiarvieira.lark.links.TwitterLinks
import pt.aguiarvieira.lark.ui.LarkApp

/**
 * Shows what other apps open or share. Each link has a task of its own with nothing below it,
 * so the system itself leads back to the other app, predictive animation included.
 */
class LinkActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as LarkApplication).container
        splash.setKeepOnScreenCondition { !container.isLoaded }
        val link = intent.link()
        setContent { LarkApp(container, onExit = ::finish, link = link) }
    }

    /** The link to open, empty if something without one was shared. */
    private fun Intent.link(): String = when (action) {
        Intent.ACTION_SEND -> getStringExtra(Intent.EXTRA_TEXT)?.let(TwitterLinks::findUrl)
        else -> dataString
    }.orEmpty()
}
