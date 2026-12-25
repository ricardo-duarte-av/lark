package pt.aguiarvieira.lark

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import pt.aguiarvieira.lark.links.TwitterLinks
import pt.aguiarvieira.lark.ui.LarkApp

class MainActivity : ComponentActivity() {
    private val incomingLink = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as LarkApplication).container
        splash.setKeepOnScreenCondition { container.settings.value == null || container.library.value == null }
        // when restored, the link is on the back stack already
        if (savedInstanceState == null) incomingLink.value = intent.link()

        setContent {
            val link by incomingLink.collectAsStateWithLifecycle()
            LarkApp(container, link, onLinkHandled = { incomingLink.value = null })
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingLink.value = intent.link()
    }

    /** The link to open, empty if something without one was shared. */
    private fun Intent.link(): String? = when (action) {
        Intent.ACTION_VIEW -> dataString
        Intent.ACTION_SEND -> getStringExtra(Intent.EXTRA_TEXT)?.let(TwitterLinks::findUrl).orEmpty()
        else -> null
    }
}
