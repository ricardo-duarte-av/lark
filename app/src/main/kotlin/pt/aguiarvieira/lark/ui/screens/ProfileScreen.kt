package pt.aguiarvieira.lark.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.api.AccountInfo
import pt.aguiarvieira.lark.data.api.Media
import pt.aguiarvieira.lark.data.api.ProfileTab
import pt.aguiarvieira.lark.data.api.TweetThread
import pt.aguiarvieira.lark.data.api.User
import pt.aguiarvieira.lark.data.api.media
import pt.aguiarvieira.lark.data.cursorSource
import pt.aguiarvieira.lark.links.Route
import pt.aguiarvieira.lark.links.UsersKind
import pt.aguiarvieira.lark.ui.Loaded
import pt.aguiarvieira.lark.ui.LocalContainer
import pt.aguiarvieira.lark.ui.LocalNavigator
import pt.aguiarvieira.lark.ui.LocalSession
import pt.aguiarvieira.lark.ui.components.ActionButton
import pt.aguiarvieira.lark.ui.components.Avatar
import pt.aguiarvieira.lark.ui.components.ConnectedButtons
import pt.aguiarvieira.lark.ui.components.ErrorState
import pt.aguiarvieira.lark.ui.components.LarkScaffold
import pt.aguiarvieira.lark.ui.components.LoadingState
import pt.aguiarvieira.lark.ui.components.MessageState
import pt.aguiarvieira.lark.ui.components.NameText
import pt.aguiarvieira.lark.ui.components.PagedList
import pt.aguiarvieira.lark.ui.components.RichText
import pt.aguiarvieira.lark.ui.components.ThreadCard
import pt.aguiarvieira.lark.ui.components.formatCount
import pt.aguiarvieira.lark.ui.components.formatDate
import pt.aguiarvieira.lark.ui.components.viewerRoute
import pt.aguiarvieira.lark.ui.rememberFeed
import pt.aguiarvieira.lark.ui.rememberItem
import pt.aguiarvieira.lark.ui.shareText
import pt.aguiarvieira.lark.ui.valueOrNull

@Composable
fun ProfileScreen(route: Route.Profile) {
    val context = LocalContext.current
    val api = LocalContainer.current.api
    val instance = LocalSession.current.instance
    val model = rememberItem("user") { api.user(route.username) }
    val state by model.state.collectAsStateWithLifecycle()
    val user = state.valueOrNull
    var showAbout by rememberSaveable { mutableStateOf(false) }

    LarkScaffold(
        // the name is right below, in the header
        title = "@${user?.username ?: route.username}",
        actions = {
            if (user != null) {
                ActionButton(Icons.Rounded.Info, stringResource(R.string.about_account), { showAbout = true })
                ActionButton(Icons.Rounded.Share, stringResource(R.string.share), {
                    context.shareText(instance.newBuilder().addPathSegment(user.username).build().toString())
                })
            }
        },
    ) { padding ->
        when (val current = state) {
            is Loaded.Loading -> LoadingState(Modifier.fillMaxSize().padding(padding))
            is Loaded.Failed -> ErrorState(current.error, model::reload, Modifier.fillMaxSize().padding(padding))
            is Loaded.Success -> ProfileContent(current.value, route, padding)
        }
    }
    if (showAbout && user != null) AboutSheet(user.username) { showAbout = false }
}

private val ProfileTab.label
    get() = when (this) {
        ProfileTab.TWEETS -> R.string.tab_tweets
        ProfileTab.REPLIES -> R.string.tab_replies
        ProfileTab.MEDIA -> R.string.tab_media
        ProfileTab.ARTICLES -> R.string.tab_articles
    }

@Composable
private fun ProfileContent(
    user: User,
    route: Route.Profile,
    padding: PaddingValues,
) {
    val api = LocalContainer.current.api
    var tab by rememberSaveable {
        mutableStateOf(ProfileTab.entries.firstOrNull { it.name == route.tab } ?: ProfileTab.TWEETS)
    }
    if (user.protected) {
        Column(Modifier.padding(padding).padding(horizontal = 12.dp)) {
            ProfileHeader(user)
            MessageState(Icons.Rounded.Lock, stringResource(R.string.protected_text))
        }
        return
    }
    // the lambda outlives this composition, so it needs its own copy of the tab
    val current = tab
    val feed = rememberFeed("tweets:$current", TweetThread::key) {
        cursorSource({ api.userTimeline(user.username, current, it) }, { it.cursor }, { it.threads })
    }
    PagedList(feed, padding, header = {
        item("header") { ProfileHeader(user) }
        item("tabs") { ConnectedButtons(ProfileTab.entries, tab, { tab = it }) { stringResource(it.label) } }
    }) { _, _, thread -> ThreadCard(thread) }
}

