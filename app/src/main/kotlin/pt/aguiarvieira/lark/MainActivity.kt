package pt.aguiarvieira.lark

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import pt.aguiarvieira.lark.ui.LarkApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as LarkApplication).container
        splash.setKeepOnScreenCondition { !container.isLoaded }
        setContent { LarkApp(container, onExit = ::finish) }
    }
}
