package pt.aguiarvieira.lark.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.coroutines.launch
import okhttp3.HttpUrl
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.AppContainer
import pt.aguiarvieira.lark.data.instanceUrl
import pt.aguiarvieira.lark.links.Route
import pt.aguiarvieira.lark.links.TwitterLinks
import pt.aguiarvieira.lark.ui.components.AuthDialog
import pt.aguiarvieira.lark.ui.components.isWideWindow
import pt.aguiarvieira.lark.ui.screens.ArticleScreen
import pt.aguiarvieira.lark.ui.screens.BroadcastScreen
import pt.aguiarvieira.lark.ui.screens.CommunityScreen
import pt.aguiarvieira.lark.ui.screens.HistoryScreen
import pt.aguiarvieira.lark.ui.screens.HomeScreen
import pt.aguiarvieira.lark.ui.screens.LibraryScreen
import pt.aguiarvieira.lark.ui.screens.ListBySlugScreen
import pt.aguiarvieira.lark.ui.screens.ListScreen
import pt.aguiarvieira.lark.ui.screens.ProfileScreen
import pt.aguiarvieira.lark.ui.screens.ResolveScreen
import pt.aguiarvieira.lark.ui.screens.SearchScreen
import pt.aguiarvieira.lark.ui.screens.SettingsScreen
import pt.aguiarvieira.lark.ui.screens.SpaceScreen
import pt.aguiarvieira.lark.ui.screens.TweetScreen
import pt.aguiarvieira.lark.ui.screens.UnsupportedScreen
import pt.aguiarvieira.lark.ui.screens.UsersScreen
import pt.aguiarvieira.lark.ui.screens.ViewerScreen
import pt.aguiarvieira.lark.ui.theme.LarkTheme

/**
 * @param onExit called to go back from the first screen
 * @param link one to start with instead of the home screen, empty if there was none in what the app was given
 */
@Composable
fun LarkApp(container: AppContainer, onExit: () -> Unit, link: String? = null) {
    val settings = container.settings.collectAsStateWithLifecycle().value ?: return
    val library = container.library.collectAsStateWithLifecycle().value ?: return
    val revision by container.authGate.revision.collectAsStateWithLifecycle()
    val challenge by container.authGate.challenge.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = rememberNavController()
    val session = remember(settings.instance, revision) { Session(settings.instanceUrl, revision) }
    val currentOnExit by rememberUpdatedState(onExit)
    val navigator = remember(controller, context, session.instance) {
        AppNavigator(controller, context, session.instance) { currentOnExit() }
    }
    // stays the same if the instance is changed later on
    val start = remember(link) { if (link == null) Route.Home else TwitterLinks.parse(link, session.instance) }
    if (start == null) {
        LaunchedEffect(Unit) {
            Toast.makeText(context, R.string.no_link, Toast.LENGTH_SHORT).show()
            currentOnExit()
        }
        return
    }
    val bookmarks = remember(library) {
        Bookmarks(library) { tweet -> scope.launch { container.libraryStore.toggleBookmark(tweet) } }
    }

    LarkTheme(settings.theme, settings.dynamicColor) {
        CompositionLocalProvider(
            LocalContainer provides container,
            LocalNavigator provides navigator,
            LocalSession provides session,
            LocalBookmarks provides bookmarks,
        ) {
            AppFrame(controller, navigator, start)
            challenge?.let {
                AuthDialog(
                    challenge = it,
                    onSubmit = { credentials -> container.authGate.submit(it, credentials) },
                    onDismiss = container.authGate::dismiss,
                )
            }
        }
    }
}

