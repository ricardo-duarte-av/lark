package pt.aguiarvieira.lark.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Badge
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.api.Author
import pt.aguiarvieira.lark.data.api.media
import pt.aguiarvieira.lark.ui.ItemViewModel
import pt.aguiarvieira.lark.ui.Loaded
import pt.aguiarvieira.lark.ui.LocalContainer
import pt.aguiarvieira.lark.ui.LocalSession
import pt.aguiarvieira.lark.ui.components.ErrorState
import pt.aguiarvieira.lark.ui.components.LarkScaffold
import pt.aguiarvieira.lark.ui.components.LoadingState
import pt.aguiarvieira.lark.ui.components.MessageState
import pt.aguiarvieira.lark.ui.components.Stream
import pt.aguiarvieira.lark.ui.components.UserItem
import pt.aguiarvieira.lark.ui.components.VideoPlayer
import pt.aguiarvieira.lark.ui.components.formatCount
import pt.aguiarvieira.lark.ui.components.formatDateTime
import pt.aguiarvieira.lark.ui.components.withMargins
import pt.aguiarvieira.lark.ui.rememberItem

@Composable
fun BroadcastScreen(id: String) {
    val api = LocalContainer.current.api
    val model = rememberItem("broadcast") { api.broadcast(id) }
    LiveScreen(model) { broadcast ->
        LiveInfo(
            title = broadcast.title,
            live = broadcast.live,
            audience = stringResource(R.string.viewers_count, formatCount(broadcast.viewers)),
            startedAt = broadcast.startedAt,
            stream = broadcast.stream,
        )
        People(stringResource(R.string.host), listOfNotNull(broadcast.host))
    }
}

@Composable
fun SpaceScreen(id: String) {
    val api = LocalContainer.current.api
    val model = rememberItem("space") { api.space(id) }
    LiveScreen(model) { space ->
        LiveInfo(
            title = space.title,
            live = space.live,
            audience = stringResource(R.string.listeners_count, formatCount(space.listeners)),
            startedAt = space.startedAt,
            stream = space.stream,
        )
        val hosts = (listOfNotNull(space.host) + space.admins).distinctBy { it.username }
        People(stringResource(R.string.host), hosts)
        People(stringResource(R.string.speakers), space.speakers - hosts.toSet())
    }
}

@Composable
private fun <T : Any> LiveScreen(model: ItemViewModel<T>, content: @Composable ColumnScope.(T) -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    LarkScaffold(title = stringResource(R.string.live)) { padding ->
        when (val current = state) {
            is Loaded.Loading -> LoadingState(Modifier.fillMaxSize().padding(padding))
            is Loaded.Failed -> ErrorState(current.error, model::reload, Modifier.fillMaxSize().padding(padding))
            is Loaded.Success -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding.withMargins()),
                Arrangement.spacedBy(12.dp),
            ) {
                content(current.value)
            }
        }
    }
}

@Composable
private fun LiveInfo(title: String, live: Boolean, audience: String, startedAt: Long?, stream: String?) {
    val url = LocalSession.current.instance.media(stream)
    if (url != null) {
        VideoPlayer(
            Stream(url, isHls = true),
            active = true,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9).clip(MaterialTheme.shapes.extraLarge),
        )
    } else {
        MessageState(Icons.Rounded.VideocamOff, stringResource(R.string.no_stream))
    }
    if (live) Badge { Text(stringResource(R.string.live)) }
    Text(title, style = MaterialTheme.typography.headlineSmallEmphasized)
    val status = if (live) null else stringResource(R.string.ended)
    Text(
        listOfNotNull(status, audience, startedAt?.let(::formatDateTime)).joinToString(" · "),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun People(label: String, people: List<Author>) {
    if (people.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        Text(label, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.titleMediumEmphasized)
        people.forEachIndexed { index, person -> UserItem(person, index, people.size) }
    }
}
