package pt.aguiarvieira.lark.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import okhttp3.HttpUrl
import pt.aguiarvieira.lark.BuildConfig
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.AppContainer
import pt.aguiarvieira.lark.data.api.ApiException
import pt.aguiarvieira.lark.data.api.DefaultInstance
import pt.aguiarvieira.lark.data.api.InstanceUrl
import pt.aguiarvieira.lark.data.api.LarkApi
import pt.aguiarvieira.lark.data.store.ThemeMode
import pt.aguiarvieira.lark.ui.LocalContainer
import pt.aguiarvieira.lark.ui.LocalNavigator
import pt.aguiarvieira.lark.ui.LocalSession
import pt.aguiarvieira.lark.ui.components.ConnectedButtons
import pt.aguiarvieira.lark.ui.components.ErrorText
import pt.aguiarvieira.lark.ui.components.LarkScaffold
import pt.aguiarvieira.lark.ui.components.errorText
import pt.aguiarvieira.lark.ui.components.withMargins
import pt.aguiarvieira.lark.ui.theme.groupColors
import pt.aguiarvieira.lark.data.store.Settings as LarkSettings

private const val SourceUrl = "https://github.com/ricardo-duarte-av/lark"

@Composable
fun SettingsScreen() {
    val container = LocalContainer.current
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val settings = container.settings.collectAsStateWithLifecycle().value ?: return
    val update = { change: (LarkSettings) -> LarkSettings ->
        scope.launch { container.settingsStore.update(change) }
        Unit
    }

    LarkScaffold(title = stringResource(R.string.nav_settings), topLevel = true) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding.withMargins()),
            Arrangement.spacedBy(20.dp),
        ) {
            Group(stringResource(R.string.settings_instance)) { InstanceItems(container) }
            Group(stringResource(R.string.settings_appearance)) { AppearanceItems(settings, update) }
            Group(stringResource(R.string.settings_feed)) {
                SwitchItem(
                    Icons.Rounded.Repeat,
                    stringResource(R.string.settings_hide_retweets),
                    settings.hideRetweets,
                    { update { current -> current.copy(hideRetweets = it) } },
                )
            }
            Group(stringResource(R.string.settings_links)) {
                Item(
                    Icons.Rounded.Link,
                    stringResource(R.string.settings_open_links),
                    stringResource(R.string.settings_open_links_text),
                    onClick = context::openLinkSettings,
                )
            }
            Group(stringResource(R.string.settings_about)) {
                Item(
                    Icons.Rounded.Info,
                    stringResource(R.string.app_name),
                    stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                    index = 0,
                    count = 2,
                )
                Item(
                    Icons.Rounded.Code,
                    stringResource(R.string.settings_source),
                    SourceUrl.removePrefix("https://"),
                    index = 1,
                    count = 2,
                    onClick = { navigator.openInBrowser(SourceUrl) },
                )
            }
        }
    }
}

/** Android 12 made users approve links in a screen of its own. */
private fun Context.openLinkSettings() {
    val app = "package:$packageName".toUri()
    val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return startActivity(details)
    try {
        startActivity(Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, app))
    } catch (_: ActivityNotFoundException) {
        startActivity(details)
    }
}

@Composable
private fun InstanceItems(container: AppContainer) {
    val session = LocalSession.current
    val credentials = remember(session) { container.authGate.credentials(session.instance) }
    var editing by rememberSaveable { mutableStateOf(false) }
    val count = if (credentials == null) 1 else 2

    Item(
        Icons.Rounded.Dns,
        session.instance.toString().removePrefix("https://").trimEnd('/'),
        stringResource(R.string.settings_instance_text),
        count = count,
        onClick = { editing = true },
    )
    if (credentials != null) {
        Item(
            Icons.AutoMirrored.Rounded.Logout,
            stringResource(R.string.settings_sign_out),
            stringResource(R.string.settings_signed_in_as, credentials.username),
            index = 1,
            count = count,
            onClick = { container.authGate.signOut(session.instance) },
        )
    }
    if (editing) InstanceDialog(container, session.instance) { editing = false }
}