private class AppNavigator(
    private val controller: NavController,
    private val context: Context,
    private val instance: HttpUrl,
    private val onExit: () -> Unit,
) : Navigator {
    private val isFirstScreen get() = controller.previousBackStackEntry == null

    override fun open(route: Route) {
        if (route == Route.Home) openTab(route) else controller.navigate(route)
    }

    fun openTab(route: Route) = controller.navigate(route) {
        popUpTo(controller.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    override fun openUrl(url: String) {
        when (val route = TwitterLinks.parse(url, instance)) {
            null -> openInBrowser(url)
            else -> open(route)
        }
    }

    override fun replaceWithUrl(url: String) {
        val route = TwitterLinks.parse(url, instance)
        val current = controller.currentDestination
        if (route != null && current != null && isFirstScreen) {
            // going back would leave the app
            controller.navigate(route) { popUpTo(current.id) { inclusive = true } }
        } else {
            back()
            openUrl(url)
        }
    }

    override fun openInBrowser(url: String) = context.openBrowser(url)

    override fun back() {
        if (isFirstScreen) onExit() else controller.popBackStack()
    }
}

private enum class Tab(val route: Route, val label: Int, val icon: ImageVector, val selectedIcon: ImageVector) {
    HOME(Route.Home, R.string.nav_home, Icons.Outlined.Home, Icons.Rounded.Home),
    SEARCH(Route.Search(), R.string.nav_search, Icons.Outlined.Search, Icons.Rounded.Search),
    LIBRARY(Route.Library, R.string.nav_library, Icons.Outlined.VideoLibrary, Icons.Rounded.VideoLibrary),
    SETTINGS(Route.Settings, R.string.nav_settings, Icons.Outlined.Settings, Icons.Rounded.Settings),
    ;

    fun isSelected(destination: NavDestination?) = destination?.hasRoute(route::class) == true
}

@Composable
private fun AppFrame(controller: NavHostController, navigator: AppNavigator, start: Route) {
    val entry by controller.currentBackStackEntryAsState()
    val current = Tab.entries.firstOrNull { it.isSelected(entry?.destination) }
    val wide = isWideWindow()

    Row(Modifier.fillMaxSize()) {
        if (wide && current != null) {
            WideNavigationRail {
                Tab.entries.forEach { tab ->
                    WideNavigationRailItem(
                        selected = tab == current,
                        onClick = { navigator.openTab(tab.route) },
                        icon = { TabIcon(tab, tab == current) },
                        label = { Text(stringResource(tab.label)) },
                        railExpanded = false,
                    )
                }
            }
        }
        Scaffold(
            modifier = Modifier.weight(1f),
            bottomBar = {
                if (!wide && current != null) {
                    ShortNavigationBar {
                        Tab.entries.forEach { tab ->
                            ShortNavigationBarItem(
                                selected = tab == current,
                                onClick = { navigator.openTab(tab.route) },
                                icon = { TabIcon(tab, tab == current) },
                                label = { Text(stringResource(tab.label)) },
                            )
                        }
                    }
                }
            },
            contentWindowInsets = WindowInsets(0),
        ) { padding ->
            Screens(controller, start, Modifier.padding(padding).consumeWindowInsets(padding))
        }
    }
}

@Composable
private fun TabIcon(tab: Tab, selected: Boolean) {
    // the label next to it describes it
    Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null)
}

@Composable
private fun Screens(controller: NavHostController, start: Route, modifier: Modifier = Modifier) {
    val motion = MaterialTheme.motionScheme
    NavHost(
        navController = controller,
        startDestination = start,
        modifier = modifier,
        enterTransition = {
            fadeIn(motion.defaultEffectsSpec()) + slideInHorizontally(motion.defaultSpatialSpec()) { it / 6 }
        },
        exitTransition = { fadeOut(motion.fastEffectsSpec()) },
        popEnterTransition = { fadeIn(motion.defaultEffectsSpec()) },
        popExitTransition = {
            fadeOut(motion.fastEffectsSpec()) + slideOutHorizontally(motion.defaultSpatialSpec()) { it / 6 }
        },
    ) {
        composable<Route.Home> { HomeScreen() }
        composable<Route.Search> { SearchScreen(it.toRoute()) }
        composable<Route.Library> { LibraryScreen() }
        composable<Route.Settings> { SettingsScreen() }
        composable<Route.Profile> { ProfileScreen(it.toRoute()) }
        composable<Route.Tweet> { TweetScreen(it.toRoute<Route.Tweet>().id) }
        composable<Route.History> { HistoryScreen(it.toRoute<Route.History>().id) }
        composable<Route.Article> { ArticleScreen(it.toRoute<Route.Article>().id) }
        composable<Route.TwitterList> { ListScreen(it.toRoute<Route.TwitterList>().id) }
        composable<Route.ListBySlug> { ListBySlugScreen(it.toRoute()) }
        composable<Route.Community> { CommunityScreen(it.toRoute<Route.Community>().id) }
        composable<Route.Users> { UsersScreen(it.toRoute()) }
        composable<Route.Broadcast> { BroadcastScreen(it.toRoute<Route.Broadcast>().id) }
        composable<Route.Space> { SpaceScreen(it.toRoute<Route.Space>().id) }
        composable<Route.Viewer> { ViewerScreen(it.toRoute()) }
        composable<Route.Resolve> { ResolveScreen(it.toRoute<Route.Resolve>().path) }
        composable<Route.Unsupported> { UnsupportedScreen(it.toRoute<Route.Unsupported>().url) }
    }
}
