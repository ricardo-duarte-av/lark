package pt.aguiarvieira.lark.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.api.ApiException
import pt.aguiarvieira.lark.ui.Loaded
import pt.aguiarvieira.lark.ui.LocalContainer
import pt.aguiarvieira.lark.ui.LocalNavigator
import pt.aguiarvieira.lark.ui.components.ErrorState
import pt.aguiarvieira.lark.ui.components.LarkScaffold
import pt.aguiarvieira.lark.ui.components.LoadingState
import pt.aguiarvieira.lark.ui.components.MessageState
import pt.aguiarvieira.lark.ui.rememberItem

/** Finds out where a short link leads, and is replaced by that. */
@Composable
fun ResolveScreen(path: String) {
    val api = LocalContainer.current.api
    val navigator = LocalNavigator.current
    val model = rememberItem("link") {
        api.resolve(path)?.toString() ?: throw ApiException.Rejected("link_not_found", path)
    }
    val state by model.state.collectAsStateWithLifecycle()

    LaunchedEffect(state) {
        val target = (state as? Loaded.Success)?.value ?: return@LaunchedEffect
        navigator.back()
        navigator.openUrl(target)
    }
    LarkScaffold(title = "") { padding ->
        val modifier = Modifier.fillMaxSize().padding(padding)
        when (val current = state) {
            is Loaded.Failed -> ErrorState(current.error, model::reload, modifier)
            else -> LoadingState(modifier)
        }
    }
}

@Composable
fun UnsupportedScreen(url: String) {
    val navigator = LocalNavigator.current
    LarkScaffold(title = "") { padding ->
        MessageState(
            icon = Icons.Rounded.LinkOff,
            title = stringResource(R.string.unsupported_title),
            text = stringResource(R.string.unsupported_text),
            action = stringResource(R.string.open_in_browser),
            onAction = { navigator.openInBrowser(url) },
            modifier = Modifier.fillMaxSize().padding(padding),
        )
    }
}