@Composable
private fun InstanceDialog(container: AppContainer, current: HttpUrl, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf(current.toString()) }
    var checking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<ApiException?>(null) }
    val url = InstanceUrl.parse(text)

    fun save() {
        if (url == null || checking) return
        checking = true
        error = null
        scope.launch {
            error = checkInstance(container, url)
            checking = false
            if (error == null) {
                container.settingsStore.update { it.copy(instance = url.toString()) }
                onDismiss()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Dns, contentDescription = null) },
        title = { Text(stringResource(R.string.settings_instance)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.settings_instance_url)) },
                    singleLine = true,
                    isError = url == null || error != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                )
                when {
                    url == null -> ErrorText(stringResource(R.string.settings_instance_invalid))
                    !url.isHttps -> ErrorText(stringResource(R.string.settings_instance_insecure))
                }
                error?.let { ErrorText(errorText(it)) }
                TextButton(onClick = { text = DefaultInstance }) {
                    Text(stringResource(R.string.settings_instance_reset))
                }
            }
        },
        confirmButton = {
            Button(onClick = ::save, shapes = ButtonDefaults.shapes(), enabled = url != null && !checking) {
                if (checking) LoadingIndicator() else Text(stringResource(R.string.settings_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Returns what's wrong with an instance, if anything. */
private suspend fun checkInstance(container: AppContainer, url: HttpUrl): ApiException? = try {
    LarkApi(container.httpClient) { url }.instance()
    null
} catch (_: ApiException.AuthRequired) {
    // it can only be checked after logging in, which is asked for once it's in use
    null
} catch (e: ApiException) {
    e
}

@Composable
private fun AppearanceItems(settings: LarkSettings, update: ((LarkSettings) -> LarkSettings) -> Unit) {
    val hasDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val count = if (hasDynamicColor) 2 else 1
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(0, count),
        colors = groupColors(),
        supportingContent = {
            ConnectedButtons(
                ThemeMode.entries,
                settings.theme,
                { theme -> update { it.copy(theme = theme) } },
                Modifier.padding(top = 8.dp),
            ) {
                stringResource(
                    when (it) {
                        ThemeMode.SYSTEM -> R.string.theme_system
                        ThemeMode.LIGHT -> R.string.theme_light
                        ThemeMode.DARK -> R.string.theme_dark
                    },
                )
            }
        },
    ) {
        Text(stringResource(R.string.settings_theme))
    }
    if (hasDynamicColor) {
        SwitchItem(
            Icons.Rounded.Palette,
            stringResource(R.string.settings_dynamic_color),
            settings.dynamicColor,
            { enabled -> update { it.copy(dynamicColor = enabled) } },
            text = stringResource(R.string.settings_dynamic_color_text),
            index = 1,
            count = count,
        )
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        Text(
            title,
            Modifier.padding(start = 12.dp, bottom = 8.dp),
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.primary,
        )
        content()
    }
}

@Composable
private fun Item(
    icon: ImageVector,
    title: String,
    text: String,
    index: Int = 0,
    count: Int = 1,
    onClick: (() -> Unit)? = null,
) {
    val shapes = ListItemDefaults.segmentedShapes(index, count)
    val leading = @Composable { Icon(icon, contentDescription = null) }
    val supporting = @Composable { Text(text) }
    if (onClick == null) {
        SegmentedListItem(
            shapes = shapes,
            colors = groupColors(),
            leadingContent = leading,
            supportingContent = supporting,
        ) {
            Text(title)
        }
    } else {
        SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            colors = groupColors(),
            leadingContent = leading,
            supportingContent = supporting,
        ) {
            Text(title)
        }
    }
}

@Composable
private fun SwitchItem(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    text: String? = null,
    index: Int = 0,
    count: Int = 1,
) {
    SegmentedListItem(
        checked = checked,
        onCheckedChange = onChange,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = groupColors(),
        leadingContent = { Icon(icon, contentDescription = null) },
        // the whole item is the switch
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        supportingContent = text?.let { { Text(it) } },
    ) {
        Text(title)
    }
}