@Composable
private fun ProfileHeader(user: User) {
    val navigator = LocalNavigator.current
    Column(Modifier.padding(bottom = 8.dp), Arrangement.spacedBy(10.dp)) {
        Column {
            Banner(user)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp).offset(y = (-24).dp),
                Arrangement.SpaceBetween,
                Alignment.Bottom,
            ) {
                val shape = MaterialShapes.Cookie12Sided.toShape()
                Avatar(
                    user.toAuthor(),
                    Modifier.border(4.dp, MaterialTheme.colorScheme.surface, shape),
                    size = 104.dp,
                    shape = shape,
                    onClick = user.avatar?.let { { navigator.open(viewerRoute(listOf(Media(url = it)), 0)) } },
                )
                FollowButton(user)
            }
        }
        Column(Modifier.padding(horizontal = 12.dp).offset(y = (-16).dp), Arrangement.spacedBy(10.dp)) {
            NameText(user.toAuthor(), style = MaterialTheme.typography.headlineMediumEmphasized)
            if (user.bio.isNotEmpty()) RichText(user.bio)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                user.location?.ifBlank { null }?.let { Fact(Icons.Rounded.Place, it) }
                user.website?.ifBlank { null }?.let { url ->
                    val short = url.removePrefix("https://").removePrefix("http://").trimEnd('/')
                    Fact(Icons.Rounded.Link, short, Modifier.clickable { navigator.openUrl(url) })
                }
                user.joinedAt?.let {
                    Fact(Icons.Rounded.CalendarMonth, stringResource(R.string.joined, formatDate(it)))
                }
            }
            // lines up the text of the buttons with the rest
            Row(Modifier.offset(x = (-12).dp)) {
                TextButton(onClick = { navigator.open(Route.Users(UsersKind.FOLLOWING, user.username)) }) {
                    Text(stringResource(R.string.following_count, formatCount(user.stats.following)))
                }
                TextButton(onClick = { navigator.open(Route.Users(UsersKind.FOLLOWERS, user.username)) }) {
                    Text(stringResource(R.string.followers_count, formatCount(user.stats.followers)))
                }
            }
        }
    }
}

@Composable
private fun Banner(user: User) {
    val navigator = LocalNavigator.current
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(3f)
            .clip(MaterialTheme.shapes.extraLargeIncreased)
            .background(MaterialTheme.colorScheme.primaryContainer),
    ) {
        if (user.banner != null) {
            AsyncImage(
                model = LocalSession.current.instance.media(user.banner),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clickable {
                    navigator.open(viewerRoute(listOf(Media(url = user.banner)), 0))
                },
            )
        }
    }
}

@Composable
private fun FollowButton(user: User) {
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    val library by container.library.collectAsStateWithLifecycle()
    val following = library?.follows(user.username) == true
    ToggleButton(
        checked = following,
        onCheckedChange = { scope.launch { container.libraryStore.toggleFollow(user.toAuthor()) } },
        icon = {
            Icon(if (following) Icons.Rounded.Check else Icons.Rounded.PersonAdd, contentDescription = null)
        },
    ) {
        Text(stringResource(if (following) R.string.following_state else R.string.follow))
    }
}

@Composable
private fun Fact(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Row(modifier, Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AboutSheet(username: String, onDismiss: () -> Unit) {
    val api = LocalContainer.current.api
    // only loaded once opened, it costs the instance a request
    val model = rememberItem("about") { api.about(username) }
    val state by model.state.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            Text(
                stringResource(R.string.about_account),
                Modifier.padding(bottom = 12.dp),
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
            when (val current = state) {
                is Loaded.Loading -> LoadingState()
                is Loaded.Failed -> ErrorState(current.error, model::reload)
                is Loaded.Success -> {
                    val facts = aboutFacts(current.value)
                    facts.forEachIndexed { index, (label, value) ->
                        SegmentedListItem(
                            shapes = ListItemDefaults.segmentedShapes(index, facts.size),
                            supportingContent = { Text(value) },
                        ) {
                            Text(stringResource(label))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun aboutFacts(about: AccountInfo): List<Pair<Int, String>> = listOfNotNull(
    about.joinedAt?.let { R.string.about_joined to formatDate(it) },
    about.basedIn?.ifBlank { null }?.let { R.string.about_based_in to it },
    about.source?.ifBlank { null }?.let { R.string.about_source to it },
    about.verifiedSince?.let { R.string.about_verified_since to formatDate(it) },
    if (about.identityVerified) R.string.about_identity_verified to stringResource(R.string.yes) else null,
    about.affiliateUsername?.ifBlank { null }?.let { R.string.about_affiliate to "@$it" },
    R.string.about_renames to when (val last = about.lastUsernameChangeAt) {
        null -> about.usernameChanges.toString()
        else -> stringResource(R.string.about_renames_last, about.usernameChanges, formatDate(last))
    },
)
